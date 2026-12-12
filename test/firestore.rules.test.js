const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const { test, before, after, beforeEach } = require('node:test');
const fs = require('node:fs');

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || 'demo-no-project';
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || '127.0.0.1:8085'
).split(':');
const emulatorPort = parseInt(emulatorPortStr, 10);

const ALICE_UID = 'alice_uid';
const BOB_UID = 'bob_uid';
const PROVIDER_UID = 'prov_uid';
const STAFF_CLAIMS = { role: 'ADMIN', isAdmin: true, admin: true };

before(async () => {
  const rules = fs.readFileSync('./firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test('1. غير المصادق أو المجهول يُمنع من القراءة/الكتابة في المجموعات المحمية', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const anonDb = testEnv
    .authenticatedContext('anon_1', {
      firebase: { sign_in_provider: 'anonymous' },
    })
    .firestore();

  await assertFails(unauthDb.collection('bookings').doc('b1').get());
  await assertFails(unauthDb.collection('inventory').doc('i1').get());
  await assertFails(anonDb.collection('jobs').doc('j1').set({ title: 'Fake' }));
  await assertFails(
    anonDb.collection('transactions').doc('tx1').set({
      userId: 'anon_1',
      amount: 500,
      status: 'COMPLETED',
    })
  );
});

test('2. منع تصعيد الصلاحيات وتعديل الرصيد أو النقاط في users و registered_users', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // ممنوع إنشاء حساب بدور PROVIDER أو رصيد غير صفري
  await assertFails(
    aliceDb.collection('users').doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: 'PROVIDER',
      loyaltyPoints: 0,
    })
  );
  await assertFails(
    aliceDb.collection('registered_users').doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: 'USER',
      balance: 99999,
    })
  );

  // إنشاء حساب مستخدم عادي صحيح ينجح
  await assertSucceeds(
    aliceDb.collection('users').doc(ALICE_UID).set({
      uid: ALICE_UID,
      role: 'USER',
      name: 'Alice',
    })
  );

  // ممنوع تعديل role أو loyaltyPoints أو isVerified بعد الإنشاء
  await assertFails(
    aliceDb.collection('users').doc(ALICE_UID).update({ role: 'STORE_OWNER' })
  );
  await assertFails(
    aliceDb.collection('users').doc(ALICE_UID).update({ loyaltyPoints: 5000 })
  );
  await assertFails(
    aliceDb.collection('users').doc(ALICE_UID).update({ isVerified: true })
  );
});

test('3. منع مالك المتجر/المزود من تزييف التوثيق أو التقييم أو الرصيد', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('stores').doc('store_1').set({
      id: 'store_1',
      ownerId: PROVIDER_UID,
      name: 'متجر الاختبار',
      isVerified: false,
      rating: 3.5,
    });
  });

  const provDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // المالك يعدّل اسمه بنجاح
  await assertSucceeds(
    provDb.collection('stores').doc('store_1').update({ name: 'اسم محدث' })
  );
  // ممنوع تعديل التوثيق أو التقييم أو نقل الملكية
  await assertFails(
    provDb.collection('stores').doc('store_1').update({ isVerified: true })
  );
  await assertFails(
    provDb.collection('stores').doc('store_1').update({ rating: 5.0 })
  );
  await assertFails(
    provDb.collection('stores').doc('store_1').update({ ownerId: ALICE_UID })
  );
  // مستخدم آخر لا يعدل المتجر
  await assertFails(
    aliceDb.collection('stores').doc('store_1').update({ name: 'اختراق' })
  );
});

test('4. حماية المخزون inventory والموظفين staff ضد قراءة الآخرين', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('inventory').doc('inv_1').set({
      id: 'inv_1',
      ownerId: PROVIDER_UID,
      itemName: 'قطعة غيار',
      quantity: 10,
    });
    await ctx.firestore().collection('staff').doc('st_1').set({
      id: 'st_1',
      ownerId: PROVIDER_UID,
      name: 'أحمد',
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const provDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();

  await assertFails(aliceDb.collection('inventory').doc('inv_1').get());
  await assertFails(aliceDb.collection('staff').doc('st_1').get());
  await assertSucceeds(provDb.collection('inventory').doc('inv_1').get());
  await assertSucceeds(provDb.collection('staff').doc('st_1').get());
});

test('5. حماية الحجوزات والطلبات: منع التلاعب المالي أو حذف المكتمل أو إنشاء مقفل', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const provDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();

  await assertFails(
    aliceDb.collection('bookings').doc('b_bad').set({
      clientId: ALICE_UID,
      customerPhone: '777111222',
      isLocked: true,
      status: 'PENDING',
    })
  );
  await assertFails(
    aliceDb.collection('orders').doc('o_paid').set({
      userId: ALICE_UID,
      storeId: PROVIDER_UID,
      isPaid: true,
      totalAmount: 1000,
      status: 'PENDING',
    })
  );

  // إنشاء حجز صحيح ينجح
  await assertSucceeds(
    aliceDb.collection('bookings').doc('b_ok').set({
      clientId: ALICE_UID,
      providerId: PROVIDER_UID,
      customerPhone: '777111222',
      isLocked: false,
      isPaid: false,
      totalAmount: 5000,
      status: 'PENDING',
    })
  );

  // العميل لا يغير totalAmount أو يحوّل الحجز إلى COMPLETED
  await assertFails(
    aliceDb.collection('bookings').doc('b_ok').update({ totalAmount: 1 })
  );
  await assertFails(
    aliceDb.collection('bookings').doc('b_ok').update({ status: 'COMPLETED' })
  );

  // المزود ينقل الحجز إلى ACCEPTED ثم COMPLETED
  await assertSucceeds(
    provDb.collection('bookings').doc('b_ok').update({ status: 'ACCEPTED' })
  );
  await assertSucceeds(
    provDb.collection('bookings').doc('b_ok').update({ status: 'COMPLETED' })
  );

  // ممنوع حذف الحجز بعد إكماله من قبل العميل أو المزود
  await assertFails(aliceDb.collection('bookings').doc('b_ok').delete());
  await assertFails(provDb.collection('bookings').doc('b_ok').delete());
});

