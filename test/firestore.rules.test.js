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
    const db = ctx.firestore();
    await db.collection('inventory').doc('inv_1').set({
      id: 'inv_1',
      ownerId: PROVIDER_UID,
      itemName: 'قطعة غيار',
      quantity: 10,
    });
    await db.collection('staff').doc('st_1').set({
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
    const db = ctx.firestore();
    await db.collection('instant_requests').doc('req_1').set({
      id: 'req_1',
      userId: ALICE_UID,
      status: 'COMPLETED',
    });
    await db.collection('request_offers').doc('off_1').set({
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

test('10. حماية حزم الكتالوج catalogs: قراءة عامة وكتابة للإدارة فقط', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('catalogs').doc('providers').set({
      collection: 'providers',
      count: 1,
      payloadJson: '[]',
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  await assertSucceeds(unauthDb.collection('catalogs').doc('providers').get());
  await assertFails(
    aliceDb.collection('catalogs').doc('providers').set({ payloadJson: 'hacked' })
  );
  await assertSucceeds(
    adminDb.collection('catalogs').doc('providers').set({
      collection: 'providers',
      count: 2,
      payloadJson: '[]',
    })
  );
});

test('11. حماية الإحصائيات المجمعة agg_stats/global: قراءة للمسجل وزيادة +1 آمنة فقط', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('agg_stats').doc('global').set({
      totalBookings: 10,
      totalOrders: 5,
      totalProviders: 3,
      updatedAt: 1000,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  await assertFails(unauthDb.collection('agg_stats').doc('global').get());
  await assertSucceeds(aliceDb.collection('agg_stats').doc('global').get());

  // زيادة +1 فقط على totalBookings مسموحة
  await assertSucceeds(
    aliceDb.collection('agg_stats').doc('global').update({
      totalBookings: 11,
      updatedAt: 2000,
    })
  );
  // ممنوع تعديل totalProviders أو القفز العشوائي في العداد
  await assertFails(
    aliceDb.collection('agg_stats').doc('global').update({ totalProviders: 999 })
  );
  await assertFails(
    aliceDb.collection('agg_stats').doc('global').update({ totalBookings: 9999 })
  );
  await assertSucceeds(
    adminDb.collection('agg_stats').doc('global').update({ totalProviders: 4 })
  );
});

test('12. حماية عدادات النسخ التفاضلية meta/versions: زيادة +1 فقط دون قفز', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('meta').doc('versions').set({
      providers_v: 5,
      stores_v: 2,
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  await assertSucceeds(unauthDb.collection('meta').doc('versions').get());
  await assertSucceeds(
    aliceDb.collection('meta').doc('versions').update({ providers_v: 6 })
  );
  await assertFails(
    aliceDb.collection('meta').doc('versions').update({ providers_v: 100 })
  );
  await assertFails(aliceDb.collection('meta').doc('versions').delete());
});

test('13. تسريع رسائل الدردشة عبر participantUids وعزل الغرباء ومنع تزوير المرسل', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const chRef = ctx.firestore().collection('chat_channels').doc('ch_fast');
    await chRef.set({
      id: 'ch_fast',
      participants: [ALICE_UID, BOB_UID],
      participantUids: [ALICE_UID, BOB_UID],
    });
    await chRef.collection('messages').doc('m_1').set({
      id: 'm_1',
      channelId: 'ch_fast',
      senderId: ALICE_UID,
      message: 'مرحباً',
      participantUids: [ALICE_UID, BOB_UID],
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const strangerDb = testEnv.authenticatedContext('stranger_uid').firestore();

  await assertSucceeds(
    aliceDb.collection('chat_channels').doc('ch_fast').collection('messages').doc('m_1').get()
  );
  await assertFails(
    strangerDb.collection('chat_channels').doc('ch_fast').collection('messages').doc('m_1').get()
  );
  await assertFails(
    strangerDb.collection('chat_channels').doc('ch_fast').collection('messages').doc('m_bad').set({
      id: 'm_bad',
      senderId: 'stranger_uid',
      message: 'اختراق',
      participantUids: ['stranger_uid'],
    })
  );
  // بوب يعدل حالة القراءة فقط، ولا يحذف رسالة أليس
  await assertSucceeds(
    bobDb.collection('chat_channels').doc('ch_fast').collection('messages').doc('m_1').update({
      status: 'READ',
      isRead: true,
    })
  );
  await assertFails(
    bobDb.collection('chat_channels').doc('ch_fast').collection('messages').doc('m_1').delete()
  );
});

test('14. حماية الحقول الحرجة في providers و properties ضد تلاعب المالك', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('providers').doc('p_1').set({
      id: 'p_1',
      ownerId: PROVIDER_UID,
      name: 'فني كهرباء',
      isVerified: false,
      rating: 4.0,
    });
    await db.collection('properties').doc('prop_1').set({
      id: 'prop_1',
      ownerId: PROVIDER_UID,
      title: 'شقة للإيجار',
      isApproved: false,
    });
  });

  const provDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  await assertSucceeds(
    provDb.collection('providers').doc('p_1').update({ name: 'فني كهرباء محترف' })
  );
  await assertFails(
    provDb.collection('providers').doc('p_1').update({ isVerified: true })
  );
  await assertFails(
    provDb.collection('properties').doc('prop_1').update({ isApproved: true })
  );
});

test('15. حماية المجموعات المرجعية الثابتة categories/cities/banners/color_themes', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  await assertSucceeds(unauthDb.collection('categories').doc('c1').get());
  await assertFails(aliceDb.collection('categories').doc('c1').set({ name: 'مزيف' }));
  await assertFails(aliceDb.collection('cities').doc('ye_san').set({ nameAr: 'مزيف' }));
  await assertFails(aliceDb.collection('banners').doc('b1').set({ title: 'إعلان' }));
  await assertFails(aliceDb.collection('color_themes').doc('t1').set({ name: 'ثيم' }));
  await assertSucceeds(adminDb.collection('categories').doc('c1').set({ name: 'سباكة' }));
});

test('16. قفل مجموعات الإدارة والأسرار admin_users/security/audit_logs وحصر supervisors بالمالك فقط', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();
  const ownerDb = testEnv.authenticatedContext('owner_1', {
    role: 'OWNER',
    isOwner: true,
    isAdmin: true,
  }).firestore();

  // ممنوع الوصول المباشر نهائياً حتى للإدارة في المجموعات المقفلة
  await assertFails(adminDb.collection('admin_users').doc('a1').get());
  await assertFails(adminDb.collection('security').doc('s1').get());
  await assertFails(ownerDb.collection('admin_users').doc('a1').get());
  await assertFails(ownerDb.collection('security').doc('s1').get());

  // المشرفون (supervisors) للمالك فقط وممنوعون عن الأدمن والمستخدم العادي
  await assertFails(aliceDb.collection('supervisors').doc('sup1').get());
  await assertFails(adminDb.collection('supervisors').doc('sup1').get());
  await assertFails(adminDb.collection('supervisors').doc('sup1').set({ name: 'Sup' }));
  await assertSucceeds(ownerDb.collection('supervisors').doc('sup1').set({ name: 'Sup' }));
  await assertSucceeds(ownerDb.collection('supervisors').doc('sup1').get());

  // سجلات التدقيق والإعدادات الإدارية متاحة للإدارة فقط وممنوعة للمستخدم
  await assertFails(aliceDb.collection('audit_logs').doc('log1').get());
  await assertFails(aliceDb.collection('admin_settings').doc('cfg').get());
  await assertSucceeds(adminDb.collection('audit_logs').doc('log1').set({ action: 'TEST' }));
});

test('17. حماية طلبات الانضمام join_requests و pending_providers ومنع الموافقة الذاتية', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  await assertFails(
    aliceDb.collection('join_requests').doc('jr_bad').set({
      uid: ALICE_UID,
      status: 'APPROVED',
    })
  );
  await assertSucceeds(
    aliceDb.collection('join_requests').doc('jr_ok').set({
      uid: ALICE_UID,
      status: 'PENDING',
      name: 'طلب انضمام',
    })
  );
  await assertFails(bobDb.collection('join_requests').doc('jr_ok').get());
  await assertFails(
    aliceDb.collection('join_requests').doc('jr_ok').update({ status: 'APPROVED' })
  );
  await assertSucceeds(
    adminDb.collection('join_requests').doc('jr_ok').update({ status: 'APPROVED' })
  );
});

test('18. عزل المفضلة favorites والمفضلة الفرعية users/{uid}/favorites لكل مستخدم', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection('users').doc(ALICE_UID).collection('favorites').doc('fav_1').set({
      targetId: 'store_1',
    })
  );
  await assertFails(
    bobDb.collection('users').doc(ALICE_UID).collection('favorites').doc('fav_1').get()
  );
  await assertSucceeds(
    aliceDb.collection('favorites').doc('f_top_1').set({
      userId: ALICE_UID,
      targetId: 'store_1',
    })
  );
  await assertFails(bobDb.collection('favorites').doc('f_top_1').get());
});

