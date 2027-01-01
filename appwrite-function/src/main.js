import { createFirestoreAdminClient, isFirebaseAdminConfigured } from "./firebase-admin.js";
import { getUrlEndpoint, handleImageAuth, handleImageDelete, handleImageUpload } from "./imagekit.js";
import { handlePushNotification } from "./notifications.js";
import { handleAcceptOffer, handleRecalculateRating, handleResetUserPassword, handleSetUserRole, handleVerifyPayment } from "./sensitive-ops.js";

function parseJsonBody(req) {
  if (req.bodyJson && typeof req.bodyJson === "object") return req.bodyJson;
  if (req.body && typeof req.body === "object") return req.body;
  const raw = typeof req.bodyText === "string" ? req.bodyText : typeof req.body === "string" ? req.body : "";
  if (!raw.trim()) return {};
  return JSON.parse(raw);
}

function getHeader(req, name) {
  const headers = req.headers || {};
  const target = name.toLowerCase();
  for (const [k, v] of Object.entries(headers)) {
    if (k.toLowerCase() === target) return String(v || "");
  }
  return "";
}

function getCorsHeaders(req, env) {
  const origin = getHeader(req, "origin");
  const allowed = String(env.ALLOWED_ORIGIN || "").trim();
  if (origin && allowed && origin === allowed) {
    return {
      "Access-Control-Allow-Origin": allowed,
      "Access-Control-Allow-Methods": "GET, POST, DELETE, OPTIONS",
      "Access-Control-Allow-Headers": "Authorization, Content-Type",
      Vary: "Origin",
    };
  }
  return {};
}

export async function verifyFirebaseIdToken(req, env, fetchImpl = fetch) {
  const authHeader = getHeader(req, "authorization");
  if (!authHeader.startsWith("Bearer ")) return null;
  const idToken = authHeader.slice(7).trim();
  if (!idToken || idToken.length > 4096) return null;

  if (!env.FIREBASE_WEB_API_KEY) {
    const err = new Error("FIREBASE_WEB_API_KEY is not configured");
    err.status = 500;
    throw err;
  }

  const res = await fetchImpl(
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
    uid: String(user.localId),
    email: String(user.email || ""),
    emailVerified: user.emailVerified === true,
    customClaims,
  };
}

export function createHandler({ env = process.env, fetchImpl = fetch, adminDb = null } = {}) {
  const db = adminDb || createFirestoreAdminClient(env, fetchImpl);

  return async function handle({ req, res, error }) {
    const cors = getCorsHeaders(req, env);
    const send = (body, status = 200) =>
      res.json(body, status, {
        "Cache-Control": "no-store",
        ...cors,
      });

    try {
      const method = String(req.method || "GET").toUpperCase();
      const rawPath = String(req.path || "/").split("?")[0] || "/";
      const path = rawPath.length > 1 ? rawPath.replace(/\/+$/, "") : rawPath;

      if (method === "OPTIONS") {
        return res.empty ? res.empty() : res.send("", 204, cors);
      }

      if ((path === "/" || path === "/health") && method === "GET") {
        return send(
          {
            ok: true,
            service: "alyemenservices-appwrite-backend",
            mode: "imagekit+sensitive-ops",
            configured: {
              privateKey: Boolean(env.IMAGEKIT_PRIVATE_KEY),
              publicKey: Boolean(env.IMAGEKIT_PUBLIC_KEY),
              firebaseWebApiKey: Boolean(env.FIREBASE_WEB_API_KEY),
              firebaseAdmin: isFirebaseAdminConfigured(env),
              urlEndpoint: getUrlEndpoint(env),
            },
          },
          200
        );
      }

      const user = await verifyFirebaseIdToken(req, env, fetchImpl);
      if (!user) {
        return send({ error: "Unauthorized" }, 401);
      }

      let body = {};
      if (method === "POST" || method === "DELETE") {
        try {
          body = parseJsonBody(req);
        } catch {
          return send({ error: "Invalid JSON body" }, 400);
        }
      }

      if (path === "/auth" && method === "POST") {
        const result = await handleImageAuth(body, env, user);
        return send(result.body, result.status);
      }
      if (path === "/upload" && method === "POST") {
        const result = await handleImageUpload(body, env, user, fetchImpl);
        return send(result.body, result.status);
      }
      if (path === "/delete" && method === "DELETE") {
        const result = await handleImageDelete(body, env, user, fetchImpl);
        return send(result.body, result.status);
      }
      if (path === "/wallet/verify-payment" && method === "POST") {
        const result = await handleVerifyPayment(body, env, user, db);
        return send(result.body, result.status);
      }
      if (path === "/orders/accept-offer" && method === "POST") {
        const result = await handleAcceptOffer(body, env, user, db);
        return send(result.body, result.status);
      }
      if (path === "/admin/set-role" && method === "POST") {
        const result = await handleSetUserRole(body, env, user, db);
        return send(result.body, result.status);
      }
      if (path === "/admin/reset-password" && method === "POST") {
        const result = await handleResetUserPassword(body, env, user, db);
        return send(result.body, result.status);
      }
      if (path === "/ratings/recalculate" && method === "POST") {
        const result = await handleRecalculateRating(body, env, user, db);
        return send(result.body, result.status);
      }
      if (path === "/notifications/push" && method === "POST") {
        const result = await handlePushNotification(body, env, user, db);
        return send(result.body, result.status);
      }

      return send({ error: "Not found" }, 404);
    } catch (err) {
      if (typeof error === "function") error(err?.message || "Internal error");
      const status = typeof err?.status === "number" ? err.status : 500;
      return send({ error: err?.message || "Internal server error" }, status);
    }
  };
}

export default createHandler();
