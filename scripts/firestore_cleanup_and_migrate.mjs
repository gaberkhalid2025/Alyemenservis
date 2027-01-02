#!/usr/bin/env node
/**
 * Safe, idempotent Firestore cleanup & migration tool.
 *
 * Defaults strictly to --dry-run (no database writes).
 * Live execution requires explicit --apply flag and Firebase Admin credentials
 * (via GOOGLE_APPLICATION_CREDENTIALS or FIREBASE_SERVICE_ACCOUNT_JSON).
 */
import { pathToFileURL } from 'node:url';

export const TEST_PHONES = Object.freeze([
  '700000101',
  '700000102',
  '700000103',
  '700000104',
  '700000105',
  '700000106',
  '700000107',
  '700000108',
]);

export const TEST_DOC_IDS = Object.freeze([
  'prov_700000101',
  'store_700000102',
  'store_700000103',
  'prop_700000104',
  'store_700000105',
  'job_700000107',
  ...TEST_PHONES,
]);

export const PUBLIC_PASSWORD_COLLECTIONS = Object.freeze([
  'stores',
  'properties',
  'providers',
  'jobs',
  'job_listings',
  'join_requests',
  'pending_providers',
  'password_recovery_requests',
  'password_resets',
]);

export const LEGACY_BOOL_MAP = Object.freeze({
  blocked: 'isBlocked',
  vip: 'isVip',
  verified: 'isVerified',
  approved: 'isApproved',
  available: 'isAvailable',
  deleted: 'isDeleted',
  pinned: 'isPinned',
  recommended: 'isRecommended',
  read: 'isRead',
  offer: 'isOffer',
  active: 'isActive',
  enabled: 'isEnabled',
  banned: 'isBanned',
  chatDisabled: 'isChatDisabled',
  notificationsDisabled: 'isNotificationsDisabled',
  paymentRequired: 'isPaymentRequired',
});

export const TARGET_COLLECTIONS = Object.freeze([
  'providers',
  'stores',
  'properties',
  'jobs',
  'job_listings',
  'products',
  'notifications',
  'offers',
  'users',
  'pending_providers',
  'join_requests',
  'password_recovery_requests',
  'password_resets',
]);

const TEST_PHONE_SET = new Set(TEST_PHONES);
const TEST_DOC_ID_SET = new Set(TEST_DOC_IDS);
const PUBLIC_PASSWORD_COLLECTION_SET = new Set(PUBLIC_PASSWORD_COLLECTIONS);

export function normalizeDigitsPhone(value) {
  if (typeof value !== 'string') return '';
  return value.replace(/\s+/g, '').replace(/^(\+?00967|\+?967|0)/, '');
}

export function isTestRecord(docId, data = {}) {
  if (typeof docId === 'string' && TEST_DOC_ID_SET.has(docId)) {
    return true;
  }
  const phoneCandidates = [
    data?.phone,
    data?.customerPhone,
    data?.providerPhone,
    data?.ownerId,
    data?.ownerPhone,
  ];
  for (const candidate of phoneCandidates) {
    const normalized = normalizeDigitsPhone(candidate);
    if (normalized && TEST_PHONE_SET.has(normalized)) {
      return true;
    }
  }
  if (typeof docId === 'string') {
    const strippedId = docId.replace(/^(store|prov|prop|job|user|usr)_/, '');
    if (TEST_PHONE_SET.has(normalizeDigitsPhone(strippedId))) {
      return true;
    }
  }
  return false;
}

/**
 * Computes a pure migration plan for a single Firestore document.
 * Never mutates the input object.
 */
export function planDocMigration(collectionName, docId, data = {}) {
  if (isTestRecord(docId, data)) {
    return {
      collection: collectionName,
      docId,
      action: 'delete',
      setFields: {},
      deleteFields: [],
      reasons: ['test_record'],
    };
  }

  const setFields = {};
  const deleteFields = [];
  const reasons = [];

  if (PUBLIC_PASSWORD_COLLECTION_SET.has(collectionName)) {
    const secretFields =
      collectionName === 'password_recovery_requests' || collectionName === 'password_resets'
        ? ['password', 'passwordHash', 'tempPassword', 'newPassword']
        : ['password', 'passwordHash', 'tempPassword'];
    for (const secretField of secretFields) {
      if (Object.prototype.hasOwnProperty.call(data, secretField)) {
        deleteFields.push(secretField);
        if (!reasons.includes('strip_public_password')) {
          reasons.push('strip_public_password');
        }
      }
    }
  }

  for (const [legacyKey, canonicalKey] of Object.entries(LEGACY_BOOL_MAP)) {
    if (!Object.prototype.hasOwnProperty.call(data, legacyKey)) {
      continue;
    }
    const legacyValue = data[legacyKey];
    if (typeof legacyValue !== 'boolean') {
      continue;
    }
    const hasCanonical =
      Object.prototype.hasOwnProperty.call(data, canonicalKey) &&
      typeof data[canonicalKey] === 'boolean';
    if (!hasCanonical) {
      setFields[canonicalKey] = legacyValue;
    }
    deleteFields.push(legacyKey);
    if (!reasons.includes('migrate_legacy_bool')) {
      reasons.push('migrate_legacy_bool');
    }
  }

  if (collectionName === 'providers' && data?.subscriptionStatus === 'APPROVED' && data?.isApproved !== true && setFields.isApproved === undefined) {
    setFields.isApproved = true;
    if (!reasons.includes('backfill_provider_approved')) {
      reasons.push('backfill_provider_approved');
    }
  }

  if (Object.keys(setFields).length === 0 && deleteFields.length === 0) {
    return {
      collection: collectionName,
      docId,
      action: 'noop',
      setFields,
      deleteFields,
      reasons,
    };
  }

  return {
    collection: collectionName,
    docId,
    action: 'update',
    setFields,
    deleteFields,
    reasons,
  };
}

