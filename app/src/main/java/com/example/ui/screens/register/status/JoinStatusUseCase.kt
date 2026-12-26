package com.example.ui.screens.register.status

import com.example.data.*
import com.example.ui.*
import com.example.ui.helpers.AppPreferenceHelper

/**
 * 🎯 الحالات المحددة لطلب الانضمام أو الدخول للوحة التحكم
 */
sealed class JoinStatus {
    object NoRequest : JoinStatus()
    data class ActiveStore(val store: StoreEntity, val businessType: String) : JoinStatus()
    data class ActiveProperty(val property: PropertyEntity) : JoinStatus()
    data class ApprovedTechnician(val provider: ProviderEntity, val categoryName: String) : JoinStatus()
    data class ActiveJobPoster(val job: JobEntity) : JoinStatus()
    data class ActiveClient(val userMap: Map<String, Any>) : JoinStatus()
    data class Rejected(val reason: String) : JoinStatus()
    data class PendingStore(val store: StoreEntity) : JoinStatus()
    data class PendingRestaurant(val store: StoreEntity) : JoinStatus()
    data class PendingMedical(val store: StoreEntity) : JoinStatus()
    data class PendingProperty(val property: PropertyEntity) : JoinStatus()
    data class PendingJob(val job: JobEntity) : JoinStatus()
    data class PendingTechnician(val provider: PendingProviderEntity) : JoinStatus()
    data class PendingJobSeeker(val provider: PendingProviderEntity) : JoinStatus()
    data class PendingClient(val userMap: Map<String, Any>) : JoinStatus()
    data class PendingGeneric(val phone: String) : JoinStatus()
}

/**
 * 💼 حالات واجهة مستخدم متابعة حالة الطلب
 */
sealed class JoinStatusUiState {
    object Loading : JoinStatusUiState()
    data class Ready(val status: JoinStatus) : JoinStatusUiState()
    data class Error(val message: String) : JoinStatusUiState()
}

/**
 * 🔍 UseCase لتحديد وتصنيف حالة طلب الانضمام للمستخدم
 */
class JoinStatusUseCase {

