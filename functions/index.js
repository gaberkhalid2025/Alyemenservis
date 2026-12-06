// functions/index.js
const functions = require('firebase-functions');
const admin = require('firebase-admin');
const crypto = require('crypto');
const { SecretManagerServiceClient } = require('@google-cloud/secret-manager');

// تهيئة Firebase Admin (إذا لم تكن مهيأة)
if (!admin.apps.length) {
    admin.initializeApp();
}
const db = admin.firestore();
const secretManager = new SecretManagerServiceClient();

// Helper: fetch with timeout
async function fetchWithTimeout(resource, options = {}, timeout = 10000) {
    const controller = new AbortController();
    const id = setTimeout(() => controller.abort(), timeout);
    try {
        const response = await fetch(resource, {
            ...options,
            signal: controller.signal
        });
        clearTimeout(id);
        return response;
    } catch (err) {
        clearTimeout(id);
        throw err;
    }
}


/**
 * تهيئة Claims المالك والأدمن — مرة واحدة فقط.
 * محمية بمفتاح سري من متغيرات البيئة.
 * احذفها بعد الاستخدام.
 */


/**
 * ⚠️ يُستدعى لتعيين Custom Claim للأدمن أو المالك عبر البريد الإلكتروني (getUserByEmail)
 * يوحد كافة حقول المطالبات (admin, isAdmin, isOwner, isSuperAdmin, role) للتوافق التام بين
 * Cloud Functions و firestore.rules وتطبيق الأندرويد.
 */
exports.setAdminClaim = functions.https.onCall(async (data, context) => {
    const SUPER_ADMIN_SECRET = process.env.SUPER_ADMIN_SECRET;
    const callerClaims = context.auth?.token || {};
    const isCallerOwner = callerClaims.isSuperAdmin === true ||
                          callerClaims.isOwner === true ||
                          callerClaims.role === 'owner' ||
                          callerClaims.role === 'super_admin';

    if (!isCallerOwner && (!SUPER_ADMIN_SECRET || data.secret !== SUPER_ADMIN_SECRET)) {
        throw new functions.https.HttpsError('permission-denied', 'Invalid secret or insufficient permissions');
    }

    const email = (data.email || '').trim().toLowerCase();
    if (!email) {
        throw new functions.https.HttpsError('invalid-argument', 'Email is required');
    }

    const requestedRole = (data.role || (email === 'mah73646@gmail.com' ? 'owner' : 'admin')).toLowerCase();
    const isOwnerRole = requestedRole === 'owner' || requestedRole === 'super_admin';

    try {
        const user = await admin.auth().getUserByEmail(email);
        const claimsPayload = {
            admin: true,
            isAdmin: true,
            isOwner: isOwnerRole,
            isSuperAdmin: isOwnerRole,
            role: isOwnerRole ? 'owner' : 'admin',
            registeredAt: Date.now()
        };
        await admin.auth().setCustomUserClaims(user.uid, claimsPayload);

        await db.collection('admin_users').doc(user.uid).set({
            uid: user.uid,
            email: email,
            role: isOwnerRole ? 'OWNER' : 'ADMIN',
            updatedAt: admin.firestore.FieldValue.serverTimestamp()
        }, { merge: true });

        await db.collection('audit_logs').add({
            action: 'ADMIN_CLAIM_SET',
            targetEmail: email,
            targetUid: user.uid,
            assignedRole: claimsPayload.role,
            timestamp: admin.firestore.FieldValue.serverTimestamp()
        });

        return {
            success: true,
            uid: user.uid,
            email: user.email,
            role: claimsPayload.role,
            claims: claimsPayload,
            creationTime: user.metadata.creationTime,
            lastSignInTime: user.metadata.lastSignInTime
        };
    } catch (error) {
        throw new functions.https.HttpsError('not-found', `User not found for email: ${email}`);
    }
});

/**
 * 🔑 المهمة 0: الإعداد التلقائي لـ Custom Claims لحسابات المالك والأدمن عبر getUserByEmail
 * يبحث تلقائياً عن:
 * - OWNER: mah73646@gmail.com
 * - ADMIN: meh777644@gmail.com
 * ويعين لهم Custom Claims الموحدة دون الحاجة لنسخ UIDs يدوياً.
 */
exports.setupInitialAdminClaims = functions.https.onCall(async (data, context) => {
    const SUPER_ADMIN_SECRET = process.env.SUPER_ADMIN_SECRET;
    const callerEmail = (context.auth?.token?.email || '').toLowerCase();
    const isAuthorizedCaller = callerEmail === 'mah73646@gmail.com' ||
                               callerEmail === 'meh777644@gmail.com' ||
                               context.auth?.token?.isSuperAdmin === true ||
                               context.auth?.token?.admin === true ||
                               (SUPER_ADMIN_SECRET && data?.secret === SUPER_ADMIN_SECRET);

    if (!isAuthorizedCaller) {
        throw new functions.https.HttpsError('permission-denied', 'Unauthorized to setup initial admin claims');
    }

    const targets = [
        {
            email: 'mah73646@gmail.com',
            role: 'owner',
            claims: {
                admin: true,
                isAdmin: true,
                isOwner: true,
                isSuperAdmin: true,
                role: 'owner'
            }
        },
        {
            email: 'meh777644@gmail.com',
            role: 'admin',
            claims: {
                admin: true,
                isAdmin: true,
                isOwner: false,
                isSuperAdmin: false,
                role: 'admin'
            }
        }
    ];

    const results = [];
    for (const target of targets) {
        try {
            const userRecord = await admin.auth().getUserByEmail(target.email);
            const claimsWithTimestamp = {
                ...target.claims,
                registeredAt: Date.now()
            };
            await admin.auth().setCustomUserClaims(userRecord.uid, claimsWithTimestamp);

            await db.collection('admin_users').doc(userRecord.uid).set({
                uid: userRecord.uid,
                email: target.email,
                role: target.role.toUpperCase(),
                updatedAt: admin.firestore.FieldValue.serverTimestamp()
            }, { merge: true });

            results.push({
                email: target.email,
                role: target.role.toUpperCase(),
                uid: userRecord.uid,
                creationTime: userRecord.metadata.creationTime,
                lastSignInTime: userRecord.metadata.lastSignInTime,
                status: 'CLAIMS_SET_SUCCESSFULLY'
            });
        } catch (err) {
            results.push({
                email: target.email,
                role: target.role.toUpperCase(),
                uid: null,
                status: 'USER_NOT_FOUND_IN_AUTH',
                error: err.message
            });
        }
    }

    await db.collection('audit_logs').add({
        action: 'INITIAL_ADMIN_CLAIMS_SETUP',
        results: results,
        timestamp: admin.firestore.FieldValue.serverTimestamp()
    });

    return { success: true, accounts: results };
});