test('19. حماية البلاغات reports وسجلات النشاط activity_logs: إنشاء للمصادق وقراءة للإدارة فقط', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  await assertSucceeds(
    aliceDb.collection('reports').doc('rep_1').set({
      userId: ALICE_UID,
      status: 'PENDING',
      reason: 'مخالفة',
    })
  );
  await assertFails(aliceDb.collection('reports').doc('rep_1').get());
  await assertFails(bobDb.collection('reports').doc('rep_1').update({ status: 'RESOLVED' }));
  await assertSucceeds(adminDb.collection('reports').doc('rep_1').get());

  await assertSucceeds(
    aliceDb.collection('activity_logs').doc('act_1').set({
      userId: ALICE_UID,
      action: 'VIEW_STORE',
    })
  );
  await assertFails(aliceDb.collection('activity_logs').doc('act_1').get());
});

test('20. الحظر الافتراضي العام (Deny by default) لأي مجموعة غير مصرح بها', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  await assertFails(aliceDb.collection('unknown_collection_xyz').doc('d1').get());
  await assertFails(aliceDb.collection('unknown_collection_xyz').doc('d1').set({ a: 1 }));
  await assertFails(adminDb.collection('unknown_collection_xyz').doc('d1').get());
});

test('21. استعادة كلمة المرور دون تسجيل دخول: نجاح إشعار الـ 13 حقلاً وفشل إشعار الـ 22 حقلاً', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = Date.now();

  await assertSucceeds(
    unauthDb.collection('password_recovery_requests').doc('771234567').set({
      id: '771234567',
      uid: '',
      phone: '771234567',
      name: 'أحمد علي',
      accountType: 'STORE',
      channel: 'IN_APP',
      note: 'نسيت كلمة المرور',
      status: 'PENDING',
      newPassword: '',
      passwordHash: '',
      createdAt: now,
      requestedAt: now,
      timestamp: now,
    })
  );

  // الإشعار المطابق لقواعد الحماية (13 حقلاً فقط) ينجح
  await assertSucceeds(
    unauthDb.collection('notifications').doc('reset_ok_1').set({
      id: 'reset_ok_1',
      title: '🔑 طلب إعادة تعيين كلمة مرور لمستخدم',
      message: 'طلب صاحب الهاتف 771234567 إعادة تعيين كلمة المرور.',
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      targetAudience: 'ADMIN_ONLY',
      notificationType: 'PASSWORD_RECOVERY',
      senderId: '',
      isRead: false,
      fcmSent: false,
      timestamp: now,
      createdAt: now,
      dedupKey: 'PWD_RESET_771234567',
    })
  );

  // إشعار NotificationEntity الكامل (حقول إضافية مثل targetRoles/channel) يُرفَض
  await assertFails(
    unauthDb.collection('notifications').doc('reset_bad_22').set({
      id: 'reset_bad_22',
      title: '🔑 طلب إعادة تعيين',
      message: 'اختبار رفض الحقول الإضافية',
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      targetAudience: 'ADMIN_ONLY',
      targetRoles: [],
      targetUserIds: [],
      notificationType: 'PASSWORD_RECOVERY',
      senderId: 'SYSTEM',
      senderName: 'النظام',
      channel: 'IN_APP',
      isRead: false,
      fcmSent: false,
      timestamp: now,
      createdAt: now,
      dedupKey: 'PWD_RESET_771234567',
    })
  );
});

