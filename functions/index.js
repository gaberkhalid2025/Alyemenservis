// functions/index.js
const functions = require('firebase-functions/v1');
const admin = require('firebase-admin');
const crypto = require('crypto');
const { SecretManagerServiceClient } = require('@google-cloud/secret-manager');

// تهيئة Firebase Admin (إذا لم تكن مهيأة)
if (!admin.apps.length) {
    admin.initializeApp();
}
const db = admin.firestore();
const secretManager = new SecretManagerServiceClient();

// Helper: constant-time secret comparison (prevents timing & length side-channels)
function safeEqualSecret(provided, expected) {
    if (typeof provided !== 'string' || typeof expected !== 'string' || !provided || !expected) {
        return false;
    }
    const a = crypto.createHash('sha256').update(provided, 'utf8').digest();
    const b = crypto.createHash('sha256').update(expected, 'utf8').digest();
    return crypto.timingSafeEqual(a, b);
}

// Helper: resolve GCP project ID across v1/v2 Cloud Functions runtimes
function getProjectId() {
    const projectId = process.env.GCLOUD_PROJECT ||
        process.env.GOOGLE_CLOUD_PROJECT ||
        admin.app().options.projectId ||
        process.env.GCP_PROJECT ||
        '';
    if (!projectId) {
        throw new functions.https.HttpsError('failed-precondition', 'Project ID is not configured');
    }
    return projectId;
}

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

    if (!isCallerOwner && !safeEqualSecret(data?.secret, SUPER_ADMIN_SECRET)) {
        throw new functions.https.HttpsError('permission-denied', 'Invalid secret or insufficient permissions');
    }

    const email = (data.email || '').trim().toLowerCase();
    if (!email) {
        throw new functions.https.HttpsError('invalid-argument', 'Email is required');
    }

    const OWNER_EMAIL = (process.env.OWNER_EMAIL || '').trim().toLowerCase();
    const requestedRole = (data.role || (OWNER_EMAIL && email === OWNER_EMAIL ? 'owner' : 'admin')).toLowerCase();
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
        if (error && error.code === 'auth/user-not-found') {
            throw new functions.https.HttpsError('not-found', `User not found for email: ${email}`);
        }
        console.error('Error in setAdminClaim:', error);
        throw new functions.https.HttpsError('internal', 'Failed to assign admin claim');
    }
});

/**
 * 🔑 المهمة 0: الإعداد التلقائي لـ Custom Claims لحسابات المالك والأدمن عبر getUserByEmail
 */