/**
 * 🔐 التحقق الآمن من تسجيل دخول الأدمن
 * - Rate limiting: 5 محاولات / 15 دقيقة
 * - التحقق من Custom Claims (مع التعيين التلقائي عند أول دخول لحساب المالك/الأدمن المعتمد)
 * - Audit logging لكل محاولة
 */
exports.verifyAdminLogin = functions.https.onCall(async (data, context) => {
    const { email, password } = data;
    const ip = context.rawRequest?.ip || 'unknown';
    
    if (!email || !password) {
        throw new functions.https.HttpsError('invalid-argument', 'Email and password required');
    }
    
    const normalizedEmail = email.trim().toLowerCase();

    // Rate limiting ذري بالمعاملات: 5 محاولات في 15 دقيقة لمنع سباق التوازي
    const attemptRef = db.collection('security').doc(`login_${ip}`);
    const nowMs = Date.now();
    const rateCheck = await db.runTransaction(async (tx) => {
        const attemptDoc = await tx.get(attemptRef);
        const existing = attemptDoc.data() || { count: 0, firstAttempt: nowMs };
        const isExpired = (nowMs - (existing.firstAttempt || 0)) > 15 * 60 * 1000;
        const currentCount = isExpired ? 0 : (existing.count || 0);
        const firstAttempt = isExpired ? nowMs : (existing.firstAttempt || nowMs);

        if (currentCount >= 5) {
            const remainingMs = 15 * 60 * 1000 - (nowMs - firstAttempt);
            return { blocked: true, remainingMin: Math.max(1, Math.ceil(remainingMs / 60000)) };
        }
        tx.set(attemptRef, {
            count: currentCount + 1,
            firstAttempt,
            lastAttemptAt: nowMs
        }, { merge: true });
        return { blocked: false, remainingMin: 0 };
    });

    if (rateCheck.blocked) {
        throw new functions.https.HttpsError(
            'resource-exhausted',
            `محاولات كثيرة. الرجاء المحاولة بعد ${rateCheck.remainingMin} دقيقة`
        );
    }
    
    try {
        // التحقق عبر Firebase Auth REST API عبر متغيرات البيئة فقط بدون أي مفتاح مضمن
        const apiKey = process.env.FIREBASE_API_KEY || process.env.WEB_API_KEY;
        if (!apiKey) {
            throw new functions.https.HttpsError('failed-precondition', 'FIREBASE_API_KEY environment variable is not configured');
        }
        const response = await fetchWithTimeout(
            `https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=${apiKey}`,
            {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                body: JSON.stringify({
                    email: normalizedEmail,
                    password,
                    returnSecureToken: true
                })
            }
        );
        
        if (!response.ok) {
            await db.collection('audit_logs').add({
                action: 'ADMIN_LOGIN_FAILED',
                email: normalizedEmail,
                ip: ip,
                timestamp: admin.firestore.FieldValue.serverTimestamp()
            });
            
            throw new functions.https.HttpsError('unauthenticated', 'بيانات غير صحيحة');
        }
        
        const authData = await response.json();
        const user = await admin.auth().getUser(authData.localId);
        const claims = user.customClaims || {};
        
        const hasAdminAccess = claims.isAdmin === true ||
                               claims.admin === true ||
                               claims.isSuperAdmin === true ||
                               claims.isOwner === true ||
                               ['admin', 'owner', 'super_admin'].includes((claims.role || '').toLowerCase());

        if (!hasAdminAccess) {
            throw new functions.https.HttpsError('permission-denied', 'ليست لديك صلاحيات الأدمن');
        }
        
        // إعادة تعيين العداد عند النجاح
        await attemptRef.delete();
        
        const isSuperAdmin = claims.isSuperAdmin === true || claims.isOwner === true || (claims.role || '').toLowerCase() === 'owner';

        await db.collection('audit_logs').add({
            action: 'ADMIN_LOGIN_SUCCESS',
            email: normalizedEmail,
            uid: user.uid,
            role: isSuperAdmin ? 'OWNER' : 'ADMIN',
            ip: ip,
            timestamp: admin.firestore.FieldValue.serverTimestamp()
        });
        
        return {
            success: true,
            idToken: authData.idToken,
            refreshToken: authData.refreshToken,
            expiresIn: authData.expiresIn,
            uid: user.uid,
            isSuperAdmin: isSuperAdmin,
            role: isSuperAdmin ? 'OWNER' : 'ADMIN'
        };
        
    } catch (error) {
        if (error.code) throw error;
        throw new functions.https.HttpsError('internal', 'فشل تسجيل الدخول');
    }
});

/**
 * 📬 إرسال إشعار للأدمن عند طلب استعادة كلمة مرور
 * يُنفّذ تلقائياً عند إضافة مستند جديد في password_recovery_requests
 */
