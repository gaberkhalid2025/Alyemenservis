import { parseAdminEmails } from "./imagekit.js";

const ID_PATTERN = /^[a-zA-Z0-9_-]{2,128}$/;

function sanitizePushText(raw, maxLen) {
  return String(raw || "")
    .replace(/[\u0000-\u001F\u007F]/g, " ")
    .replace(/\s+/g, " ")
    .trim()
    .slice(0, maxLen);
}

function normalizeYemeniPhone(raw) {
  const digits = String(raw || "")
    .trim()
    .replace(/^user_/, "")
    .replace(/^usr_/, "")
    .replace(/^prov_/, "")
    .replace(/^store_/, "")
    .replace(/^prop_/, "")
    .replace(/^job_/, "")
    .replace(/[^\d]/g, "");
  if (digits.startsWith("00967") && digits.length > 7) return digits.slice(5);
  if (digits.startsWith("967") && digits.length > 7) return digits.slice(3);
  if (digits.startsWith("0") && digits.length > 7) return digits.slice(1);
  return digits;
}

function buildPhoneVariants(normPhone) {
  if (!normPhone || normPhone.length < 7) return [];
  return Array.from(
    new Set([normPhone, `0${normPhone}`, `967${normPhone}`, `+967${normPhone}`, `00967${normPhone}`])
  ).slice(0, 10);
}

