import crypto from "node:crypto";

const DEFAULT_PROJECT_ID = "al-yemen-services";
const FIRESTORE_SCOPE = "https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/identitytoolkit https://www.googleapis.com/auth/firebase.messaging";
const TOKEN_URL = "https://oauth2.googleapis.com/token";

let cachedToken = { accessToken: "", expiresAtMs: 0, clientEmail: "" };

export function parseServiceAccount(env = process.env) {
  const raw = String(env.FIREBASE_SERVICE_ACCOUNT_JSON || "").trim();
  if (!raw) return null;
  try {
    const parsed = JSON.parse(raw);
    if (!parsed.client_email || !parsed.private_key) return null;
    return {
      projectId: String(parsed.project_id || env.FIREBASE_PROJECT_ID || DEFAULT_PROJECT_ID).trim(),
      clientEmail: String(parsed.client_email).trim(),
      privateKey: String(parsed.private_key).replace(/\\n/g, "\n"),
    };
  } catch {
    return null;
  }
}

export function isFirebaseAdminConfigured(env = process.env) {
  return parseServiceAccount(env) !== null;
}

function base64UrlEncode(input) {
  const buf = Buffer.isBuffer(input) ? input : Buffer.from(String(input), "utf8");
  return buf.toString("base64").replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/g, "");
}