    fun determineStatus(
        joinPhone: String,
        pendingProviders: List<PendingProviderEntity>,
        providers: List<ProviderEntity>,
        stores: List<StoreEntity>,
        properties: List<PropertyEntity>,
        categories: List<CategoryEntity>,
        notifications: List<NotificationEntity>,
        jobs: List<JobEntity> = emptyList(),
        registeredUsersList: List<Map<String, Any>> = emptyList(),
        preferredRole: String? = null
    ): JoinStatus {
        val cleanPhone = AppPreferenceHelper.normalizePhoneNumber(joinPhone)
        if (cleanPhone.isEmpty()) {
            return JoinStatus.NoRequest
        }

        val matchingStore = stores.find {
            (AppPreferenceHelper.normalizePhoneNumber(it.ownerId) == cleanPhone ||
                    AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone) &&
                !it.isDeleted && !it.isBlocked
        }
        val matchingProperty = properties.find {
            (AppPreferenceHelper.normalizePhoneNumber(it.ownerId) == cleanPhone ||
                    AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone) &&
                !it.isDeleted && !it.isBlocked
        }
        val matchingApproved = providers.find {
            AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone &&
                !it.isDeleted && !it.isBlocked
        }
        val matchingJob = jobs.find {
            (AppPreferenceHelper.normalizePhoneNumber(it.ownerId) == cleanPhone ||
                    AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone) &&
                (it.isActive || it.isApproved) && !it.isDeleted && !it.isBlocked
        }
        val matchingClient = registeredUsersList.find {
            val p = (it["phone"] as? String) ?: ""
            val st = (it["status"] as? String)?.uppercase() ?: ""
            val appSt = (it["approvalStatus"] as? String)?.uppercase() ?: ""
            AppPreferenceHelper.normalizePhoneNumber(p) == cleanPhone &&
                (it["isApproved"] == true || st == "APPROVED" || st == "ACCEPTED" || appSt == "APPROVED" || appSt == "ACCEPTED")
        }

        fun resolveActiveStoreBusinessType(store: StoreEntity): String {
            val sec = store.sectionId.lowercase().trim()
            val cat = store.categoryId.lowercase().trim()
            val name = store.name
            val isRest = sec == "restaurants" || sec.startsWith("restaurant") || name.contains("مطعم") || name.contains("كافيه")
            val isMed = sec == "medical" || sec.startsWith("medical") ||
                    store.medicalLicenseNo.isNotBlank() ||
                    name.contains("طبي") || name.contains("عيادة") || name.contains("مستشفى") || name.contains("صيدل")
            val isMall = sec == "malls" || sec.startsWith("mall") || cat.contains("مول")
            return when {
                isMall -> "malls"
                isRest -> "restaurants"
                isMed -> "medical"
                name.contains("مول") -> "malls"
                else -> "stores"
            }
        }

        // Preferred role routing for users who own multiple entities under the same phone
        val pref = preferredRole?.trim()?.uppercase()
        if (!pref.isNullOrBlank()) {
            when (pref) {
                "PROPERTY", "PROPERTY_OWNER", "REAL_ESTATE", "PROPERTY_DASHBOARD" -> {
                    if (matchingProperty != null && (matchingProperty.isActive || matchingProperty.isApproved)) {
                        return JoinStatus.ActiveProperty(matchingProperty)
                    }
                }
                "RESTAURANT", "RESTAURANT_OWNER", "RESTAURANT_DASHBOARD" -> {
                    if (matchingStore != null && (matchingStore.isActive || matchingStore.isApproved) &&
                        resolveActiveStoreBusinessType(matchingStore) == "restaurants"
                    ) {
                        return JoinStatus.ActiveStore(matchingStore, "restaurants")
                    }
                }
                "MEDICAL", "MEDICAL_CENTER", "MEDICAL_DASHBOARD" -> {
                    if (matchingStore != null && (matchingStore.isActive || matchingStore.isApproved) &&
                        resolveActiveStoreBusinessType(matchingStore) == "medical"
                    ) {
                        return JoinStatus.ActiveStore(matchingStore, "medical")
                    }
                    if (matchingApproved != null && (
                            matchingApproved.providerType.contains("medical", ignoreCase = true) ||
                            matchingApproved.categoryId.contains("medical", ignoreCase = true) ||
                            matchingApproved.profession.contains("طبي", ignoreCase = true) ||
                            matchingApproved.profession.contains("دكتور", ignoreCase = true) ||
                            matchingApproved.profession.contains("عياد", ignoreCase = true) ||
                            matchingApproved.profession.contains("مستشفى", ignoreCase = true)
                        )
                    ) {
                        val catName = categories.find { it.id == matchingApproved.categoryId }?.name
                            ?: matchingApproved.customCategoryName.ifBlank { "الخدمات الطبية" }
                        return JoinStatus.ApprovedTechnician(matchingApproved, catName)
                    }
                }
                "MALL", "MALL_OWNER", "MALL_DASHBOARD" -> {
                    if (matchingStore != null && (matchingStore.isActive || matchingStore.isApproved) &&
                        resolveActiveStoreBusinessType(matchingStore) == "malls"
                    ) {
                        return JoinStatus.ActiveStore(matchingStore, "malls")
                    }
                }
                "STORE", "STORE_OWNER", "STORE_DASHBOARD" -> {
                    if (matchingStore != null && (matchingStore.isActive || matchingStore.isApproved) &&
                        resolveActiveStoreBusinessType(matchingStore) == "stores"
                    ) {
                        return JoinStatus.ActiveStore(matchingStore, "stores")
                    }
                }
                "TECHNICIAN", "PROVIDER", "TECHNICIAN_DASHBOARD" -> {
                    if (matchingApproved != null) {
                        val catName = categories.find { it.id == matchingApproved.categoryId }?.name
                            ?: matchingApproved.customCategoryName.ifBlank { "صيانة فنية" }
                        return JoinStatus.ApprovedTechnician(matchingApproved, catName)
                    }
                }
                "JOB", "JOB_POSTER", "JOB_POSTER_DASHBOARD" -> {
                    if (matchingJob != null) return JoinStatus.ActiveJobPoster(matchingJob)
                }
                "CLIENT", "CLIENT_DASHBOARD" -> {
                    if (matchingClient != null) return JoinStatus.ActiveClient(matchingClient)
                }
            }
        }

        // 1. Check Active Store / Restaurant / Medical
        if (matchingStore != null && (matchingStore.isActive || matchingStore.isApproved)) {
            return JoinStatus.ActiveStore(matchingStore, resolveActiveStoreBusinessType(matchingStore))
        }

        // 2. Check Active Property
        if (matchingProperty != null && (matchingProperty.isActive || matchingProperty.isApproved)) {
            return JoinStatus.ActiveProperty(matchingProperty)
        }

        // 3. Check Approved Provider / Technician
        if (matchingApproved != null) {
            val catName = categories.find { it.id == matchingApproved.categoryId }?.name ?: matchingApproved.customCategoryName.ifBlank { "صيانة فنية" }
            return JoinStatus.ApprovedTechnician(matchingApproved, catName)
        }

        // 4. Check Active Job Poster
        if (matchingJob != null) {
            return JoinStatus.ActiveJobPoster(matchingJob)
        }

        // 5. Check Active Client
        if (matchingClient != null) {
            return JoinStatus.ActiveClient(matchingClient)
        }

        // 6. Pick the most relevant pending doc for this phone:
        //    APPROVED/ACCEPTED > newest PENDING/blank > newest REJECTED (handles re-application with timestamped IDs)
        fun pendingDocTimestamp(doc: PendingProviderEntity): Long {
            val idSuffixTs = doc.id.substringAfterLast("_", "").toLongOrNull()
                ?.takeIf { it > 1_600_000_000_000L } ?: 0L
            return maxOf(doc.timestamp, idSuffixTs)
        }
        val matchingPendingDocs = pendingProviders.filter {
            AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone
        }
        val matchingPending = matchingPendingDocs.firstOrNull {
            it.status.equals("APPROVED", ignoreCase = true) || it.status.equals("ACCEPTED", ignoreCase = true)
        } ?: matchingPendingDocs
            .filter { it.status.equals("PENDING", ignoreCase = true) || it.status.isBlank() }
            .maxByOrNull { pendingDocTimestamp(it) }
            ?: matchingPendingDocs.maxByOrNull { pendingDocTimestamp(it) }

        if (matchingPending != null && (matchingPending.status.equals("APPROVED", ignoreCase = true) || matchingPending.status.equals("ACCEPTED", ignoreCase = true))) {
            val cat = matchingPending.categoryId.uppercase()
            val custom = matchingPending.customCategoryName
            val prof = matchingPending.profession.uppercase()
            val pName = matchingPending.name

            val isRestaurant = cat == "RESTAURANT" || cat.startsWith("RESTAURANT_") || custom.contains("مطعم") || pName.contains("مطعم")
            val isMedical = cat == "MEDICAL" || cat.startsWith("MEDICAL_") || custom.contains("طبي") || pName.contains("عيادة") || pName.contains("مستشفى") || pName.contains("صيدل")
            val isMall = cat == "MALL" || cat.startsWith("MALL_") || prof == "MALL_OWNER" || custom.contains("مول") || pName.contains("مول")
            val isProperty = cat == "PROPERTY" || cat.startsWith("PROPERTY_") || prof == "PROPERTY_OWNER"
            val isJob = (cat == "JOB" || cat.startsWith("JOB_")) && cat != "JOB_SEEKER" || prof == "JOB_POSTER"
            val isStore = cat == "STORE" || cat.startsWith("STORE_") || prof == "STORE_OWNER"
            val isClient = cat == "CLIENT" || cat.startsWith("CLIENT_") || prof == "CLIENT"

            return when {
                isMall -> JoinStatus.ActiveStore(
                    StoreEntity(id = "store_$cleanPhone", name = pName, phone = matchingPending.phone, sectionId = "malls", isActive = true, isApproved = true),
                    "malls"
                )
                isRestaurant -> JoinStatus.ActiveStore(
                    StoreEntity(id = "store_$cleanPhone", name = pName, phone = matchingPending.phone, sectionId = "restaurants", isActive = true, isApproved = true),
                    "restaurants"
                )
                isMedical -> JoinStatus.ActiveStore(
                    StoreEntity(id = "store_$cleanPhone", name = pName, phone = matchingPending.phone, sectionId = "medical", isActive = true, isApproved = true),
                    "medical"
                )
                isStore -> JoinStatus.ActiveStore(
                    StoreEntity(id = "store_$cleanPhone", name = pName, phone = matchingPending.phone, sectionId = "stores", isActive = true, isApproved = true),
                    "stores"
                )
                isProperty -> JoinStatus.ActiveProperty(
                    PropertyEntity(id = "prop_$cleanPhone", title = pName, phone = matchingPending.phone, isActive = true, isApproved = true)
                )
                isJob -> JoinStatus.ActiveJobPoster(
                    JobEntity(id = "job_$cleanPhone", title = custom.ifBlank { "وظيفة - $pName" }, companyName = pName, phone = matchingPending.phone, isActive = true, isApproved = true)
                )
                isClient -> JoinStatus.ActiveClient(
                    mapOf("name" to pName, "phone" to matchingPending.phone, "residence" to matchingPending.area, "isApproved" to true)
                )
                else -> JoinStatus.ApprovedTechnician(
                    ProviderEntity(id = "prov_$cleanPhone", name = pName, phone = matchingPending.phone, categoryId = matchingPending.categoryId, subscriptionStatus = "APPROVED", isAvailable = true),
                    matchingPending.customCategoryName.ifBlank { "صيانة فنية" }
                )
            }
        }

        // 7. Check Rejection Notifications or Pending Provider Rejection Status
        val activePending = matchingPending?.takeIf {
            it.status.equals("PENDING", ignoreCase = true) || it.status.isBlank()
        }
        val hasActivePending = activePending != null
        val activePendingTs = activePending?.let { pendingDocTimestamp(it) } ?: 0L

        if (matchingPending != null && (matchingPending.status.equals("REJECTED", ignoreCase = true) || (matchingPending.reason.isNotBlank() && !hasActivePending))) {
            return JoinStatus.Rejected(matchingPending.reason.ifBlank { "تم رفض طلب الانضمام من قبل الإدارة لعدم استيفاء الشروط." })
        }

        val targetNotifs = notifications.filter {
            AppPreferenceHelper.normalizePhoneNumber(it.targetValue) == cleanPhone
        }
        val latestRejection = targetNotifs
            .filter { it.title.contains("رفض") || it.message.contains("رفض") }
            .maxByOrNull { it.timestamp }
        val latestApproval = targetNotifs
            .filter { it.title.contains("موافقة") || it.title.contains("قبول") || it.title.contains("تفعيل") || it.message.contains("تمت الموافقة") }
            .maxByOrNull { it.timestamp }
        val hasNewerActivePending = hasActivePending && latestRejection != null && activePendingTs > latestRejection.timestamp
        if (latestRejection != null && !hasNewerActivePending && (latestApproval == null || latestRejection.timestamp >= latestApproval.timestamp)) {
            return JoinStatus.Rejected(latestRejection.message)
        }

        // 8. Check Pending entities in collections
        if (matchingStore != null && !matchingStore.isActive && !matchingStore.isApproved) {
            val sec = matchingStore.sectionId.lowercase()
            val cat = matchingStore.categoryId.lowercase()
            return when {
                sec == "restaurants" || sec.startsWith("restaurant") || cat.contains("مطعم") || cat.contains("كافيه") -> JoinStatus.PendingRestaurant(matchingStore)
                sec == "medical" || sec.startsWith("medical") || cat.contains("طبي") || cat.contains("عياد") || cat.contains("صيدل") -> JoinStatus.PendingMedical(matchingStore)
                else -> JoinStatus.PendingStore(matchingStore)
            }
        }
        if (matchingProperty != null && !matchingProperty.isActive && !matchingProperty.isApproved) {
            return JoinStatus.PendingProperty(matchingProperty)
        }
        val pendingJob = jobs.find {
            AppPreferenceHelper.normalizePhoneNumber(it.phone) == cleanPhone && !it.isActive && !it.isApproved && !it.isDeleted
        }
        if (pendingJob != null) {
            return JoinStatus.PendingJob(pendingJob)
        }

        if (matchingPending != null) {
            val cat = matchingPending.categoryId.uppercase()
            val custom = matchingPending.customCategoryName
            val prof = matchingPending.profession.uppercase()
            val pName = matchingPending.name

            val isRestaurant = cat == "RESTAURANT" || cat.startsWith("RESTAURANT_") ||
                    custom.contains("مطعم") || custom.contains("كافيه") || pName.contains("مطعم") || pName.contains("كافيه")

            val isMedical = cat == "MEDICAL" || cat.startsWith("MEDICAL_") ||
                    custom.contains("طبي") || custom.contains("عياد") || custom.contains("صيدل") || custom.contains("مستشفى") ||
                    pName.contains("طبي") || pName.contains("عيادة") || pName.contains("مستشفى") || pName.contains("صيدلية")

            val isProperty = cat == "PROPERTY" || cat.startsWith("PROPERTY_") || prof == "PROPERTY_OWNER" ||
                    custom.contains("عقار") || custom.contains("شقة") || custom.contains("أرض") || pName.contains("عقار")

            val isJob = (cat == "JOB" || (cat.startsWith("JOB_") && cat != "JOB_SEEKER") || prof == "JOB_POSTER" ||
                    custom.contains("وظيفة") || custom.contains("توظيف") || custom.contains("شاغر")) &&
                    cat != "JOB_SEEKER" && prof != "JOB_SEEKER"

            val isMall = cat == "MALL" || cat.startsWith("MALL_") || prof == "MALL_OWNER" ||
                    custom.contains("مول") || pName.contains("مول")

            val isStore = cat == "STORE" || cat.startsWith("STORE_") || prof == "STORE_OWNER" ||
                    custom.contains("متجر") || custom.contains("محل") || custom.contains("معرض") || custom.contains("سوق") ||
                    pName.contains("متجر") || pName.contains("محل")

            val isJobSeeker = cat == "JOB_SEEKER" || cat.startsWith("JOB_SEEKER") || prof == "JOB_SEEKER" ||
                    custom.contains("باحث عن عمل") || pName.contains("باحث عن عمل")

            val isClient = cat == "CLIENT" || cat.startsWith("CLIENT_") || prof == "CLIENT" || custom.contains("عميل")

            return when {
                isJobSeeker -> JoinStatus.PendingJobSeeker(matchingPending)
                isClient -> {
                    val userMap = mapOf(
                        "name" to matchingPending.name,
                        "phone" to matchingPending.phone,
                        "residence" to matchingPending.area
                    )
                    JoinStatus.PendingClient(userMap)
                }
                isRestaurant -> {
                    val tempStore = StoreEntity(
                        id = matchingPending.id,
                        name = matchingPending.name,
                        phone = matchingPending.phone,
                        ownerName = matchingPending.name,
                        cityId = matchingPending.area,
                        localNeighborhood = matchingPending.localNeighborhood,
                        sectionId = "restaurants",
                        categoryId = "مطاعم وكافيهات",
                        isActive = false
                    )
                    JoinStatus.PendingRestaurant(tempStore)
                }
                isMedical -> {
                    val tempStore = StoreEntity(
                        id = matchingPending.id,
                        name = matchingPending.name,
                        phone = matchingPending.phone,
                        ownerName = matchingPending.name,
                        cityId = matchingPending.area,
                        localNeighborhood = matchingPending.localNeighborhood,
                        sectionId = "medical",
                        categoryId = "مراكز طبية وعيادات",
                        isActive = false
                    )
                    JoinStatus.PendingMedical(tempStore)
                }
                isProperty -> {
                    val tempProp = PropertyEntity(
                        id = matchingPending.id,
                        title = matchingPending.name,
                        phone = matchingPending.phone,
                        cityId = matchingPending.area,
                        localNeighborhood = matchingPending.localNeighborhood,
                        isActive = false
                    )
                    JoinStatus.PendingProperty(tempProp)
                }
                isJob -> {
                    val tempJob = JobEntity(
                        id = matchingPending.id,
                        title = custom.ifBlank { "وظيفة - ${matchingPending.name}" },
                        companyName = matchingPending.name,
                        phone = matchingPending.phone,
                        cityId = matchingPending.area,
                        isActive = false
                    )
                    JoinStatus.PendingJob(tempJob)
                }
                isMall -> {
                    val tempStore = StoreEntity(
                        id = matchingPending.id,
                        name = matchingPending.name,
                        phone = matchingPending.phone,
                        ownerName = matchingPending.name,
                        cityId = matchingPending.area,
                        localNeighborhood = matchingPending.localNeighborhood,
                        sectionId = "malls",
                        categoryId = "مراكز تجارية ومولات",
                        isActive = false
                    )
                    JoinStatus.PendingStore(tempStore)
                }
                isStore -> {
                    val tempStore = StoreEntity(
                        id = matchingPending.id,
                        name = matchingPending.name,
                        phone = matchingPending.phone,
                        ownerName = matchingPending.name,
                        cityId = matchingPending.area,
                        localNeighborhood = matchingPending.localNeighborhood,
                        sectionId = "stores",
                        categoryId = "محلات ومراكز تجارية",
                        isActive = false
                    )
                    JoinStatus.PendingStore(tempStore)
                }
                else -> JoinStatus.PendingTechnician(matchingPending)
            }
        }

        return JoinStatus.PendingGeneric(joinPhone)
    }
}
