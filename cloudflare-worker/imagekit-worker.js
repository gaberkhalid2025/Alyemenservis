/**
 * Cloudflare Worker (Free Tier) — ImageKit Signed Direct Upload & Proxy
 *
 * Security design:
 * - IMAGEKIT_PRIVATE_KEY is stored ONLY as a Cloudflare Worker secret (never in APK or Git).
 * - Verifies caller's Firebase ID token before issuing upload signatures, uploading, or deleting.
 * - Rejects anonymous sessions and sensitive KYC paths (id_card, selfie, license, passport, kyc).
 * - Enforces strict MIME allowlist, 500 KB max upload size, and per-user rate limit (15/min).
 * - Top-level try/catch ensures clean JSON errors instead of Cloudflare error code 1101.
 *
 * Endpoints:
 * - GET    /health  -> Health status (booleans only, never reveals secret values)
 * - POST   /auth    -> Issues short-lived { token, expire, signature, publicKey, urlEndpoint }
 *                      so the Android app uploads directly to ImageKit via OkHttp.
 * - POST   /upload  -> Direct server-proxied upload (fallback for older clients)
 * - DELETE /delete  -> Owner-tag or admin-email verified deletion
 *
 * Required secrets (set in Cloudflare Dashboard -> Settings -> Variables and Secrets):
 * - IMAGEKIT_PRIVATE_KEY   (Secret — your newly rotated ImageKit private key)
 * - FIREBASE_WEB_API_KEY   (Secret — Firebase Project Web API key for ID token lookup)
 *
 * Optional variables / secrets:
 * - IMAGEKIT_PUBLIC_KEY    (Variable — needed only for /auth direct client upload)
 * - IMAGEKIT_URL_ENDPOINT  (Variable — defaults to https://ik.imagekit.io/alyemenservices)
 * - ADMIN_EMAILS           (Secret/Var — comma-separated admin emails allowed to delete any image)
 * - ALLOWED_ORIGIN         (Variable — optional web CORS origin; Android OkHttp needs no wildcard CORS)
 */

const DEFAULT_URL_ENDPOINT = "https://ik.imagekit.io/alyemenservices";
const ALLOWED_MIME = new Set(["image/webp", "image/jpeg", "image/png"]);
const MAX_UPLOAD_BYTES = 500 * 1024;
const SENSITIVE_PATTERN = /(id_card|idcard|identity|national_id|selfie|license|passport|kyc)/i;
const SAFE_FOLDER_PATTERN = /^[a-zA-Z0-9/_-]{1,80}$/;
const RATE_WINDOW_MS = 60 * 1000;
const RATE_MAX_UPLOADS_PER_WINDOW = 15;
const SIGNATURE_TTL_SECONDS = 5 * 60; // 5 minutes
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

function getUrlEndpoint(env) {
  const raw = String(env.IMAGEKIT_URL_ENDPOINT || DEFAULT_URL_ENDPOINT).trim().replace(/\/+$/, "");
  return raw.startsWith("https://ik.imagekit.io/") ? raw : DEFAULT_URL_ENDPOINT;
}

async function verifyFirebaseIdToken(request, env) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return null;
  }
  const idToken = authHeader.slice(7).trim();
  if (!idToken || idToken.length > 4096) return null;

  if (!env.FIREBASE_WEB_API_KEY) {
    const err = new Error("FIREBASE_WEB_API_KEY secret is not configured");
    err.status = 500;
    throw err;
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
  // Reject anonymous sessions
  if (!user.email && !user.phoneNumber && (!user.providerUserInfo || user.providerUserInfo.length === 0)) {
    return null;
  }
  let customClaims = {};
  if (typeof user.customAttributes === "string" && user.customAttributes.trim()) {
    try {
      customClaims = JSON.parse(user.customAttributes);
    } catch {
      customClaims = {};
    }
  }
  return {
    uid: user.localId,
    email: user.email || "",
    emailVerified: user.emailVerified === true,
    customClaims,
  };
}

function basicAuthHeader(privateKey) {
  return "Basic " + btoa(`${privateKey}:`);
}