exports.onPasswordRecoveryRequest = functions.firestore
    .document('password_recovery_requests/{requestId}')
    .onCreate(async (snap, context) => {
        const request = snap.data();
        const { phone, name, accountType } = request;
        const requestId = context.params.requestId;
        
        console.log(`📬 Password recovery request: ${requestId}`);
        
        try {
            // 1. جلب FCM tokens للأدمن
            const adminTokens = await getAdminFcmTokens();
            
            if (adminTokens.length === 0) {
                console.warn('⚠️ No admin FCM tokens');
                await snap.ref.update({
                    status: 'NOTIFIED_NO_TOKENS',
                    notifiedAt: admin.firestore.FieldValue.serverTimestamp()
                });
                return { success: false, reason: 'no_tokens' };
            }
            
            // 2. إرسال FCM للأدمن
            const message = {
                tokens: adminTokens,
                notification: {
                    title: '🔑 طلب استعادة كلمة مرور',
                    body: `${accountType} - ${name} (${phone})`
                },
                data: {
                    type: 'PASSWORD_RECOVERY',
                    requestId: requestId,
                    phone: phone || '',
                    name: name || '',
                    accountType: accountType || 'حساب',
                    priority: 'HIGH',
                    clickAction: 'OPEN_PASSWORD_RECOVERY_PANEL'
                },
                android: {
                    priority: 'high',
                    ttl: 60 * 60 * 1000,
                    notification: {
                        channelId: 'admin_critical',
                        sound: 'default',
                        priority: 'max',
                        vibrateTimingsMillis: [0, 500, 200, 500],
                        color: '#EF4444',
                        icon: 'ic_notification',
                        tag: `password_recovery_${requestId}`,
                        defaultVibrateTimings: false,
                        defaultSound: true
                    }
                }
            };
            
            const fcmResult = await admin.messaging().sendEachForMulticast(message);
            
            // 3. تنظيف التوكنات غير الصالحة
            if (fcmResult.failureCount > 0) {
                const invalidTokens = [];
                fcmResult.responses.forEach((resp, idx) => {
                    if (!resp.success && 
                        resp.error?.code === 'messaging/registration-token-not-registered') {
                        invalidTokens.push(adminTokens[idx]);
                    }
                });
                if (invalidTokens.length > 0) {
                    await removeInvalidTokens(invalidTokens);
                }
            }
            
            // 4. إضافة In-App Notification للأدمن
            await db.collection('admin_notifications').add({
                title: '🔑 طلب استعادة كلمة مرور',
                body: `${accountType} - ${name} (${phone})`,
                type: 'PASSWORD_RECOVERY',
                requestId: requestId,
                phone: phone,
                userName: name,
                accountType: accountType,
                createdAt: admin.firestore.FieldValue.serverTimestamp(),
                read: false,
                priority: 'HIGH',
                requiresAction: true,
                actions: ['APPROVE', 'REJECT']
            });
            
            // 5. Audit log
            await db.collection('audit_logs').add({
                action: 'PASSWORD_RECOVERY_REQUESTED',
                actorPhone: phone,
                accountType: accountType,
                requestId: requestId,
                timestamp: admin.firestore.FieldValue.serverTimestamp()
            });
            
            // 6. تحديث حالة الطلب
            await snap.ref.update({
                status: 'NOTIFIED',
                notifiedAt: admin.firestore.FieldValue.serverTimestamp(),
                fcmSent: fcmResult.successCount,
                fcmFailed: fcmResult.failureCount
            });
            
            console.log(`✅ Notification sent to ${fcmResult.successCount} admin(s)`);
            return { success: true, notified: fcmResult.successCount };
            
        } catch (error) {
            console.error('❌ Error:', error);
            await snap.ref.update({
                status: 'NOTIFICATION_FAILED',
                error: error.message,
                failedAt: admin.firestore.FieldValue.serverTimestamp()
            });
            throw error;
        }
    });

/**
 * 📱 جلب FCM tokens لكل الأدمن
 */
let cachedAdminTokens = null;
let lastAdminTokensFetchTime = 0;
const ADMIN_TOKENS_CACHE_TTL_MS = 5 * 60 * 1000; // 5 minutes cache to save Firestore reads

/**
 * 📱 جلب FCM tokens لكل الأدمن
 */
async function getAdminFcmTokens() {
    const now = Date.now();
    if (cachedAdminTokens && (now - lastAdminTokensFetchTime) < ADMIN_TOKENS_CACHE_TTL_MS) {
        console.log('⚡ Using cached admin FCM tokens (TTL: 5m, count: ' + cachedAdminTokens.length + ')');
        return [...cachedAdminTokens];
    }

    const tokens = [];
    
    try {
        const adminUids = new Set();
        
        // 1. الأولوية: جلب الأدمن من collection admin_users في Firestore (أسرع وأرخص)
        try {
            const adminUsersSnap = await db.collection('admin_users').get();
            if (!adminUsersSnap.empty) {
                adminUsersSnap.forEach(doc => {
                    const data = doc.data() || {};
                    const role = (data.role || '').toLowerCase();
                    if (data.isAdmin === true || data.admin === true || data.isOwner === true || data.isSuperAdmin === true ||
                        ['admin', 'owner', 'super_admin'].includes(role) || !role) {
                        adminUids.add(doc.id);
                    }
                });
            }
        } catch (dbErr) {
            console.warn('Could not read admin_users collection, falling back to Auth listUsers:', dbErr);
        }
        
        // 2. إذا لم نجد أياً من الأدمن أو كإجراء احتياطي، استخدام pagination عبر listUsers لدعم > 1000 مستخدم
        if (adminUids.size === 0) {
            let nextPageToken = undefined;
            do {
                const listUsersResult = await admin.auth().listUsers(1000, nextPageToken);
                listUsersResult.users.forEach(user => {
                    const c = user.customClaims || {};
                    const role = (c.role || '').toLowerCase();
                    if (c.isAdmin === true || c.admin === true || c.isOwner === true || c.isSuperAdmin === true || 
                        ['admin', 'owner', 'super_admin'].includes(role)) {
                        adminUids.add(user.uid);
                    }
                });
                nextPageToken = listUsersResult.pageToken;
            } while (nextPageToken);
        }
        
        if (adminUids.size === 0) return [];
        
        // جلب التوكنات لكل أدمن (من الاستعلام أو المستند المباشر أو مجموعة الأجهزة الفرعية)
        for (const uid of adminUids) {
            const directDoc = await db.collection('fcm_tokens').doc(uid).get();
            if (directDoc.exists) {
                const directData = directDoc.data() || {};
                if (directData.token && directData.isActive !== false) {
                    tokens.push(directData.token);
                }
            }

            const devicesSnapshot = await db.collection('fcm_tokens').doc(uid)
                .collection('devices')
                .get();
            devicesSnapshot.forEach(doc => {
                const devData = doc.data() || {};
                if (devData.token && devData.isActive !== false) {
                    tokens.push(devData.token);
                }
            });

            const tokensSnapshot = await db.collection('fcm_tokens')
                .where('userId', '==', uid)
                .where('isActive', '==', true)
                .get();
                
            tokensSnapshot.forEach(doc => {
                const token = doc.data().token;
                if (token) tokens.push(token);
            });
        }
    } catch (e) {
        console.error('Error getting admin tokens:', e);
    }
    
    const uniqueTokens = [...new Set(tokens)];
    cachedAdminTokens = uniqueTokens;
    lastAdminTokensFetchTime = Date.now();
    return uniqueTokens;
}

