import crypto from "node:crypto";
import { encodeFields, fullDocResourceName } from "./firebase-admin.js";
import { parseAdminEmails } from "./imagekit.js";

const ID_PATTERN = /^[a-zA-Z0-9_-]{2,128}$/;
const MAX_AMOUNT = 50_000_000;
const ALLOWED_ROLES = new Set([
  "USER",
  "PROVIDER",
  "STORE_OWNER",
  "RESTAURANT_OWNER",
  "MEDICAL_OWNER",
  "PROPERTY_OWNER",
  "SUPERVISOR",
  "ADMIN",
  "OWNER",
]);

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

function parseOwnerEmails(env) {
  const explicitOwners = String(env?.OWNER_EMAILS || "")
    .split(",")
    .map((s) => s.trim().toLowerCase())
    .filter(Boolean);
  if (explicitOwners.length > 0) return explicitOwners;
  const adminEmails = parseAdminEmails(env);
  return adminEmails.length > 0 ? [adminEmails[0]] : [];
}

function isOwnerAdminUser(user, env) {
  const email = String(user?.email || "").toLowerCase();
  const emailVerified = user?.emailVerified === true;
  if (email && emailVerified && parseOwnerEmails(env).includes(email)) {
    return true;
  }
  const claims = user?.customClaims || {};
  return Boolean(
    claims.isOwner === true ||
      claims.isSuperAdmin === true ||
      ["OWNER", "SUPER_ADMIN", "MAIN_ADMIN"].includes(String(claims.role || "").toUpperCase())
  );
}

function sanitizeNote(raw) {
  return String(raw || "").trim().slice(0, 400);
}

function normalizeYemeniPhone(raw) {
  const cleaned = String(raw || "").trim().replace(/^user_/, "").replace(/^usr_/, "").replace(/\s+/g, "");
  if (cleaned.length > 7) {
    return cleaned.replace(/^(\+?00967|\+?967|0)/, "");
  }
  return cleaned;
}

function docMatchesOwner(data, user) {
  if (!data || !user?.uid) return false;
  const uid = user.uid;
  const email = String(user.email || "").toLowerCase();
  if (data.userId === uid || data.clientId === uid || data.ownerId === uid || data.uid === uid) {
    return true;
  }
  if (email.endsWith("@yemen-services.app")) {
    const local = email.split("@")[0];
    const normLocal = normalizeYemeniPhone(local);
    const candidates = [data.customerPhone, data.userPhone, data.clientId, data.userId].filter(Boolean);
    for (const c of candidates) {
      const s = String(c);
      if (local === s || local === `user_${s}` || local === `usr_${s}`) return true;
      const normCand = normalizeYemeniPhone(s);
      if (normLocal && normCand && normLocal === normCand) return true;
    }
  }
  return false;
}

/**
 * POST /wallet/verify-payment
 * Staff-only payment verification with idempotency guard (blocks double-crediting),
 * optional atomic wallet balance credit, and immutable audit log entry.
 */