test('22. إزالة تجاوز البريد الثابت: صلاحيات المالك/الأدمن تعتمد حصرياً على Custom Claims', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('pending_providers').doc('771234567').set({
      id: '771234567',
      ownerId: ALICE_UID,
      phone: '771234567',
      status: 'PENDING',
    });
    await db.collection('password_recovery_requests').doc('771234567').set({
      id: '771234567',
      phone: '771234567',
      status: 'PENDING',
    });
    await db.collection('stores').doc('store_yusri').set({
      id: 'store_yusri',
      ownerId: PROVIDER_UID,
      name: 'اليسري للبهارات',
    });
  });

  const unverifiedOwnerEmailDb = testEnv
    .authenticatedContext('owner_unverified', {
      email: 'mah73646@gmail.com',
      email_verified: false,
    })
    .firestore();
  const verifiedOwnerEmailOnlyDb = testEnv
    .authenticatedContext('owner_verified_no_claims', {
      email: 'mah73646@gmail.com',
      email_verified: true,
    })
    .firestore();
  const ownerWithClaimsDb = testEnv
    .authenticatedContext('owner_claims_uid', {
      isOwner: true,
      role: 'OWNER',
      email_verified: true,
    })
    .firestore();

  // بدون Custom Claims (حتى لو كان البريد موثّقاً): يفشل الوصول الإداري وتحديث صور متجر آخر
  await assertFails(unverifiedOwnerEmailDb.collection('pending_providers').doc('771234567').get());
  await assertFails(unverifiedOwnerEmailDb.collection('password_recovery_requests').doc('771234567').get());
  await assertFails(
    unverifiedOwnerEmailDb.collection('stores').doc('store_yusri').update({
      coverImage: 'https://ik.imagekit.io/alyemenservices/covers/test.webp',
    })
  );
  await assertFails(verifiedOwnerEmailOnlyDb.collection('pending_providers').doc('771234567').get());
  await assertFails(verifiedOwnerEmailOnlyDb.collection('password_recovery_requests').doc('771234567').get());
  await assertFails(
    verifiedOwnerEmailOnlyDb.collection('stores').doc('store_yusri').update({
      coverImage: 'https://ik.imagekit.io/alyemenservices/covers/test.webp',
    })
  );

  // مع Custom Claims (isOwner/role OWNER): ينجح الوصول الإداري والتحديث
  await assertSucceeds(ownerWithClaimsDb.collection('pending_providers').doc('771234567').get());
  await assertSucceeds(ownerWithClaimsDb.collection('password_recovery_requests').doc('771234567').get());
  await assertSucceeds(
    ownerWithClaimsDb.collection('stores').doc('store_yusri').update({
      coverImage: 'https://ik.imagekit.io/alyemenservices/covers/test.webp',
    })
  );
});

test('23. حفظ شعار وغلاف المتجر: السماح بروابط ImageKit ورفض الروابط غير الموثوقة', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('stores').doc('store_img').set({
      id: 'store_img',
      ownerId: PROVIDER_UID,
      name: 'متجر الصور',
    });
  });

  const ownerDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  await assertSucceeds(
    ownerDb.collection('stores').doc('store_img').update({
      logoImage: 'https://ik.imagekit.io/alyemenservices/stores/logos/logo1.webp',
      profileImage: 'https://ik.imagekit.io/alyemenservices/stores/logos/logo1.webp',
      coverImage: 'https://ik.imagekit.io/alyemenservices/stores/covers/cover1.webp',
    })
  );
  await assertFails(
    ownerDb.collection('stores').doc('store_img').update({
      coverImage: 'https://evil.example.com/fake.webp',
    })
  );
});

test('24. إعادة إرسال طلب الانضمام بمعرّف فريد مع الوقت + إشعار الإدارة', async () => {
  const newUserDb = testEnv
    .authenticatedContext('new_user_uid', {
      email: 'user_778889999@yemen-services.app',
      firebase: { sign_in_provider: 'password' },
    })
    .firestore();
  const retryId = '778889999_1700000500000';
  const now = Date.now();

  await assertSucceeds(
    newUserDb.collection('pending_providers').doc(retryId).set({
      id: retryId,
      uid: 'new_user_uid',
      ownerId: 'new_user_uid',
      phone: '778889999',
      name: 'متجر الاختبار',
      categoryId: 'STORE',
      status: 'PENDING',
      createdAt: now,
    })
  );
  await assertSucceeds(
    newUserDb.collection('join_requests').doc(retryId).set({
      id: retryId,
      uid: 'new_user_uid',
      userId: 'new_user_uid',
      phone: '778889999',
      type: 'STORE',
      status: 'PENDING',
      submittedAt: now,
    })
  );
  await assertSucceeds(
    newUserDb.collection('notifications').doc('join_notif_retry').set({
      id: 'join_notif_retry',
      title: '🏪 طلب انضمام متجر جديد',
      message: 'قدم متجر الاختبار طلب انضمام.',
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      targetAudience: 'ADMIN_ONLY',
      senderId: 'new_user_uid',
      notificationType: 'JOIN_REQUEST',
      relatedRequestId: retryId,
      isRead: false,
      fcmSent: false,
      timestamp: now,
      createdAt: now,
    })
  );
  await assertFails(
    newUserDb.collection('pending_providers').doc(retryId).update({ status: 'APPROVED' })
  );
});