async function hmacSha1Hex(secret, message) {
  const encoder = new TextEncoder();
  const key = await crypto.subtle.importKey(
    "raw",
    encoder.encode(secret),
    { name: "HMAC", hash: "SHA-1" },
    false,
    ["sign"]
  );
  const sigBuf = await crypto.subtle.sign("HMAC", key, encoder.encode(message));
  return Array.from(new Uint8Array(sigBuf))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

async function handleAuthSignature(request, env, user, corsOrigin) {
  if (isRateLimited(user.uid)) {
    return jsonResponse({ error: "Too many upload requests, please wait a minute" }, 429, corsOrigin);
  }
  if (!env.IMAGEKIT_PUBLIC_KEY) {
    return jsonResponse({ error: "IMAGEKIT_PUBLIC_KEY variable is not configured" }, 500, corsOrigin);
  }

  let body = {};
  try {
    const raw = await request.text();
    if (raw) body = JSON.parse(raw);
  } catch {
    return jsonResponse({ error: "Invalid JSON body" }, 400, corsOrigin);
  }

  const rawFolder = String(body.folder || "uploads").trim().replace(/^\/+|\/+$/g, "");
  const rawFileName = String(body.fileName || "").trim();
  if (!SAFE_FOLDER_PATTERN.test(rawFolder) || rawFolder.includes("..")) {
    return jsonResponse({ error: "Invalid folder path" }, 400, corsOrigin);
  }
  if (SENSITIVE_PATTERN.test(`/${rawFolder}/${rawFileName}`)) {
    return jsonResponse({ error: "Sensitive documents are not allowed on public CDN" }, 403, corsOrigin);
  }

  const token = crypto.randomUUID();
  const expire = Math.floor(Date.now() / 1000) + SIGNATURE_TTL_SECONDS;
  const signature = await hmacSha1Hex(env.IMAGEKIT_PRIVATE_KEY, `${token}${expire}`);
  const safeName = (rawFileName || "image.webp").replace(/[^a-zA-Z0-9._-]/g, "_").slice(0, 80);

  return jsonResponse(
    {
      token,
      expire,
      signature,
      publicKey: String(env.IMAGEKIT_PUBLIC_KEY).trim(),
      urlEndpoint: getUrlEndpoint(env),
      folder: `/alyemenservices/${rawFolder}`,
      fileName: `${user.uid.slice(0, 12)}_${Date.now()}_${safeName}`,
      ownerTag: `uid_${user.uid.slice(0, 20)}`,
    },
    200,
    corsOrigin
  );
}

async function handleUpload(request, env, user, corsOrigin) {
  if (isRateLimited(user.uid)) {
    return jsonResponse({ error: "Too many uploads, please wait a minute" }, 429, corsOrigin);
  }

  let form;
  try {
    form = await request.formData();
  } catch {
    return jsonResponse({ error: "Expected multipart/form-data with image file" }, 400, corsOrigin);
  }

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
  const expectedPrefix = `${getUrlEndpoint(env)}/`;
  if (!url.startsWith(expectedPrefix)) {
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
  const adminEmails = String(env.ADMIN_EMAILS || "")
    .split(",")
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean);
  const claims = user.customClaims || {};
  const isClaimAdmin =
    claims.admin === true ||
    claims.isAdmin === true ||
    claims.isOwner === true ||
    claims.isSuperAdmin === true ||
    ["ADMIN", "OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "SUPERVISOR"].includes(String(claims.role || "").toUpperCase());
  const isAdmin =
    isClaimAdmin ||
    Boolean(user.email && user.emailVerified === true && adminEmails.includes(user.email.toLowerCase()));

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
    try {
      if (request.method === "OPTIONS") {
        return new Response(null, {
          status: 204,
          headers: corsOrigin
            ? {
                "Access-Control-Allow-Origin": corsOrigin,
                "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
                "Access-Control-Allow-Headers": "Authorization, Content-Type",
                Vary: "Origin",
              }
            : {},
        });
      }

      const url = new URL(request.url);
      if (url.pathname === "/health" && request.method === "GET") {
        return jsonResponse(
          {
            ok: true,
            service: "alyemenservices-imagekit-proxy",
            mode: "signed-direct+proxy",
            configured: {
              privateKey: Boolean(env.IMAGEKIT_PRIVATE_KEY),
              publicKey: Boolean(env.IMAGEKIT_PUBLIC_KEY),
              firebaseWebApiKey: Boolean(env.FIREBASE_WEB_API_KEY),
              urlEndpoint: getUrlEndpoint(env),
            },
          },
          200,
          corsOrigin
        );
      }

      if (!env.IMAGEKIT_PRIVATE_KEY) {
        return jsonResponse({ error: "IMAGEKIT_PRIVATE_KEY secret is not configured" }, 500, corsOrigin);
      }

      const user = await verifyFirebaseIdToken(request, env);
      if (!user) {
        return jsonResponse({ error: "Unauthorized" }, 401, corsOrigin);
      }

      if (url.pathname === "/auth" && request.method === "POST") {
        return await handleAuthSignature(request, env, user, corsOrigin);
      }
      if (url.pathname === "/upload" && request.method === "POST") {
        return await handleUpload(request, env, user, corsOrigin);
      }
      if (url.pathname === "/delete" && request.method === "DELETE") {
        return await handleDelete(request, env, user, corsOrigin);
      }

      return jsonResponse({ error: "Not found" }, 404, corsOrigin);
    } catch (err) {
      const status = typeof err?.status === "number" ? err.status : 500;
      return jsonResponse({ error: err?.message || "Internal worker error" }, status, corsOrigin);
    }
  },
};