export async function handleVerifyPayment(body, env, user, adminDb) {
  if (!isStaffUser(user, env)) {
    return { status: 403, body: { error: "Forbidden: staff role required" } };
  }
  const paymentId = String(body?.paymentId || "").trim();
  const isVerified = body?.isVerified === true;
  const creditWallet = body?.creditWallet === true;
  const note = sanitizeNote(body?.note);
  const adminName = String(body?.adminName || user.email || user.uid).trim().slice(0, 120);

  if (!ID_PATTERN.test(paymentId)) {
    return { status: 400, body: { error: "Invalid paymentId" } };
  }

  const paymentDoc = await adminDb.getDoc(`payments/${paymentId}`);
  if (!paymentDoc) {
    return { status: 404, body: { error: "Payment document not found" } };
  }

  const payment = paymentDoc.data;
  const currentStatus = String(payment.status || "").toUpperCase();
  const currentVerStatus = String(payment.verificationStatus || "").toUpperCase();
  if (
    ["VERIFIED", "APPROVED", "COMPLETED"].includes(currentStatus) ||
    currentVerStatus === "VERIFIED"
  ) {
    return { status: 409, body: { error: "Payment already verified" } };
  }

  const amount = Number(payment.amount || 0);
  if (isVerified && (!Number.isFinite(amount) || amount <= 0 || amount > MAX_AMOUNT)) {
    return { status: 400, body: { error: "Invalid payment amount on record" } };
  }

  const targetUserId = String(payment.userId || payment.customerId || "").trim();
  const shouldCredit = isVerified && creditWallet && ID_PATTERN.test(targetUserId);
  const walletDoc = shouldCredit ? await adminDb.getDoc(`wallets/wallet_${targetUserId}`) : null;
  const linkedBookingId = String(payment.bookingId || "").trim();
  const hasLinkedBooking = payment.isLinkedToBooking === true && ID_PATTERN.test(linkedBookingId);
  const bookingDoc = hasLinkedBooking ? await adminDb.getDoc(`bookings/${linkedBookingId}`) : null;

  const now = Date.now();
  const newStatus = isVerified ? "COMPLETED" : "FAILED";
  const verificationStatus = isVerified ? "VERIFIED" : "REJECTED";
  const auditId = `audit_pay_${now}_${crypto.randomUUID().slice(0, 8)}`;

  const paymentFields = {
    status: newStatus,
    verificationStatus,
    verificationNote: note,
    adminNote: note,
    verifiedBy: adminName,
    verifiedByUid: user.uid,
    verifiedByEmail: user.email || "",
    verifiedAt: now,
    updatedAt: now,
  };
  if (isVerified) {
    paymentFields.paidAt = now;
  }

  await adminDb.commitWrites((projectId) => {
    const writes = [
      {
        update: {
          name: fullDocResourceName(projectId, `payments/${paymentId}`),
          fields: encodeFields(paymentFields),
        },
        updateMask: { fieldPaths: Object.keys(paymentFields) },
        currentDocument: { updateTime: paymentDoc.updateTime },
      },
      {
        update: {
          name: fullDocResourceName(projectId, `audit_logs/${auditId}`),
          fields: encodeFields({
            id: auditId,
            action: isVerified ? "PAYMENT_VERIFIED" : "PAYMENT_REJECTED",
            paymentId,
            targetUserId,
            amount,
            creditedWallet: shouldCredit,
            linkedBookingId: hasLinkedBooking ? linkedBookingId : "",
            note,
            actorUid: user.uid,
            actorEmail: user.email || "",
            createdAt: now,
          }),
        },
        currentDocument: { exists: false },
      },
    ];

    if (bookingDoc) {
      const curBookingStatus = String(bookingDoc.data?.status || "").toUpperCase();
      const isTerminalStatus = ["CANCELLED", "CANCELED", "COMPLETED", "REJECTED", "FAILED"].includes(curBookingStatus);
      const bookingFields = {
        paymentStatus: isVerified ? "PAID" : "FAILED",
        updatedAt: now,
      };
      if (isVerified && !isTerminalStatus) {
        bookingFields.status = "ACCEPTED";
      }
      writes.push({
        update: {
          name: fullDocResourceName(projectId, `bookings/${linkedBookingId}`),
          fields: encodeFields(bookingFields),
        },
        updateMask: { fieldPaths: Object.keys(bookingFields) },
        currentDocument: { updateTime: bookingDoc.updateTime },
      });
    }

    if (shouldCredit) {
      const cur = String(payment.currency || "YER").toUpperCase();
      const currencyField = cur === "USD" ? "balanceUsd" : cur === "SAR" ? "balanceSar" : "balanceYer";
      const rawCurrent = Number(walletDoc?.data?.[currencyField] ?? (cur === "YER" ? walletDoc?.data?.balance : 0) ?? 0);
      const currentBalance = Number.isFinite(rawCurrent) ? rawCurrent : 0;
      const nextBalance = currentBalance + amount;
      if (!Number.isFinite(nextBalance) || nextBalance < 0) {
        throw new Error("Invalid resulting wallet balance");
      }
      const walletFields = {
        userId: targetUserId,
        [currencyField]: nextBalance,
        updatedAt: now,
      };
      if (cur === "YER") {
        walletFields.balance = nextBalance;
      }
      const walletWrite = {
        update: {
          name: fullDocResourceName(projectId, `wallets/wallet_${targetUserId}`),
          fields: encodeFields(walletFields),
        },
        updateMask: { fieldPaths: Object.keys(walletFields) },
      };
      walletWrite.currentDocument = walletDoc?.updateTime
        ? { updateTime: walletDoc.updateTime }
        : { exists: false };
      writes.push(walletWrite);

      // [إصلاح 10/10] تسجيل حركة المحفظة في wallet_transactions ذرياً مع التحديث
      const txId = `TXN-PAY-${now}-${crypto.randomUUID().slice(0, 8)}`;
      writes.push({
        update: {
          name: fullDocResourceName(projectId, `wallet_transactions/${txId}`),
          fields: encodeFields({
            id: txId,
            walletId: `wallet_${targetUserId}`,
            userId: targetUserId,
            paymentId,
            type: "CREDIT",
            amount,
            balanceAfter: nextBalance,
            currency: cur,
            note: note || `Payment verified ${paymentId}`,
            status: "COMPLETED",
            createdAt: now,
            timestamp: now,
          }),
        },
        currentDocument: { exists: false },
      });
    }

    return writes;
  });

  return {
    status: 200,
    body: {
      ok: true,
      paymentId,
      status: newStatus,
      verificationStatus,
      creditedWallet: shouldCredit,
      bookingUpdated: Boolean(bookingDoc),
      auditId,
    },
  };
}