test('25. مالك المتجر (+967) يحدّث الغلاف والمنتجات المرتبطة بـ storeId مع منع الغرباء', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('stores').doc('store_auto_id').set({
      id: 'store_auto_id',
      name: 'اليسري للبهارات',
      phone: '+967770111666',
      ownerId: 'legacy_owner_ref',
      isApproved: true,
      isActive: true,
    });
    await db.collection('password_recovery_requests').doc('770111666').set({
      id: '770111666',
      phone: '770111666',
      status: 'RESOLVED',
      newPassword: 'gcm3:secret',
    });
    await db.collection('notifications').doc('n_priv_reset').set({
      id: 'n_priv_reset',
      title: 'إعادة تعيين كلمة المرور',
      targetType: 'USER',
      targetValue: '770111666',
      targetAudience: 'SPECIFIC_USERS',
      notificationType: 'PASSWORD_RESET',
    });
  });

  const ownerDb = testEnv
    .authenticatedContext('store_owner_uid', {
      email: 'user_770111666@yemen-services.app',
      firebase: { sign_in_provider: 'password' },
    })
    .firestore();
  const intruderDb = testEnv
    .authenticatedContext('intruder_uid', {
      email: 'user_779998888@yemen-services.app',
      firebase: { sign_in_provider: 'password' },
    })
    .firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  await assertSucceeds(
    ownerDb.collection('stores').doc('store_auto_id').update({
      coverImage: 'https://ik.imagekit.io/alyemenservices/covers/spices.webp',
      workingHours: '9:00 AM - 10:00 PM',
    })
  );

  await assertSucceeds(
    ownerDb.collection('products').doc('prod_owner_1').set({
      id: 'prod_owner_1',
      ownerId: 'store_auto_id',
      storeId: 'store_auto_id',
      title: 'بهارات يمنية فاخرة',
      priceYer: 2000,
      imageUrl: 'https://ik.imagekit.io/alyemenservices/products/spices.webp',
      isAvailable: true,
    })
  );
  await assertSucceeds(
    ownerDb.collection('products').doc('prod_owner_1').update({
      priceYer: 2500,
      isAvailable: false,
    })
  );
  await assertFails(
    intruderDb.collection('products').doc('prod_owner_1').update({ priceYer: 1 })
  );
  await assertFails(
    intruderDb.collection('stores').doc('store_auto_id').update({ name: 'مهكر' })
  );
  await assertSucceeds(ownerDb.collection('products').doc('prod_owner_1').delete());

  await assertSucceeds(ownerDb.collection('notifications').doc('n_priv_reset').get());
  await assertFails(unauthDb.collection('notifications').doc('n_priv_reset').get());
  await assertFails(unauthDb.collection('password_recovery_requests').doc('770111666').get());
});

test('26. لوحات التحكم (الأطباء، المعارض، العروض، الرد على التقييمات، المولات) مع منع الاختراق', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('stores').doc('store_dash_1').set({
      id: 'store_dash_1',
      name: 'مركز الأمل الطبي ومول الأمل',
      phone: '771112223',
      ownerId: 'legacy_clinic_owner',
      isApproved: true,
      isActive: true,
    });
    await db.collection('malls').doc('store_dash_1').set({
      id: 'store_dash_1',
      name: 'مول الأمل',
      ownerId: 'legacy_clinic_owner',
      floorsCount: 3,
    });
    await db.collection('ratings').doc('rev_dash_1').set({
      id: 'rev_dash_1',
      userId: 'customer_uid_9',
      targetId: 'store_dash_1',
      rating: 5,
      comment: 'ممتاز',
    });
  });

  const ownerDb = testEnv
    .authenticatedContext('dash_owner_uid', {
      email: 'user_771112223@yemen-services.app',
      firebase: { sign_in_provider: 'password' },
    })
    .firestore();
  const intruderDb = testEnv
    .authenticatedContext('intruder_dash_uid', {
      email: 'user_779990001@yemen-services.app',
      firebase: { sign_in_provider: 'password' },
    })
    .firestore();

  // الطبيب: إضافة + حذف ناعم بواسطة مالك المركز الطبي
  await assertSucceeds(
    ownerDb.collection('doctors').doc('doc_1').set({
      id: 'doc_1',
      ownerId: 'store_dash_1',
      storeId: 'store_dash_1',
      ownerUid: 'dash_owner_uid',
      phone: '771112223',
      name: 'د. أحمد',
      specialty: 'باطنية',
    })
  );
  await assertFails(intruderDb.collection('doctors').doc('doc_1').update({ isDeleted: true }));
  await assertSucceeds(ownerDb.collection('doctors').doc('doc_1').update({ isDeleted: true }));

  // المعرض: إضافة + حذف بواسطة المالك، ومنع الغريب
  await assertSucceeds(
    ownerDb.collection('galleries').doc('gal_1').set({
      id: 'gal_1',
      ownerId: 'store_dash_1',
      ownerUid: 'dash_owner_uid',
      phone: '771112223',
      title: 'أعمال سابقة',
      imageUrls: ['https://ik.imagekit.io/alyemenservices/galleries/g1.webp'],
    })
  );
  await assertFails(intruderDb.collection('galleries').doc('gal_1').delete());
  await assertSucceeds(ownerDb.collection('galleries').doc('gal_1').delete());

  // العروض الخاصة: إضافة + تحديث + حذف بواسطة المالك، ومنع الغريب
  await assertSucceeds(
    ownerDb.collection('special_offers').doc('off_1').set({
      id: 'off_1',
      providerId: 'store_dash_1',
      ownerId: 'store_dash_1',
      storeId: 'store_dash_1',
      ownerUid: 'dash_owner_uid',
      title: 'خصم 20%',
      discountPercent: 20,
      isEnabled: true,
    })
  );
  await assertFails(intruderDb.collection('special_offers').doc('off_1').update({ discountPercent: 99 }));
  await assertSucceeds(ownerDb.collection('special_offers').doc('off_1').update({ isEnabled: false }));
  await assertSucceeds(ownerDb.collection('special_offers').doc('off_1').delete());

  // الرد على التقييمات: ينجح للمالك مع repliedByUid ويفشل للغريب
  await assertSucceeds(
    ownerDb.collection('ratings').doc('rev_dash_1').update({
      ownerReply: 'شكراً لتقييمك!',
      replyText: 'شكراً لتقييمك!',
      repliedAt: Date.now(),
      repliedByUid: 'dash_owner_uid',
    })
  );
  await assertFails(
    intruderDb.collection('ratings').doc('rev_dash_1').update({
      ownerReply: 'اختراق',
      replyText: 'اختراق',
      repliedAt: Date.now(),
      repliedByUid: 'intruder_dash_uid',
    })
  );

  // المول: ينجح تحديث الطوابق للمالك ويُمنع الغريب من سرقة ملكية المول
  await assertSucceeds(
    ownerDb.collection('malls').doc('store_dash_1').update({ floorsCount: 5 })
  );
  await assertFails(
    intruderDb.collection('malls').doc('store_dash_1').update({
      ownerId: 'intruder_dash_uid',
      floorsCount: 99,
    })
  );
  // منع الغريب من ربط منتج بمتجر الضحية عبر storeId
  await assertFails(
    intruderDb.collection('products').doc('hijack_prod').set({
      id: 'hijack_prod',
      ownerId: 'intruder_dash_uid',
      storeId: 'store_dash_1',
      title: 'منتج مسروق',
      priceYer: 1,
    })
  );
});