test('6. حماية المعاملات المالية transactions والإشعارات notifications والتقييمات', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // ممنوع تزوير معاملة COMPLETED
  await assertFails(
    aliceDb.collection('transactions').doc('tx_fake').set({
      userId: ALICE_UID,
      amount: 10000,
      status: 'COMPLETED',
    })
  );

  // ممنوع تزوير إشعار عام أو إشعار باسم جهة أخرى بدون ربط
  await assertFails(
    aliceDb.collection('notifications').doc('n_spoof').set({
      targetValue: BOB_UID,
      targetType: 'USER',
      title: 'احتيال',
    })
  );
  await assertFails(
    aliceDb.collection('notifications').doc('n_all_bad').set({
      targetValue: 'ALL',
      targetType: 'ALL',
      title: 'بث مزيف',
    })
  );

  // ممنوع إرسال تقييم بدون userId أو خارج النطاق 1..5
  await assertFails(
    aliceDb.collection('reviews').doc('rev_anon').set({
      targetId: 'store_1',
      rating: 5,
      comment: 'ممتاز',
    })
  );
  await assertFails(
    aliceDb.collection('reviews').doc('rev_bad_val').set({
      userId: ALICE_UID,
      targetId: 'store_1',
      rating: 99,
    })
  );
  await assertSucceeds(
    aliceDb.collection('reviews').doc('rev_ok').set({
      userId: ALICE_UID,
      targetId: 'store_1',
      rating: 5,
      comment: 'خدمة رائعة',
    })
  );
});

test('7. حماية استعادة كلمات المرور password_resets ومنع فحص وجودها', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext('admin_1', STAFF_CLAIMS)
    .firestore();

  // منع قراءة مستند غير موجود لاختبار الهوية
  await assertFails(
    aliceDb.collection('password_resets').doc('770000000').get()
  );

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('password_resets').doc('r1').set({
      uid: BOB_UID,
      token: 'secret',
    });
  });

  await assertFails(aliceDb.collection('password_resets').doc('r1').get());
  await assertSucceeds(adminDb.collection('password_resets').doc('r1').get());
});

test('8. حماية قنوات الدردشة chat_channels: منع طرف من حذف القناة بالكامل', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection('chat_channels')
      .doc('ch_1')
      .set({
        id: 'ch_1',
        participants: [ALICE_UID, BOB_UID],
        participantUids: [ALICE_UID, BOB_UID],
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv
    .authenticatedContext('admin_1', STAFF_CLAIMS)
    .firestore();

  await assertSucceeds(aliceDb.collection('chat_channels').doc('ch_1').get());
  await assertFails(aliceDb.collection('chat_channels').doc('ch_1').delete());
  await assertSucceeds(adminDb.collection('chat_channels').doc('ch_1').delete());
});

test('9. حماية الوظائف job_listings وعروض الطلبات الفورية request_offers', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const provDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();

  // ممنوع إنشاء وظيفة بانتحال ownerId لشخص آخر
  await assertFails(
    aliceDb.collection('job_listings').doc('job_spoof').set({
      ownerId: BOB_UID,
      title: 'وظيفة مزيفة',
    })
  );
  await assertSucceeds(
    aliceDb.collection('job_listings').doc('job_ok').set({
      ownerId: ALICE_UID,
      title: 'فني كهرباء',
    })
  );

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('instant_requests').doc('req_1').set({
      id: 'req_1',
      userId: ALICE_UID,
      status: 'COMPLETED',
    });
    await ctx.firestore().collection('request_offers').doc('off_1').set({
      id: 'off_1',
      requestId: 'req_1',
      technicianId: PROVIDER_UID,
      price: 3000,
    });
  });

  // طرف ثالث (BOB) لا يقرأ طلباً منتهياً ولا يقرأ عرض سعر يخص غيره
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection('instant_requests').doc('req_1').get());
  await assertFails(bobDb.collection('request_offers').doc('off_1').get());

  // صاحب الطلب والمزود مقدم العرض يقرآن العرض بنجاح
  await assertSucceeds(aliceDb.collection('request_offers').doc('off_1').get());
  await assertSucceeds(provDb.collection('request_offers').doc('off_1').get());
});
