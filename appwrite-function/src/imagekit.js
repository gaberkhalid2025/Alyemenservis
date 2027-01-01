import crypto from "node:crypto";

const DEFAULT_URL_ENDPOINT = "https://ik.imagekit.io/alyemenservices";
const ALLOWED_MIME = new Set(["image/webp", "image/jpeg", "image/png"]);
const MAX_UPLOAD_BYTES = 500 * 1024;
const SENSITIVE_PATTERN = /(id_card|idcard|identity|national_id|selfie|license|passport|kyc)/i;
const SAFE_FOLDER_PATTERN = /^[a-zA-Z0-9/_-]{1,80}$/;
const RATE_WINDOW_MS = 60 * 1000;
const RATE_MAX_UPLOADS_PER_WINDOW = 15;
const SIGNATURE_TTL_SECONDS = 5 * 60;
const uploadBuckets = new Map();

export function getUrlEndpoint(env = process.env) {
  const raw = String(env.IMAGEKIT_URL_ENDPOINT || DEFAULT_URL_ENDPOINT).trim().replace(/\/+$/, "");
  return raw.startsWith("https://ik.imagekit.io/") ? raw : DEFAULT_URL_ENDPOINT;
}

export function isRateLimited(uid, now = Date.now()) {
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

function basicAuthHeader(privateKey) {
  return "Basic " + Buffer.from(`${privateKey}:`, "utf8").toString("base64");
}

export function hmacSha1Hex(secret, message) {
  return crypto.createHmac("sha1", secret).update(message).digest("hex");
}

export function parseAdminEmails(env = process.env) {
  return String(env.ADMIN_EMAILS || "")
    .split(",")
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean);
}

function isStaffUploader(user, env) {
  const email = String(user?.email || "").toLowerCase();
  if (email && user?.emailVerified === true && parseAdminEmails(env).includes(email)) {
    return true;
  }
  const claims = user?.customClaims || {};
  return Boolean(
    claims.isOwner === true ||
      claims.isSuperAdmin === true ||
      claims.isAdmin === true ||
      claims.admin === true ||
      ["OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN", "SUPERVISOR"].includes(String(claims.role || "").toUpperCase())
  );
}

function isCrossUserFolderBlocked(rawFolder, user, env) {
  if (isStaffUploader(user, env)) return false;
  const parts = rawFolder.split("/").filter(Boolean);
  if (parts.length >= 2 && parts[0].toLowerCase() === "users") {
    return parts[1] !== user.uid;
  }
  return false;
}

export async function handleImageAuth(body, env, user) {
  if (!env.IMAGEKIT_PRIVATE_KEY) {
    return { status: 500, body: { error: "IMAGEKIT_PRIVATE_KEY is not configured" } };
  }
  if (!env.IMAGEKIT_PUBLIC_KEY) {
    return { status: 500, body: { error: "IMAGEKIT_PUBLIC_KEY is not configured" } };
  }
  if (isRateLimited(user.uid)) {
    return { status: 429, body: { error: "Too many upload requests, please wait a minute" } };
  }

  const rawFolder = String(body?.folder || "uploads").trim().replace(/^\/+|\/+$/g, "");
  const rawFileName = String(body?.fileName || "").trim();
  if (!SAFE_FOLDER_PATTERN.test(rawFolder) || rawFolder.includes("..")) {
    return { status: 400, body: { error: "Invalid folder path" } };
  }
  if (SENSITIVE_PATTERN.test(`/${rawFolder}/${rawFileName}`)) {
    return { status: 403, body: { error: "Sensitive documents are not allowed on public CDN" } };
  }
  if (isCrossUserFolderBlocked(rawFolder, user, env)) {
    return { status: 403, body: { error: "Forbidden: cannot upload into another user folder" } };
  }

  const token = crypto.randomUUID();
  const expire = Math.floor(Date.now() / 1000) + SIGNATURE_TTL_SECONDS;
  const signature = hmacSha1Hex(env.IMAGEKIT_PRIVATE_KEY, `${token}${expire}`);
  const safeName = (rawFileName || "image.webp").replace(/[^a-zA-Z0-9._-]/g, "_").slice(0, 80);

  return {
    status: 200,
    body: {
      token,
      expire,
      signature,
      publicKey: String(env.IMAGEKIT_PUBLIC_KEY).trim(),
      urlEndpoint: getUrlEndpoint(env),
      folder: `/alyemenservices/${rawFolder}`,
      fileName: `${user.uid.slice(0, 12)}_${Date.now()}_${safeName}`,
      ownerTag: `uid_${user.uid.slice(0, 20)}`,
    },
  };
}