exports.setupInitialAdminClaims = functions.https.onCall(async (data, context) => {
    const SUPER_ADMIN_SECRET = process.env.SUPER_ADMIN_SECRET;
    const OWNER_EMAIL = (process.env.OWNER_EMAIL || '').trim().toLowerCase();
    const ADMIN_EMAIL = (process.env.ADMIN_EMAIL || '').trim().toLowerCase();
    const callerEmail = (context.auth?.token?.email || '').toLowerCase();
    const isAuthorizedCaller = Boolean(OWNER_EMAIL && callerEmail === OWNER_EMAIL) ||
                               Boolean(ADMIN_EMAIL && callerEmail === ADMIN_EMAIL) ||
                               context.auth?.token?.isSuperAdmin === true ||
                               context.auth?.token?.admin === true ||
                               safeEqualSecret(data?.secret, SUPER_ADMIN_SECRET);

    if (!isAuthorizedCaller) {
        throw new functions.https.HttpsError('permission-denied', 'Unauthorized to setup initial admin claims');
    }

    if (!OWNER_EMAIL && !ADMIN_EMAIL) {
        throw new functions.https.HttpsError('failed-precondition', 'OWNER_EMAIL or ADMIN_EMAIL must be configured in environment');
    }

    const targets = [
        OWNER_EMAIL ? {
            email: OWNER_EMAIL,
            role: 'owner',
            claims: {
                admin: true,
                isAdmin: true,
                isOwner: true,
                isSuperAdmin: true,
                role: 'owner'
            }
        } : null,
        ADMIN_EMAIL ? {
            email: ADMIN_EMAIL,
            role: 'admin',
            claims: {
                admin: true,
                isAdmin: true,
                isOwner: false,
                isSuperAdmin: false,
                role: 'admin'
            }
        } : null
    ].filter(Boolean);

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
    const email = typeof data?.email === 'string' ? data.email : '';
    const password = typeof data?.password === 'string' ? data.password : '';
    const ip = context.rawRequest?.ip || 'unknown';
    
    if (!email.trim() || !password) {
        throw new functions.https.HttpsError('invalid-argument', 'Email and password required');
    }
    
    const normalizedEmail = email.trim().toLowerCase();
    const pairKey = crypto.createHash('sha256').update(`${ip}_${normalizedEmail}`).digest('hex').slice(0, 24);
    const ipKey = ip !== 'unknown' ? crypto.createHash('sha256').update(ip).digest('hex').slice(0, 24) : null;

    // Rate limiting ذري بالمعاملات: 5 محاولات في 15 دقيقة لكل (IP + بريد) لمنع القفل الجماعي أو التخمين
    const attemptRef = db.collection('security').doc(`login_${pairKey}`);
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
        if (ipKey) {
            const ipRef = db.collection('security').doc(`login_ip_${ipKey}`);
            const ipDoc = await tx.get(ipRef);
            const ipExisting = ipDoc.data() || { count: 0, firstAttempt: nowMs };
            const ipExpired = (nowMs - (ipExisting.firstAttempt || 0)) > 15 * 60 * 1000;
            const ipCount = ipExpired ? 0 : (ipExisting.count || 0);
            const ipFirst = ipExpired ? nowMs : (ipExisting.firstAttempt || nowMs);
            if (ipCount >= 20) {
                const remainingMs = 15 * 60 * 1000 - (nowMs - ipFirst);
                return { blocked: true, remainingMin: Math.max(1, Math.ceil(remainingMs / 60000)) };
            }
            tx.set(ipRef, { count: ipCount + 1, firstAttempt: ipFirst, lastAttemptAt: nowMs }, { merge: true });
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
        
        // إعادة تعيين العداد عند النجاح (بما في ذلك عداد الـ IP لتفادي حجب شبكات CGNAT المشتركة في اليمن)
        await attemptRef.delete();
        if (ipKey) {
            const ipRef = db.collection('security').doc(`login_ip_${ipKey}`);
            await db.runTransaction(async (tx) => {
                const snap = await tx.get(ipRef);
                if (!snap.exists) return;
                const count = Number(snap.data()?.count || 0);
                if (count <= 1) {
                    tx.delete(ipRef);
                } else {
                    tx.set(ipRef, { count: count - 1 }, { merge: true });
                }
            }).catch(() => {});
        }
        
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
            
            // 2. إرسال FCM للأدمن (مع تنظيف النصوص من المحارف التحكمية وأسطر التزوير)
            const sanitizeText = (val, fallback, maxLen) => {
                const cleaned = String(val ?? '')
                    .replace(/[\r\n\t\u0000-\u001F\u007F]+/g, ' ')
                    .trim()
                    .slice(0, maxLen);
                return cleaned || fallback;
            };
            const safePhone = sanitizeText(phone, '', 20);
            const safeName = sanitizeText(name, 'مستخدم', 120);
            const safeAccountType = sanitizeText(accountType, 'حساب', 40);
            const safeBody = `${safeAccountType} - ${safeName} (${safePhone || 'غير محدد'})`;

            const message = {
                tokens: adminTokens,
                notification: {
                    title: '🔑 طلب استعادة كلمة مرور',
                    body: safeBody
                },
                data: {
                    type: 'PASSWORD_RECOVERY',
                    requestId: requestId,
                    phone: safePhone,
                    name: safeName,
                    accountType: safeAccountType,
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
                body: safeBody,
                type: 'PASSWORD_RECOVERY',
                requestId: requestId,
                phone: safePhone,
                userName: safeName,
                accountType: safeAccountType,
                createdAt: admin.firestore.FieldValue.serverTimestamp(),
                read: false,
                priority: 'HIGH',
                requiresAction: true,
                actions: ['APPROVE', 'REJECT']
            });
            
            // 5. Audit log
            await db.collection('audit_logs').add({
                action: 'PASSWORD_RECOVERY_REQUESTED',
                actorPhone: safePhone,
                accountType: safeAccountType,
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
                        ['admin', 'owner', 'super_admin'].includes(role)) {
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
        const projectId = getProjectId();
        const [version] = await secretManager.accessSecretVersion({
            name: `projects/${projectId}/secrets/${secretName}/versions/latest`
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
        const projectId = getProjectId();
        // محاولة الحصول على السر الموجود
        try {
            await secretManager.getSecret({
                name: `projects/${projectId}/secrets/${secretName}`
            });
            // موجود — نضيف نسخة جديدة
        } catch (e) {
            // غير موجود — ننشئه
            await secretManager.createSecret({
                parent: `projects/${projectId}`,
                secretId: secretName,
                secret: {
                    replication: { automatic: {} }
                }
            });
        }
        
        // إضافة نسخة جديدة بصيغة UTF-8 متطابقة تماماً مع getApiKey
        await secretManager.addSecretVersion({
            parent: `projects/${projectId}/secrets/${secretName}`,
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
        const participantUids = Array.isArray(channelData.participantUids) ? channelData.participantUids : [];
        const ownerId = channelData.ownerId || '';
        const tokenEmail = String(context.auth.token?.email || '').toLowerCase();
        const emailLocal = /^[^@]+@yemen-services\.app$/.test(tokenEmail)
            ? tokenEmail.split('@')[0].replace(/^user_/, '').replace(/^usr_/, '')
            : '';
        const normalizePhone = (v) => String(v || '').replace(/[^\d+]/g, '').replace(/^(\+?00967|\+?967|0)/, '');
        const normalizedLocal = emailLocal ? normalizePhone(emailLocal) : '';
        const matchesParticipantByPhone = normalizedLocal.length >= 7 &&
            participants.some((p) => normalizePhone(p) === normalizedLocal);
        const isAuthorizedParticipant =
            participants.includes(currentUid) ||
            participantUids.includes(currentUid) ||
            ownerId === currentUid ||
            (ownerId && normalizedLocal.length >= 7 && normalizePhone(ownerId) === normalizedLocal) ||
            matchesParticipantByPhone;
        if (!isStaff && !isAuthorizedParticipant) {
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
async function collectApprovedRatingsFromCollection(collectionName, targetId, seenMap) {
    let lastDoc = null;
    const PAGE_SIZE = 500;
    const MAX_PAGES = 4; // cap at 2,000 docs per collection to prevent runaway reads
    for (let page = 0; page < MAX_PAGES; page++) {
        let query = db.collection(collectionName)
            .where('targetId', '==', targetId)
            .limit(PAGE_SIZE);
        if (lastDoc) {
            query = query.startAfter(lastDoc);
        }
        const snap = await query.get();
        if (snap.empty) break;
        snap.docs.forEach(doc => {
            const d = doc.data() || {};
            if (d.isApproved !== false && typeof d.rating === 'number' && Number.isFinite(d.rating) && d.rating >= 1 && d.rating <= 5) {
                const dedupKey = doc.id || `${collectionName}_${seenMap.size}`;
                if (!seenMap.has(dedupKey)) {
                    seenMap.set(dedupKey, d.rating);
                }
            }
        });
        if (snap.size < PAGE_SIZE) break;
        lastDoc = snap.docs[snap.docs.length - 1];
    }
}

async function recalculateEntityRating(targetId, targetTypeRaw) {
    const cleanId = (targetId || '').trim();
    if (!cleanId) return;

    const seenRatings = new Map();
    await collectApprovedRatingsFromCollection('ratings', cleanId, seenRatings);
    await collectApprovedRatingsFromCollection('reviews', cleanId, seenRatings);

    const approvedRatings = Array.from(seenRatings.values());
    const count = approvedRatings.length;
    const avg = count > 0
        ? Math.round((approvedRatings.reduce((acc, v) => acc + v, 0) / count) * 10) / 10
        : 0;

    const t = (targetTypeRaw || 'PROVIDER').toUpperCase();
    const collectionName = (t === 'STORE' || t === 'RESTAURANT' || t === 'MEDICAL')
        ? 'stores'
        : (t === 'PROPERTY' ? 'properties' : (t === 'MALL' ? 'malls' : 'providers'));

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

function isAnonymousAuth(context) {
    return !context.auth || context.auth.token?.firebase?.sign_in_provider === 'anonymous';
}

function roundCurrency(value, currency) {
    return currency === 'YER' ? Math.round(value) : Math.round(value * 100) / 100;
}

function verifySinglePinCandidate(rawPin, storedValue) {
    if (!rawPin || !storedValue || typeof storedValue !== 'string') return false;
    const cleanInput = rawPin.trim();
    const cleanStored = storedValue.trim();
    if (!cleanInput || !cleanStored) return false;

    // 1. Legacy 64-char SHA-256 hex
    if (/^[0-9a-fA-F]{64}$/.test(cleanStored)) {
        const candidateHex = crypto.createHash('sha256').update(cleanInput, 'utf8').digest('hex');
        return crypto.timingSafeEqual(
            Buffer.from(candidateHex, 'utf8'),
            Buffer.from(cleanStored.toLowerCase(), 'utf8')
        );
    }

    // 2. Android SecureHasher PBKDF2WithHmacSHA256 format: saltBase64:hashBase64 (10000 or 12000 iters, 32 bytes)
    if (cleanStored.includes(':')) {
        const parts = cleanStored.split(':');
        if (parts.length !== 2 || !parts[0] || !parts[1]) return false;
        try {
            const salt = Buffer.from(parts[0], 'base64');
            const expected = Buffer.from(parts[1], 'base64');
            if (salt.length < 8 || expected.length < 16) return false;
            for (const iterations of [10000, 12000]) {
                const derived = crypto.pbkdf2Sync(cleanInput, salt, iterations, expected.length, 'sha256');
                if (crypto.timingSafeEqual(derived, expected)) {
                    return true;
                }
            }
        } catch (_) {
            return false;
        }
    }
    return false;
}

function verifyBookingPin(pinInput, bookingData) {
    const hasConfiguredPin = Boolean(bookingData?.pinHash || bookingData?.pinCode);
    if (!hasConfiguredPin) return false;
    if (!pinInput || typeof pinInput !== 'string' || !pinInput.trim()) return false;
    return verifySinglePinCandidate(pinInput, bookingData.pinHash) ||
        verifySinglePinCandidate(pinInput, bookingData.pinCode);
}

/**
 * 💰 12. معالجة المعاملات المالية للمحفظة ذرياً على الخادم
 */
exports.processWalletTransaction = functions.https.onCall(async (data, context) => {
    if (isAnonymousAuth(context)) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول بحساب موثق لإجراء المعاملة المالية.');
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
    if (!walletId || walletId.includes('/') || walletId.length > 128) {
        throw new functions.https.HttpsError('invalid-argument', 'معرّف المحفظة غير صالح.');
    }

    const rawWalletOwner = walletId.replace(/^wallet_/, '');
    const normWalletOwner = rawWalletOwner.replace(/^(\+?00967|\+?967|0)/, '');
    const emailMatchesWallet = !!tokenEmail && (
        tokenEmail === `${rawWalletOwner}@yemen-services.app` ||
        tokenEmail === `user_${rawWalletOwner}@yemen-services.app` ||
        tokenEmail === `usr_${rawWalletOwner}@yemen-services.app` ||
        (normWalletOwner.length >= 7 && (
            tokenEmail === `${normWalletOwner}@yemen-services.app` ||
            tokenEmail === `user_${normWalletOwner}@yemen-services.app` ||
            tokenEmail === `usr_${normWalletOwner}@yemen-services.app`
        ))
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
        const allowedWalletTypes = ['USER', 'PROVIDER', 'STORE', 'RESTAURANT', 'MEDICAL', 'PROPERTY', 'ADMIN'];
        const requestedType = String(data?.type || 'USER').toUpperCase().trim();
        const safeWalletType = allowedWalletTypes.includes(requestedType) ? requestedType : 'USER';
        const newWallet = {
            id: walletId,
            userId: rawWalletOwner || uid,
            type: safeWalletType,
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
        if (walletSnap.exists) {
            await walletRef.update({
                status: nextStatus,
                freezeReason: action === 'FREEZE' ? note : '',
                updatedAt: now
            });
        } else {
            await walletRef.set({
                id: walletId,
                userId: rawWalletOwner,
                balanceYer: 0,
                balanceUsd: 0,
                balanceSar: 0,
                balance: 0,
                status: nextStatus,
                freezeReason: action === 'FREEZE' ? note : '',
                createdAt: now,
                updatedAt: now
            }, { merge: true });
        }
        return {
            success: true,
            walletId,
            status: nextStatus
        };
    }

    if (!['YER', 'USD', 'SAR'].includes(currency)) {
        throw new functions.https.HttpsError('invalid-argument', 'العملة غير مدعومة.');
    }
    if (!Number.isFinite(amount) || amount <= 0 || amount > 100000000) {
        throw new functions.https.HttpsError('invalid-argument', 'المبلغ غير صالح أو يتجاوز الحد الأقصى المسموح به.');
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
        if (!walletSnap.exists && (action === 'WITHDRAW' || action === 'TRANSFER')) {
            throw new functions.https.HttpsError('not-found', 'المحفظة غير موجودة.');
        }

        const walletData = walletSnap.exists ? (walletSnap.data() || {}) : {
            id: walletId,
            userId: rawWalletOwner || uid,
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
        if (action === 'DEPOSIT') newBal = roundCurrency(currentBal + amount, currency);
        else if (action === 'WITHDRAW' || action === 'TRANSFER') newBal = roundCurrency(currentBal - amount, currency);
        else throw new functions.https.HttpsError('invalid-argument', 'نوع المعاملة غير مدعوم.');

        if (action === 'TRANSFER') {
            if (!targetWalletId || targetWalletId === walletId || targetWalletId.includes('/') || targetWalletId.length > 128) {
                throw new functions.https.HttpsError('invalid-argument', 'محفظة المستلم غير صالحة.');
            }
            const targetRef = db.collection('wallets').doc(targetWalletId);
            const targetSnap = await tx.get(targetRef);
            if (!targetSnap.exists) {
                throw new functions.https.HttpsError('not-found', 'محفظة المستلم غير موجودة. يرجى التأكد من رقم المحفظة قبل التحويل.');
            }
            const targetData = targetSnap.data() || {};
            if (targetData.status === 'FROZEN') {
                throw new functions.https.HttpsError('failed-precondition', 'محفظة المستلم مجمدة حالياً.');
            }
            const nextTargetBal = roundCurrency(Number(targetData[fieldName] || 0) + amount, currency);
            const targetPatch = { [fieldName]: nextTargetBal, updatedAt: now };
            if (currency === 'YER') targetPatch.balance = nextTargetBal;
            tx.update(targetRef, targetPatch);
        }

        if (walletSnap.exists) {
            const patch = { [fieldName]: newBal, updatedAt: now };
            if (currency === 'YER') patch.balance = newBal;
            tx.update(walletRef, patch);
        } else {
            const initWallet = {
                id: walletId,
                userId: rawWalletOwner || uid,
                balanceYer: 0,
                balanceUsd: 0,
                balanceSar: 0,
                balance: currency === 'YER' ? newBal : 0,
                status: 'ACTIVE',
                createdAt: now,
                updatedAt: now,
                [fieldName]: newBal
            };
            tx.set(walletRef, initWallet, { merge: true });
        }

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
    if (isAnonymousAuth(context)) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول بحساب موثق لتحديث حالة الدفع.');
    }

    const uid = context.auth.uid;
    const token = context.auth.token || {};
    const isStaff = token.admin === true || token.isAdmin === true || token.isOwner === true ||
        token.isSuperAdmin === true || ['admin', 'owner', 'super_admin', 'supervisor'].includes((token.role || '').toLowerCase());

    const transactionId = String(data?.transactionId || '').trim();
    const action = String(data?.action || '').toUpperCase().trim();
    const confirmationCode = String(data?.confirmationCode || '').trim();
    const refundedAmount = Number(data?.refundedAmount || 0);

    if (!transactionId || transactionId.includes('/')) {
        throw new functions.https.HttpsError('invalid-argument', 'رقم المعاملة المالية مطلوب.');
    }
    if (!['CONFIRM', 'CANCEL', 'REFUND'].includes(action)) {
        throw new functions.https.HttpsError('invalid-argument', 'الإجراء غير مدعوم.');
    }

    const txRef = db.collection('payment_transactions').doc(transactionId);
    const now = Date.now();

    const finalStatus = await db.runTransaction(async (tx) => {
        const txSnap = await tx.get(txRef);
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

        const updateData = { updatedAt: now, updatedBy: uid };
        if (action === 'CONFIRM') {
            updateData.status = 'CONFIRMED';
            updateData.confirmationCode = confirmationCode || `CONF-${now.toString(36).toUpperCase()}`;
            updateData.confirmedAt = now;
        } else if (action === 'CANCEL') {
            if (['CONFIRMED', 'REFUNDED'].includes(String(existing.status || '').toUpperCase())) {
                throw new functions.https.HttpsError('failed-precondition', 'لا يمكن إلغاء معاملة مؤكدة أو مستردة.');
            }
            updateData.status = 'CANCELLED';
            updateData.cancelledAt = now;
        } else if (action === 'REFUND') {
            if (String(existing.status || '').toUpperCase() === 'REFUNDED') {
                throw new functions.https.HttpsError('failed-precondition', 'تم استرداد هذه المعاملة مسبقاً.');
            }
            const origAmount = Number(existing.amount);
            const alreadyRefunded = Number(existing.refundedAmount || 0);
            if (
                !Number.isFinite(origAmount) ||
                origAmount <= 0 ||
                !Number.isFinite(alreadyRefunded) ||
                alreadyRefunded < 0 ||
                !Number.isFinite(refundedAmount) ||
                refundedAmount <= 0 ||
                (alreadyRefunded + refundedAmount) > origAmount
            ) {
                throw new functions.https.HttpsError('invalid-argument', 'مبلغ الاسترداد غير صالح أو يتجاوز أصل المعاملة.');
            }
            const totalRefunded = alreadyRefunded + refundedAmount;
            updateData.status = totalRefunded >= origAmount ? 'REFUNDED' : 'PARTIAL_REFUND';
            updateData.refundedAmount = totalRefunded;
            updateData.refundedAt = now;

            // إرجاع المبلغ تلقائياً للمحفظة إذا كانت عملية الدفع قد تمت عبر المحفظة
            const targetWalletId = String(existing.walletId || (existingOwner ? `wallet_${existingOwner}` : '')).trim();
            if (targetWalletId && (String(existing.paymentMethod || '').toUpperCase().includes('WALLET') || existing.walletId)) {
                const walletRef = db.collection('wallets').doc(targetWalletId);
                const wSnap = await tx.get(walletRef);
                if (!wSnap.exists) {
                    throw new functions.https.HttpsError('failed-precondition', 'محفظة العميل غير موجودة لإتمام الاسترداد المالي.');
                }
                if (wSnap.exists) {
                    const wData = wSnap.data() || {};
                    const currency = String(existing.currency || 'YER').toUpperCase();
                    const fieldName = currency === 'USD' ? 'balanceUsd' : (currency === 'SAR' ? 'balanceSar' : 'balanceYer');
                    const nextBal = roundCurrency(Number(wData[fieldName] || 0) + refundedAmount, currency);
                    const patch = { [fieldName]: nextBal, updatedAt: now };
                    if (currency === 'YER') patch.balance = nextBal;
                    tx.update(walletRef, patch);

                    const refundTxId = `REF-${now}-${crypto.randomBytes(3).toString('hex').toUpperCase()}`;
                    tx.set(db.collection('wallet_transactions').doc(refundTxId), {
                        id: refundTxId,
                        walletId: targetWalletId,
                        userId: wData.userId || existingOwner,
                        type: 'REFUND',
                        amount: refundedAmount,
                        balanceAfter: nextBal,
                        currency,
                        note: `استرداد معاملة #${transactionId}`,
                        status: 'COMPLETED',
                        timestamp: now,
                        createdAt: now
                    });
                }
            }
        }

        tx.set(txRef, updateData, { merge: true });
        return updateData.status;
    });

    return { success: true, transactionId, status: finalStatus };
});

/**
 * 📅 13. إدارة الحجوزات بأمان على الخادم (قاعدة الـ 8 ساعات + انتقالات الحالة + رمز الأمان PBKDF2/SHA-256)
 */
exports.manageBookingAction = functions.https.onCall(async (data, context) => {
    if (isAnonymousAuth(context)) {
        throw new functions.https.HttpsError('unauthenticated', 'يجب تسجيل الدخول بحساب موثق لإدارة الحجز.');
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
    const newDate = String(data?.newDate || data?.date || '').trim();
    const newTime = String(data?.newTime || data?.time || '').trim();

    if (!bookingId || bookingId.includes('/') || !['CANCEL', 'UPDATE_STATUS', 'RESCHEDULE'].includes(action)) {
        throw new functions.https.HttpsError('invalid-argument', 'بيانات إجراء الحجز غير مكتملة.');
    }

    const bookingRef = db.collection('bookings').doc(bookingId);
    const bookingSnap = await bookingRef.get();
    if (!bookingSnap.exists) {
        throw new functions.https.HttpsError('not-found', 'الحجز غير موجود.');
    }
    const existing = bookingSnap.data() || {};

    const matchesEmail = (val) => {
        if (!val || !tokenEmail) return false;
        const s = String(val);
        const norm = s.replace(/^(\+?00967|\+?967|0)/, '');
        return tokenEmail === `${s}@yemen-services.app` ||
            tokenEmail === `user_${s}@yemen-services.app` ||
            tokenEmail === `usr_${s}@yemen-services.app` ||
            (norm.length >= 7 && (
                tokenEmail === `${norm}@yemen-services.app` ||
                tokenEmail === `user_${norm}@yemen-services.app` ||
                tokenEmail === `usr_${norm}@yemen-services.app`
            ));
    };
    const isClient = existing.clientId === uid ||
        existing.userId === uid ||
        matchesEmail(existing.clientId) ||
        matchesEmail(existing.customerPhone);
    const isProvider = existing.providerId === uid ||
        existing.storeId === uid ||
        existing.ownerId === uid ||
        matchesEmail(existing.providerId) ||
        matchesEmail(existing.storeId) ||
        matchesEmail(existing.providerPhone);

    if (!isStaff && !isClient && !isProvider) {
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
            if (!isProvider && !verifyBookingPin(pinInput, existing)) {
                throw new functions.https.HttpsError('permission-denied', 'رمز الأمان غير صحيح أو مفقود.');
            }
        }
        await bookingRef.set({
            status: 'CANCELLED',
            cancellationReason: reason,
            cancelledBy: isStaff ? 'ADMIN' : (isProvider ? 'PROVIDER' : 'USER'),
            cancelledAt: now,
            updatedAt: now
        }, { merge: true });
        return { success: true, bookingId, status: 'CANCELLED' };
    }

    if (action === 'RESCHEDULE') {
        if (!newDate || !newTime) {
            throw new functions.https.HttpsError('invalid-argument', 'التاريخ والوقت الجديدان مطلوبان.');
        }
        if (['IN_PROGRESS', 'COMPLETED', 'PAID', 'CLOSED', 'CANCELLED', 'REJECTED'].includes(currStatus)) {
            throw new functions.https.HttpsError('failed-precondition', 'لا يمكن إعادة جدولة حجز منتهٍ أو قيد التنفيذ.');
        }
        if (!isStaff) {
            if (existing.isLocked === true || (scheduledAt > 0 && (scheduledAt - now) <= EIGHT_HOURS_MS)) {
                throw new functions.https.HttpsError('failed-precondition', 'تعديل الموعد غير متاح قبل الموعد بأقل من 8 ساعات.');
            }
            if (!isProvider && !verifyBookingPin(pinInput, existing)) {
                throw new functions.https.HttpsError('permission-denied', 'رمز الأمان غير صحيح أو مفقود.');
            }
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

    // UPDATE_STATUS: متاح فقط للإدارة أو مزود الخدمة المالك للكيان
    if (!isStaff && !isProvider) {
        throw new functions.https.HttpsError('permission-denied', 'تغيير حالة الحجز متاح لمزود الخدمة أو الإدارة فقط.');
    }

    const targetStatus = normalizeStatus(newStatusInput);
    const validTargets = allowedTransitions[currStatus] || [];
    if (!isStaff && currStatus !== targetStatus && !validTargets.includes(targetStatus)) {
        throw new functions.https.HttpsError('failed-precondition', `انتقال غير مسموح من ${currStatus} إلى ${targetStatus}.`);
    }

    const statusUpdate = {
        status: targetStatus,
        notes: reason ? reason : (existing.notes || ''),
        updatedAt: now
    };
    if (targetStatus === 'COMPLETED' && !existing.completedAt) {
        statusUpdate.completedAt = now;
    }

    await bookingRef.set(statusUpdate, { merge: true });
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

/**
 * 🥈 15. الطبقة 2: توليد الحزم التجميعية catalogs/{bundleId} لتخفيض قراءات التشغيل البارد (1 قراءة لـ ~1000 مستند)
 */
const BUNDLE_COLLECTIONS = ['categories', 'cities', 'providers', 'stores', 'properties', 'banners', 'products'];

const MAX_BUNDLE_CHUNK_BYTES = 450 * 1024; // ~450 KB UTF-8 safe margin below Firestore 1 MiB limit

async function buildCatalogBundleForCollection(colName) {
    const snap = await db.collection(colName).limit(1000).get();
    const items = snap.docs.map(doc => ({ id: doc.id, ...doc.data() }));
    const now = Date.now();
    const bundleRef = db.collection('catalogs').doc(colName);
    const fullPayload = JSON.stringify(items);

    if (Buffer.byteLength(fullPayload, 'utf8') <= MAX_BUNDLE_CHUNK_BYTES) {
        await bundleRef.set({
            collection: colName,
            count: items.length,
            chunkCount: 1,
            payloadJson: fullPayload,
            updatedAt: now
        });
        return { collection: colName, count: items.length, chunkCount: 1 };
    }

    // تقسيم الحزمة إلى أجزاء لا يتجاوز كل منها 450KB لتفادي تجاوز حد مستند Firestore (1 MiB)
    const chunks = [];
    let current = [];
    let currentBytes = 2; // []
    for (const item of items) {
        const serialized = JSON.stringify(item);
        const itemBytes = Buffer.byteLength(serialized, 'utf8') + (current.length > 0 ? 1 : 0);
        if (current.length > 0 && (currentBytes + itemBytes) > MAX_BUNDLE_CHUNK_BYTES) {
            chunks.push(current);
            current = [item];
            currentBytes = 2 + Buffer.byteLength(serialized, 'utf8');
        } else {
            current.push(item);
            currentBytes += itemBytes;
        }
    }
    if (current.length > 0) chunks.push(current);

    const chunksCol = bundleRef.collection('chunks');
    const existingChunks = await chunksCol.get();
    const batch = db.batch();
    chunks.forEach((chunkItems, idx) => {
        batch.set(chunksCol.doc(String(idx)), {
            index: idx,
            count: chunkItems.length,
            payloadJson: JSON.stringify(chunkItems),
            updatedAt: now
        });
    });
    existingChunks.docs.forEach(d => {
        const idx = Number(d.id);
        if (!Number.isInteger(idx) || idx < 0 || idx >= chunks.length) {
            batch.delete(d.ref);
        }
    });
    batch.set(bundleRef, {
        collection: colName,
        count: items.length,
        chunkCount: chunks.length,
        payloadJson: '',
        updatedAt: now
    });
    await batch.commit();
    return { collection: colName, count: items.length, chunkCount: chunks.length };
}

exports.generateCatalogs = functions.pubsub
    .schedule('every 6 hours')
    .onRun(async () => {
        for (const colName of BUNDLE_COLLECTIONS) {
            await buildCatalogBundleForCollection(colName);
        }
        return null;
    });

exports.rebuildCatalogBundles = functions.https.onCall(async (data, context) => {
    const claims = context.auth?.token || {};
    const isStaff = claims.isOwner === true || claims.isSuperAdmin === true || claims.isAdmin === true || claims.admin === true ||
        ['owner', 'admin', 'super_admin', 'OWNER', 'ADMIN', 'SUPER_ADMIN', 'MAIN_ADMIN'].includes(claims.role);
    if (!isStaff) {
        throw new functions.https.HttpsError('permission-denied', 'إعادة بناء الحزم متاح للإدارة فقط.');
    }
    const target = typeof data?.collection === 'string' && BUNDLE_COLLECTIONS.includes(data.collection)
        ? [data.collection]
        : BUNDLE_COLLECTIONS;
    const results = [];
    for (const colName of target) {
        results.push(await buildCatalogBundleForCollection(colName));
    }
    return { success: true, bundles: results };
});

/**
 * 🥉 16. الطبقة 3: تصدير كتالوج المنتجات مضغوطاً بـ Gzip إلى CDN / Cloud Storage
 */
const zlib = require('zlib');

async function exportProductsBundleGzip() {
    const snap = await db.collection('products').where('isDeleted', '==', false).limit(2000).get();
    const products = snap.docs.map(doc => ({ id: doc.id, ...doc.data() }));
    const gzipped = zlib.gzipSync(Buffer.from(JSON.stringify(products), 'utf8'));
    const webhookUrl = process.env.R2_UPLOAD_ENDPOINT || process.env.CDN_WEBHOOK_URL || '';
    if (webhookUrl) {
        const cdnToken = process.env.CDN_UPLOAD_TOKEN || process.env.R2_UPLOAD_TOKEN || '';
        const headers = {
            'Content-Type': 'application/json',
            'Content-Encoding': 'gzip',
            'Cache-Control': 'public, max-age=300'
        };
        if (cdnToken) {
            headers['Authorization'] = `Bearer ${cdnToken}`;
        }
        const resp = await fetchWithTimeout(webhookUrl, {
            method: 'PUT',
            headers,
            body: gzipped
        }, 12000);
        if (!resp || !resp.ok) {
            throw new Error(`CDN upload failed with status ${resp ? resp.status : 'unknown'}`);
        }
        return { exported: products.length, destination: 'external_cdn', bytes: gzipped.length };
    }
    const bucket = admin.storage().bucket();
    const file = bucket.file('cdn/products.json.gz');
    await file.save(gzipped, {
        metadata: {
            contentType: 'application/json',
            contentEncoding: 'gzip',
            cacheControl: 'public, max-age=300'
        }
    });
    return { exported: products.length, destination: 'firebase_storage', bytes: gzipped.length };
}

exports.exportProductsToR2 = functions.pubsub
    .schedule('every 24 hours')
    .onRun(async () => {
        try {
            await exportProductsBundleGzip();
        } catch (err) {
            console.warn('exportProductsToR2 skipped:', err.message);
        }
        return null;
    });

exports.triggerProductsCdnExport = functions.https.onCall(async (_, context) => {
    const claims = context.auth?.token || {};
    const isStaff = claims.isOwner === true || claims.isSuperAdmin === true || claims.isAdmin === true || claims.admin === true;
    if (!isStaff) {
        throw new functions.https.HttpsError('permission-denied', 'التصدير متاح للإدارة فقط.');
    }
    return await exportProductsBundleGzip();
});

/**
 * 🏅 17. الطبقة 5.2: تجميع الإحصائيات الدورية في agg_stats/global (قراءة واحدة بدلاً من مسح كامل المجموعات)
 */
async function computeAndSaveAggregatedStats() {
    const [bookingsCount, ordersCount, instantCount, providersCount, storesCount, usersCount] = await Promise.all([
        db.collection('bookings').count().get(),
        db.collection('orders').count().get(),
        db.collection('instant_requests').count().get(),
        db.collection('providers').count().get(),
        db.collection('stores').count().get(),
        db.collection('users').count().get()
    ]);
    const payload = {
        totalBookings: bookingsCount.data().count || 0,
        totalOrders: ordersCount.data().count || 0,
        totalInstantRequests: instantCount.data().count || 0,
        totalProviders: providersCount.data().count || 0,
        totalStores: storesCount.data().count || 0,
        totalUsers: usersCount.data().count || 0,
        updatedAt: Date.now()
    };
    await db.collection('agg_stats').doc('global').set(payload, { merge: true });
    return payload;
}

exports.recomputeAggregatedStats = functions.pubsub
    .schedule('every 6 hours')
    .onRun(async () => {
        await computeAndSaveAggregatedStats();
        return null;
    });

exports.refreshAggregatedStats = functions.https.onCall(async (_, context) => {
    const claims = context.auth?.token || {};
    const isStaff = claims.isOwner === true || claims.isSuperAdmin === true || claims.isAdmin === true || claims.admin === true;
    if (!isStaff) {
        throw new functions.https.HttpsError('permission-denied', 'تحديث الإحصائيات متاح للإدارة فقط.');
    }
    return await computeAndSaveAggregatedStats();
});