/**
 * POST /orders/accept-offer
 * Authoritative atomic offer acceptance: verifies caller owns the request,
 * uses Firestore updateTime precondition to prevent double acceptance,
 * and reads price from the stored offer document (never trusts client price).
 */
export async function handleAcceptOffer(body, env, user, adminDb) {
  const requestId = String(body?.requestId || "").trim();
  const offerId = String(body?.offerId || "").trim();
  if (!ID_PATTERN.test(requestId) || !ID_PATTERN.test(offerId)) {
    return { status: 400, body: { error: "Invalid requestId or offerId" } };
  }

  const reqDoc = await adminDb.getDoc(`instant_requests/${requestId}`);
  if (!reqDoc) {
    return { status: 404, body: { error: "Instant request not found" } };
  }
  const reqData = reqDoc.data;
  if (!docMatchesOwner(reqData, user) && !isStaffUser(user, env)) {
    return { status: 403, body: { error: "Forbidden: only request owner can accept an offer" } };
  }

  const status = String(reqData.status || "WAITING_FOR_OFFERS").toUpperCase();
  const existingAccepted = String(reqData.acceptedOfferId || "").trim();
  if (["CANCELLED", "COMPLETED", "EXPIRED"].includes(status)) {
    return { status: 409, body: { error: `Request cannot accept offers in status ${status}` } };
  }
  if (status === "ACCEPTED" && existingAccepted && existingAccepted !== offerId) {
    return { status: 409, body: { error: "Another offer has already been accepted" } };
  }

  const offerDoc = await adminDb.getDoc(`instant_requests/${requestId}/offers/${offerId}`);
  if (!offerDoc) {
    return { status: 404, body: { error: "Offer not found" } };
  }
  const topOfferDoc = await adminDb.getDoc(`request_offers/${offerId}`);
  const offer = offerDoc.data;
  const offerStatus = String(offer.status || "PENDING").toUpperCase();
  if (["REJECTED", "WITHDRAWN", "CANCELLED"].includes(offerStatus)) {
    return { status: 409, body: { error: `Offer cannot be accepted in status ${offerStatus}` } };
  }
  const acceptedPrice = Number(offer.price ?? offer.proposedPrice ?? offer.amount ?? 0);
  if (!Number.isFinite(acceptedPrice) || acceptedPrice < 0 || acceptedPrice > MAX_AMOUNT) {
    return { status: 400, body: { error: "Invalid stored offer price" } };
  }
  if (topOfferDoc?.data?.requestId && String(topOfferDoc.data.requestId).trim() !== requestId) {
    return { status: 409, body: { error: "Top-level offer does not belong to this request" } };
  }

  const now = Date.now();
  await adminDb.commitWrites((projectId) => {
    const writes = [
      {
        update: {
          name: fullDocResourceName(projectId, `instant_requests/${requestId}`),
          fields: encodeFields({
            status: "ACCEPTED",
            acceptedOfferId: offerId,
            acceptedTechnicianId: String(offer.technicianId || offer.providerId || ""),
            acceptedTechnicianName: String(offer.technicianName || offer.providerName || ""),
            acceptedTechnicianPhone: String(offer.technicianPhone || offer.providerPhone || ""),
            acceptedPrice,
            acceptedAt: now,
            updatedAt: now,
          }),
        },
        updateMask: {
          fieldPaths: [
            "status",
            "acceptedOfferId",
            "acceptedTechnicianId",
            "acceptedTechnicianName",
            "acceptedTechnicianPhone",
            "acceptedPrice",
            "acceptedAt",
            "updatedAt",
          ],
        },
        currentDocument: { updateTime: reqDoc.updateTime },
      },
      {
        update: {
          name: fullDocResourceName(projectId, `instant_requests/${requestId}/offers/${offerId}`),
          fields: encodeFields({ status: "ACCEPTED", updatedAt: now }),
        },
        updateMask: { fieldPaths: ["status", "updatedAt"] },
        currentDocument: { updateTime: offerDoc.updateTime },
      },
    ];

    if (topOfferDoc) {
      writes.push({
        update: {
          name: fullDocResourceName(projectId, `request_offers/${offerId}`),
          fields: encodeFields({ status: "ACCEPTED", updatedAt: now }),
        },
        updateMask: { fieldPaths: ["status", "updatedAt"] },
        currentDocument: { updateTime: topOfferDoc.updateTime },
      });
    }

    return writes;
  });

  return {
    status: 200,
    body: {
      ok: true,
      requestId,
      offerId,
      acceptedPrice,
      status: "ACCEPTED",
    },
  };
}

