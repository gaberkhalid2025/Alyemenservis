import assert from "node:assert/strict";
import test from "node:test";
import { createHandler } from "../src/main.js";

function mockRes() {
  return {
    statusCode: 200,
    headers: {},
    payload: null,
    json(body, status = 200, headers = {}) {
      this.payload = body;
      this.statusCode = status;
      this.headers = headers;
      return this;
    },
    send(body, status = 200, headers = {}) {
      this.payload = body;
      this.statusCode = status;
      this.headers = headers;
      return this;
    },
  };
}

function makeEnv(extra = {}) {
  return {
    IMAGEKIT_PRIVATE_KEY: "test_server_secret_not_real",
    IMAGEKIT_PUBLIC_KEY: "public_test_key",
    IMAGEKIT_URL_ENDPOINT: "https://ik.imagekit.io/alyemenservices",
    FIREBASE_WEB_API_KEY: "test_web_key",
    ADMIN_EMAILS: "owner@example.com",
    ...extra,
  };
}

function makeFetch({ user = null, upstreamUrl = "https://ik.imagekit.io/alyemenservices/stores/a.webp" } = {}) {
  return async (url) => {
    const s = String(url);
    if (s.includes("identitytoolkit.googleapis.com/v1/accounts:lookup")) {
      if (!user) return new Response(JSON.stringify({ error: "INVALID_ID_TOKEN" }), { status: 400 });
      return new Response(JSON.stringify({ users: [user] }), { status: 200 });
    }
    if (s.includes("upload.imagekit.io")) {
      return new Response(
        JSON.stringify({ url: upstreamUrl, fileId: "file_abcdef1234", name: "a.webp" }),
        { status: 200 }
      );
    }
    return new Response(JSON.stringify({}), { status: 404 });
  };
}

function makeFakeDb() {
  const docs = new Map();
  const claims = new Map();
  const commits = [];
  return {
    docs,
    claims,
    commits,
    async getDoc(path) {
      return docs.get(path) || null;
    },
    async commitWrites(buildWrites) {
      const w = buildWrites("al-yemen-services");
      commits.push(w);
      return { writeResults: w.map(() => ({})) };
    },
    async setCustomUserClaims(uid, obj) {
      claims.set(uid, obj);
      return { ok: true };
    },
    async lookupUsersByEmails(emails) {
      return emails
        .filter((e) => e.includes("771234567"))
        .slice(0, 1)
        .map((email) => ({ localId: "uid_771234567", email }));
    },
    async updateUserPassword(uid, newPassword) {
      claims.set(`pwd:${uid}`, newPassword);
      return { ok: true };
    },
    async queryRatingsByTarget(targetId) {
      const out = [];
      for (const [path, doc] of docs.entries()) {
        if (path.startsWith("ratings/") && doc?.data?.targetId === targetId) {
          out.push(doc);
        }
      }
      return out;
    },
    sentFcmMessages: [],
    async queryFcmTokensByPhone(variants) {
      const out = [];
      for (const [path, doc] of docs.entries()) {
        if (path.startsWith("fcm_tokens/") && variants.includes(doc?.data?.phone)) {
          out.push(doc);
        }
      }
      return out;
    },
    async sendFcmMessage(msg) {
      this.sentFcmMessages.push(msg);
      return { name: `projects/al-yemen-services/messages/${this.sentFcmMessages.length}` };
    },
  };
}

test("GET /health returns booleans only without revealing secrets", async () => {
  const env = makeEnv();
  const handler = createHandler({ env, fetchImpl: makeFetch() });
  const res = mockRes();
  await handler({ req: { method: "GET", path: "/health", headers: {} }, res });
  assert.equal(res.statusCode, 200);
  assert.equal(res.payload.ok, true);
  assert.equal(res.payload.configured.privateKey, true);
  assert.equal(JSON.stringify(res.payload).includes("test_server_secret_not_real"), false);
});

test("Protected endpoints reject missing or invalid Firebase token with 401", async () => {
  const handler = createHandler({ env: makeEnv(), fetchImpl: makeFetch({ user: null }) });
  const res = mockRes();
  await handler({
    req: { method: "POST", path: "/auth", headers: {}, bodyJson: { folder: "stores" } },
    res,
  });
  assert.equal(res.statusCode, 401);
});