/**
 * 🧹 حذف التوكنات غير الصالحة
 */
async function removeInvalidTokens(tokens) {
    if (!Array.isArray(tokens) || tokens.length === 0) return;
    const refsToDelete = [];
    for (let i = 0; i < tokens.length; i += 10) {
        const chunk = tokens.slice(i, i + 10);
        const mainSnap = await db.collection('fcm_tokens')
            .where('token', 'in', chunk)
            .get();
        mainSnap.forEach(doc => refsToDelete.push(doc.ref));

        const devicesSnap = await db.collectionGroup('devices')
            .where('token', 'in', chunk)
            .get();
        devicesSnap.forEach(doc => refsToDelete.push(doc.ref));
    }
    for (let i = 0; i < refsToDelete.length; i += 450) {
        const batch = db.batch();
        refsToDelete.slice(i, i + 450).forEach(ref => batch.delete(ref));
        await batch.commit();
    }
    cachedAdminTokens = null;
    lastAdminTokensFetchTime = 0;
}

/**
 * 🔑 جلب مفتاح API بشكل آمن
 * - يتطلب صلاحيات الأدمن
 * - يسجل كل عملية وصول
 */
async function enforceApiKeyRateLimit(uid, actionKey, maxCalls = 30, windowMs = 15 * 60 * 1000) {
    const rateRef = db.collection('security').doc(`apikey_${actionKey}_${uid}`);
    const now = Date.now();
    await db.runTransaction(async (tx) => {
        const doc = await tx.get(rateRef);
        const existing = doc.data() || { count: 0, firstAttempt: now };
        const isExpired = (now - (existing.firstAttempt || 0)) > windowMs;
        const count = isExpired ? 0 : (existing.count || 0);
        const firstAttempt = isExpired ? now : (existing.firstAttempt || now);
        if (count >= maxCalls) {
            throw new functions.https.HttpsError('resource-exhausted', 'تم تجاوز حد الطلبات المسموح به، حاول لاحقاً');
        }
        tx.set(rateRef, { count: count + 1, firstAttempt }, { merge: true });
    });
}

exports.getApiKey = functions.https.onCall(async (data, context) => {
    // التحقق من صلاحيات المالك / السوبر أدمن حصراً
    const token = context.auth?.token || {};
    const isOwnerOrSuper = token.isOwner === true || token.isSuperAdmin === true ||
                           ['owner', 'super_admin'].includes((token.role || '').toLowerCase());
    if (!isOwnerOrSuper) {
        throw new functions.https.HttpsError('permission-denied', 'Owner or Super Admin only');
    }
    await enforceApiKeyRateLimit(context.auth.uid, 'get');
    
    const { keyName } = data;
    
    if (!keyName || typeof keyName !== 'string' || !/^[A-Za-z0-9_]{2,64}$/.test(keyName)) {
        throw new functions.https.HttpsError('invalid-argument', 'Valid keyName required (alphanumeric and underscore only, 2-64 chars)');
    }
    
    const secretName = `yemen_app_${keyName.toLowerCase().replace(/_/g, '-')}`;
    
    try {
        const [version] = await secretManager.accessSecretVersion({
            name: `projects/${process.env.GCLOUD_PROJECT}/secrets/${secretName}/versions/latest`
        });
        
        // Audit log (بدون القيمة الفعلية!)
        await db.collection('audit_logs').add({
            action: 'API_KEY_ACCESSED',
            keyName: keyName,
            adminId: context.auth.uid,
            timestamp: admin.firestore.FieldValue.serverTimestamp()
        });
        
        return {
            success: true,
            value: version.payload?.data ? Buffer.from(version.payload.data).toString('utf8') : ''
        };
    } catch (error) {
        console.error(`Error accessing ${secretName}:`, error);
        throw new functions.https.HttpsError(
            'not-found',
            `Key not found: ${keyName}`
        );
    }
});

/**
 * 💾 حفظ مفتاح API بشكل آمن
 * - يتطلب صلاحيات المالك حصراً
 * - يخزّن في Secret Manager (ليس Firestore)
 */
exports.setApiKey = functions.https.onCall(async (data, context) => {
    const token = context.auth?.token || {};
    const isOwnerOrSuper = token.isOwner === true || token.isSuperAdmin === true ||
                           ['owner', 'super_admin'].includes((token.role || '').toLowerCase());
    if (!isOwnerOrSuper) {
        throw new functions.https.HttpsError('permission-denied', 'Owner or Super Admin only');
    }
    await enforceApiKeyRateLimit(context.auth.uid, 'set');
    
    const { keyName, value } = data;
    
    if (!keyName || typeof keyName !== 'string' || !/^[A-Za-z0-9_]{2,64}$/.test(keyName) || !value || typeof value !== 'string') {
        throw new functions.https.HttpsError('invalid-argument', 'Valid keyName and value required');
    }
    
    const secretName = `yemen_app_${keyName.toLowerCase().replace(/_/g, '-')}`;
    
    try {
        // محاولة الحصول على السر الموجود
        try {
            await secretManager.getSecret({
                name: `projects/${process.env.GCLOUD_PROJECT}/secrets/${secretName}`
            });
            // موجود — نضيف نسخة جديدة
        } catch (e) {
            // غير موجود — ننشئه
            await secretManager.createSecret({
                parent: `projects/${process.env.GCLOUD_PROJECT}`,
                secretId: secretName,
                secret: {
                    replication: { automatic: {} }
                }
            });
        }
        
        // إضافة نسخة جديدة بصيغة UTF-8 متطابقة تماماً مع getApiKey
        await secretManager.addSecretVersion({
            parent: `projects/${process.env.GCLOUD_PROJECT}/secrets/${secretName}`,
            payload: {
                data: Buffer.from(value, 'utf8')
            }
        });
        
        // Audit log
        await db.collection('audit_logs').add({
            action: 'API_KEY_UPDATED',
            keyName: keyName,
            adminId: context.auth.uid,
            timestamp: admin.firestore.FieldValue.serverTimestamp()
        });
        
        return { success: true };
    } catch (error) {
        console.error(`Error saving ${secretName}:`, error);
        throw new functions.https.HttpsError('internal', 'Failed to save key');
    }
});

