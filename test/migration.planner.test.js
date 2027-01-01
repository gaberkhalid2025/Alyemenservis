import test from 'node:test';
import assert from 'node:assert/strict';
import {
  TEST_PHONES,
  TEST_DOC_IDS,
  isTestRecord,
  planDocMigration,
  summarizePlan,
} from '../scripts/firestore_cleanup_and_migrate.mjs';

test('isTestRecord identifies test doc IDs and normalized Yemen test phones', () => {
  for (const id of TEST_DOC_IDS) {
    assert.equal(isTestRecord(id, {}), true, `Expected ${id} to be detected as test doc`);
  }
  for (const phone of TEST_PHONES) {
    assert.equal(isTestRecord('random_doc', { phone: `+967${phone}` }), true);
    assert.equal(isTestRecord('random_doc', { customerPhone: `0${phone}` }), true);
    assert.equal(isTestRecord(`store_${phone}`, {}), true);
  }
  assert.equal(isTestRecord('store_real_1', { phone: '771234567' }), false);
  assert.equal(isTestRecord('prov_real_2', { phone: '+967779876543' }), false);
});

test('planDocMigration deletes test records and leaves clean records untouched', () => {
  const delPlan = planDocMigration('stores', 'store_700000102', { name: 'متجر تجريبي' });
  assert.equal(delPlan.action, 'delete');
  assert.deepEqual(delPlan.reasons, ['test_record']);

  const cleanPlan = planDocMigration('stores', 'store_real_1', {
    name: 'متجر حقيقي',
    phone: '771234567',
    isApproved: true,
    isBlocked: false,
  });
  assert.equal(cleanPlan.action, 'noop');
  assert.deepEqual(cleanPlan.setFields, {});
  assert.deepEqual(cleanPlan.deleteFields, []);
});

test('planDocMigration strips password fields from public collections only', () => {
  const storePlan = planDocMigration('stores', 'store_real_1', {
    phone: '771234567',
    password: 'plain',
    passwordHash: 'sha256:abc',
  });
  assert.equal(storePlan.action, 'update');
  assert.deepEqual(storePlan.deleteFields.sort(), ['password', 'passwordHash']);
  assert.ok(storePlan.reasons.includes('strip_public_password'));

  const userPlan = planDocMigration('users', 'user_771234567', {
    phone: '771234567',
    passwordHash: 'pbkdf2:xyz',
  });
  assert.equal(userPlan.action, 'noop');
});

test('planDocMigration migrates stripped legacy booleans without overwriting canonical is* keys', () => {
  const plan = planDocMigration('providers', 'prov_real_1', {
    phone: '771234567',
    vip: true,
    blocked: true,
    isBlocked: false, // canonical already exists — must NOT be overwritten
    verified: true,
    approved: false,
    available: true,
    note: 'keep',
  });

  assert.equal(plan.action, 'update');
  assert.deepEqual(plan.setFields, {
    isVip: true,
    isVerified: true,
    isApproved: false,
    isAvailable: true,
  });
  assert.equal(Object.prototype.hasOwnProperty.call(plan.setFields, 'isBlocked'), false);
  assert.deepEqual(plan.deleteFields.sort(), [
    'approved',
    'available',
    'blocked',
    'verified',
    'vip',
  ]);
  assert.ok(plan.reasons.includes('migrate_legacy_bool'));
});

test('planDocMigration ignores non-boolean values sharing legacy key names', () => {
  const plan = planDocMigration('notifications', 'n_1', {
    read: 'legacy_string',
    active: 1,
    isRead: false,
  });
  assert.equal(plan.action, 'noop');
});

test('summarizePlan aggregates deletes, updates, and noops per collection', () => {
  const summary = summarizePlan([
    planDocMigration('stores', 'store_700000102', {}),
    planDocMigration('stores', 'store_real_1', { passwordHash: 'x' }),
    planDocMigration('stores', 'store_real_2', { isVip: false }),
    planDocMigration('users', 'u_1', { phone: '771112223' }),
  ]);

  assert.deepEqual(summary, {
    total: 4,
    deletes: 1,
    updates: 1,
    noops: 2,
    byCollection: {
      stores: { deletes: 1, updates: 1, noops: 1 },
      users: { deletes: 0, updates: 0, noops: 1 },
    },
  });
});

test('planDocMigration backfills isApproved=true for APPROVED providers missing the flag', () => {
  const plan = planDocMigration('providers', 'prov_771112223', {
    subscriptionStatus: 'APPROVED',
    isBlocked: false,
  });
  assert.equal(plan.action, 'update');
  assert.equal(plan.setFields.isApproved, true);
  assert.ok(plan.reasons.includes('backfill_provider_approved'));
});