function isStaffUser(user, env) {
  const email = String(user?.email || "").toLowerCase();
  const emailVerified = user?.emailVerified === true;
  if (email && emailVerified && parseAdminEmails(env).includes(email)) {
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

function callerIdentifiers(user) {
  const uid = String(user?.uid || "").trim();
  const email = String(user?.email || "").trim().toLowerCase();
  let phone = "";
  if (email.endsWith("@yemen-services.app")) {
    phone = normalizeYemeniPhone(email.split("@")[0]);
  }
  return { uid, phone };
}

function userParticipatesInDoc(docData, caller) {
  if (!docData || !caller.uid) return false;
  const uidFields = [
    docData.userId,
    docData.clientId,
    docData.ownerId,
    docData.applicantId,
    docData.providerId,
    docData.storeId,
    docData.technicianId,
    docData.requestOwnerId,
    docData.senderId,
    docData.acceptedTechnicianId,
  ];
  if (uidFields.some((v) => String(v || "").trim() === caller.uid)) return true;

  const listFields = [docData.participantUids, docData.participants];
  for (const list of listFields) {
    if (Array.isArray(list)) {
      for (const item of list) {
        const s = String(item || "").trim();
        if (s === caller.uid || (caller.phone && normalizeYemeniPhone(s) === caller.phone)) {
          return true;
        }
      }
    }
  }

  if (caller.phone) {
    const phoneFields = [
      docData.customerPhone,
      docData.clientPhone,
      docData.userPhone,
      docData.providerPhone,
      docData.storePhone,
      docData.technicianPhone,
      docData.acceptedTechnicianPhone,
      docData.applicantPhone,
      docData.targetPhone,
      docData.phone,
    ];
    if (phoneFields.some((v) => normalizeYemeniPhone(v) === caller.phone)) {
      return true;
    }
  }
  return false;
}

function targetBelongsToDoc(docData, targetUid, targetPhone) {
  if (!docData) return false;
  const normTargetPhone = normalizeYemeniPhone(targetPhone);
  const idCandidates = [
    docData.userId,
    docData.clientId,
    docData.ownerId,
    docData.applicantId,
    docData.providerId,
    docData.storeId,
    docData.technicianId,
    docData.requestOwnerId,
    docData.targetId,
    docData.acceptedTechnicianId,
  ];
  if (targetUid && idCandidates.some((v) => String(v || "").trim() === targetUid)) {
    return true;
  }
  for (const list of [docData.participantUids, docData.participants]) {
    if (Array.isArray(list)) {
      for (const item of list) {
        const s = String(item || "").trim();
        if ((targetUid && s === targetUid) || (normTargetPhone && normalizeYemeniPhone(s) === normTargetPhone)) {
          return true;
        }
      }
    }
  }
  if (normTargetPhone) {
    const phoneFields = [
      docData.customerPhone,
      docData.clientPhone,
      docData.userPhone,
      docData.providerPhone,
      docData.storePhone,
      docData.technicianPhone,
      docData.acceptedTechnicianPhone,
      docData.applicantPhone,
      docData.targetPhone,
      docData.phone,
    ];
    if (phoneFields.some((v) => normalizeYemeniPhone(v) === normTargetPhone)) {
      return true;
    }
  }
  return false;
}

async function resolveTargetTokens(adminDb, targetUid, targetPhone) {
  const tokens = new Set();
  const docPaths = [];
  if (ID_PATTERN.test(targetUid)) {
    docPaths.push(`fcm_tokens/${targetUid}`, `users/${targetUid}`, `registered_users/${targetUid}`);
  }
  const normPhone = normalizeYemeniPhone(targetPhone || targetUid);
  if (normPhone && normPhone.length >= 7) {
    docPaths.push(
      `fcm_tokens/${normPhone}`,
      `fcm_tokens/user_${normPhone}`,
      `fcm_tokens/usr_${normPhone}`,
      `fcm_tokens/prov_${normPhone}`,
      `fcm_tokens/store_${normPhone}`,
      `users/${normPhone}`,
      `registered_users/${normPhone}`
    );
  }

  for (const p of Array.from(new Set(docPaths))) {
    try {
      const doc = await adminDb.getDoc(p);
      const t = String(doc?.data?.token || doc?.data?.fcmToken || "").trim();
      if (t) tokens.add(t);
    } catch {
      // ignore missing/lookup failures on candidate doc
    }
  }

  if (tokens.size === 0 && normPhone && typeof adminDb.queryFcmTokensByPhone === "function") {
    try {
      const rows = await adminDb.queryFcmTokensByPhone(buildPhoneVariants(normPhone));
      for (const row of rows) {
        const t = String(row?.data?.token || row?.data?.fcmToken || "").trim();
        if (t) tokens.add(t);
      }
    } catch {
      // ignore query failure
    }
  }
  return Array.from(tokens).slice(0, 5);
}

/**
 * POST /notifications/push
 * Sends real closed-app FCM push notifications via Firebase HTTP v1 without requiring Blaze Cloud Functions.
 * Enforces context-verified participation for non-staff callers to prevent spam and spoofing.
 */
export async function handlePushNotification(body, env, user, adminDb) {
  const title = sanitizePushText(body?.title, 120);
  const msgBody = sanitizePushText(body?.body, 400);
  if (!title || !msgBody) {
    return { status: 400, body: { error: "title and body are required" } };
  }

  const targetUid = String(body?.targetUserId || "").trim();
  const targetPhone = normalizeYemeniPhone(body?.targetPhone || "");
  if (!targetUid && !targetPhone) {
    return { status: 400, body: { error: "targetUserId or targetPhone is required" } };
  }

  const staff = isStaffUser(user, env);
  if (!staff) {
    const contextType = String(body?.contextType || "").trim().toUpperCase();
    const contextId = String(body?.contextId || "").trim();
    const collectionMap = {
      BOOKING: "bookings",
      ORDER: "orders",
      INSTANT_REQUEST: "instant_requests",
      CHAT: "chat_channels",
      JOB_APPLICATION: "job_applications",
    };
    const collectionName = collectionMap[contextType];
    if (!collectionName || !ID_PATTERN.test(contextId)) {
      return {
        status: 403,
        body: { error: "Forbidden: verified contextType and contextId required for non-staff push" },
      };
    }

    const contextDoc = await adminDb.getDoc(`${collectionName}/${contextId}`);
    if (!contextDoc?.data) {
      return { status: 404, body: { error: "Context document not found" } };
    }

    const caller = callerIdentifiers(user);
    let callerAuthorized = userParticipatesInDoc(contextDoc.data, caller);
    if (!callerAuthorized && contextType === "INSTANT_REQUEST") {
      const candidateOfferId = String(body?.offerId || body?.data?.offerId || "").trim();
      if (ID_PATTERN.test(candidateOfferId)) {
        try {
          const offerDoc = await adminDb.getDoc(`request_offers/${candidateOfferId}`);
          if (
            offerDoc?.data &&
            String(offerDoc.data.requestId || "").trim() === contextId &&
            userParticipatesInDoc(offerDoc.data, caller)
          ) {
            callerAuthorized = true;
          }
        } catch {
          // keep unauthorized if offer lookup fails
        }
      }
    }
    if (!callerAuthorized) {
      return { status: 403, body: { error: "Forbidden: caller is not a participant of context" } };
    }
    if (!targetBelongsToDoc(contextDoc.data, targetUid, targetPhone)) {
      return { status: 403, body: { error: "Forbidden: target does not belong to context" } };
    }
  }

  const tokens = await resolveTargetTokens(adminDb, targetUid, targetPhone);
  if (tokens.length === 0) {
    return { status: 200, body: { ok: true, sentCount: 0, skipped: "no_device_token" } };
  }

  let sentCount = 0;
  let failedCount = 0;
  const payloadData = body?.data && typeof body.data === "object" ? body.data : {};
  for (const token of tokens) {
    try {
      await adminDb.sendFcmMessage({ token, title, body: msgBody, data: payloadData });
      sentCount += 1;
    } catch {
      failedCount += 1;
    }
  }

  return {
    status: 200,
    body: {
      ok: sentCount > 0 || failedCount === 0,
      sentCount,
      failedCount,
    },
  };
}