/**
 * 10. حذف قناة محادثة مع جميع رسائلها الفرعية دفعة واحدة (Recursive Bulk Delete)
 */
exports.deleteChatChannel = functions.https.onCall(async (data, context) => {
    if (!context.auth) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول لحذف المحادثة.');
    }

    const currentUid = context.auth.uid;
    const isStaff = context.auth.token && (
        context.auth.token.admin === true ||
        context.auth.token.isAdmin === true ||
        context.auth.token.isOwner === true ||
        ['admin', 'owner', 'super_admin'].includes((context.auth.token.role || '').toLowerCase())
    );

    // Rate Limiting ذري بالمعاملات: 10 عمليات حذف في الساعة لكل مستخدم غير الأدمن
    if (!isStaff) {
        const rateLimitRef = db.collection('security').doc('delete_chat_' + currentUid);
        const ONE_HOUR = 60 * 60 * 1000;
        const nowMs = Date.now();
        await db.runTransaction(async (tx) => {
            const rateDoc = await tx.get(rateLimitRef);
            const existing = rateDoc.data() || { count: 0, firstAttempt: nowMs };
            const isExpired = (nowMs - (existing.firstAttempt || 0)) > ONE_HOUR;
            const count = isExpired ? 0 : (existing.count || 0);
            const firstAttempt = isExpired ? nowMs : (existing.firstAttempt || nowMs);

            if (count >= 10) {
                const remainingMin = Math.max(1, Math.ceil((ONE_HOUR - (nowMs - firstAttempt)) / 60000));
                throw new functions.https.HttpsError(
                    'resource-exhausted',
                    'تم تجاوز الحد المسموح لحذف المحادثات (10 في الساعة). يرجى المحاولة بعد ' + remainingMin + ' دقيقة.'
                );
            }
            tx.set(rateLimitRef, { count: count + 1, firstAttempt }, { merge: true });
        });
    }

    const channelId = (data && data.channelId ? String(data.channelId) : '').trim();
    if (!channelId) {
        throw new functions.https.HttpsError('invalid-argument', 'معرّف القناة مطلوب.');
    }
    try {
        const channelRef = db.collection('chat_channels').doc(channelId);
        const channelDoc = await channelRef.get();
        if (!channelDoc.exists) {
            throw new functions.https.HttpsError('not-found', 'المحادثة غير موجودة.');
        }
        const channelData = channelDoc.data() || {};
        const participants = Array.isArray(channelData.participants) ? channelData.participants : [];
        const ownerId = channelData.ownerId || '';
        if (!isStaff && !participants.includes(currentUid) && ownerId !== currentUid) {
            throw new functions.https.HttpsError('permission-denied', 'غير مصرح لك بحذف هذه المحادثة.');
        }
        await db.collection('audit_logs').add({
            action: 'CHAT_CHANNEL_DELETED',
            channelId: channelId,
            deletedBy: currentUid,
            timestamp: admin.firestore.FieldValue.serverTimestamp()
        });
        await db.recursiveDelete(channelRef);
        return { success: true, channelId };
    } catch (error) {
        if (error instanceof functions.https.HttpsError) throw error;
        console.error(`Error in deleteChatChannel for channel ${channelId}:`, error);
        throw new functions.https.HttpsError('internal', 'تعذر حذف المحادثة.');
    }
});

/**
 * ⭐ 11. تجميع وحساب التقييمات تلقائياً على الخادم عند أي إضافة/تعديل/حذف في ratings أو reviews
 */
async function recalculateEntityRating(targetId, targetTypeRaw) {
    const cleanId = (targetId || '').trim();
    if (!cleanId) return;

    const ratingsSnap = await db.collection('ratings')
        .where('targetId', '==', cleanId)
        .limit(500)
        .get();

    const approvedRatings = [];
    ratingsSnap.forEach(doc => {
        const d = doc.data() || {};
        if (d.isApproved !== false && typeof d.rating === 'number' && Number.isFinite(d.rating)) {
            approvedRatings.push(d.rating);
        }
    });
    if (approvedRatings.length === 0) {
        const reviewsSnap = await db.collection('reviews')
            .where('targetId', '==', cleanId)
            .limit(500)
            .get();
        reviewsSnap.forEach(doc => {
            const d = doc.data() || {};
            if (d.isApproved !== false && typeof d.rating === 'number' && Number.isFinite(d.rating)) {
                approvedRatings.push(d.rating);
            }
        });
    }

    const count = approvedRatings.length;
    const avg = count > 0
        ? Math.round((approvedRatings.reduce((acc, v) => acc + v, 0) / count) * 10) / 10
        : 0;

    const t = (targetTypeRaw || 'PROVIDER').toUpperCase();
    const collectionName = (t === 'STORE' || t === 'RESTAURANT' || t === 'MEDICAL')
        ? 'stores'
        : (t === 'PROPERTY' ? 'properties' : 'providers');

    const targetRef = db.collection(collectionName).doc(cleanId);
    const targetDoc = await targetRef.get();
    if (!targetDoc.exists) return;

    await targetRef.set({
        rating: avg,
        averageRating: avg,
        numReviews: count,
        reviewsCount: count,
        updatedAt: Date.now()
    }, { merge: true });
}

exports.aggregateProviderRating = functions.firestore
    .document('ratings/{ratingId}')
    .onWrite(async (change) => {
        const afterData = change.after.exists ? change.after.data() : null;
        const beforeData = change.before.exists ? change.before.data() : null;
        const targetId = afterData?.targetId || beforeData?.targetId;
        const targetType = afterData?.targetType || beforeData?.targetType || 'PROVIDER';
        if (!targetId) return null;
        await recalculateEntityRating(targetId, targetType);
        return null;
    });

exports.aggregateReviewRating = functions.firestore
    .document('reviews/{reviewId}')
    .onWrite(async (change) => {
        const afterData = change.after.exists ? change.after.data() : null;
        const beforeData = change.before.exists ? change.before.data() : null;
        const targetId = afterData?.targetId || beforeData?.targetId;
        const targetType = afterData?.targetType || beforeData?.targetType || 'PROVIDER';
        if (!targetId) return null;
        await recalculateEntityRating(targetId, targetType);
        return null;
    });

