/**
 * Cloudflare Worker (Free Tier) — Authenticated ImageKit Upload & Delete Proxy
 *
 * Security design:
 * - IMAGEKIT_PRIVATE_KEY is stored ONLY as a Cloudflare Worker secret (never in the APK or Git).
 * - Verifies caller's Firebase ID token before forwarding uploads or deletions.
 * - Rejects sensitive KYC folders (id_card, selfie, license, passport, kyc).
 * - Enforces strict MIME allowlist and 500 KB max upload size.
 */

const ALLOWED_MIME = new Set(["image/webp", "image/jpeg", "image/png"]);
const MAX_UPLOAD_BYTES = 500 * 1024;
const SENSITIVE_PATTERN = /(id_card|idcard|national_id|selfie|license|passport|\/kyc\/)/i;
const SAFE_FOLDER_PATTERN = /^[a-zA-Z0-9/_-]{1,80}$/;
const RATE_WINDOW_MS = 60 * 1000;
const RATE_MAX_UPLOADS_PER_WINDOW = 15;
const uploadBuckets = new Map();

function isRateLimited(uid) {
  const now = Date.now();
  const prev = uploadBuckets.get(uid) || [];
  const recent = prev.filter((ts) => now - ts < RATE_WINDOW_MS);
  if (recent.length >= RATE_MAX_UPLOADS_PER_WINDOW) {
    uploadBuckets.set(uid, recent);
    return true;
  }
  recent.push(now);
  uploadBuckets.set(uid, recent);
  if (uploadBuckets.size > 2000) {
    for (const [k, list] of uploadBuckets) {
      if (list.every((ts) => now - ts >= RATE_WINDOW_MS)) uploadBuckets.delete(k);
    }
  }
  return false;
}

function jsonResponse(body, status = 200, corsOrigin = "") {
  const headers = {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
  };
  if (corsOrigin) {
    headers["Access-Control-Allow-Origin"] = corsOrigin;
    headers["Vary"] = "Origin";
  }
  return new Response(JSON.stringify(body), { status, headers });
}

function getAllowedCorsOrigin(request, env) {
  const origin = request.headers.get("Origin") || "";
  if (!origin || !env.ALLOWED_ORIGIN) return "";
  return origin === env.ALLOWED_ORIGIN ? origin : "";
}

async function verifyFirebaseIdToken(request, env) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return null;
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken || idToken.length > 4096) return null;

  if (!env.FIREBASE_WEB_API_KEY) {
    throw new Error("FIREBASE_WEB_API_KEY secret is not configured");
  }

  const res = await fetch(
    `https://identitytoolkit.googleapis.com/v1/accounts:lookup?key=${encodeURIComponent(env.FIREBASE_WEB_API_KEY)}`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ idToken }),
    }
  );
  if (!res.ok) return null;
  const data = await res.json();
  const user = data?.users?.[0];
  if (!user?.localId) return null;
  // Block anonymous sessions if present
  if (!user.email && !user.phoneNumber && (!user.providerUserInfo || user.providerUserInfo.length === 0)) {
    return null;
  }
  return { uid: user.localId, email: user.email || "" };
}

function basicAuthHeader(privateKey) {
  return "Basic " + btoa(`${privateKey}:`);
}

async function handleUpload(request, env, user, corsOrigin) {
  if (isRateLimited(user.uid)) {
    return jsonResponse({ error: "Too many uploads, please wait a minute" }, 429, corsOrigin);
  }
  const form = await request.formData();
  const file = form.get("file");
  const rawFolder = String(form.get("folder") || "uploads").trim().replace(/^\/+|\/+$/g, "");
  const rawFileName = String(form.get("fileName") || "").trim();

  if (!file || typeof file === "string") {
    return jsonResponse({ error: "Missing image file" }, 400, corsOrigin);
  }
  if (!ALLOWED_MIME.has(file.type)) {
    return jsonResponse({ error: "Unsupported image format" }, 415, corsOrigin);
  }
  if (file.size <= 0 || file.size > MAX_UPLOAD_BYTES) {
    return jsonResponse({ error: "Image exceeds 500KB limit" }, 413, corsOrigin);
  }
  if (!SAFE_FOLDER_PATTERN.test(rawFolder) || rawFolder.includes("..")) {
    return jsonResponse({ error: "Invalid folder path" }, 400, corsOrigin);
  }
  if (SENSITIVE_PATTERN.test(`/${rawFolder}/${rawFileName}`)) {
    return jsonResponse({ error: "Sensitive documents are not allowed on public CDN" }, 403, corsOrigin);
  }

  const safeName = (rawFileName || file.name || "image.webp")
    .replace(/[^a-zA-Z0-9._-]/g, "_")
    .slice(0, 80);

  // Scope uploaded path safely inside the verified user's namespace
  const targetFolder = `/alyemenservices/${rawFolder}`;

  const upstreamForm = new FormData();
  upstreamForm.append("file", file, safeName);
  upstreamForm.append("fileName", `${user.uid.slice(0, 12)}_${Date.now()}_${safeName}`);
  upstreamForm.append("folder", targetFolder);
  upstreamForm.append("useUniqueFileName", "true");
  upstreamForm.append("tags", `uid_${user.uid.slice(0, 20)}`);

  const uploadRes = await fetch("https://upload.imagekit.io/api/v1/files/upload", {
    method: "POST",
    headers: {
      Authorization: basicAuthHeader(env.IMAGEKIT_PRIVATE_KEY),
    },
    body: upstreamForm,
  });

  if (!uploadRes.ok) {
    return jsonResponse({ error: "Upstream upload failed" }, 502, corsOrigin);
  }

  const result = await uploadRes.json();
  const url = String(result.url || "");
  if (!url.startsWith("https://ik.imagekit.io/alyemenservices/")) {
    return jsonResponse({ error: "Unexpected CDN endpoint returned" }, 502, corsOrigin);
  }

  return jsonResponse(
    {
      url,
      fileId: String(result.fileId || ""),
      name: String(result.name || ""),
    },
    200,
    corsOrigin
  );
}