test('27. حماية رسائل chats/{chatId}/messages وحزم catalogs/{bundleId}/chunks', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('chats').doc('chat_pair_1').set({
      participants: [ALICE_UID, BOB_UID],
    });
    await db.collection('chats').doc('chat_pair_1').collection('messages').doc('m_alice').set({
      senderId: ALICE_UID,
      text: 'مرحبا',
      isRead: false,
    });
    await db.collection('catalogs').doc('stores').set({
      version: 2,
      fullVersion: 1,
      chunkCount: 2,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_uid_27', { role: 'ADMIN', isAdmin: true }).firestore();

  // المشارك يرسل رسالة بهويته الصحيحة ويُمنع من انتحال هوية الطرف الآخر
  await assertSucceeds(
    bobDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_bob').set({
      senderId: BOB_UID,
      text: 'أهلاً',
      isRead: false,
    })
  );
  await assertFails(
    bobDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_spoof').set({
      senderId: ALICE_UID,
      text: 'انتحال',
    })
  );
  // الطرف الآخر يحدّث حالة القراءة فقط ويُمنع من تعديل النص أو حذف رسالة المرسل
  await assertSucceeds(
    bobDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_alice').update({
      isRead: true,
      status: 'READ',
    })
  );
  await assertFails(
    bobDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_alice').update({
      text: 'تعديل خبيث',
    })
  );
  await assertFails(
    bobDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_alice').delete()
  );
  await assertFails(
    outsiderDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_alice').get()
  );
  // المرسل الأصلي يستطيع حذف رسالته
  await assertSucceeds(
    aliceDb.collection('chats').doc('chat_pair_1').collection('messages').doc('m_alice').delete()
  );

  // حزم الكتالوج المجزأة: الكتابة للإدارة فقط والقراءة عامة
  await assertFails(
    outsiderDb.collection('catalogs').doc('stores').collection('chunks').doc('0').set({
      index: 0,
      payloadJson: '[]',
    })
  );
  await assertSucceeds(
    adminDb.collection('catalogs').doc('stores').collection('chunks').doc('0').set({
      index: 0,
      payloadJson: '[]',
    })
  );
  await assertSucceeds(
    testEnv.unauthenticatedContext().firestore().collection('catalogs').doc('stores').collection('chunks').doc('0').get()
  );
});

test('28. حدود ملخص التقييم (averageRating/reviewsCount) وحقول طلب الاستعادة (accountType/channel)', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection('stores').doc('store_rate_bounds').set({
      id: 'store_rate_bounds',
      ownerId: PROVIDER_UID,
      rating: 4.0,
      averageRating: 4.0,
      numReviews: 5,
      reviewsCount: 5,
    });
  });

  const customerDb = testEnv.authenticatedContext(ALICE_UID, {
    firebase: { sign_in_provider: 'password' },
  }).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();

  const ownerDb = testEnv.authenticatedContext(PROVIDER_UID, {
    firebase: { sign_in_provider: 'password' },
  }).firestore();
  const staffDb = testEnv.authenticatedContext('admin_rating', STAFF_CLAIMS).firestore();

  // إغلاق ثغرة التقييمات (Doc 1 #13): منع العملاء وأصحاب الصفحات من تعديل ملخص التقييم مباشرة
  await assertFails(
    customerDb.collection('stores').doc('store_rate_bounds').update({
      rating: 4.2,
      averageRating: 4.2,
      numReviews: 6,
      reviewsCount: 6,
    })
  );
  await assertFails(
    ownerDb.collection('stores').doc('store_rate_bounds').update({
      rating: 5.0,
      averageRating: 5.0,
      numReviews: 100,
      reviewsCount: 100,
    })
  );
  await assertFails(
    customerDb.collection('stores').doc('store_rate_bounds').update({
      rating: 4.5,
      averageRating: 9.0,
      numReviews: 7,
      reviewsCount: 7,
    })
  );
  // السماح للإدارة/الخادم الموثوق فقط بتحديث ملخص التقييم
  await assertSucceeds(
    staffDb.collection('stores').doc('store_rate_bounds').update({
      rating: 4.2,
      averageRating: 4.2,
      numReviews: 6,
      reviewsCount: 6,
    })
  );

  // طلب الاستعادة: قبول قيم سليمة ورفض accountType/channel أطول من 40 حرفاً
  await assertSucceeds(
    unauthDb.collection('password_recovery_requests').doc('rec_ok_1').set({
      phone: '770001122',
      status: 'PENDING',
      accountType: 'USER',
      channel: 'WHATSAPP',
    })
  );
  await assertFails(
    unauthDb.collection('password_recovery_requests').doc('rec_bad_type').set({
      phone: '770001123',
      status: 'PENDING',
      accountType: 'A'.repeat(41),
    })
  );
  await assertFails(
    unauthDb.collection('password_recovery_requests').doc('rec_bad_chan').set({
      phone: '770001124',
      status: 'PENDING',
      channel: 'C'.repeat(41),
    })
  );
});

test('29. منع الاستيلاء المسبق على معرّفات registered_users و devices عبر حمولة مزيفة', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    firebase: { sign_in_provider: 'password' },
  }).firestore();

  // ممنوع إنشاء مستند بمعرّف شخص آخر حتى مع تمرير ownerId/uid للمستخدم نفسه
  await assertFails(
    aliceDb.collection('registered_users').doc(BOB_UID).set({
      uid: ALICE_UID,
      ownerId: ALICE_UID,
      role: 'USER',
      name: 'Spoofed',
    })
  );
  await assertFails(
    aliceDb.collection('devices').doc(BOB_UID).set({
      ownerId: ALICE_UID,
      fcmToken: 'spoofed_token',
    })
  );

  // إنشاء المستخدم لمستند devices الخاص بمعرّفه ينجح
  await assertSucceeds(
    aliceDb.collection('devices').doc(ALICE_UID).set({
      ownerId: ALICE_UID,
      fcmToken: 'valid_token',
    })
  );
});

