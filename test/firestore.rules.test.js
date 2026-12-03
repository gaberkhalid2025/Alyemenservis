const { initializeTestEnvironment, assertSucceeds, assertFails } = require('@firebase/rules-unit-testing');

let testEnv;

beforeAll(async () => {
    testEnv = await initializeTestEnvironment({
        projectId: 'al-yemen-services',
        firestore: {
            rules: require('fs').readFileSync('firestore.rules', 'utf8'),
        },
    });
});

afterAll(async () => {
    await testEnv.cleanup();
});

beforeEach(async () => {
    await testEnv.clearFirestore();
});

describe('firestore.rules', () => {
    test('مستخدم غير مصادق لا يقرأ jobs', async () => {
        const db = testEnv.unauthenticatedContext().firestore();
        await assertFails(db.collection('jobs').doc('test').get());
    });

    test('مستخدم عادي لا يقرأ password_resets لغيره', async () => {
        const db = testEnv.authenticatedContext('user1').firestore();
        await testEnv.withSecurityRulesDisabled(async (ctx) => {
            await ctx.firestore().collection('password_resets').doc('r1').set({
                uid: 'user2', token: 'x'
            });
        });
        await assertFails(db.collection('password_resets').doc('r1').get());
    });

    test('أدمن يقرأ password_resets', async () => {
        const db = testEnv.authenticatedContext('admin1', {
            role: 'ADMIN', isAdmin: true
        }).firestore();
        await assertSucceeds(db.collection('password_resets').doc('any').get());
    });

    test('أدمن يقرأ chat messages', async () => {
        const db = testEnv.authenticatedContext('admin1', {
            role: 'ADMIN'
        }).firestore();
        await assertSucceeds(db.collection('chat_channels').doc('c1').collection('messages').doc('m1').get());
    });

    test('مستخدم لا يقرأ إشعاراً خاصاً لمستخدم آخر', async () => {
        await testEnv.withSecurityRulesDisabled(async (ctx) => {
            await ctx.firestore().collection('notifications').doc('n_priv').set({
                title: 'خاص', targetType: 'USER', targetValue: 'user2', notificationType: 'INFO'
            });
        });
        const db = testEnv.authenticatedContext('user1').firestore();
        await assertFails(db.collection('notifications').doc('n_priv').get());
    });

    test('مستخدم يقرأ إشعار البث العام الموجه للجميع', async () => {
        await testEnv.withSecurityRulesDisabled(async (ctx) => {
            await ctx.firestore().collection('notifications').doc('n_all').set({
                title: 'إعلان', targetType: 'ALL', targetValue: 'ALL', notificationType: 'ANNOUNCEMENT'
            });
        });
        const db = testEnv.authenticatedContext('user1').firestore();
        await assertSucceeds(db.collection('notifications').doc('n_all').get());
    });

    test('مستخدم لا يستطيع تعديل رصيد internal_wallets مباشرة', async () => {
        await testEnv.withSecurityRulesDisabled(async (ctx) => {
            await ctx.firestore().collection('internal_wallets').doc('user1').set({
                id: 'user1', balance: 1000
            });
        });
        const db = testEnv.authenticatedContext('user1').firestore();
        await assertFails(db.collection('internal_wallets').doc('user1').update({ balance: 999999 }));
    });

    test('مستخدم لا ينشئ حجزاً مقفلاً عند الإنشاء', async () => {
        const db = testEnv.authenticatedContext('user1').firestore();
        await assertFails(db.collection('bookings').doc('b_locked').set({
            clientId: 'user1', isLocked: true, status: 'PENDING'
        }));
    });
});