/**
 * POST /admin/set-role
 * Owner-only endpoint to assign Firebase Auth Custom Claims + Firestore role + audit log.
 */
export async function handleSetUserRole(body, env, user, adminDb) {
  if (!isOwnerAdminUser(user, env)) {
    return { status: 403, body: { error: "Forbidden: owner privileges required" } };
  }
  const targetUid = String(body?.targetUid || "").trim();
  const role = String(body?.role || "").trim().toUpperCase();
  if (!ID_PATTERN.test(targetUid)) {
    return { status: 400, body: { error: "Invalid targetUid" } };
  }
  if (!ALLOWED_ROLES.has(role)) {
    return { status: 400, body: { error: "Unsupported role" } };
  }

  const isOwner = role === "OWNER";
  const isAdmin = role === "ADMIN" || isOwner;
  const claims = {
    role,
    isAdmin,
    isOwner,
    isSuperAdmin: isOwner,
  };

  await adminDb.setCustomUserClaims(targetUid, claims);
  const now = Date.now();
  const auditId = `audit_role_${now}_${crypto.randomUUID().slice(0, 8)}`;

  await adminDb.commitWrites((projectId) => [
    {
      update: {
        name: fullDocResourceName(projectId, `users/${targetUid}`),
        fields: encodeFields({
          role,
          isAdmin,
          isOwner,
          updatedAt: now,
        }),
      },
      updateMask: { fieldPaths: ["role", "isAdmin", "isOwner", "updatedAt"] },
    },
    {
      update: {
        name: fullDocResourceName(projectId, `audit_logs/${auditId}`),
        fields: encodeFields({
          id: auditId,
          action: "ROLE_UPDATED",
          targetUid,
          role,
          actorUid: user.uid,
          actorEmail: user.email || "",
          createdAt: now,
        }),
      },
      currentDocument: { exists: false },
    },
  ]);

  return {
    status: 200,
    body: {
      ok: true,
      targetUid,
      role,
      auditId,
    },
  };
}

function generateOneTimeTempPassword() {
  const alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
  const bytes = crypto.randomBytes(12);
  let out = "";
  for (let i = 0; i < bytes.length; i++) {
    out += alphabet[bytes[i] % alphabet.length];
  }
  return out;
}

/**
 * POST /admin/reset-password
 * Staff-only endpoint to synchronize a user's Firebase Auth password after an admin reset.
 * Prefers server-issued one-time passwords (generateOneTime: true / omitted newPassword)
 * so clients do not send plaintext passwords over the wire.
 */
