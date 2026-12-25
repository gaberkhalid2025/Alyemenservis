package com.example.ui.helpers

import android.content.Context
import com.example.ui.*
import com.example.data.NotificationEntity
import com.example.data.PendingProviderEntity
import com.example.data.StoreEntity
import com.example.data.PropertyEntity
import com.example.data.JobEntity
import com.example.data.models.JoinRequestEntity
import com.example.utils.FirebaseStorageUploader
import com.example.utils.SecurityCryptoUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Helper class for handling provider/store/property/job join requests and registrations.
 */
class RegistrationHelper(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val preferenceHelper: AppPreferenceHelper
) {

    suspend fun uploadImageStringOrUri(
        context: Context,
        input: String,
        storagePath: String,
        maxSizeBytes: Long
    ): String {
        if (input.isBlank()) return ""
        if (input.startsWith("http://", ignoreCase = true)) return "https://" + input.substring(7)
        if (input.startsWith("https://", ignoreCase = true)) return input
        return try {
            if (input.startsWith("content://") || input.startsWith("file://")) {
                val uri = android.net.Uri.parse(input)
                val uploadedUrl = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.uploadImageUri(
                        context, uri, storagePath, maxDimension = 800, maxSizeBytes = maxSizeBytes
                    ).getOrNull()
                }
                if (!uploadedUrl.isNullOrBlank()) {
                    uploadedUrl
                } else {
                    val compressed = kotlinx.coroutines.withTimeoutOrNull(4_000L) {
                        FirebaseStorageUploader.compressImageToBytes(context, uri, maxDimension = 320, maxSizeBytes = 35 * 1024L)
                    }
                    if (compressed != null) {
                        "data:image/webp;base64," + android.util.Base64.encodeToString(compressed, android.util.Base64.NO_WRAP)
                    } else ""
                }
            } else {
                kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    FirebaseStorageUploader.resolveBase64ToStorageUrl(input, storagePath, maxDimension = 800, maxSizeBytes = maxSizeBytes)
                }.orEmpty()
            }
        } catch (e: Exception) {
            android.util.Log.w("RegistrationHelper", "Image upload failed: ${e.message}")
            ""
        }
    }

    fun submitJoinForm(
        context: Context,
        scope: CoroutineScope,
        name: String,
        phone: String,
        catId: String,
        area: String,
        neighborhood: String,
        photoPath: String,
        idCardPath: String,
        gpsCoords: String,
        workPhotos: List<String> = emptyList(),
        customCategoryName: String = "",
        password: String = "",
        productAttachmentsJson: String = "",
        checkDuplicate: (String) -> String?,
        logAdminActivity: (String) -> Unit,
        triggerNotification: (String) -> Unit,
        addApplicantNotification: (String, String, String, String) -> Unit,
        onPendingAdded: (PendingProviderEntity) -> Unit,
        onStoreAdded: (StoreEntity) -> Unit,
        onPropertyAdded: (PropertyEntity) -> Unit,
        onJobAdded: (JobEntity) -> Unit,
        onClientAdded: (Map<String, Any>) -> Unit,
        onJoinRequestPhoneUpdated: (String) -> Unit,
        onNavigateToScreen: (String) -> Unit,
        onSubmissionResult: ((Boolean) -> Unit)? = null
    ) {
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone)
        val duplicateType = checkDuplicate(cleanPhone)
        if (duplicateType != null) {
            triggerNotification("❌ عذراً! رقم الهاتف ($phone) مسجل بالفعل كـ ($duplicateType). لا يُسمح بتكرار الحسابات.")
            logAdminActivity("محاولة تسجيل فني مكرر محجوبة لرقم: $cleanPhone - نوع التكرار: $duplicateType")
            onSubmissionResult?.invoke(false)
            return
        }

        scope.launch {
            try {
                // Background check in join_requests (allowing re-application after REJECTED/CANCELLED)
                val hasActiveJoinReq = kotlinx.coroutines.withTimeoutOrNull(5_000L) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val qs = db.collection("join_requests").whereEqualTo("phone", cleanPhone).get().await()
                        qs.documents.any {
                            val st = (it.getString("status") ?: "PENDING").uppercase()
                            st !in listOf("REJECTED", "CANCELLED")
                        }
                    }
                } ?: false
                if (hasActiveJoinReq) {
                    triggerNotification("❌ يوجد طلب انضمام مسجل بالفعل قيد المراجعة أو مفعل لرقم الهاتف هذا")
                    onSubmissionResult?.invoke(false)
                    return@launch
                }
            } catch (e: Exception) {
                android.util.Log.w("RegistrationHelper", "Join request duplicate check skipped: ${e.message}")
            }

            try {
            var authErrorDetail = ""
            if (password.isNotEmpty()) {
                val valResult = SecurityCryptoUtils.validatePasswordPolicy(password)
                if (valResult.first) {
                    val authEmail = "user_$cleanPhone@yemen-services.app"
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                        val curEmail = auth.currentUser?.email.orEmpty()
                        if (curEmail.isNotBlank() && !curEmail.equals(authEmail, ignoreCase = true)) {
                            runCatching { auth.signOut() }
                        }
                        if (auth.currentUser == null || auth.currentUser?.isAnonymous == true ||
                            !auth.currentUser?.email.equals(authEmail, ignoreCase = true)
                        ) {
                            val createRes = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                                runCatching {
                                    auth.createUserWithEmailAndPassword(authEmail, password.trim()).await()
                                }
                            }
                            if (createRes == null) {
                                authErrorDetail = "انتهت مهلة الاتصال بخادم التحقق. تحقق من الإنترنت وأعد المحاولة."
                            } else if (createRes.isFailure) {
                                val createErr = createRes.exceptionOrNull()
                                android.util.Log.w("RegistrationHelper", "createUser failed for $authEmail: ${createErr?.message}")
                                val signInRes = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                                    runCatching {
                                        auth.signInWithEmailAndPassword(authEmail, password.trim()).await()
                                    }
                                }
                                if (signInRes == null) {
                                    authErrorDetail = "انتهت مهلة الاتصال بخادم التحقق. تحقق من الإنترنت وأعد المحاولة."
                                } else if (signInRes.isFailure) {
                                    val signInErr = signInRes.exceptionOrNull()
                                    android.util.Log.w("RegistrationHelper", "signIn failed for $authEmail: ${signInErr?.message}")
                                    val rawMsg = (signInErr?.message ?: createErr?.message).orEmpty().lowercase()
                                    authErrorDetail = when {
                                        "password" in rawMsg || "credential" in rawMsg || "invalid" in rawMsg ->
                                            "هذا الرقم مسجل مسبقاً بكلمة مرور مختلفة."
                                        "network" in rawMsg || "resolve" in rawMsg || "timeout" in rawMsg ->
                                            "تعذر الاتصال بخادم التحقق. تحقق من الإنترنت وأعد المحاولة."
                                        "too many" in rawMsg ->
                                            "محاولات كثيرة متتالية. انتظر قليلاً ثم أعد المحاولة."
                                        else -> signInErr?.localizedMessage ?: createErr?.localizedMessage.orEmpty()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    authErrorDetail = valResult.second.orEmpty()
                }
            }

            triggerNotification("⏳ جاري ضغط الصور وحفظ الملفات في سحابة التخزين...")
            val finalSelfie = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                uploadImageStringOrUri(
                    context, photoPath,
                    FirebaseStorageUploader.getProviderProfilePath(cleanPhone),
                    maxSizeBytes = 150 * 1024L
                )
            }
            val finalIdCard = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                uploadImageStringOrUri(
                    context, idCardPath,
                    FirebaseStorageUploader.getProviderIdCardPath(cleanPhone),
                    maxSizeBytes = 150 * 1024L
                )
            }
            val finalWorkPhotos = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                workPhotos.mapIndexed { idx, p ->
                    uploadImageStringOrUri(
                        context, p,
                        FirebaseStorageUploader.getProviderWorkPhotoPath(cleanPhone, idx),
                        maxSizeBytes = 300 * 1024L
                    )
                }
            }
            val encSelfie = if (finalSelfie.isNotEmpty()) SecurityCryptoUtils.encrypt(finalSelfie) else ""
            val encIdCard = if (finalIdCard.isNotEmpty()) SecurityCryptoUtils.encrypt(finalIdCard) else ""
            val meta = resolveJoinRequestMeta(catId, customCategoryName)
            val requestType = meta.requestType
            val requestProfession = meta.requestProfession
            val requestDocId = cleanPhone
            val currentAuthUid = auth.currentUser?.takeIf { !it.isAnonymous }?.uid.orEmpty()
            if (currentAuthUid.isBlank()) {
                val detailSuffix = if (authErrorDetail.isNotBlank()) " ($authErrorDetail)" else ""
                triggerNotification("❌ تعذر توثيق جلسة الحساب لإرسال الطلب$detailSuffix")
                onSubmissionResult?.invoke(false)
                return@launch
            }
            val securedPasswordHash = if (password.isNotBlank()) com.example.utils.PasswordHasher.hash(password.trim()) else ""
            val coordParts = gpsCoords.split(",")
            val parsedLat = coordParts.getOrNull(0)?.trim()?.toDoubleOrNull() ?: 15.3694
            val parsedLng = coordParts.getOrNull(1)?.trim()?.toDoubleOrNull() ?: 44.1910

            val parsedJson = runCatching {
                if (productAttachmentsJson.trim().startsWith("{")) {
                    org.json.JSONObject(productAttachmentsJson)
                } else null
            }.getOrNull()
            val parsedDesc = parsedJson?.optString("description", "")?.trim().orEmpty()
            val parsedQual = parsedJson?.optString("qualification", "")?.trim().orEmpty()
            val parsedExp = parsedJson?.optString("experienceYears", "")?.trim().orEmpty()

            val newRequest = PendingProviderEntity(
                id = requestDocId,
                name = name,
                phone = cleanPhone,
                categoryId = catId,
                area = area,
                localNeighborhood = neighborhood,
                status = "PENDING",
                selfiePhotoBase64 = encSelfie,
                idPhotoBase64 = encIdCard,
                workPhotosBase64 = finalWorkPhotos,
                customCategoryName = customCategoryName,
                passwordHash = securedPasswordHash,
                productAttachmentsJson = productAttachmentsJson,
                profession = requestProfession,
                providerType = requestProfession,
                gpsCoords = gpsCoords,
                latitude = parsedLat,
                longitude = parsedLng,
                experienceYears = parsedExp,
                qualification = parsedQual,
                description = parsedDesc
            )

            val pendingDataMap = buildPendingProviderMap(
                requestDocId, currentAuthUid, name, cleanPhone, catId, area, neighborhood,
                gpsCoords, parsedLat, parsedLng, encSelfie, encIdCard, finalWorkPhotos,
                customCategoryName, securedPasswordHash, productAttachmentsJson,
                requestProfession, parsedExp, parsedQual, parsedDesc
            )
            val joinRequestMap = buildJoinRequestMap(
                requestDocId, currentAuthUid, requestType, name, cleanPhone, securedPasswordHash,
                area, neighborhood, gpsCoords, parsedLat, parsedLng, catId, customCategoryName,
                finalSelfie, finalIdCard, finalWorkPhotos, parsedExp, parsedQual, parsedDesc
            )
            var savedDocId = requestDocId
            var savedPending = newRequest
            suspend fun writeBothDocs(docId: String) {
                val pMap = pendingDataMap + ("id" to docId)
                val jMap = joinRequestMap + ("id" to docId)
                val wrote = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                    db.collection("pending_providers").document(docId).set(pMap).await()
                    db.collection("join_requests").document(docId).set(jMap).await()
                    true
                } ?: false
                if (!wrote) {
                    throw java.util.concurrent.TimeoutException("انتهت مهلة إرسال الطلب للخادم. تحقق من اتصال الإنترنت وأعد المحاولة.")
                }
            }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    writeBothDocs(savedDocId)
                } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                    if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        val retryDocId = "${cleanPhone}_${System.currentTimeMillis()}"
                        android.util.Log.w("RegistrationHelper", "Doc ID $savedDocId rejected (likely exists); retrying as $retryDocId")
                        writeBothDocs(retryDocId)
                        savedDocId = retryDocId
                        savedPending = newRequest.copy(id = retryDocId)
                    } else {
                        throw e
                    }
                }
            }

            val (adminNotifId, adminNotif) = buildAdminJoinNotification(
                meta, name, area, currentAuthUid, savedDocId
            )
            try {
                kotlinx.coroutines.withTimeoutOrNull(5_000L) {
                    db.collection("notifications").document(adminNotifId).set(adminNotif).await()
                }
            } catch (notifErr: Exception) {
                android.util.Log.w("RegistrationHelper", "Admin join notification failed: ${notifErr.message}")
            }

            onPendingAdded(savedPending)
            preferenceHelper.setJoinRequestPhone(context, cleanPhone)
            onJoinRequestPhoneUpdated(cleanPhone)

            val userEntityLabel = meta.userEntityLabel
            addApplicantNotification(
                "📨 تم استلام طلب انضمامك بنجاح",
                "مرحباً $name، تم استلام طلب تسجيلك كـ ($userEntityLabel) وجاري مراجعته والتحقق من البيانات من قِبل إدارة التطبيق. نسعد بانضمامك وسنبلغك بإشعار فور التفعيل والاعتماد!",
                "USER",
                cleanPhone
            )

            triggerNotification("📨 تم إرسال طلب انضمامك بنجاح، وهو قيد المراجعة لدى الإدارة")
            onSubmissionResult?.invoke(true)
            onNavigateToScreen("JOIN_REQUEST_STATUS")
            } catch (e: Exception) {
                android.util.Log.e("RegistrationHelper", "submitJoinForm error: ${e.message}", e)
                com.example.utils.AppErrorLogManager.logFirestoreError("RegistrationHelper", "Error in submitJoinForm", e)
                triggerNotification("❌ حدث خطأ أثناء إرسال الطلب: ${e.localizedMessage ?: "يرجى المحاولة مجدداً"}")
                onSubmissionResult?.invoke(false)
            }
        }
    }

    fun registerClientUser(
        name: String,
        phone: String,
        residence: String,
        password: String = "",
        onClientAdded: (Map<String, Any>) -> Unit
    ) {
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone)
        val currentAuthUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val hashedPassword = if (password.isNotBlank()) com.example.utils.PasswordHasher.hash(password.trim()) else ""
        val userMap = mapOf(
            "id" to cleanPhone,
            "uid" to currentAuthUid,
            "userId" to currentAuthUid,
            "name" to name,
            "phone" to cleanPhone,
            "residence" to residence,
            "password" to "",
            "passwordHash" to hashedPassword,
            "isApproved" to false,
            "createdAt" to System.currentTimeMillis()
        )
        if (currentAuthUid.isBlank()) {
            android.util.Log.w("RegistrationHelper", "registerClientUser skipped cloud write: no authenticated UID")
            return
        }
        try {
            db.collection("registered_users").document(cleanPhone).set(userMap)
                .addOnFailureListener { e ->
                    android.util.Log.w("RegistrationHelper", "registered_users write failed: ${e.message}")
                }
            db.collection("users").document(cleanPhone).set(userMap)
                .addOnFailureListener { e ->
                    android.util.Log.w("RegistrationHelper", "users write failed: ${e.message}")
                }
        } catch (e: Exception) {
            android.util.Log.w("RegistrationHelper", "registerClientUser exception: ${e.message}")
        }
        onClientAdded(userMap)
    }

    fun cancelOrResetJoinRequest(
        context: Context,
        phone: String,
        pendingProviders: List<PendingProviderEntity>,
        onPendingRemoved: (String) -> Unit,
        onPhoneCleared: () -> Unit,
        onGoBack: () -> Boolean
    ) {
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone)
        if (cleanPhone.isNotEmpty()) {
            val matchingList = pendingProviders.filter {
                com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(it.phone) == cleanPhone ||
                    it.id == cleanPhone || it.id == phone || it.id.startsWith("${cleanPhone}_")
            }
            matchingList.forEach { matched ->
                onPendingRemoved(matched.id)
                try {
                    db.collection("pending_providers").document(matched.id).delete()
                    db.collection("join_requests").document(matched.id).delete()
                } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("RegistrationHelper", ignoredErr) }
            }
            try {
                db.collection("pending_providers").document(cleanPhone).delete()
                db.collection("join_requests").document(cleanPhone).delete()
                listOf("PROVIDER", "STORE", "MALL", "RESTAURANT", "MEDICAL", "PROPERTY", "JOB", "JOB_SEEKER", "CLIENT").forEach { rType ->
                    val compId = "${cleanPhone}_${rType}"
                    db.collection("pending_providers").document(compId).delete()
                    db.collection("join_requests").document(compId).delete()
                }
                if (phone != cleanPhone) {
                    db.collection("pending_providers").document(phone).delete()
                    db.collection("join_requests").document(phone).delete()
                }
            } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("RegistrationHelper", ignoredErr) }
        }
        preferenceHelper.clearJoinRequestPhone(context)
        onPhoneCleared()
        onGoBack()
    }

    fun setJoinRequestPhone(
        context: Context,
        phone: String,
        onPhoneUpdated: (String) -> Unit
    ) {
        val cleanPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(phone)
        preferenceHelper.setJoinRequestPhone(context, cleanPhone)
        onPhoneUpdated(cleanPhone)
    }
}