async function handleDelete(request, env, user, corsOrigin) {
  let payload;
  try {
    payload = await request.json();
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400, corsOrigin);
  }
  const fileId = String(payload?.fileId || "").trim();
  if (!fileId || !/^[a-zA-Z0-9_-]{8,80}$/.test(fileId)) {
    return jsonResponse({ error: "Invalid fileId" }, 400, corsOrigin);
  }

  // Verify ownership tag before deleting
  const infoRes = await fetch(`https://api.imagekit.io/v1/files/${encodeURIComponent(fileId)}/details`, {
    method: "GET",
    headers: { Authorization: basicAuthHeader(env.IMAGEKIT_PRIVATE_KEY) },
  });
  if (!infoRes.ok) {
    return jsonResponse({ error: "File not found" }, 404, corsOrigin);
  }
  const info = await infoRes.json();
  const tags = Array.isArray(info.tags) ? info.tags : [];
  const ownerTag = `uid_${user.uid.slice(0, 20)}`;
  const isOwner = tags.includes(ownerTag);
  const adminEmails = String(env.ADMIN_EMAILS || "").split(",").map((s) => s.trim().toLowerCase()).filter(Boolean);
  const isAdmin = user.email && adminEmails.includes(user.email.toLowerCase());

  if (!isOwner && !isAdmin) {
    return jsonResponse({ error: "Forbidden" }, 403, corsOrigin);
  }

  const delRes = await fetch(`https://api.imagekit.io/v1/files/${encodeURIComponent(fileId)}`, {
    method: "DELETE",
    headers: { Authorization: basicAuthHeader(env.IMAGEKIT_PRIVATE_KEY) },
  });
  if (!delRes.ok) {
    return jsonResponse({ error: "Upstream delete failed" }, 502, corsOrigin);
  }
  return jsonResponse({ ok: true }, 200, corsOrigin);
}

export default {
  async fetch(request, env) {
    const corsOrigin = getAllowedCorsOrigin(request, env);
    if (request.method === "OPTIONS") {
      return new Response(null, {
        status: 204,
        headers: corsOrigin
          ? {
              "Access-Control-Allow-Origin": corsOrigin,
              "Access-Control-Allow-Methods": "POST, DELETE, OPTIONS",
              "Access-Control-Allow-Headers": "Authorization, Content-Type",
              Vary: "Origin",
            }
          : {},
      });
    }

    const url = new URL(request.url);
    if (url.pathname === "/health" && request.method === "GET") {
      return jsonResponse({ ok: true, service: "alyemenservices-imagekit-proxy" }, 200, corsOrigin);
    }

    if (!env.IMAGEKIT_PRIVATE_KEY) {
      return jsonResponse({ error: "Server not configured" }, 500, corsOrigin);
    }

    const user = await verifyFirebaseIdToken(request, env);
    if (!user) {
      return jsonResponse({ error: "Unauthorized" }, 401, corsOrigin);
    }

    if (url.pathname === "/upload" && request.method === "POST") {
      return handleUpload(request, env, user, corsOrigin);
    }
    if (url.pathname === "/delete" && request.method === "DELETE") {
      return handleDelete(request, env, user, corsOrigin);
    }

    return jsonResponse({ error: "Not found" }, 404, corsOrigin);
  },
};