export function buildServiceAccountJwt(sa, nowSec = Math.floor(Date.now() / 1000)) {
  const header = base64UrlEncode(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claim = base64UrlEncode(
    JSON.stringify({
      iss: sa.clientEmail,
      scope: FIRESTORE_SCOPE,
      aud: TOKEN_URL,
      iat: nowSec,
      exp: nowSec + 3600,
    })
  );
  const signingInput = `${header}.${claim}`;
  const signer = crypto.createSign("RSA-SHA256");
  signer.update(signingInput);
  signer.end();
  const signature = base64UrlEncode(signer.sign(sa.privateKey));
  return `${signingInput}.${signature}`;
}

export async function getAdminAccessToken(env = process.env, fetchImpl = fetch) {
  const sa = parseServiceAccount(env);
  if (!sa) {
    const err = new Error("FIREBASE_SERVICE_ACCOUNT_JSON is not configured");
    err.status = 503;
    throw err;
  }
  const now = Date.now();
  if (
    cachedToken.accessToken &&
    cachedToken.clientEmail === sa.clientEmail &&
    cachedToken.expiresAtMs - 60_000 > now
  ) {
    return { accessToken: cachedToken.accessToken, projectId: sa.projectId };
  }

  const assertion = buildServiceAccountJwt(sa, Math.floor(now / 1000));
  const body = new URLSearchParams({
    grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
    assertion,
  });

  const res = await fetchImpl(TOKEN_URL, {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: body.toString(),
  });
  if (!res.ok) {
    const err = new Error(`Failed to obtain Firebase Admin access token (${res.status})`);
    err.status = 502;
    throw err;
  }
  const data = await res.json();
  const expiresInMs = Math.max(60, Number(data.expires_in || 3600)) * 1000;
  cachedToken = {
    accessToken: String(data.access_token || ""),
    expiresAtMs: now + expiresInMs,
    clientEmail: sa.clientEmail,
  };
  return { accessToken: cachedToken.accessToken, projectId: sa.projectId };
}

export function fromFirestoreValue(val) {
  if (!val || typeof val !== "object") return null;
  if ("stringValue" in val) return val.stringValue;
  if ("integerValue" in val) return Number(val.integerValue);
  if ("doubleValue" in val) return Number(val.doubleValue);
  if ("booleanValue" in val) return Boolean(val.booleanValue);
  if ("nullValue" in val) return null;
  if ("timestampValue" in val) return val.timestampValue;
  if ("arrayValue" in val) {
    const list = val.arrayValue?.values || [];
    return list.map(fromFirestoreValue);
  }
  if ("mapValue" in val) {
    const out = {};
    const fields = val.mapValue?.fields || {};
    for (const [k, v] of Object.entries(fields)) {
      out[k] = fromFirestoreValue(v);
    }
    return out;
  }
  return null;
}

export function toFirestoreValue(val) {
  if (val === null || val === undefined) return { nullValue: null };
  if (typeof val === "boolean") return { booleanValue: val };
  if (typeof val === "number") {
    if (!Number.isFinite(val)) return { doubleValue: 0 };
    return Number.isInteger(val) ? { integerValue: String(val) } : { doubleValue: val };
  }
  if (typeof val === "string") return { stringValue: val };
  if (Array.isArray(val)) return { arrayValue: { values: val.map(toFirestoreValue) } };
  if (typeof val === "object") {
    const fields = {};
    for (const [k, v] of Object.entries(val)) {
      if (v !== undefined) fields[k] = toFirestoreValue(v);
    }
    return { mapValue: { fields } };
  }
  return { stringValue: String(val) };
}

export function decodeFirestoreDoc(doc) {
  if (!doc || !doc.fields) return null;
  const data = {};
  for (const [k, v] of Object.entries(doc.fields)) {
    data[k] = fromFirestoreValue(v);
  }
  return {
    name: String(doc.name || ""),
    updateTime: String(doc.updateTime || ""),
    data,
  };
}

export function encodeFields(obj) {
  const fields = {};
  for (const [k, v] of Object.entries(obj)) {
    if (v !== undefined) fields[k] = toFirestoreValue(v);
  }
  return fields;
}

function docBaseUrl(projectId, docPath) {
  const clean = String(docPath || "").replace(/^\/+/, "");
  return `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents/${clean}`;
}

export function fullDocResourceName(projectId, docPath) {
  const clean = String(docPath || "").replace(/^\/+/, "");
  return `projects/${projectId}/databases/(default)/documents/${clean}`;
}

export function createFirestoreAdminClient(env = process.env, fetchImpl = fetch) {
  return {
    async getDoc(docPath) {
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const res = await fetchImpl(docBaseUrl(projectId, docPath), {
        method: "GET",
        headers: { Authorization: `Bearer ${accessToken}` },
      });
      if (res.status === 404) return null;
      if (!res.ok) {
        const err = new Error(`Firestore read failed (${res.status})`);
        err.status = 502;
        throw err;
      }
      return decodeFirestoreDoc(await res.json());
    },

    async queryRatingsByTarget(targetId) {
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents:runQuery`;
      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          structuredQuery: {
            from: [{ collectionId: "ratings" }],
            where: {
              fieldFilter: {
                field: { fieldPath: "targetId" },
                op: "EQUAL",
                value: { stringValue: String(targetId) },
              },
            },
            limit: 500,
          },
        }),
      });
      if (!res.ok) {
        const err = new Error(`Firestore ratings query failed (${res.status})`);
        err.status = 502;
        throw err;
      }
      const rows = await res.json();
      if (!Array.isArray(rows)) return [];
      return rows
        .map((row) => decodeFirestoreDoc(row?.document))
        .filter(Boolean);
    },

    async commitWrites(buildWrites) {
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const writes = buildWrites(projectId);
      const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents:commit`;
      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ writes }),
      });
      if (res.status === 409 || res.status === 412) {
        const err = new Error("Conflict: document was modified concurrently");
        err.status = 409;
        throw err;
      }
      if (!res.ok) {
        const err = new Error(`Firestore commit failed (${res.status})`);
        err.status = 502;
        throw err;
      }
      return await res.json();
    },

    async setCustomUserClaims(targetUid, claimsObj) {
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const url = `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/accounts:update`;
      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          localId: targetUid,
          customAttributes: JSON.stringify(claimsObj),
        }),
      });
      if (!res.ok) {
        const err = new Error(`Firebase Auth claims update failed (${res.status})`);
        err.status = res.status === 400 ? 400 : 502;
        throw err;
      }
      return await res.json();
    },

    async lookupUsersByEmails(emails) {
      const cleanEmails = (Array.isArray(emails) ? emails : [])
        .map((e) => String(e || "").trim().toLowerCase())
        .filter((e) => e.includes("@"))
        .slice(0, 10);
      if (cleanEmails.length === 0) return [];
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const url = `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/accounts:lookup`;
      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ email: cleanEmails }),
      });
      if (!res.ok) {
        const err = new Error(`Firebase Auth lookup failed (${res.status})`);
        err.status = res.status === 400 ? 400 : 502;
        throw err;
      }
      const data = await res.json();
      return Array.isArray(data?.users) ? data.users : [];
    },

    async updateUserPassword(targetUid, newPassword) {
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const url = `https://identitytoolkit.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/accounts:update`;
      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          localId: targetUid,
          password: newPassword,
        }),
      });
      if (!res.ok) {
        const err = new Error(`Firebase Auth password update failed (${res.status})`);
        err.status = res.status === 400 ? 400 : 502;
        throw err;
      }
      return await res.json();
    },
    async queryFcmTokensByPhone(phoneVariants) {
      const variants = (Array.isArray(phoneVariants) ? phoneVariants : [])
        .map((v) => String(v || "").trim())
        .filter(Boolean)
        .slice(0, 10);
      if (variants.length === 0) return [];
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const url = `https://firestore.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/databases/(default)/documents:runQuery`;
      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          structuredQuery: {
            from: [{ collectionId: "fcm_tokens" }],
            where: {
              fieldFilter: {
                field: { fieldPath: "phone" },
                op: "IN",
                value: { arrayValue: { values: variants.map((v) => ({ stringValue: v })) } },
              },
            },
            limit: 10,
          },
        }),
      });
      if (!res.ok) return [];
      const rows = await res.json();
      if (!Array.isArray(rows)) return [];
      return rows.map((r) => decodeFirestoreDoc(r?.document)).filter(Boolean);
    },

    async sendFcmMessage({ token, title, body, data = {} }) {
      const cleanToken = String(token || "").trim();
      if (!cleanToken) {
        const err = new Error("Missing FCM device token");
        err.status = 400;
        throw err;
      }
      const { accessToken, projectId } = await getAdminAccessToken(env, fetchImpl);
      const url = `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(projectId)}/messages:send`;
      const safeData = {};
      if (data && typeof data === "object") {
        for (const [k, v] of Object.entries(data).slice(0, 10)) {
          const cleanKey = String(k || "").replace(/[^A-Za-z0-9_.-]/g, "").slice(0, 48);
          if (cleanKey && v !== undefined && v !== null) {
            safeData[cleanKey] = String(v).slice(0, 250);
          }
        }
      }
      safeData.title = String(title || "").slice(0, 120);
      safeData.body = String(body || "").slice(0, 400);

      const res = await fetchImpl(url, {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          message: {
            token: cleanToken,
            notification: {
              title: safeData.title,
              body: safeData.body,
            },
            data: safeData,
            android: {
              priority: "HIGH",
              notification: {
                channel_id: "yemen_services_alerts",
                sound: "default",
              },
            },
          },
        }),
      });
      if (!res.ok) {
        const err = new Error(`FCM send failed (${res.status})`);
        err.status = res.status === 404 || res.status === 400 ? res.status : 502;
        throw err;
      }
      return await res.json();
    },
  };
}