test('30. تشديد طلبات الاستعادة وإشعاراتها بلا تسجيل دخول: رفض id/senderId/dedupKey/timestamp المزيفة', async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = Date.now();

  await assertFails(
    unauthDb.collection('password_recovery_requests').doc('771112223').set({
      id: 'different_doc_id',
      phone: '771112223',
      status: 'PENDING',
      createdAt: now,
    })
  );

  await assertFails(
    unauthDb.collection('password_recovery_requests').doc('771112224').set({
      id: '771112224',
      phone: '771112224',
      status: 'PENDING',
      createdAt: 'not-a-number',
    })
  );

  await assertFails(
    unauthDb.collection('notifications').doc('reset_bad_sender').set({
      id: 'reset_bad_sender',
      title: '🔑 طلب إعادة تعيين',
      message: 'اختبار رفض senderId المزيف دون هوية',
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      targetAudience: 'ADMIN_ONLY',
      notificationType: 'PASSWORD_RECOVERY',
      senderId: 'spoofed_uid',
      isRead: false,
      fcmSent: false,
      timestamp: now,
      createdAt: now,
      dedupKey: 'PWD_RESET_771112224',
    })
  );

  await assertFails(
    unauthDb.collection('notifications').doc('reset_bad_dedup').set({
      id: 'reset_bad_dedup',
      title: '🔑 طلب إعادة تعيين',
      message: 'اختبار رفض dedupKey غير مطابق',
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      targetAudience: 'ADMIN_ONLY',
      notificationType: 'PASSWORD_RECOVERY',
      senderId: '',
      isRead: false,
      fcmSent: false,
      timestamp: now,
      createdAt: now,
      dedupKey: 'RANDOM_SPAM_KEY',
    })
  );

  await assertFails(
    unauthDb.collection('notifications').doc('reset_bad_ts').set({
      id: 'reset_bad_ts',
      title: '🔑 طلب إعادة تعيين',
      message: 'اختبار رفض timestamp غير رقمي',
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      targetAudience: 'ADMIN_ONLY',
      notificationType: 'PASSWORD_RECOVERY',
      senderId: '',
      isRead: false,
      fcmSent: false,
      timestamp: 'invalid',
      createdAt: now,
      dedupKey: 'PWD_RESET_771112224',
    })
  );
});

test('31. حماية VIP/التثبيت وإصلاح صلاحيات الوظائف والكوبونات والتحقق من قناة المحادثة', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('stores').doc('store_vip').set({
      id: 'store_vip',
      ownerId: PROVIDER_UID,
      phone: '771234567',
      isVip: false,
      isPinned: false,
      isRecommended: false,
    });
    await db.collection('coupons').doc('cp_1').set({
      id: 'cp_1',
      storeId: 'store_vip',
      code: 'SAVE10',
    });
    await db.collection('jobs').doc('job_1').set({
      id: 'job_1',
      ownerId: PROVIDER_UID,
      title: 'فني كهرباء',
    });
  });

  const ownerDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext('admin_1', STAFF_CLAIMS).firestore();

  // ممنوع على صاحب الصفحة منح نفسه VIP أو التثبيت أو الترشيح أو التفعيل
  await assertFails(ownerDb.collection('stores').doc('store_vip').update({ isVip: true }));
  await assertFails(ownerDb.collection('stores').doc('store_vip').update({ isPinned: true }));
  await assertFails(ownerDb.collection('stores').doc('store_vip').update({ isRecommended: true }));
  await assertFails(ownerDb.collection('stores').doc('store_vip').update({ isActive: true }));

  // صاحب المتجر يستطيع تعديل/حذف كوبون متجره عبر storeId
  await assertSucceeds(ownerDb.collection('coupons').doc('cp_1').update({ code: 'SAVE15' }));
  await assertSucceeds(ownerDb.collection('coupons').doc('cp_1').delete());

  // الإدارة تستطيع إنشاء سجل باحث عن عمل عند الاعتماد
  await assertSucceeds(adminDb.collection('job_seekers').doc('js_1').set({ name: 'أحمد', isPublic: true }));

  // المستخدم يستطيع التقديم على وظيفة عبر applicantId وصاحب الوظيفة يستطيع قراءة الطلب
  await assertSucceeds(aliceDb.collection('job_applications').doc('ja_1').set({
    id: 'ja_1',
    jobId: 'job_1',
    applicantId: ALICE_UID,
    applicantName: 'Alice',
  }));
  await assertSucceeds(ownerDb.collection('job_applications').doc('ja_1').get());

  // المستخدم المسجل يستطيع فحص وجود قناة غير موجودة قبل إنشائها
  await assertSucceeds(aliceDb.collection('chat_channels').doc('channel_not_yet_created').get());
});