export async function handleResetUserPassword(body, env, user, adminDb) {
  if (!isStaffUser(user, env)) {
    return { status: 403, body: { error: "Forbidden: staff role required" } };
  }
  const rawPhone = String(body?.phone || "").replace(/\D+/g, "");
  const normalizedPhone = rawPhone.startsWith("00967")
    ? rawPhone.slice(5)
    : rawPhone.startsWith("967") && rawPhone.length > 9
      ? rawPhone.slice(3)
      : rawPhone.startsWith("0") && rawPhone.length > 9
        ? rawPhone.slice(1)
        : rawPhone;
  const rawSuppliedPassword = String(body?.newPassword || "").trim();
  const isOneTimeGenerated = body?.generateOneTime === true || rawSuppliedPassword.length === 0;
  const newPassword = isOneTimeGenerated ? generateOneTimeTempPassword() : rawSuppliedPassword;

  if (normalizedPhone.length < 7 || normalizedPhone.length > 15) {
    return { status: 400, body: { error: "Invalid phone number" } };
  }
  if (!isOneTimeGenerated && (newPassword.length < 6 || newPassword.length > 128)) {
    return { status: 400, body: { error: "Password must be between 6 and 128 characters" } };
  }

  const candidateEmails = [
    `user_${normalizedPhone}@yemen-services.app`,
    `usr_${normalizedPhone}@yemen-services.app`,
    `${normalizedPhone}@yemen-services.app`,
  ];

  const matchedUsers = await adminDb.lookupUsersByEmails(candidateEmails);
  if (!Array.isArray(matchedUsers) || matchedUsers.length === 0) {
    return {
      status: 404,
      body: { ok: false, error: "No matching Firebase Auth account found", updatedCount: 0 },
    };
  }

  const updatedUids = [];
  let partialError = null;
  try {
    for (const matched of matchedUsers) {
      const uid = String(matched?.localId || "").trim();
      if (!uid) continue;
      await adminDb.updateUserPassword(uid, newPassword);
      updatedUids.push(uid);
    }
  } catch (err) {
    partialError = err;
  } finally {
    if (updatedUids.length > 0 || !partialError) {
      const now = Date.now();
      const auditId = `audit_pwd_${now}_${crypto.randomUUID().slice(0, 8)}`;
      await adminDb.commitWrites((projectId) => [
        {
          update: {
            name: fullDocResourceName(projectId, `audit_logs/${auditId}`),
            fields: encodeFields({
              id: auditId,
              action: "AUTH_PASSWORD_RESET",
              targetPhone: normalizedPhone,
              updatedCount: updatedUids.length,
              updatedUids,
              oneTimeGenerated: isOneTimeGenerated,
              partialFailure: Boolean(partialError),
              actorUid: user.uid,
              actorEmail: user.email || "",
              createdAt: now,
            }),
          },
          currentDocument: { exists: false },
        },
      ]);
      if (!partialError) {
        return {
          status: 200,
          body: {
            ok: true,
            updatedCount: updatedUids.length,
            auditId,
            ...(isOneTimeGenerated ? { tempPassword: newPassword, oneTime: true } : {}),
          },
        };
      }
    }
  }
  throw partialError;
}

const RATING_TARGET_COLLECTIONS = Object.freeze({
  PROVIDER: "providers",
  TECHNICIAN: "providers",
  STORE: "stores",
  RESTAURANT: "stores",
  MEDICAL: "stores",
  PROPERTY: "properties",
});

/**
 * POST /ratings/recalculate
 * Server-authoritative rating summary recalculation (Doc 1 #13).
 * Never trusts client-supplied averages or review counts; recomputes directly from stored ratings.
 */
export async function handleRecalculateRating(body, env, user, adminDb) {
  if (!user?.uid) {
    return { status: 401, body: { error: "Unauthorized" } };
  }
  const targetId = String(body?.targetId || "").trim();
  const targetType = String(body?.targetType || "").trim().toUpperCase();
  const collectionName = RATING_TARGET_COLLECTIONS[targetType];

  if (!ID_PATTERN.test(targetId)) {
    return { status: 400, body: { error: "Invalid targetId" } };
  }
  if (!collectionName) {
    return { status: 400, body: { error: "Unsupported targetType" } };
  }

  const targetDoc = await adminDb.getDoc(`${collectionName}/${targetId}`);
  if (!targetDoc) {
    return { status: 404, body: { error: "Target entity not found" } };
  }

  const ratingDocs = await adminDb.queryRatingsByTarget(targetId);
  const validRatings = [];
  for (const doc of Array.isArray(ratingDocs) ? ratingDocs : []) {
    const d = doc?.data || {};
    if (d.isApproved === false || d.approved === false) continue;
    const score = Number(d.rating);
    if (!Number.isFinite(score) || score < 1 || score > 5) continue;
    validRatings.push(score);
  }

  const count = validRatings.length;
  const average = count > 0
    ? Math.min(5, Math.max(1, Math.round((validRatings.reduce((a, b) => a + b, 0) / count) * 100) / 100))
    : 0;
  const now = Date.now();

  await adminDb.commitWrites((projectId) => [
    {
      update: {
        name: fullDocResourceName(projectId, `${collectionName}/${targetId}`),
        fields: encodeFields({
          rating: average,
          averageRating: average,
          numReviews: count,
          reviewsCount: count,
          updatedAt: now,
        }),
      },
      updateMask: {
        fieldPaths: ["rating", "averageRating", "numReviews", "reviewsCount", "updatedAt"],
      },
      currentDocument: targetDoc.updateTime ? { updateTime: targetDoc.updateTime } : undefined,
    },
  ]);

  return {
    status: 200,
    body: {
      ok: true,
      targetId,
      targetType,
      rating: average,
      averageRating: average,
      numReviews: count,
      reviewsCount: count,
    },
  };
}