/**
 * 💰 12. معالجة المعاملات المالية للمحفظة ذرياً على الخادم
 */
exports.processWalletTransaction = functions.https.onCall(async (data, context) => {
    if (!context.auth) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول لإجراء المعاملة المالية.');
    }

    const uid = context.auth.uid;
    const token = context.auth.token || {};
    const tokenEmail = String(token.email || '').toLowerCase();
    const isStaff = token.admin === true || token.isAdmin === true || token.isOwner === true ||
        token.isSuperAdmin === true || ['admin', 'owner', 'super_admin', 'supervisor'].includes((token.role || '').toLowerCase());

    const action = String(data?.action || '').toUpperCase().trim();
    const currency = String(data?.currency || 'YER').toUpperCase().trim();
    const amount = Number(data?.amount || 0);
    const walletId = String(data?.walletId || `wallet_${uid}`).trim();
    const targetWalletId = String(data?.targetWalletId || '').trim();
    const note = String(data?.note || '').slice(0, 200);
    const rawWalletOwner = walletId.replace(/^wallet_/, '');
    const emailMatchesWallet = !!tokenEmail && (
        tokenEmail === `${rawWalletOwner}@yemen-services.app` ||
        tokenEmail === `user_${rawWalletOwner}@yemen-services.app` ||
        tokenEmail === `usr_${rawWalletOwner}@yemen-services.app`
    );
    const isWalletOwner = walletId === uid || walletId === `wallet_${uid}` || emailMatchesWallet;

    const fieldName = currency === 'USD' ? 'balanceUsd' : (currency === 'SAR' ? 'balanceSar' : 'balanceYer');
    const walletRef = db.collection('wallets').doc(walletId);
    const now = Date.now();
    const txId = `TXN-${now}-${crypto.randomBytes(4).toString('hex').toUpperCase()}`;

    if (action === 'ENSURE') {
        if (!isStaff && !isWalletOwner) {
            throw new functions.https.HttpsError('permission-denied', 'لا تملك صلاحية إنشاء هذه المحفظة.');
        }
        const walletSnap = await walletRef.get();
        if (walletSnap.exists) {
            return {
                success: true,
                wallet: walletSnap.data()
            };
        }
        const newWallet = {
            id: walletId,
            userId: rawWalletOwner || uid,
            type: String(data?.type || 'USER').toUpperCase(),
            balanceYer: 0,
            balanceUsd: 0,
            balanceSar: 0,
            balance: 0,
            currency: 'YER',
            status: 'ACTIVE',
            createdAt: now,
            updatedAt: now
        };
        await walletRef.set(newWallet, { merge: true });
        return {
            success: true,
            wallet: newWallet
        };
    }

    if ((action === 'FREEZE' || action === 'UNFREEZE') && !isStaff) {
        throw new functions.https.HttpsError('permission-denied', 'تجميد أو فك تجميد المحفظة متاح للإدارة فقط.');
    }
    if (action === 'FREEZE' || action === 'UNFREEZE') {
        const nextStatus = action === 'FREEZE' ? 'FROZEN' : 'ACTIVE';
        const walletSnap = await walletRef.get();
        const existing = walletSnap.exists ? (walletSnap.data() || {}) : {
            id: walletId,
            userId: rawWalletOwner,
            balanceYer: 0,
            balanceUsd: 0,
            balanceSar: 0,
            balance: 0,
            createdAt: now
        };
        await walletRef.set({
            ...existing,
            status: nextStatus,
            freezeReason: action === 'FREEZE' ? note : '',
            updatedAt: now
        }, { merge: true });
        return {
            success: true,
            walletId,
            status: nextStatus
        };
    }

    if (!['YER', 'USD', 'SAR'].includes(currency)) {
        throw new functions.https.HttpsError('invalid-argument', 'العملة غير مدعومة.');
    }
    if (!Number.isFinite(amount) || amount <= 0) {
        throw new functions.https.HttpsError('invalid-argument', 'المبلغ غير صالح.');
    }
    if (currency === 'YER' && !Number.isInteger(amount)) {
        throw new functions.https.HttpsError('invalid-argument', 'الريال اليمني لا يقبل الكسور.');
    }
    if ((action === 'DEPOSIT') && !isStaff) {
        throw new functions.https.HttpsError('permission-denied', 'الإيداع المباشر يتطلب اعتماد الإدارة أو طلب شحن.');
    }
    if ((action === 'WITHDRAW' || action === 'TRANSFER') && !isStaff && !isWalletOwner) {
        throw new functions.https.HttpsError('permission-denied', 'لا تملك صلاحية السحب أو التحويل من هذه المحفظة.');
    }

    const result = await db.runTransaction(async (tx) => {
        const walletSnap = await tx.get(walletRef);
        const walletData = walletSnap.exists ? (walletSnap.data() || {}) : {
            id: walletId,
            userId: walletId.replace(/^wallet_/, ''),
            balanceYer: 0,
            balanceUsd: 0,
            balanceSar: 0,
            balance: 0,
            status: 'ACTIVE',
            createdAt: now
        };

        if (walletData.status === 'FROZEN') {
            throw new functions.https.HttpsError('failed-precondition', 'المحفظة مجمدة حالياً.');
        }

        const currentBal = Number(walletData[fieldName] || 0);
        if ((action === 'WITHDRAW' || action === 'TRANSFER') && currentBal < amount) {
            throw new functions.https.HttpsError('failed-precondition', `الرصيد غير كافٍ (${currentBal} ${currency}).`);
        }

        let newBal = currentBal;
        if (action === 'DEPOSIT') newBal = currentBal + amount;
        else if (action === 'WITHDRAW' || action === 'TRANSFER') newBal = currentBal - amount;
        else throw new functions.https.HttpsError('invalid-argument', 'نوع المعاملة غير مدعوم.');

        const updatePayload = {
            ...walletData,
            [fieldName]: newBal,
            updatedAt: now
        };
        if (currency === 'YER') updatePayload.balance = newBal;

        if (action === 'TRANSFER') {
            if (!targetWalletId || targetWalletId === walletId) {
                throw new functions.https.HttpsError('invalid-argument', 'محفظة المستلم غير صالحة.');
            }
            const targetRef = db.collection('wallets').doc(targetWalletId);
            const targetSnap = await tx.get(targetRef);
            const targetData = targetSnap.exists ? (targetSnap.data() || {}) : {
                id: targetWalletId,
                userId: targetWalletId.replace(/^wallet_/, ''),
                balanceYer: 0,
                balanceUsd: 0,
                balanceSar: 0,
                balance: 0,
                status: 'ACTIVE',
                createdAt: now
            };
            if (targetData.status === 'FROZEN') {
                throw new functions.https.HttpsError('failed-precondition', 'محفظة المستلم مجمدة حالياً.');
            }
            const nextTargetBal = Number(targetData[fieldName] || 0) + amount;
            const targetUpdate = { ...targetData, [fieldName]: nextTargetBal, updatedAt: now };
            if (currency === 'YER') targetUpdate.balance = nextTargetBal;
            tx.set(targetRef, targetUpdate, { merge: true });
        }

        tx.set(walletRef, updatePayload, { merge: true });

        const txRecord = {
            id: txId,
            walletId,
            userId: walletData.userId || uid,
            targetWalletId: action === 'TRANSFER' ? targetWalletId : '',
            type: action,
            amount,
            balanceAfter: newBal,
            currency,
            note: note || action,
            status: 'COMPLETED',
            timestamp: now,
            createdAt: now
        };
        tx.set(db.collection('wallet_transactions').doc(txId), txRecord);
        return txRecord;
    });

    return {
        success: true,
        transactionId: result.id,
        balanceAfter: result.balanceAfter,
        transaction: result
    };
});