test("POST /auth returns valid HMAC signature and blocks sensitive KYC paths", async () => {
  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({
      user: { localId: "user_123456", email: "tech@example.com", emailVerified: true },
    }),
  });

  const okRes = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/auth",
      headers: { Authorization: "Bearer valid_token" },
      bodyJson: { folder: "providers/work", fileName: "work.webp" },
    },
    res: okRes,
  });
  assert.equal(okRes.statusCode, 200);
  assert.match(okRes.payload.signature, /^[a-f0-9]{40}$/);
  assert.equal(okRes.payload.folder, "/alyemenservices/providers/work");

  const kycRes = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/auth",
      headers: { Authorization: "Bearer valid_token" },
      bodyJson: { folder: "providers/kyc", fileName: "id_card.webp" },
    },
    res: kycRes,
  });
  assert.equal(kycRes.statusCode, 403);
});

test("POST /upload uploads JSON base64 safely and rejects untrusted endpoint", async () => {
  const user = { localId: "user_abc", email: "shop@example.com", emailVerified: true };
  const smallPngBase64 = Buffer.from("fake-image-bytes").toString("base64");

  const okHandler = createHandler({ env: makeEnv(), fetchImpl: makeFetch({ user }) });
  const okRes = mockRes();
  await okHandler({
    req: {
      method: "POST",
      path: "/upload",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { folder: "stores/logos", fileName: "logo.webp", mimeType: "image/webp", fileBase64: smallPngBase64 },
    },
    res: okRes,
  });
  assert.equal(okRes.statusCode, 200);
  assert.equal(okRes.payload.fileId, "file_abcdef1234");

  const badHandler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user, upstreamUrl: "https://evil.example.com/x.webp" }),
  });
  const badRes = mockRes();
  await badHandler({
    req: {
      method: "POST",
      path: "/upload",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { folder: "stores/logos", fileName: "logo.webp", mimeType: "image/webp", fileBase64: smallPngBase64 },
    },
    res: badRes,
  });
  assert.equal(badRes.statusCode, 502);
});

test("POST /wallet/verify-payment enforces staff access and prevents double verification", async () => {
  const db = makeFakeDb();
  db.docs.set("payments/pay_1", {
    updateTime: "2026-12-21T00:00:00Z",
    data: { status: "PROCESSING", amount: 5000, userId: "cust_1", isLinkedToBooking: true, bookingId: "bk_1" },
  });
  db.docs.set("bookings/bk_1", {
    updateTime: "2026-12-21T00:00:00Z",
    data: { status: "PENDING", paymentStatus: "PENDING" },
  });
  db.docs.set("wallets/wallet_cust_1", {
    updateTime: "2026-12-21T00:00:00Z",
    data: { userId: "cust_1", balance: 1000 },
  });

  // Non-staff caller rejected
  const userHandler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "cust_1", email: "user@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const denied = mockRes();
  await userHandler({
    req: {
      method: "POST",
      path: "/wallet/verify-payment",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { paymentId: "pay_1", isVerified: true, creditWallet: true },
    },
    res: denied,
  });
  assert.equal(denied.statusCode, 403);

  // Verified admin succeeds & credits wallet + writes audit log
  const staffHandler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "adm_1", email: "owner@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const ok = mockRes();
  await staffHandler({
    req: {
      method: "POST",
      path: "/wallet/verify-payment",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { paymentId: "pay_1", isVerified: true, creditWallet: true, note: "matched receipt" },
    },
    res: ok,
  });
  assert.equal(ok.statusCode, 200);
  assert.equal(ok.payload.status, "COMPLETED");
  assert.equal(ok.payload.verificationStatus, "VERIFIED");
  assert.equal(ok.payload.creditedWallet, true);
  assert.equal(ok.payload.bookingUpdated, true);
  assert.equal(db.commits[0].length, 5);
  assert.equal(db.commits[0][0].update.fields.status.stringValue, "COMPLETED");
  assert.equal(db.commits[0][0].update.fields.verificationStatus.stringValue, "VERIFIED");
  assert.ok(db.commits[0][0].update.fields.paidAt);
  assert.equal(db.commits[0][2].update.fields.paymentStatus.stringValue, "PAID");
  assert.equal(db.commits[0][2].update.fields.status.stringValue, "ACCEPTED");
  assert.equal(db.commits[0][3].update.fields.balance.integerValue, "6000");
  assert.match(db.commits[0][4].update.name, /wallet_transactions\/TXN-PAY-/);
  assert.equal(db.commits[0][4].update.fields.type.stringValue, "CREDIT");
  assert.equal(db.commits[0][4].update.fields.balanceAfter.integerValue, "6000");

  // Re-verifying an already verified payment returns 409
  db.docs.set("payments/pay_1", {
    updateTime: "2026-12-21T00:05:00Z",
    data: { status: "VERIFIED", amount: 5000, userId: "cust_1" },
  });
  const dup = mockRes();
  await staffHandler({
    req: {
      method: "POST",
      path: "/wallet/verify-payment",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { paymentId: "pay_1", isVerified: true, creditWallet: true },
    },
    res: dup,
  });
  assert.equal(dup.statusCode, 409);
});

