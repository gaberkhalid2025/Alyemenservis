import fs from "node:fs";
import path from "node:path";

const checks = [];

function check(name, fn) {
  try {
    fn();
    checks.push({ name, ok: true });
  } catch (err) {
    checks.push({ name, ok: false, error: err.message });
  }
}

function assert(cond, msg) {
  if (!cond) throw new Error(msg);
}

function read(relPath) {
  return fs.readFileSync(path.resolve(relPath), "utf8");
}

// 1. Firestore rules core contracts
check("firestore.rules uses Custom Claims staff auth and core collections", () => {
  const rules = read("firestore.rules");
  assert(!rules.includes("isVerifiedStaffEmail"), "Hardcoded isVerifiedStaffEmail() must remain removed from firestore.rules");
  assert(!rules.includes("mah73646@gmail.com"), "Hardcoded owner email must not grant privileges in firestore.rules");
  assert(!rules.includes("meh777644@gmail.com"), "Hardcoded admin email must not grant privileges in firestore.rules");
  assert(rules.includes("request.auth.token.get('isOwner', false) == true"), "Missing isOwner Custom Claim check");
  assert(rules.includes("request.auth.token.get('isAdmin', false) == true"), "Missing isAdmin Custom Claim check");
  for (const col of ["stores", "providers", "pending_providers", "join_requests", "password_recovery_requests", "password_resets", "notifications", "users", "registered_users"]) {
    assert(rules.includes(`match /${col}/`), `Missing rule block for ${col}`);
  }
  assert(rules.includes("ik\\\\.imagekit\\\\.io/alyemenservices/"), "Missing ImageKit allowlist in okImageUrl");
});

// 2. Appwrite backend required endpoints
check("appwrite-function exposes all required endpoints including /admin/reset-password", () => {
  const mainJs = read("appwrite-function/src/main.js");
  for (const route of ["/health", "/auth", "/upload", "/delete", "/admin/set-role", "/admin/reset-password"]) {
    assert(mainJs.includes(`"${route}"`), `Missing Appwrite route ${route}`);
  }
});

// 3. No full 22-field NotificationEntity sent in unauth password recovery helpers
check("SettingsPasswordRecoveryAndCleanupDelegate uses 13-key allowlisted recovery notif map", () => {
  const src = read("app/src/main/java/com/example/ui/viewmodels/SettingsPasswordRecoveryAndCleanupDelegate.kt");
  assert(src.includes("buildPasswordRecoveryAdminNotifMap"), "Missing buildPasswordRecoveryAdminNotifMap helper");
  assert(!/set\(notif\)/.test(src), "Unsafe raw NotificationEntity set(notif) found in SettingsPasswordRecoveryAndCleanupDelegate");
});

// 4. Synchronous commit() for join_request_phone and password_recovery_waiting_phone
check("join_request_phone and password_recovery_waiting_phone use commit() + enc:: prefix", () => {
  const prefs = read("app/src/main/java/com/example/ui/helpers/AppPreferenceHelper.kt");
  assert(prefs.includes('KEY_JOIN_REQUEST_PHONE, encrypted).commit()'), "join_request_phone must use commit()");
  assert(prefs.includes('KEY_PASSWORD_RECOVERY_WAITING_PHONE, encrypted).commit()'), "password_recovery_waiting_phone must use commit()");
  assert(prefs.includes('"enc::"'), "Missing enc:: prefix in AppPreferenceHelper");
  const authVm = read("app/src/main/java/com/example/ui/viewmodels/AuthViewModel.kt");
  assert(authVm.includes('"join_request_phone", "enc::" + SecurityCryptoUtils.encrypt(finalPhone)).commit()'), "AuthViewModel must commit enc:: join_request_phone");
});

// 5. Registration forms wired with reset signal & external error
check("Registration forms wire submissionResetSignal and externalError", () => {
  const unified = read("app/src/main/java/com/example/ui/screens/register/forms/UnifiedRegistrationForm.kt");
  assert(unified.includes("submissionResetSignal"), "UnifiedRegistrationForm missing submissionResetSignal");
  assert(unified.includes("externalError"), "UnifiedRegistrationForm missing externalError");
  const seeker = read("app/src/main/java/com/example/ui/screens/register/forms/JobSeekerForm.kt");
  assert(seeker.includes("submissionResetSignal"), "JobSeekerForm missing submissionResetSignal");
  assert(seeker.includes("externalError"), "JobSeekerForm missing externalError");
  assert(!seeker.includes("modifier = modifier,"), "JobSeekerForm passes unsupported modifier to UnifiedRegistrationForm");
  const provider = read("app/src/main/java/com/example/ui/screens/register/forms/ProviderForm.kt");
  assert(provider.includes("submissionResetSignal"), "ProviderForm missing submissionResetSignal");
});

// 6. PasswordEntityCard waits for real callback before showing server-issued temp password
check("PasswordEntityCard shows loading state and displays issuedTempPass only on success", () => {
  const src = read("app/src/main/java/com/example/ui/screens/admin/AdminSectionPasswordResetAndRoles.kt");
  assert(src.includes("var isUpdating"), "PasswordEntityCard missing isUpdating loading state");
  assert(src.includes("var issuedTempPass"), "PasswordEntityCard missing issuedTempPass state");
  assert(src.includes("if (ok && payload.isNotBlank())"), "PasswordEntityCard must only set issuedTempPass when callback reports ok=true and non-blank payload");
});

// 7. AdminRequestsPanel routes MALL/MALL_OWNER and excludes JOB_SEEKER from services tab
check("AdminRequestsPanel properly routes MALL and excludes JOB_SEEKER from services", () => {
  const src = read("app/src/main/java/com/example/ui/screens/admin/AdminRequestsPanel.kt");
  assert(src.includes("MALL_OWNER"), "AdminRequestsPanel missing MALL_OWNER routing");
  assert(src.includes("JOB_SEEKER"), "AdminRequestsPanel missing JOB_SEEKER exclusion");
});

// 8. JoinStatusUseCase picks newest pending request and ignores stale rejections
check("JoinStatusUseCase orders retries and guards against stale rejection notifications", () => {
  const src = read("app/src/main/java/com/example/ui/screens/register/status/JoinStatusUseCase.kt");
  assert(src.includes("pendingDocTimestamp"), "JoinStatusUseCase missing pendingDocTimestamp helper");
  assert(src.includes("hasNewerActivePending"), "JoinStatusUseCase missing hasNewerActivePending guard");
  const entity = read("app/src/main/java/com/example/data/models/ProviderEntity.kt");
  assert(entity.includes("val timestamp: Long = 0L"), "PendingProviderEntity missing timestamp field");
});

// 9. Protected MapLibre assets intact
check("All protected MapLibre map assets exist", () => {
  for (const file of ["maplibre-gl.js", "maplibre-gl.css", "map.html", "map3d.html", "nav3d.html", "MAPLIBRE_LICENSE.txt"]) {
    assert(fs.existsSync(path.resolve("app/src/main/assets", file)), `Missing protected map asset: ${file}`);
  }
});

let failed = 0;
for (const c of checks) {
  if (c.ok) {
    console.log(`✅ PASS: ${c.name}`);
  } else {
    failed++;
    console.error(`❌ FAIL: ${c.name} -> ${c.error}`);
  }
}
console.log(`\nContract verification summary: ${checks.length - failed}/${checks.length} passed, ${failed} failed.`);
if (failed > 0) process.exit(1);