test('32. حزمة الإغلاق 1: استعادة adminNotes + طلبات store_ + حماية الحقول المجردة + منع نشر غير المعتمد + إلغاء الطلب المعلّق', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('stores').doc('store_771234567').set({
      id: 'store_771234567',
      ownerId: 'legacy_store_owner',
      phone: '771234567',
      name: 'متجر معتمد',
      isApproved: true,
      isBlocked: false,
      isVip: false,
    });
    await db.collection('stores').doc('store_unapproved').set({
      id: 'store_unapproved',
      ownerId: ALICE_UID,
      phone: '772223334',
      name: 'متجر غير معتمد',
      isApproved: false,
      isBlocked: false,
    });
    await db.collection('orders').doc('ord_prefixed_1').set({
      id: 'ord_prefixed_1',
      storeId: 'store_771234567',
      userId: ALICE_UID,
      customerPhone: '779998887',
      status: 'PENDING',
      totalAmount: 5000,
    });
    await db.collection('bookings').doc('bk_prefixed_1').set({
      id: 'bk_prefixed_1',
      storeId: 'store_771234567',
      clientId: ALICE_UID,
      customerPhone: '779998887',
      status: 'PENDING',
    });
    await db.collection('pending_providers').doc('pend_cancel_1').set({
      id: 'pend_cancel_1',
      ownerId: ALICE_UID,
      phone: '779998887',
      status: 'PENDING',
    });
    await db.collection('pending_providers').doc('pend_approved_1').set({
      id: 'pend_approved_1',
      ownerId: ALICE_UID,
      phone: '779998887',
      status: 'APPROVED',
    });
    await db.collection('join_requests').doc('jr_cancel_1').set({
      id: 'jr_cancel_1',
      uid: ALICE_UID,
      userId: ALICE_UID,
      phone: '779998887',
      status: 'PENDING',
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const storeOwnerDb = testEnv
    .authenticatedContext('store_uid_771', {
      email: 'user_771234567@yemen-services.app',
      firebase: { sign_in_provider: 'password' },
    })
    .firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // 1) استعادة كلمة المرور مع حقل adminNotes تنجح الآن
  await assertSucceeds(
    unauthDb.collection('password_recovery_requests').doc('775551112').set({
      id: '775551112',
      uid: '',
      phone: '775551112',
      name: 'طلب استعادة (775551112)',
      accountType: 'مسترجع',
      status: 'PENDING',
      createdAt: Date.now(),
      requestedAt: Date.now(),
      timestamp: Date.now(),
      newPassword: '',
      passwordHash: '',
      adminNotes: 'القناة: WHATSAPP | ملاحظة: نسيت كلمة المرور',
    })
  );

  // 2) صاحب المتجر ذو البادئة store_771234567 يستطيع قراءة وقبول طلبه وحجزه
  await assertSucceeds(storeOwnerDb.collection('orders').doc('ord_prefixed_1').get());
  await assertSucceeds(
    storeOwnerDb.collection('orders').doc('ord_prefixed_1').update({ status: 'ACCEPTED' })
  );
  await assertSucceeds(storeOwnerDb.collection('bookings').doc('bk_prefixed_1').get());
  await assertSucceeds(
    storeOwnerDb.collection('bookings').doc('bk_prefixed_1').update({ status: 'ACCEPTED' })
  );

  // 3) منع صاحب المتجر من التحايل بتعديل الأسماء القديمة المجردة (vip/blocked/verified/approved)
  await assertFails(storeOwnerDb.collection('stores').doc('store_771234567').update({ vip: true }));
  await assertFails(storeOwnerDb.collection('stores').doc('store_771234567').update({ blocked: false }));
  await assertFails(storeOwnerDb.collection('stores').doc('store_771234567').update({ verified: true }));
  await assertFails(storeOwnerDb.collection('stores').doc('store_771234567').update({ approved: true }));

  // 4) منع المتجر غير المعتمد من نشر منتجات أو التحايل بمعرّف storeId وهمي
  await assertFails(
    aliceDb.collection('products').doc('prod_unapproved_1').set({
      id: 'prod_unapproved_1',
      storeId: 'store_unapproved',
      ownerId: ALICE_UID,
      name: 'منتج غير مصرح',
      priceYer: 1000,
    })
  );
  await assertFails(
    aliceDb.collection('products').doc('prod_fake_store_1').set({
      id: 'prod_fake_store_1',
      storeId: 'nonexistent_fake_store',
      ownerId: ALICE_UID,
      name: 'منتج بمعرف وهمي',
      priceYer: 1000,
    })
  );

  // 5) السماح لصاحب الطلب بحذف طلبه المعلّق فقط ورفض حذف المعتمد
  await assertSucceeds(aliceDb.collection('pending_providers').doc('pend_cancel_1').delete());
  await assertFails(aliceDb.collection('pending_providers').doc('pend_approved_1').delete());
  await assertSucceeds(aliceDb.collection('join_requests').doc('jr_cancel_1').delete());
});

test('33. تحصين قواعد f04d1e8: الموافقات، الطلبات الفورية، isOpen، الإشعارات، طلبات الوظائف، المنتجات، وصلاحيات المالك', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    // #3 / #15 approved provider
    await db.collection('providers').doc('prov_771111111').set({
      id: 'prov_771111111',
      ownerId: PROVIDER_UID,
      phone: '771111111',
      isApproved: true,
      subscriptionStatus: 'APPROVED',
      name: 'فني معتمد',
    });
    // #9 store owned by alice (via phone email)
    await db.collection('stores').doc('store_open_test').set({
      id: 'store_open_test',
      ownerId: 'store_772222222',
      phone: '772222222',
      isApproved: true,
      isActive: false,
      isOpen: true,
      name: 'متجر تجربة',
    });
    // #5 instant request linked by phone
    await db.collection('instant_requests').doc('ir_phone_1').set({
      id: 'ir_phone_1',
      userId: 'user_773333333',
      userPhone: '773333333',
      status: 'PENDING',
      serviceType: 'كهرباء',
    });
    // #14 real job owned by bob
    await db.collection('jobs').doc('job_real_1').set({
      id: 'job_real_1',
      ownerId: BOB_UID,
      title: 'وظيفة حقيقية',
      isApproved: true,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const provDb = testEnv.authenticatedContext(PROVIDER_UID).firestore();
  const storeOwnerDb = testEnv
    .authenticatedContext('store_uid_2', { email: 'user_772222222@yemen-services.app' })
    .firestore();
  const reqOwnerDb = testEnv
    .authenticatedContext('req_uid_3', { email: 'user_773333333@yemen-services.app' })
    .firestore();
  const secondaryAdminDb = testEnv
    .authenticatedContext('admin_sec_uid', STAFF_CLAIMS)
    .firestore();
  const ownerDb = testEnv
    .authenticatedContext('owner_uid', { role: 'OWNER', isOwner: true, isAdmin: true, admin: true })
    .firestore();

  // #3 approved provider can create product attached to its provider doc
  await assertSucceeds(
    provDb.collection('products').doc('prod_prov_ok').set({
      id: 'prod_prov_ok',
      storeId: 'prov_771111111',
      ownerId: PROVIDER_UID,
      name: 'قطعة غيار',
      priceYer: 2500,
    })
  );

  // #15 non-staff cannot create product without storeId
  await assertFails(
    provDb.collection('products').doc('prod_no_store').set({
      id: 'prod_no_store',
      ownerId: PROVIDER_UID,
      name: 'منتج بلا متجر',
      priceYer: 1000,
    })
  );

  // #9 store owner can toggle isOpen, still blocked on isActive
  await assertSucceeds(
    storeOwnerDb.collection('stores').doc('store_open_test').update({ isOpen: false })
  );
  await assertFails(
    storeOwnerDb.collection('stores').doc('store_open_test').update({ isActive: true })
  );

  // #5 instant request owner by userPhone can get/update/list, stranger cannot
  await assertSucceeds(reqOwnerDb.collection('instant_requests').doc('ir_phone_1').get());
  await assertSucceeds(
    reqOwnerDb.collection('instant_requests').where('userPhone', '==', '773333333').get()
  );
  await assertSucceeds(
    reqOwnerDb.collection('instant_requests').doc('ir_phone_1').update({ note: 'تحديث' })
  );
  await assertFails(aliceDb.collection('instant_requests').doc('ir_phone_1').get());
  await assertFails(aliceDb.collection('instant_requests').doc('ir_phone_1').delete());
  await assertSucceeds(reqOwnerDb.collection('instant_requests').doc('ir_phone_1').delete());

  // #13 non-staff notification senderId spoof blocked; self & ADMIN allowed
  await assertFails(
    aliceDb.collection('notifications').doc('notif_spoof').set({
      senderId: ALICE_UID,
      targetValue: BOB_UID,
      title: 'إشعار مزور',
      body: 'اختبار',
    })
  );
  await assertSucceeds(
    aliceDb.collection('notifications').doc('notif_self').set({
      senderId: ALICE_UID,
      targetValue: ALICE_UID,
      title: 'إشعار ذاتي',
      body: 'اختبار',
    })
  );
  await assertFails(
    aliceDb.collection('notifications').doc('notif_admin_bad').set({
      senderId: ALICE_UID,
      targetValue: 'ADMIN',
      title: 'إشعار ناقص',
      body: 'اختبار',
    })
  );
  await assertSucceeds(
    aliceDb.collection('notifications').doc('notif_admin').set({
      senderId: ALICE_UID,
      targetType: 'ADMIN_ONLY',
      targetValue: 'ADMIN',
      title: 'طلب حذف حساب',
      body: 'اختبار',
    })
  );

  // #14 job_applications blocks fake jobId and self-accept; allows valid pending + owner status update
  await assertFails(
    aliceDb.collection('job_applications').doc('ja_fake_job').set({
      jobId: 'nonexistent_job',
      applicantId: ALICE_UID,
      status: 'PENDING',
    })
  );
  await assertFails(
    aliceDb.collection('job_applications').doc('ja_self_accept').set({
      jobId: 'job_real_1',
      applicantId: ALICE_UID,
      status: 'ACCEPTED',
    })
  );
  await assertSucceeds(
    aliceDb.collection('job_applications').doc('ja_valid').set({
      jobId: 'job_real_1',
      applicantId: ALICE_UID,
      status: 'PENDING',
      coverLetter: 'مهتم بالوظيفة',
    })
  );
  await assertFails(
    aliceDb.collection('job_applications').doc('ja_valid').update({ status: 'ACCEPTED' })
  );
  await assertFails(
    aliceDb.collection('job_applications').doc('ja_valid').update({ rejectionReason: 'مزور' })
  );
  await assertSucceeds(
    aliceDb.collection('job_applications').doc('ja_valid').update({ coverLetter: 'محدث' })
  );
  await assertSucceeds(
    bobDb.collection('job_applications').doc('ja_valid').update({
      status: 'REJECTED',
      statusReason: 'غير مناسب',
      rejectionReason: 'غير مناسب',
      reviewedAt: 1700000000000,
    })
  );
  await assertSucceeds(
    bobDb.collection('job_applications').doc('ja_valid').update({ status: 'ACCEPTED' })
  );

  // #17 secondary admin blocked on owner-only settings docs, allowed on main_settings; owner allowed
  await assertFails(
    secondaryAdminDb.collection('settings').doc('admin_permissions_matrix').set({ a: 1 })
  );
  await assertFails(
    secondaryAdminDb.collection('settings').doc('chat_participants').set({ a: 1 })
  );
  await assertSucceeds(
    secondaryAdminDb.collection('settings').doc('main_settings').set({ maintenance: false })
  );
  await assertSucceeds(
    ownerDb.collection('settings').doc('admin_permissions_matrix').set({ a: 1 })
  );
});

test('34. قواعد الكوبونات (usedCount +1 فقط)، قفل المواعيد (booking_slots)، وقراءة المشرف لسجله', async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection('coupons').doc('cpn_active').set({
      id: 'cpn_active',
      code: 'YEMEN10',
      ownerId: PROVIDER_UID,
      status: 'ACTIVE',
      usedCount: 1,
      maxUsageCount: 2,
    });
    await db.collection('supervisors').doc('sup_uid_34').set({
      id: 'sup_uid_34',
      name: 'مشرف اختبار',
      permissions: ['MANAGE_BOOKINGS'],
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { firebase: { sign_in_provider: 'password' } }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { firebase: { sign_in_provider: 'password' } }).firestore();
  const supDb = testEnv.authenticatedContext('sup_uid_34', { firebase: { sign_in_provider: 'password' } }).firestore();

  await assertFails(aliceDb.collection('coupons').doc('cpn_active').update({ usedCount: 3 }));
  await assertFails(aliceDb.collection('coupons').doc('cpn_active').update({ usedCount: 2, discountPercentage: 99 }));
  await assertSucceeds(aliceDb.collection('coupons').doc('cpn_active').update({ usedCount: 2 }));
  await assertFails(bobDb.collection('coupons').doc('cpn_active').update({ usedCount: 3 }));

  await assertSucceeds(
    aliceDb.collection('booking_slots').doc('prov1_2027-01-05_10').set({
      providerId: 'prov1',
      date: '2027-01-05',
      time: '10',
      bookingId: 'b_1',
      createdBy: ALICE_UID,
    })
  );
  await assertFails(
    bobDb.collection('booking_slots').doc('prov1_2027-01-05_10').set({
      providerId: 'prov1',
      date: '2027-01-05',
      time: '10',
      bookingId: 'b_2',
      createdBy: BOB_UID,
    })
  );
  await assertFails(
    bobDb.collection('booking_slots').doc('prov1_2027-01-05_10').delete()
  );
  await assertSucceeds(
    aliceDb.collection('booking_slots').doc('prov1_2027-01-05_10').delete()
  );

  await assertSucceeds(supDb.collection('supervisors').doc('sup_uid_34').get());
  await assertFails(supDb.collection('supervisors').get());
  await assertFails(aliceDb.collection('supervisors').doc('sup_uid_34').get());
});



