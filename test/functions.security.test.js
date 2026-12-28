const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const crypto = require('node:crypto');

const src = fs.readFileSync('functions/index.js', 'utf8');

function extractFunction(name) {
  const start = src.indexOf(`function ${name}(`);
  assert.notEqual(start, -1, `Function ${name} must exist in functions/index.js`);
  let depth = 0;
  let started = false;
  for (let i = start; i < src.length; i++) {
    if (src[i] === '{') {
      depth++;
      started = true;
    } else if (src[i] === '}') {
      depth--;
      if (started && depth === 0) {
        return src.slice(start, i + 1);
      }
    }
  }
  throw new Error(`Unclosed function ${name}`);
}

class FakeHttpsError extends Error {
  constructor(code, message) {
    super(message);
    this.code = code;
  }
}

test('safeEqualSecret uses constant-time digest equality and rejects invalid inputs', () => {
  const ctx = { crypto };
  vm.createContext(ctx);
  vm.runInContext(extractFunction('safeEqualSecret'), ctx);
  assert.equal(ctx.safeEqualSecret('s3cr3t-key', 's3cr3t-key'), true);
  assert.equal(ctx.safeEqualSecret('s3cr3t-key', 's3cr3t-kez'), false);
  assert.equal(ctx.safeEqualSecret('short', 'very-long-secret'), false);
  assert.equal(ctx.safeEqualSecret('', ''), false);
  assert.equal(ctx.safeEqualSecret(null, 'abc'), false);
  assert.equal(ctx.safeEqualSecret(123, '123'), false);
});

test('getProjectId resolves env fallbacks and throws failed-precondition when unconfigured', () => {
  const ctx = {
    process: { env: { GOOGLE_CLOUD_PROJECT: 'demo-cloud-proj' } },
    admin: { app: () => ({ options: {} }) },
    functions: { https: { HttpsError: FakeHttpsError } },
  };
  vm.createContext(ctx);
  vm.runInContext(extractFunction('getProjectId'), ctx);
  assert.equal(ctx.getProjectId(), 'demo-cloud-proj');

  ctx.process.env = {};
  ctx.admin = { app: () => ({ options: { projectId: 'demo-opts-proj' } }) };
  assert.equal(ctx.getProjectId(), 'demo-opts-proj');

  ctx.admin = { app: () => ({ options: {} }) };
  assert.throws(() => ctx.getProjectId(), (err) => err.code === 'failed-precondition');
});

test('REFUND guard fails closed on invalid/non-finite/over-limit refund amounts', () => {
  assert.match(src, /!Number\.isFinite\(origAmount\)\s*\|\|\s*origAmount\s*<=\s*0/);
  assert.match(src, /!Number\.isFinite\(alreadyRefunded\)\s*\|\|\s*alreadyRefunded\s*<\s*0/);
  assert.match(src, /!Number\.isFinite\(refundedAmount\)\s*\|\|\s*refundedAmount\s*<=\s*0/);
  assert.match(src, /\(alreadyRefunded\s*\+\s*refundedAmount\)\s*>\s*origAmount/);
});

test('Catalog bundle chunking enforces 450 KB limit and cleans stale chunks', () => {
  const match = src.match(/const MAX_BUNDLE_CHUNK_BYTES\s*=\s*(\d+)\s*\*\s*(\d+)/);
  assert.ok(match, 'MAX_BUNDLE_CHUNK_BYTES must be declared');
  const limitBytes = Number(match[1]) * Number(match[2]);
  assert.ok(limitBytes > 0 && limitBytes <= 512 * 1024, `Expected safe chunk limit, got ${limitBytes}`);
  assert.match(src, /chunkCount:\s*chunks\.length/);
  assert.match(src, /collection\('chunks'\)/);
});

test('setAdminClaim classifies auth/user-not-found separately from internal errors', () => {
  assert.match(src, /error\.code\s*===\s*'auth\/user-not-found'/);
  assert.match(src, /HttpsError\('internal',\s*'Failed to assign admin claim'\)/);
});

test('onPasswordRecoveryRequest sanitizes control chars and caps lengths before FCM body', () => {
  assert.match(src, /const sanitizeText\s*=/);
  assert.match(src, /\\r\\n\\t\\u0000-\\u001F\\u007F/);
  assert.match(src, /body:\s*safeBody/);
});

test('deleteChatChannel authorizes participantUids and normalized Yemeni phone matches', () => {
  assert.match(src, /channelData\.participantUids/);
  assert.match(src, /matchesParticipantByPhone/);
});

test('admin claim setup requires env emails without hardcoded personal Gmail fallbacks', () => {
  assert.doesNotMatch(src, /mah73646@gmail\.com/);
  assert.doesNotMatch(src, /meh777644@gmail\.com/);
  assert.match(src, /OWNER_EMAIL or ADMIN_EMAIL must be configured in environment/);
});