test("POST /orders/accept-offer uses stored offer price and prevents double acceptance", async () => {
  const db = makeFakeDb();
  db.docs.set("instant_requests/req_1", {
    updateTime: "2026-12-21T00:00:00Z",
    data: { userId: "cust_1", status: "WAITING_FOR_OFFERS", acceptedOfferId: "" },
  });
  db.docs.set("instant_requests/req_1/offers/off_1", {
    updateTime: "2026-12-21T00:01:00Z",
    data: { technicianId: "tech_9", technicianName: "أحمد", price: 12000 },
  });
  db.docs.set("request_offers/off_1", {
    updateTime: "2026-12-21T00:01:00Z",
    data: { status: "PENDING", price: 12000 },
  });

  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "cust_1", email: "c@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const ok = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/orders/accept-offer",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { requestId: "req_1", offerId: "off_1", price: 1 }, // tampered client price ignored
    },
    res: ok,
  });
  assert.equal(ok.statusCode, 200);
  assert.equal(ok.payload.acceptedPrice, 12000);
  assert.equal(db.commits[0].length, 3);
  assert.equal(db.commits[0][0].update.fields.acceptedPrice.integerValue, "12000");
  assert.equal(db.commits[0][2].update.fields.status.stringValue, "ACCEPTED");

  // Competing offer after acceptance is blocked with 409
  db.docs.set("instant_requests/req_1", {
    updateTime: "2026-12-21T00:02:00Z",
    data: { userId: "cust_1", status: "ACCEPTED", acceptedOfferId: "off_1" },
  });
  const conflict = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/orders/accept-offer",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { requestId: "req_1", offerId: "off_2" },
    },
    res: conflict,
  });
  assert.equal(conflict.statusCode, 409);
});

test("POST /admin/set-role restricts access to verified owner and validates role allowlist", async () => {
  const db = makeFakeDb();
  const nonOwner = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "u_1", email: "u@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const denied = mockRes();
  await nonOwner({
    req: {
      method: "POST",
      path: "/admin/set-role",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetUid: "u_2", role: "ADMIN" },
    },
    res: denied,
  });
  assert.equal(denied.statusCode, 403);

  const owner = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "own_1", email: "owner@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const badRole = mockRes();
  await owner({
    req: {
      method: "POST",
      path: "/admin/set-role",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetUid: "u_2", role: "GOD_MODE" },
    },
    res: badRole,
  });
  assert.equal(badRole.statusCode, 400);

  const ok = mockRes();
  await owner({
    req: {
      method: "POST",
      path: "/admin/set-role",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetUid: "u_2", role: "SUPERVISOR" },
    },
    res: ok,
  });
  assert.equal(ok.statusCode, 200);
  assert.equal(db.claims.get("u_2").role, "SUPERVISOR");
});