export function summarizePlan(plans = []) {
  const summary = {
    total: plans.length,
    deletes: 0,
    updates: 0,
    noops: 0,
    byCollection: {},
  };
  for (const p of plans) {
    if (!summary.byCollection[p.collection]) {
      summary.byCollection[p.collection] = { deletes: 0, updates: 0, noops: 0 };
    }
    if (p.action === 'delete') {
      summary.deletes += 1;
      summary.byCollection[p.collection].deletes += 1;
    } else if (p.action === 'update') {
      summary.updates += 1;
      summary.byCollection[p.collection].updates += 1;
    } else {
      summary.noops += 1;
      summary.byCollection[p.collection].noops += 1;
    }
  }
  return summary;
}

async function runCli() {
  const args = new Set(process.argv.slice(2));
  const apply = args.has('--apply');
  const dryRun = !apply || args.has('--dry-run');

  if (apply && args.has('--dry-run')) {
    console.log('Both --apply and --dry-run provided; staying in safe --dry-run mode.');
  }

  const credPath = process.env.GOOGLE_APPLICATION_CREDENTIALS;
  const credJson = process.env.FIREBASE_SERVICE_ACCOUNT_JSON;
  if (!credPath && !credJson) {
    console.log(
      '[firestore_cleanup_and_migrate] No Admin credentials configured (GOOGLE_APPLICATION_CREDENTIALS or FIREBASE_SERVICE_ACCOUNT_JSON).'
    );
    console.log('Mode:', dryRun ? 'DRY-RUN (default)' : 'APPLY (blocked without credentials)');
    console.log('Target collections:', TARGET_COLLECTIONS.join(', '));
    process.exit(apply ? 1 : 0);
  }

  const admin = (await import('firebase-admin')).default;
  const credential = credJson
    ? admin.credential.cert(JSON.parse(credJson))
    : admin.credential.applicationDefault();

  if (admin.apps.length === 0) {
    admin.initializeApp({ credential });
  }

  const db = admin.firestore();
  const plans = [];

  for (const col of TARGET_COLLECTIONS) {
    const snap = await db.collection(col).get();
    for (const doc of snap.docs) {
      plans.push(planDocMigration(col, doc.id, doc.data()));
    }
  }

  const summary = summarizePlan(plans);
  console.log(JSON.stringify({ mode: dryRun ? 'DRY-RUN' : 'APPLY', summary }, null, 2));

  if (dryRun) {
    console.log('Dry-run complete. No documents were modified. Pass --apply to execute.');
    return;
  }

  const { FieldValue } = admin.firestore;
  const actionable = plans.filter((p) => p.action === 'delete' || p.action === 'update');
  const BATCH_LIMIT = 400;

  for (let i = 0; i < actionable.length; i += BATCH_LIMIT) {
    const chunk = actionable.slice(i, i + BATCH_LIMIT);
    const batch = db.batch();
    for (const item of chunk) {
      const ref = db.collection(item.collection).doc(item.docId);
      if (item.action === 'delete') {
        batch.delete(ref);
      } else {
        const patch = { ...item.setFields };
        for (const key of item.deleteFields) {
          patch[key] = FieldValue.delete();
        }
        batch.update(ref, patch);
      }
    }
    await batch.commit();
  }

  console.log(`Applied ${actionable.length} changes successfully.`);
}

const isMain = process.argv[1] && import.meta.url === pathToFileURL(process.argv[1]).href;
if (isMain) {
  runCli().catch((err) => {
    console.error('[firestore_cleanup_and_migrate] Error:', err);
    process.exit(1);
  });
}
