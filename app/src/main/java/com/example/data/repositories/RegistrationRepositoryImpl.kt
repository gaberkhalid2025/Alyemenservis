package com.example.data.repositories

import android.content.Context
import android.util.Log
import com.example.data.models.JoinRequestEntity
import com.example.data.NotificationEntity
import com.example.domain.entities.JoinStatusEntity
import com.example.domain.entities.RegistrationEntity
import com.example.domain.usecases.ValidatePhoneUseCase
import com.example.security.BookingSecurityHelper
import com.example.utils.AppConstants
import com.example.utils.NotificationDeduplicator
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * 📦 RegistrationRepositoryImpl
 * Production implementation of IRegistrationRepository with strict Firestore schema,
 * phone deduplication, admin notifications, and real-time status tracking.
 */
class RegistrationRepositoryImpl(
    private val context: Context
) : IRegistrationRepository {

    private val firestore = FirebaseFirestore.getInstance()
    private val deduplicator = NotificationDeduplicator(context)

    private suspend fun checkExistingPendingRequest(phone: String): Boolean = coroutineScope {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone)
        if (cleanPhone.isBlank()) return@coroutineScope false

        // 1. فحص طلبات الانضمام المعلقة أولاً (استعلام واحد فقط محدود بواحد)
        val hasPendingJoin = withTimeoutOrNull(5_000L) {
            runCatching {
                !firestore.collection(AppConstants.COL_JOIN_REQUESTS)
                    .whereEqualTo("phone", cleanPhone)
                    .whereEqualTo("status", "PENDING")
                    .limit(1)
                    .get()
                    .await()
                    .isEmpty
            }.getOrDefault(false)
        } ?: false

        if (hasPendingJoin) return@coroutineScope true

        // 2. فحص سريع للمستخدمين والكيانات المسجلة عبر المعرف المباشر
        val hasDirectUser = withTimeoutOrNull(6_000L) {
            runCatching {
                val activeDocIds = listOf(
                    "registered_users" to cleanPhone,
                    "users" to cleanPhone,
                    "providers" to "p_$cleanPhone",
                    "providers" to "prov_$cleanPhone",
                    "stores" to "store_$cleanPhone",
                    "properties" to "prop_$cleanPhone",
                    "jobs" to "job_$cleanPhone"
                )
                activeDocIds.any { (col, docId) ->
                    val snap = firestore.collection(col).document(docId).get().await()
                    snap.exists() && snap.getBoolean("isDeleted") != true
                }
            }.getOrDefault(false)
        } ?: false

        if (hasDirectUser) return@coroutineScope true

        // 3. فحص احتياطي موحد فقط عند عدم وجود وثيقة مباشرة
        val hasIndexedUser = withTimeoutOrNull(5_000L) {
            runCatching {
                !firestore.collection("registered_users")
                    .whereEqualTo("phone", cleanPhone)
                    .limit(1)
                    .get()
                    .await()
                    .isEmpty
            }.getOrDefault(false)
        } ?: false

        hasIndexedUser
    }

    private suspend fun commitRegistrationBatch(
        cleanPhone: String,
        type: String,
        baseId: String,
        requestPayload: Any,
        pendingMap: Map<String, Any>,
        withRetryRequest: (String) -> Any
    ): String {
        suspend fun writePair(docId: String, reqData: Any, pendData: Map<String, Any>) {
            val batch = firestore.batch()
            batch.set(firestore.collection(AppConstants.COL_JOIN_REQUESTS).document(docId), reqData)
            batch.set(firestore.collection("pending_providers").document(docId), pendData)
            withTimeoutOrNull(10_000L) {
                batch.commit().await()
                true
            } ?: throw IllegalStateException("انتهت مهلة إرسال الطلب إلى السحابة. تحقق من سرعة الإنترنت وحاول مرة أخرى.")
        }
        return try {
            writePair(baseId, requestPayload, pendingMap)
            baseId
        } catch (firstErr: Exception) {
            val fsErr = firstErr as? com.google.firebase.firestore.FirebaseFirestoreException
            if (fsErr?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                val retryId = "${cleanPhone}_${type}_${System.currentTimeMillis()}"
                Log.w("RegistrationRepository", "Batch create denied for $baseId, retrying with $retryId")
                writePair(retryId, withRetryRequest(retryId), pendingMap + ("id" to retryId))
                retryId
            } else {
                throw firstErr
            }
        }
    }

    private suspend fun sendAdminJoinNotification(requestId: String, applicantName: String, phone: String, type: String) {
        try {
            if (deduplicator.isJoinNotificationDuplicate(requestId, "JOIN_REQUEST")) {
                return
            }
            val notifId = UUID.randomUUID().toString()
            val userNotifId = UUID.randomUUID().toString()
            val typeTitle = when (type) {
                "PROVIDER" -> "مهني / فني"
                "STORE" -> "متجر / محل تجاري"
                "RESTAURANT" -> "مطعم / كافيه"
                "MEDICAL" -> "مركز طبي / دكتور"
                "PROPERTY" -> "عقار / مكتب عقاري"
                "JOB" -> "إعلان توظيف / صاحب عمل"
                "JOB_SEEKER" -> "متقدم للوظائف"
                "CLIENT" -> "عميل جديد"
                else -> type
            }

            val now = System.currentTimeMillis()
            val senderUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
            // 1. Admin Notification (matches firestore.rules ADMIN_ONLY/ADMIN contract)
            val notification = mapOf(
                "id" to notifId,
                "title" to "📥 طلب انضمام جديد ($typeTitle)",
                "message" to "قدم $applicantName ($phone) طلب انضمام جديد كـ ($typeTitle). يرجى مراجعة بيانات الطلب والموافقة عليه.",
                "targetType" to "ADMIN_ONLY",
                "targetValue" to "ADMIN",
                "targetAudience" to "ADMIN_ONLY",
                "senderId" to senderUid.ifBlank { "SYSTEM" },
                "notificationType" to "JOIN_REQUEST",
                "relatedRequestId" to requestId,
                "isRead" to false,
                "fcmSent" to false,
                "timestamp" to now,
                "createdAt" to now
            )

            // 2. Applicant Notification
            val userNotification = mapOf(
                "id" to userNotifId,
                "title" to "📨 تم استلام طلب انضمامك بنجاح",
                "message" to "أهلاً $applicantName، تم استلام طلب تسجيلك كـ ($typeTitle) وجاري مراجعته والتحقق من البيانات من قِبل إدارة التطبيق. نسعد بانضمامك وسنبلغك بإشعار فور التفعيل والاعتماد!",
                "targetType" to "USER",
                "targetValue" to phone,
                "targetAudience" to "SPECIFIC_USERS",
                "senderId" to senderUid.ifBlank { phone },
                "notificationType" to "JOIN_REQUEST",
                "relatedRequestId" to requestId,
                "isRead" to false,
                "fcmSent" to false,
                "timestamp" to now,
                "createdAt" to now
            )

            withTimeoutOrNull(5_000L) {
                firestore.collection(AppConstants.COL_NOTIFICATIONS).document(notifId).set(notification).await()
            }
            withTimeoutOrNull(5_000L) {
                firestore.collection(AppConstants.COL_NOTIFICATIONS).document(userNotifId).set(userNotification).await()
            }
            deduplicator.markJoinNotificationSent(requestId, "JOIN_REQUEST")
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Failed to send join notifications", e)
        }
    }

    private fun validatePhoneAndPassword(phone: String, rawPassword: String): Result<Pair<String, String>> {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phone)
        if (cleanPhone.isBlank() || cleanPhone.length < 7) {
            return Result.failure(IllegalArgumentException("رقم الهاتف غير صالح"))
        }
        val cleanPassword = rawPassword.trim()
        if (cleanPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("لا يمكن التسجيل بدون كلمة مرور صريحة"))
        }
        val policyCheck = com.example.utils.SecurityCryptoUtils.validatePasswordPolicy(cleanPassword)
        if (!policyCheck.first) {
            return Result.failure(IllegalArgumentException(policyCheck.second ?: "كلمة المرور ضعيفة"))
        }
        return Result.success(cleanPhone to cleanPassword)
    }

    private suspend fun ensureRegisteredAuthUid(cleanPhone: String, cleanPassword: String): String {
        val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
        val authEmail = "user_${cleanPhone}@yemen-services.app"
        val legacyEmail = "usr_${cleanPhone}@yemen-services.app"
        val existing = auth.currentUser
        if (existing != null && !existing.isAnonymous) {
            val curEmail = existing.email.orEmpty()
            if (curEmail.equals(authEmail, ignoreCase = true) || curEmail.equals(legacyEmail, ignoreCase = true)) {
                return existing.uid
            }
            runCatching { auth.signOut() }
        }
        var lastErr: Throwable? = null
        val created = withTimeoutOrNull(8_000L) {
            runCatching {
                auth.createUserWithEmailAndPassword(authEmail, cleanPassword).await()
                true
            }.onFailure { lastErr = it }.getOrDefault(false)
        } ?: false
        if (!created) {
            val signedInPrimary = withTimeoutOrNull(8_000L) {
                runCatching {
                    auth.signInWithEmailAndPassword(authEmail, cleanPassword).await()
                    true
                }.onFailure { lastErr = it }.getOrDefault(false)
            } ?: false
            if (!signedInPrimary) {
                withTimeoutOrNull(8_000L) {
                    runCatching {
                        auth.signInWithEmailAndPassword(legacyEmail, cleanPassword).await()
                        true
                    }.onFailure { lastErr = it }.getOrDefault(false)
                }
            }
        }
        val uid = auth.currentUser?.takeIf { !it.isAnonymous }?.uid.orEmpty()
        if (uid.isBlank()) {
            Log.e("RegistrationRepository", "Auth session failed for $cleanPhone", lastErr)
            throw IllegalStateException("تعذر إنشاء جلسة الحساب على السحابة. تحقق من اتصال الإنترنت أو أن الرقم غير مسجل بكلمة مرور أخرى.")
        }
        return uid
    }

    override suspend fun registerClient(client: RegistrationEntity.Client): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(client.phone, client.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد طلب تسجيل أو حساب مسجل بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_CLIENT"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "CLIENT",
                status = "PENDING",
                fullName = client.fullName.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                city = client.city.trim(),
                profileImage = client.profileImageUrl,
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )

            // Store request in join_requests
            val requestMap = mapOf(
                "id" to id,
                "uid" to currentUid,
                "userId" to currentUid,
                "type" to "CLIENT",
                "status" to "PENDING",
                "approvalStatus" to "PENDING",
                "fullName" to client.fullName.trim(),
                "phone" to cleanPhone,
                "passwordHash" to hashedPassword,
                "city" to client.city.trim(),
                "profileImage" to client.profileImageUrl,
                "submittedAt" to System.currentTimeMillis(),
                "createdAt" to System.currentTimeMillis(),
                "updatedAt" to System.currentTimeMillis()
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to client.fullName.trim(),
                "phone" to cleanPhone,
                "categoryId" to "CLIENT",
                "area" to client.city.trim(),
                "status" to "PENDING",
                "profession" to "CLIENT",
                "providerType" to "CLIENT",
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "CLIENT",
                baseId = id,
                requestPayload = requestMap,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> requestMap + ("id" to retryId) }
            )

            sendAdminJoinNotification(savedId, request.fullName, cleanPhone, "CLIENT")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering client", e)
            Result.failure(e)
        }
    }

    override suspend fun registerProvider(provider: RegistrationEntity.Provider): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(provider.phone, provider.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد طلب انضمام مهني قيد المراجعة بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_PROVIDER"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "PROVIDER",
                status = "PENDING",
                fullName = provider.fullName.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                city = provider.city.trim(),
                categoryId = provider.professionCategory.trim(),
                categoryName = provider.professionCategory.trim(),
                idCardImage = provider.identityDocumentUrl,
                workImages = provider.workImages,
                businessName = provider.fullName.trim(),
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                uid = currentUid,
                userId = currentUid
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to provider.fullName.trim(),
                "phone" to cleanPhone,
                "categoryId" to provider.professionCategory.trim(),
                "customCategoryName" to provider.professionCategory.trim(),
                "area" to provider.city.trim(),
                "status" to "PENDING",
                "profession" to "PROVIDER",
                "providerType" to "PROVIDER",
                "selfiePhotoBase64" to provider.identityDocumentUrl.ifBlank { "" },
                "idPhotoBase64" to provider.identityDocumentUrl,
                "workPhotosBase64" to provider.workImages,
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "PROVIDER",
                baseId = id,
                requestPayload = request,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> request.copy(id = retryId) }
            )

            sendAdminJoinNotification(savedId, request.fullName, cleanPhone, "PROVIDER")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering provider", e)
            Result.failure(e)
        }
    }

    override suspend fun registerStore(store: RegistrationEntity.Store): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(store.phone, store.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد طلب انضمام متجر قيد المراجعة بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_STORE"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "STORE",
                status = "PENDING",
                businessName = store.storeName.trim(),
                ownerName = store.ownerName.trim(),
                fullName = store.ownerName.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                categoryId = store.storeCategory.trim(),
                categoryName = store.storeCategory.trim(),
                city = store.city.trim(),
                area = store.addressDetails.trim(),
                logoImage = store.logoUrl,
                workImages = store.storeImages,
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                uid = currentUid,
                userId = currentUid
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to store.storeName.trim(),
                "ownerName" to store.ownerName.trim(),
                "phone" to cleanPhone,
                "categoryId" to "STORE",
                "customCategoryName" to store.storeCategory.trim(),
                "area" to store.city.trim(),
                "localNeighborhood" to store.addressDetails.trim(),
                "status" to "PENDING",
                "profession" to "STORE_OWNER",
                "providerType" to "STORE_OWNER",
                "selfiePhotoBase64" to store.logoUrl,
                "workPhotosBase64" to store.storeImages,
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "STORE",
                baseId = id,
                requestPayload = request,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> request.copy(id = retryId) }
            )

            sendAdminJoinNotification(savedId, request.businessName, cleanPhone, "STORE")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering store", e)
            Result.failure(e)
        }
    }

    override suspend fun registerRestaurant(restaurant: RegistrationEntity.Restaurant): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(restaurant.phone, restaurant.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد طلب انضمام مطعم قيد المراجعة بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_RESTAURANT"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "RESTAURANT",
                status = "PENDING",
                businessName = restaurant.restaurantName.trim(),
                ownerName = restaurant.ownerName.trim(),
                fullName = restaurant.ownerName.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                categoryId = restaurant.cuisineType.trim(),
                categoryName = restaurant.cuisineType.trim(),
                city = restaurant.city.trim(),
                area = restaurant.addressDetails.trim(),
                logoImage = restaurant.logoUrl,
                workImages = restaurant.menuImageUrls,
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                uid = currentUid,
                userId = currentUid
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to restaurant.restaurantName.trim(),
                "ownerName" to restaurant.ownerName.trim(),
                "phone" to cleanPhone,
                "categoryId" to "RESTAURANT",
                "customCategoryName" to restaurant.cuisineType.trim(),
                "area" to restaurant.city.trim(),
                "localNeighborhood" to restaurant.addressDetails.trim(),
                "status" to "PENDING",
                "profession" to "STORE_OWNER",
                "providerType" to "STORE_OWNER",
                "selfiePhotoBase64" to restaurant.logoUrl,
                "workPhotosBase64" to restaurant.menuImageUrls,
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "RESTAURANT",
                baseId = id,
                requestPayload = request,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> request.copy(id = retryId) }
            )

            sendAdminJoinNotification(savedId, request.businessName, cleanPhone, "RESTAURANT")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering restaurant", e)
            Result.failure(e)
        }
    }

    override suspend fun registerMedicalCenter(medical: RegistrationEntity.MedicalCenter): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(medical.phone, medical.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد طلب انضمام مركز طبي قيد المراجعة بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_MEDICAL"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "MEDICAL",
                status = "PENDING",
                businessName = medical.centerName.trim(),
                ownerName = medical.doctorName.trim(),
                fullName = medical.doctorName.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                categoryId = medical.specialtyCategory.trim(),
                categoryName = medical.specialtyCategory.trim(),
                city = medical.city.trim(),
                area = medical.addressDetails.trim(),
                logoImage = medical.logoUrl,
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                uid = currentUid,
                userId = currentUid
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to medical.centerName.trim(),
                "ownerName" to medical.doctorName.trim(),
                "phone" to cleanPhone,
                "categoryId" to "MEDICAL",
                "customCategoryName" to medical.specialtyCategory.trim(),
                "area" to medical.city.trim(),
                "localNeighborhood" to medical.addressDetails.trim(),
                "status" to "PENDING",
                "profession" to "STORE_OWNER",
                "providerType" to "STORE_OWNER",
                "selfiePhotoBase64" to medical.logoUrl,
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "MEDICAL",
                baseId = id,
                requestPayload = request,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> request.copy(id = retryId) }
            )

            sendAdminJoinNotification(savedId, request.businessName, cleanPhone, "MEDICAL")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering medical center", e)
            Result.failure(e)
        }
    }

    override suspend fun registerProperty(property: RegistrationEntity.Property): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(property.phone, property.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد طلب إضافة عقار قيد المراجعة بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_PROPERTY"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "PROPERTY",
                status = "PENDING",
                propertyTitle = property.title.trim(),
                propertyType = property.propertyType.trim(),
                categoryId = property.category.trim(),
                categoryName = property.category.trim(),
                ownerName = property.ownerName.trim(),
                fullName = property.ownerName.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                city = property.city.trim(),
                area = property.areaDetails.trim(),
                price = property.priceYer,
                workImages = property.imageUrls,
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                uid = currentUid,
                userId = currentUid
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to property.title.trim(),
                "ownerName" to property.ownerName.trim(),
                "phone" to cleanPhone,
                "categoryId" to "PROPERTY",
                "customCategoryName" to property.category.trim(),
                "area" to property.city.trim(),
                "localNeighborhood" to property.areaDetails.trim(),
                "status" to "PENDING",
                "profession" to "PROPERTY_OWNER",
                "providerType" to "PROPERTY_OWNER",
                "selfiePhotoBase64" to property.imageUrls.firstOrNull().orEmpty(),
                "workPhotosBase64" to property.imageUrls,
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "PROPERTY",
                baseId = id,
                requestPayload = request,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> request.copy(id = retryId) }
            )

            sendAdminJoinNotification(savedId, request.propertyTitle, cleanPhone, "PROPERTY")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering property", e)
            Result.failure(e)
        }
    }

    override suspend fun registerJob(job: RegistrationEntity.Job): Result<String> {
        return try {
            val (cleanPhone, cleanPassword) = validatePhoneAndPassword(job.contactPhone, job.rawPassword)
                .getOrElse { return Result.failure(it) }
            if (checkExistingPendingRequest(cleanPhone)) {
                return Result.failure(Exception("يوجد إعلان توظيف قيد المراجعة بالفعل لرقم الهاتف هذا"))
            }

            val id = "${cleanPhone}_JOB"
            val currentUid = ensureRegisteredAuthUid(cleanPhone, cleanPassword)
            val hashedPassword = com.example.utils.PasswordHasher.hash(cleanPassword)
            val request = JoinRequestEntity(
                id = id,
                type = "JOB",
                status = "PENDING",
                jobTitle = job.jobTitle.trim(),
                companyName = job.companyName.trim(),
                businessName = job.companyName.trim(),
                jobRequirements = job.requirements.trim(),
                salaryRange = job.salaryRange.trim(),
                categoryId = job.category.trim(),
                categoryName = job.category.trim(),
                phone = cleanPhone,
                passwordHash = hashedPassword,
                city = job.city.trim(),
                area = job.city.trim(),
                approvalStatus = "PENDING",
                submittedAt = System.currentTimeMillis(),
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis(),
                uid = currentUid,
                userId = currentUid
            )

            val pendingMap = mapOf(
                "id" to id,
                "ownerId" to currentUid,
                "name" to job.jobTitle.trim(),
                "ownerName" to job.companyName.trim(),
                "phone" to cleanPhone,
                "categoryId" to "JOB",
                "customCategoryName" to job.category.trim(),
                "area" to job.city.trim(),
                "details" to job.requirements.trim(),
                "salaryRange" to job.salaryRange.trim(),
                "status" to "PENDING",
                "profession" to "JOB_POSTER",
                "providerType" to "JOB_POSTER",
                "password" to "",
                "passwordHash" to hashedPassword,
                "createdAt" to System.currentTimeMillis()
            )

            val savedId = commitRegistrationBatch(
                cleanPhone = cleanPhone,
                type = "JOB",
                baseId = id,
                requestPayload = request,
                pendingMap = pendingMap,
                withRetryRequest = { retryId -> request.copy(id = retryId) }
            )

            sendAdminJoinNotification(savedId, request.jobTitle, cleanPhone, "JOB")
            Result.success(savedId)
        } catch (e: Exception) {
            Log.e("RegistrationRepository", "Error registering job", e)
            Result.failure(e)
        }
    }

    override fun getJoinStatusFlow(phoneNumber: String): Flow<JoinStatusEntity?> = callbackFlow {
        val cleanPhone = ValidatePhoneUseCase.normalizePhone(phoneNumber)
        if (cleanPhone.isBlank()) {
            trySend(null)
            close()
            awaitClose { }
            return@callbackFlow
        }

        val listener: ListenerRegistration = firestore.collection(AppConstants.COL_JOIN_REQUESTS)
            .whereEqualTo("phone", cleanPhone)
            .limit(10)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    trySend(null)
                    return@addSnapshotListener
                }
                if (snapshot != null && !snapshot.isEmpty) {
                    // Get latest request by submittedAt/createdAt
                    val doc = snapshot.documents.maxByOrNull { it.getLong("submittedAt") ?: it.getLong("createdAt") ?: 0L }
                    if (doc != null) {
                        val name = doc.getString("fullName") 
                            ?: doc.getString("businessName") 
                            ?: doc.getString("propertyTitle") 
                            ?: doc.getString("jobTitle") 
                            ?: doc.getString("name") 
                            ?: ""
                        val entity = JoinStatusEntity(
                            requestId = doc.id,
                            applicantName = name,
                            registrationType = doc.getString("type") ?: doc.getString("role") ?: "PROVIDER",
                            status = doc.getString("status") ?: doc.getString("approvalStatus") ?: "PENDING",
                            rejectionReason = doc.getString("rejectionReason") ?: "",
                            createdAt = doc.getLong("submittedAt") ?: doc.getLong("createdAt") ?: 0L,
                            updatedAt = doc.getLong("updatedAt") ?: 0L
                        )
                        trySend(entity)
                    } else {
                        trySend(null)
                    }
                } else {
                    trySend(null)
                }
            }
        awaitClose { listener.remove() }
    }
}