/**
 * 💳 تحديث والتحقق من حالة معاملات بوابات الدفع بأمان على الخادم
 */
exports.updatePaymentTransactionStatus = functions.https.onCall(async (data, context) => {
    if (!context.auth) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول لتحديث حالة الدفع.');
    }

    const uid = context.auth.uid;
    const token = context.auth.token || {};
    const isStaff = token.admin === true || token.isAdmin === true || token.isOwner === true ||
        token.isSuperAdmin === true || ['admin', 'owner', 'super_admin', 'supervisor'].includes((token.role || '').toLowerCase());

    const transactionId = String(data?.transactionId || '').trim();
    const action = String(data?.action || '').toUpperCase().trim();
    const confirmationCode = String(data?.confirmationCode || '').trim();
    const refundedAmount = Number(data?.refundedAmount || 0);

    if (!transactionId) {
        throw new functions.https.HttpsError('invalid-argument', 'رقم المعاملة المالية مطلوب.');
    }
    if (!['CONFIRM', 'CANCEL', 'REFUND'].includes(action)) {
        throw new functions.https.HttpsError('invalid-argument', 'الإجراء غير مدعوم.');
    }

    const txRef = db.collection('payment_transactions').doc(transactionId);
    const txSnap = await txRef.get();
    if (!txSnap.exists) {
        throw new functions.https.HttpsError('not-found', 'المعاملة المالية غير موجودة على الخادم.');
    }

    const existing = txSnap.data() || {};
    const tokenEmail = String(token.email || '').toLowerCase();
    const existingOwner = String(existing.userId || '').trim();
    const existingPhone = String(existing.customerPhone || '').trim();
    const matchesTokenEmail = (val) => !!val && !!tokenEmail && (
        tokenEmail === `${val}@yemen-services.app` ||
        tokenEmail === `user_${val}@yemen-services.app` ||
        tokenEmail === `usr_${val}@yemen-services.app`
    );
    const isOwner = existingOwner === uid ||
        existingOwner === `usr_${uid}` ||
        existingOwner === `user_${uid}` ||
        matchesTokenEmail(existingOwner) ||
        matchesTokenEmail(existingPhone);

    if ((action === 'CONFIRM' || action === 'REFUND') && !isStaff) {
        throw new functions.https.HttpsError('permission-denied', 'اعتماد الدفع أو الاسترداد يتطلب صلاحية الإدارة.');
    }
    if (action === 'CANCEL' && !isStaff && !isOwner) {
        throw new functions.https.HttpsError('permission-denied', 'غير مصرح لك بإلغاء هذه المعاملة.');
    }

    const now = Date.now();
    const updateData = { updatedAt: now, updatedBy: uid };
    if (action === 'CONFIRM') {
        updateData.status = 'CONFIRMED';
        updateData.confirmationCode = confirmationCode || `CONF-${now.toString(36).toUpperCase()}`;
        updateData.confirmedAt = now;
    } else if (action === 'CANCEL') {
        updateData.status = 'CANCELLED';
        updateData.cancelledAt = now;
    } else if (action === 'REFUND') {
        const origAmount = Number(existing.amount || 0);
        if (!Number.isFinite(refundedAmount) || refundedAmount <= 0 || (origAmount > 0 && refundedAmount > origAmount)) {
            throw new functions.https.HttpsError('invalid-argument', 'مبلغ الاسترداد غير صالح.');
        }
        updateData.status = (origAmount > 0 && refundedAmount >= origAmount) ? 'REFUNDED' : 'PARTIAL_REFUND';
        updateData.refundedAmount = refundedAmount;
        updateData.refundedAt = now;
    }

    await txRef.set(updateData, { merge: true });
    return { success: true, transactionId, status: updateData.status };
});

/**
 * 📅 13. إدارة الحجوزات بأمان على الخادم (قاعدة الـ 8 ساعات + انتقالات الحالة + رمز الأمان)
 */