test("POST /admin/reset-password enforces staff role, validates input, updates Auth password, and logs audit", async () => {
  const db = makeFakeDb();
  const nonStaff = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "u_1", email: "user@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const denied = mockRes();
  await nonStaff({
    req: {
      method: "POST",
      path: "/admin/reset-password",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { phone: "771234567", newPassword: "NewStrongPassword1!" },
    },
    res: denied,
  });
  assert.equal(denied.statusCode, 403);

  const staff = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "adm_1", email: "owner@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const weakPwd = mockRes();
  await staff({
    req: {
      method: "POST",
      path: "/admin/reset-password",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { phone: "771234567", newPassword: "123" },
    },
    res: weakPwd,
  });
  assert.equal(weakPwd.statusCode, 400);

  const missingUser = mockRes();
  await staff({
    req: {
      method: "POST",
      path: "/admin/reset-password",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { phone: "779999999", newPassword: "ValidPassword1!" },
    },
    res: missingUser,
  });
  assert.equal(missingUser.statusCode, 404);

  const ok = mockRes();
  await staff({
    req: {
      method: "POST",
      path: "/admin/reset-password",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { phone: "+967771234567", newPassword: "ValidPassword1!" },
    },
    res: ok,
  });
  assert.equal(ok.statusCode, 200);
  assert.equal(ok.payload.updatedCount, 1);
  assert.equal(db.claims.get("pwd:uid_771234567"), "ValidPassword1!");
  assert.ok(db.commits.length >= 1);

  const oneTime = mockRes();
  await staff({
    req: {
      method: "POST",
      path: "/admin/reset-password",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { phone: "771234567", generateOneTime: true },
    },
    res: oneTime,
  });
  assert.equal(oneTime.statusCode, 200);
  assert.equal(oneTime.payload.oneTime, true);
  assert.ok(typeof oneTime.payload.tempPassword === "string" && oneTime.payload.tempPassword.length === 12);
  assert.equal(db.claims.get("pwd:uid_771234567"), oneTime.payload.tempPassword);
});

test("POST /delete rejects unverified admin email with 403", async () => {
  const fetchMock = async (url) => {
    const s = String(url);
    if (s.includes("identitytoolkit.googleapis.com/v1/accounts:lookup")) {
      return new Response(
        JSON.stringify({ users: [{ localId: "unver_adm", email: "owner@example.com", emailVerified: false }] }),
        { status: 200 }
      );
    }
    if (s.includes("api.imagekit.io/v1/files/") && s.endsWith("/details")) {
      return new Response(JSON.stringify({ fileId: "file_12345678", tags: ["uid_other_owner"] }), { status: 200 });
    }
    return new Response(JSON.stringify({ ok: true }), { status: 200 });
  };
  const handler = createHandler({ env: makeEnv(), fetchImpl: fetchMock });
  const res = mockRes();
  await handler({
    req: {
      method: "DELETE",
      path: "/delete",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { fileId: "file_12345678" },
    },
    res,
  });
  assert.equal(res.statusCode, 403);
});

test("POST /auth blocks identity and national_id sensitive paths", async () => {
  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "u_kyc", email: "u@example.com", emailVerified: true } }),
  });
  for (const folder of ["docs/identity", "users/national_id"]) {
    const res = mockRes();
    await handler({
      req: {
        method: "POST",
        path: "/auth",
        headers: { Authorization: "Bearer tok" },
        bodyJson: { folder, fileName: "doc.webp" },
      },
      res,
    });
    assert.equal(res.statusCode, 403);
  }
});

test("POST /wallet/verify-payment preserves terminal booking status and credits multi-currency USD field", async () => {
  const db = makeFakeDb();
  db.docs.set("payments/pay_usd", {
    updateTime: "2026-12-27T00:00:00Z",
    data: {
      status: "PROCESSING",
      amount: 100,
      currency: "USD",
      userId: "cust_usd",
      isLinkedToBooking: true,
      bookingId: "bk_cancelled",
    },
  });
  db.docs.set("bookings/bk_cancelled", {
    updateTime: "2026-12-27T00:00:00Z",
    data: { status: "CANCELLED", paymentStatus: "PENDING" },
  });
  db.docs.set("wallets/wallet_cust_usd", {
    updateTime: "2026-12-27T00:00:00Z",
    data: { userId: "cust_usd", balance: 5000, balanceYer: 5000, balanceUsd: 25 },
  });

  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "adm_1", email: "owner@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const res = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/wallet/verify-payment",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { paymentId: "pay_usd", isVerified: true, creditWallet: true },
    },
    res,
  });
  assert.equal(res.statusCode, 200);
  const bookingWrite = db.commits[0][2];
  assert.equal(bookingWrite.update.fields.paymentStatus.stringValue, "PAID");
  assert.equal(bookingWrite.update.fields.status, undefined);
  const walletWrite = db.commits[0][3];
  assert.equal(walletWrite.update.fields.balanceUsd.integerValue, "125");
  assert.equal(walletWrite.update.fields.balance, undefined);
  const ledgerWrite = db.commits[0][4];
  assert.match(ledgerWrite.update.name, /wallet_transactions\/TXN-PAY-/);
  assert.equal(ledgerWrite.update.fields.currency.stringValue, "USD");
});