export async function handleImageUpload(body, env, user, fetchImpl = fetch) {
  if (!env.IMAGEKIT_PRIVATE_KEY) {
    return { status: 500, body: { error: "IMAGEKIT_PRIVATE_KEY is not configured" } };
  }
  if (isRateLimited(user.uid)) {
    return { status: 429, body: { error: "Too many uploads, please wait a minute" } };
  }

  const rawFolder = String(body?.folder || "uploads").trim().replace(/^\/+|\/+$/g, "");
  const rawFileName = String(body?.fileName || "image.webp").trim();
  const mimeType = String(body?.mimeType || "image/webp").trim().toLowerCase();
  const fileBase64 = String(body?.fileBase64 || "").trim();

  if (!fileBase64) {
    return { status: 400, body: { error: "Missing fileBase64 image data" } };
  }
  if (!ALLOWED_MIME.has(mimeType)) {
    return { status: 415, body: { error: "Unsupported image format" } };
  }
  if (!SAFE_FOLDER_PATTERN.test(rawFolder) || rawFolder.includes("..")) {
    return { status: 400, body: { error: "Invalid folder path" } };
  }
  if (SENSITIVE_PATTERN.test(`/${rawFolder}/${rawFileName}`)) {
    return { status: 403, body: { error: "Sensitive documents are not allowed on public CDN" } };
  }
  if (isCrossUserFolderBlocked(rawFolder, user, env)) {
    return { status: 403, body: { error: "Forbidden: cannot upload into another user folder" } };
  }

  const cleanB64 = fileBase64.includes(",") ? fileBase64.split(",").pop() : fileBase64;
  const bytes = Buffer.from(cleanB64, "base64");
  if (bytes.length === 0 || bytes.length > MAX_UPLOAD_BYTES) {
    return { status: 413, body: { error: "Image exceeds 500KB limit" } };
  }

  const safeName = rawFileName.replace(/[^a-zA-Z0-9._-]/g, "_").slice(0, 80) || "image.webp";
  const upstreamForm = new FormData();
  upstreamForm.append("file", new Blob([bytes], { type: mimeType }), safeName);
  upstreamForm.append("fileName", `${user.uid.slice(0, 12)}_${Date.now()}_${safeName}`);
  upstreamForm.append("folder", `/alyemenservices/${rawFolder}`);
  upstreamForm.append("useUniqueFileName", "true");
  upstreamForm.append("tags", `uid_${user.uid.slice(0, 20)}`);

  const uploadRes = await fetchImpl("https://upload.imagekit.io/api/v1/files/upload", {
    method: "POST",
    headers: { Authorization: basicAuthHeader(env.IMAGEKIT_PRIVATE_KEY) },
    body: upstreamForm,
  });

  if (!uploadRes.ok) {
    return { status: 502, body: { error: "Upstream upload failed" } };
  }

  const result = await uploadRes.json();
  const url = String(result.url || "");
  const expectedPrefix = `${getUrlEndpoint(env)}/`;
  if (!url.startsWith(expectedPrefix)) {
    return { status: 502, body: { error: "Unexpected CDN endpoint returned" } };
  }

  return {
    status: 200,
    body: {
      url,
      fileId: String(result.fileId || ""),
      name: String(result.name || ""),
    },
  };
}

export async function handleImageDelete(body, env, user, fetchImpl = fetch) {
  if (!env.IMAGEKIT_PRIVATE_KEY) {
    return { status: 500, body: { error: "IMAGEKIT_PRIVATE_KEY is not configured" } };
  }
  const fileId = String(body?.fileId || "").trim();
  if (!fileId || !/^[a-zA-Z0-9_-]{8,80}$/.test(fileId)) {
    return { status: 400, body: { error: "Invalid fileId" } };
  }

  const infoRes = await fetchImpl(`https://api.imagekit.io/v1/files/${encodeURIComponent(fileId)}/details`, {
    method: "GET",
    headers: { Authorization: basicAuthHeader(env.IMAGEKIT_PRIVATE_KEY) },
  });
  if (!infoRes.ok) {
    return { status: 404, body: { error: "File not found" } };
  }
  const info = await infoRes.json();
  const tags = Array.isArray(info.tags) ? info.tags : [];
  const ownerTag = `uid_${user.uid.slice(0, 20)}`;
  const isOwner = tags.includes(ownerTag);
  const claims = user.customClaims || {};
  const isClaimAdmin =
    claims.admin === true ||
    claims.isAdmin === true ||
    claims.isOwner === true ||
    claims.isSuperAdmin === true ||
    ["ADMIN", "OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "SUPERVISOR"].includes(String(claims.role || "").toUpperCase());
  const isAdmin =
    isClaimAdmin ||
    Boolean(user.email && user.emailVerified === true && parseAdminEmails(env).includes(user.email.toLowerCase()));

  if (!isOwner && !isAdmin) {
    return { status: 403, body: { error: "Forbidden" } };
  }

  const delRes = await fetchImpl(`https://api.imagekit.io/v1/files/${encodeURIComponent(fileId)}`, {
    method: "DELETE",
    headers: { Authorization: basicAuthHeader(env.IMAGEKIT_PRIVATE_KEY) },
  });
  if (!delRes.ok) {
    return { status: 502, body: { error: "Upstream delete failed" } };
  }
  return { status: 200, body: { ok: true } };
}