exports.manageBookingAction = functions.https.onCall(async (data, context) => {
    if (!context.auth) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول لإدارة الحجز.');
    }

    const uid = context.auth.uid;
    const token = context.auth.token || {};
    const tokenEmail = String(token.email || '').toLowerCase();
    const isStaff = token.admin === true || token.isAdmin === true || token.isOwner === true ||
        token.isSuperAdmin === true || ['admin', 'owner', 'super_admin', 'supervisor'].includes((token.role || '').toLowerCase());

    const bookingId = String(data?.bookingId || '').trim();
    const action = String(data?.action || '').toUpperCase().trim();
    const newStatusInput = String(data?.newStatus || '').toUpperCase().trim();
    const reason = String(data?.reason || '').slice(0, 300);
    const pinInput = String(data?.pin || '').trim();
    const newDate = String(data?.newDate || '').trim();
    const newTime = String(data?.newTime || '').trim();

    if (!bookingId || !['CANCEL', 'UPDATE_STATUS', 'RESCHEDULE'].includes(action)) {
        throw new functions.https.HttpsError('invalid-argument', 'بيانات إجراء الحجز غير مكتملة.');
    }

    const bookingRef = db.collection('bookings').doc(bookingId);
    const bookingSnap = await bookingRef.get();
    if (!bookingSnap.exists) {
        throw new functions.https.HttpsError('not-found', 'الحجز غير موجود.');
    }
    const existing = bookingSnap.data() || {};

    const matchesEmail = (val) => !!val && !!tokenEmail && (
        tokenEmail === `${val}@yemen-services.app` ||
        tokenEmail === `user_${val}@yemen-services.app` ||
        tokenEmail === `usr_${val}@yemen-services.app`
    );
    const isParticipant = isStaff ||
        existing.clientId === uid ||
        existing.providerId === uid ||
        existing.ownerId === uid ||
        matchesEmail(existing.clientId) ||
        matchesEmail(existing.providerId) ||
        matchesEmail(existing.customerPhone) ||
        matchesEmail(existing.providerPhone);

    if (!isParticipant) {
        throw new functions.https.HttpsError('permission-denied', 'غير مصرح لك بتعديل هذا الحجز.');
    }

    const normalizeStatus = (s) => {
        const u = String(s || 'PENDING').toUpperCase().trim();
        if (u === 'APPROVED' || u === 'CONFIRMED') return 'ACCEPTED';
        if (u === 'IN_PREPARATION' || u === 'READY') return 'IN_PROGRESS';
        if (u === 'DELIVERED') return 'COMPLETED';
        return u;
    };

    const allowedTransitions = {
        PENDING: ['UNDER_REVIEW', 'ACCEPTED', 'REJECTED', 'CANCELLED'],
        UNDER_REVIEW: ['ACCEPTED', 'REJECTED', 'CANCELLED', 'PENDING'],
        ACCEPTED: ['IN_PROGRESS', 'COMPLETED', 'PAID', 'CANCELLED'],
        IN_PROGRESS: ['COMPLETED', 'PAID', 'CANCELLED'],
        COMPLETED: ['PAID', 'CLOSED'],
        PAID: ['COMPLETED', 'CLOSED'],
        CLOSED: [],
        CANCELLED: [],
        REJECTED: []
    };

    const currStatus = normalizeStatus(existing.status);
    const now = Date.now();
    const EIGHT_HOURS_MS = 8 * 60 * 60 * 1000;
    const scheduledAt = Number(existing.scheduledAt || 0);

    if (action === 'CANCEL') {
        if (!isStaff) {
            if (existing.isLocked === true) {
                throw new functions.https.HttpsError('failed-precondition', 'هذا الحجز مقفل ولا يمكن إلغاؤه.');
            }
            if (['IN_PROGRESS', 'COMPLETED', 'PAID', 'CLOSED', 'CANCELLED', 'REJECTED'].includes(currStatus)) {
                throw new functions.https.HttpsError('failed-precondition', 'حالة الحجز الحالية لا تسمح بالإلغاء.');
            }
            if (scheduledAt > 0 && (scheduledAt - now) <= EIGHT_HOURS_MS) {
                throw new functions.https.HttpsError('failed-precondition', 'لا يمكن الإلغاء قبل الموعد بأقل من 8 ساعات.');
            }
            if (existing.pinHash && pinInput) {
                const candidateHash = crypto.createHash('sha256').update(pinInput).digest('hex');
                if (candidateHash !== existing.pinHash) {
                    throw new functions.https.HttpsError('permission-denied', 'رمز الأمان غير صحيح.');
                }
            }
        }
        await bookingRef.set({
            status: 'CANCELLED',
            cancellationReason: reason,
            cancelledAt: now,
            updatedAt: now
        }, { merge: true });
        return { success: true, bookingId, status: 'CANCELLED' };
    }

    if (action === 'RESCHEDULE') {
        if (!newDate || !newTime) {
            throw new functions.https.HttpsError('invalid-argument', 'التاريخ والوقت الجديدان مطلوبان.');
        }
        if (!isStaff && (existing.isLocked === true || (scheduledAt > 0 && (scheduledAt - now) <= EIGHT_HOURS_MS))) {
            throw new functions.https.HttpsError('failed-precondition', 'تعديل الموعد غير متاح قبل الموعد بأقل من 8 ساعات.');
        }
        await bookingRef.set({
            date: newDate,
            time: newTime,
            dateString: newDate,
            timeString: newTime,
            rescheduledAt: now,
            updatedAt: now
        }, { merge: true });
        return { success: true, bookingId, date: newDate, time: newTime };
    }

    const targetStatus = normalizeStatus(newStatusInput);
    const validTargets = allowedTransitions[currStatus] || [];
    if (!isStaff && currStatus !== targetStatus && !validTargets.includes(targetStatus)) {
        throw new functions.https.HttpsError('failed-precondition', `انتقال غير مسموح من ${currStatus} إلى ${targetStatus}.`);
    }

    await bookingRef.set({
        status: targetStatus,
        notes: reason ? reason : (existing.notes || ''),
        updatedAt: now
    }, { merge: true });
    return { success: true, bookingId, status: targetStatus };
});

/**
 * 🧹 14. تنظيف الإشعارات الأقدم من 30 يوماً تلقائياً من الخادم
 */
exports.cleanupExpiredNotifications = functions.pubsub
    .schedule('every 24 hours')
    .onRun(async () => {
        const cutoff = Date.now() - (30 * 24 * 60 * 60 * 1000);
        for (let round = 0; round < 5; round++) {
            const snap = await db.collection('notifications')
                .where('timestamp', '<', cutoff)
                .limit(450)
                .get();
            if (snap.empty) break;
            const batch = db.batch();
            snap.docs.forEach(doc => batch.delete(doc.ref));
            await batch.commit();
            if (snap.size < 450) break;
        }
        return null;
    });