test("POST /orders/accept-offer rejects withdrawn offers and mismatched top-level requestId", async () => {
  const db = makeFakeDb();
  db.docs.set("instant_requests/req_2", {
    updateTime: "2026-12-27T00:00:00Z",
    data: { userId: "cust_2", status: "WAITING_FOR_OFFERS", acceptedOfferId: "" },
  });
  db.docs.set("instant_requests/req_2/offers/off_rej", {
    updateTime: "2026-12-27T00:01:00Z",
    data: { technicianId: "tech_1", status: "REJECTED", price: 5000 },
  });
  db.docs.set("instant_requests/req_2/offers/off_mis", {
    updateTime: "2026-12-27T00:01:00Z",
    data: { technicianId: "tech_1", status: "PENDING", price: 5000 },
  });
  db.docs.set("request_offers/off_mis", {
    updateTime: "2026-12-27T00:01:00Z",
    data: { requestId: "req_other", status: "PENDING", price: 5000 },
  });

  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "cust_2", email: "c2@example.com", emailVerified: true } }),
    adminDb: db,
  });

  const r1 = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/orders/accept-offer",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { requestId: "req_2", offerId: "off_rej" },
    },
    res: r1,
  });
  assert.equal(r1.statusCode, 409);

  const r2 = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/orders/accept-offer",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { requestId: "req_2", offerId: "off_mis" },
    },
    res: r2,
  });
  assert.equal(r2.statusCode, 409);
});

test("POST /admin/reset-password writes partialFailure audit log if second account update fails", async () => {
  const db = makeFakeDb();
  let calls = 0;
  db.lookupUsersByEmails = async () => [{ localId: "uid_a" }, { localId: "uid_b" }];
  db.updateUserPassword = async () => {
    calls += 1;
    if (calls === 2) throw new Error("simulated auth error");
  };

  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "adm_1", email: "owner@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const res = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/admin/reset-password",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { phone: "771234567", newPassword: "NewStrongPassword1!" },
    },
    res,
  });
  assert.equal(res.statusCode, 500);
  assert.equal(db.commits.length, 1);
  const auditFields = db.commits[0][0].update.fields;
  assert.equal(auditFields.partialFailure.booleanValue, true);
  assert.equal(auditFields.updatedCount.integerValue, "1");
});

test("POST /admin/set-role rejects secondary ADMIN_EMAILS member when not OWNER", async () => {
  const db = makeFakeDb();
  const env = makeEnv({ ADMIN_EMAILS: "owner@example.com,admin2@example.com" });
  const secondaryAdmin = createHandler({
    env,
    fetchImpl: makeFetch({ user: { localId: "adm_2", email: "admin2@example.com", emailVerified: true } }),
    adminDb: db,
  });
  const res = mockRes();
  await secondaryAdmin({
    req: {
      method: "POST",
      path: "/admin/set-role",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetUid: "u_target", role: "OWNER" },
    },
    res,
  });
  assert.equal(res.statusCode, 403);
});

test("POST /auth blocks non-staff user from uploading into another user's folder", async () => {
  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "uid_alice", email: "alice@example.com", emailVerified: true } }),
  });
  const denied = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/auth",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { folder: "users/uid_bob/avatar", fileName: "a.webp" },
    },
    res: denied,
  });
  assert.equal(denied.statusCode, 403);

  const allowed = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/auth",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { folder: "users/uid_alice/avatar", fileName: "a.webp" },
    },
    res: allowed,
  });
  assert.equal(allowed.statusCode, 200);
});

test("POST /ratings/recalculate computes authoritative average ignoring unapproved and client-spoofed values", async () => {
  const db = makeFakeDb();
  db.docs.set("stores/store_r1", {
    updateTime: "2027-01-01T00:00:00Z",
    data: { id: "store_r1", name: "متجر التقييم", rating: 1.0, numReviews: 1 },
  });
  db.docs.set("ratings/rat_1", { data: { targetId: "store_r1", rating: 5, isApproved: true } });
  db.docs.set("ratings/rat_2", { data: { targetId: "store_r1", rating: 4, isApproved: true } });
  db.docs.set("ratings/rat_3", { data: { targetId: "store_r1", rating: 1, isApproved: false } });
  db.docs.set("ratings/rat_4", { data: { targetId: "store_r1", rating: 99, isApproved: true } });

  const handler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "uid_alice", email: "alice@example.com", emailVerified: true } }),
    adminDb: db,
  });

  const ok = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/ratings/recalculate",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetId: "store_r1", targetType: "STORE", rating: 5.0, numReviews: 999 },
    },
    res: ok,
  });
  assert.equal(ok.statusCode, 200);
  assert.equal(ok.payload.rating, 4.5);
  assert.equal(ok.payload.numReviews, 2);
  assert.equal(ok.payload.reviewsCount, 2);
  assert.equal(db.commits[0][0].update.fields.rating.doubleValue, 4.5);
  assert.equal(db.commits[0][0].update.fields.numReviews.integerValue, "2");

  const badType = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/ratings/recalculate",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetId: "store_r1", targetType: "USERS" },
    },
    res: badType,
  });
  assert.equal(badType.statusCode, 400);

  const missing = mockRes();
  await handler({
    req: {
      method: "POST",
      path: "/ratings/recalculate",
      headers: { Authorization: "Bearer tok" },
      bodyJson: { targetId: "store_missing", targetType: "STORE" },
    },
    res: missing,
  });
  assert.equal(missing.statusCode, 404);
});

test("POST /notifications/push blocks arbitrary user spam and delivers verified booking push", async () => {
  const db = makeFakeDb();
  db.docs.set("bookings/bk_1", {
    data: {
      id: "bk_1",
      userId: "uid_alice",
      customerPhone: "771234567",
      providerId: "prov_772222222",
      providerPhone: "772222222",
    },
  });
  db.docs.set("fcm_tokens/prov_772222222", {
    data: { token: "fcm_tok_provider_123", phone: "772222222" },
  });

  const aliceHandler = createHandler({
    env: makeEnv(),
    fetchImpl: makeFetch({ user: { localId: "uid_alice", email: "user_771234567@yemen-services.app", emailVerified: true } }),
    adminDb: db,
  });

  const noCtxRes = mockRes();
  await aliceHandler({
    req: {
      method: "POST",
      path: "/notifications/push",
      headers: { Authorization: "Bearer tok" },
      bodyJson: {
        targetPhone: "772222222",
        title: "رسالة من الإدارة",
        body: "تحويل مبلغ فوري",
      },
    },
    res: noCtxRes,
  });
  assert.equal(noCtxRes.statusCode, 403);

  const wrongTargetRes = mockRes();
  await aliceHandler({
    req: {
      method: "POST",
      path: "/notifications/push",
      headers: { Authorization: "Bearer tok" },
      bodyJson: {
        contextType: "BOOKING",
        contextId: "bk_1",
        targetPhone: "779999999",
        title: "تحديث",
        body: "رسالة",
      },
    },
    res: wrongTargetRes,
  });
  assert.equal(wrongTargetRes.statusCode, 403);

  const validRes = mockRes();
  await aliceHandler({
    req: {
      method: "POST",
      path: "/notifications/push",
      headers: { Authorization: "Bearer tok" },
      bodyJson: {
        contextType: "BOOKING",
        contextId: "bk_1",
        targetPhone: "772222222",
        title: "حجز جديد\n\t#BK1",
        body: "طلب حجز جديد من العميل",
        data: { type: "BOOKING", bookingId: "bk_1" },
      },
    },
    res: validRes,
  });
  assert.equal(validRes.statusCode, 200);
  assert.equal(validRes.payload.ok, true);
  assert.equal(validRes.payload.sentCount, 1);
  assert.equal(db.sentFcmMessages.length, 1);
  assert.equal(db.sentFcmMessages[0].token, "fcm_tok_provider_123");
  assert.equal(db.sentFcmMessages[0].title, "حجز جديد #BK1");
});





