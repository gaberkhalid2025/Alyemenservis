package com.example.ui.helpers

import com.example.data.BookingEntity
import com.example.data.JobApplicationEntity
import com.example.data.OrderEntity
import com.example.data.models.InstantRequestEntity
import com.example.data.models.RequestOfferEntity
import com.example.utils.AdminSecurityManager
import com.example.utils.SafeLog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

/**
 * استماع لحظي مفلتر وآمن لـ bookings و orders و job_applications حسب هوية المستخدم المسجل.
 * يلتزم بحدود قراءة Spark المجانية ولا يحمّل المجموعات كاملة للعملاء العاديين.
 */
internal fun RealtimeSyncHelper.registerActivityRealtimeListeners(
    db: FirebaseFirestore,
    appState: AppState
) {
    val fbUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return
    if (fbUser.isAnonymous) return

    val uid = fbUser.uid.trim()
    val emailPrefix = fbUser.email?.substringBefore("@").orEmpty()
    val emailLower = fbUser.email.orEmpty().trim().lowercase()
    val cachedClaims = runCatching {
        val t = fbUser.getIdToken(false)
        if (t.isSuccessful) t.result?.claims else null
    }.getOrNull()
    val isStaffByClaims = AdminSecurityManager.resolveRoleFromFirebaseClaims(cachedClaims) != null
    val isKnownStaffEmail = fbUser.isEmailVerified && (
        emailLower == AdminSecurityManager.OWNER_EMAIL.lowercase() ||
            emailLower == AdminSecurityManager.ADMIN_EMAIL.lowercase()
        )
    val isStaffAuth = isStaffByClaims || isKnownStaffEmail

    val rawPhone = (fbUser.phoneNumber?.takeIf { it.isNotBlank() }
        ?: emailPrefix.removePrefix("user_").removePrefix("usr_").takeIf { it.any(Char::isDigit) }.orEmpty())
    val normPhone = if (rawPhone.isNotBlank()) AppPreferenceHelper.normalizePhoneNumber(rawPhone) else ""
    val limit = RealtimeSyncHelper.REALTIME_QUERY_LIMIT

    fun mergeBookings(incoming: List<BookingEntity>) {
        if (incoming.isEmpty()) return
        val existing = appState._bookings.value
        val merged = (existing.filterNot { e -> incoming.any { it.id == e.id } } + incoming)
            .sortedByDescending { it.createdAt }
        appState._bookings.value = merged
    }

    fun mergeOrders(incoming: List<OrderEntity>) {
        if (incoming.isEmpty()) return
        val existing = appState._orders.value
        val merged = (existing.filterNot { e -> incoming.any { it.id == e.id } } + incoming)
            .sortedByDescending { it.timestamp }
        appState._orders.value = merged
    }

    fun mergeJobApplications(incoming: List<JobApplicationEntity>) {
        if (incoming.isEmpty()) return
        val existing = appState._jobApplications.value
        val merged = (existing.filterNot { e -> incoming.any { it.id == e.id } } + incoming)
            .distinctBy { it.id }
        appState._jobApplications.value = merged
    }

    // 1. Bookings
    if (isStaffAuth) {
        registerQueryListener(
            db.collection("bookings")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
        ) { snap, err ->
            if (err != null) {
                SafeLog.warn("RealtimeActivity", "Bookings staff listener error: ${err.message}")
                return@registerQueryListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching { doc.toObject(BookingEntity::class.java)?.copy(id = doc.id) }.getOrNull()
            }.orEmpty()
            if (list.isNotEmpty()) appState._bookings.value = list
        }
    } else {
        if (uid.isNotBlank()) {
            registerQueryListener(
                db.collection("bookings").whereEqualTo("clientId", uid).limit(limit)
            ) { snap, err ->
                if (err != null) {
                    SafeLog.warn("RealtimeActivity", "Bookings clientId error: ${err.message}")
                    return@registerQueryListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(BookingEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeBookings(list)
            }
        }
        if (normPhone.isNotBlank()) {
            registerQueryListener(
                db.collection("bookings").whereEqualTo("customerPhone", normPhone).limit(limit)
            ) { snap, err ->
                if (err != null) {
                    SafeLog.warn("RealtimeActivity", "Bookings customerPhone error: ${err.message}")
                    return@registerQueryListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(BookingEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeBookings(list)
            }
            val ownedEntityIds = buildSet {
                add(normPhone)
                add("prov_$normPhone")
                add("store_$normPhone")
                add("prop_$normPhone")
                appState._providers.value.forEach { p ->
                    val pPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(p.phone)
                    if (p.id.isNotBlank() && (p.id == uid || (normPhone.isNotBlank() && pPhone == normPhone))) {
                        add(p.id)
                    }
                }
                appState._stores.value.forEach { s ->
                    val sPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(s.phone)
                    if (s.id.isNotBlank() && (s.ownerId == uid || (normPhone.isNotBlank() && sPhone == normPhone))) {
                        add(s.id)
                    }
                }
                appState._properties.value.forEach { prop ->
                    val propPhone = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(prop.phone)
                    if (prop.id.isNotBlank() && (prop.ownerId == uid || (normPhone.isNotBlank() && propPhone == normPhone))) {
                        add(prop.id)
                    }
                }
            }.filter { it.isNotBlank() }.take(8)
            for (provId in ownedEntityIds) {
                registerQueryListener(
                    db.collection("bookings").whereEqualTo("providerId", provId).limit(limit)
                ) { snap, err ->
                    if (err != null) return@registerQueryListener
                    val list = snap?.documents?.mapNotNull { doc ->
                        runCatching { doc.toObject(BookingEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                    }.orEmpty()
                    mergeBookings(list)
                }
            }
        }
    }

    // 2. Orders
    if (isStaffAuth) {
        registerQueryListener(
            db.collection("orders")
                .orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(limit)
        ) { snap, err ->
            if (err != null) {
                SafeLog.warn("RealtimeActivity", "Orders staff listener error: ${err.message}")
                return@registerQueryListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching { doc.toObject(OrderEntity::class.java)?.copy(id = doc.id) }.getOrNull()
            }.orEmpty()
            if (list.isNotEmpty()) appState._orders.value = list
        }
    } else {
        if (uid.isNotBlank()) {
            registerQueryListener(
                db.collection("orders").whereEqualTo("userId", uid).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(OrderEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeOrders(list)
            }
        }
        if (normPhone.isNotBlank()) {
            registerQueryListener(
                db.collection("orders").whereEqualTo("customerPhone", normPhone).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(OrderEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeOrders(list)
            }
            for (storeId in listOf("store_$normPhone", normPhone)) {
                registerQueryListener(
                    db.collection("orders").whereEqualTo("storeId", storeId).limit(limit)
                ) { snap, err ->
                    if (err != null) return@registerQueryListener
                    val list = snap?.documents?.mapNotNull { doc ->
                        runCatching { doc.toObject(OrderEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                    }.orEmpty()
                    mergeOrders(list)
                }
            }
        }
    }

    // 3. Job Applications (staff gets full list; applicants & job posters get filtered queries)
    if (isStaffAuth) {
        registerQueryListener(
            db.collection("job_applications").limit(limit)
        ) { snap, err ->
            if (err != null) {
                SafeLog.warn("RealtimeActivity", "JobApplications staff error: ${err.message}")
                return@registerQueryListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching { doc.toObject(JobApplicationEntity::class.java)?.copy(id = doc.id) }.getOrNull()
            }.orEmpty()
            if (list.isNotEmpty()) appState._jobApplications.value = list
        }
    } else {
        if (uid.isNotBlank()) {
            registerQueryListener(
                db.collection("job_applications").whereEqualTo("applicantId", uid).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(JobApplicationEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeJobApplications(list)
            }
        }
        if (normPhone.isNotBlank()) {
            registerQueryListener(
                db.collection("job_applications").whereEqualTo("applicantPhone", normPhone).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(JobApplicationEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeJobApplications(list)
            }
        }
    }

    // 4. Instant Requests & Offers
    fun mergeInstantRequests(incoming: List<InstantRequestEntity>) {
        if (incoming.isEmpty()) return
        val existing = appState._instantRequests.value
        val merged = (existing.filterNot { e -> incoming.any { it.id == e.id } } + incoming)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt }
        appState._instantRequests.value = merged
    }

    fun mergeRequestOffers(incoming: List<RequestOfferEntity>) {
        if (incoming.isEmpty()) return
        val existing = appState._requestOffers.value
        val merged = (existing.filterNot { e -> incoming.any { it.id == e.id } } + incoming)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt }
        appState._requestOffers.value = merged
    }

    if (isStaffAuth) {
        registerQueryListener(
            db.collection("instant_requests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
        ) { snap, err ->
            if (err != null) {
                SafeLog.warn("RealtimeActivity", "InstantRequests staff error: ${err.message}")
                return@registerQueryListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching { doc.toObject(InstantRequestEntity::class.java)?.copy(id = doc.id) }.getOrNull()
            }.orEmpty()
            if (list.isNotEmpty()) appState._instantRequests.value = list
        }
        registerQueryListener(
            db.collection("request_offers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(limit)
        ) { snap, err ->
            if (err != null) {
                SafeLog.warn("RealtimeActivity", "RequestOffers staff error: ${err.message}")
                return@registerQueryListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching { doc.toObject(RequestOfferEntity::class.java)?.copy(id = doc.id) }.getOrNull()
            }.orEmpty()
            if (list.isNotEmpty()) appState._requestOffers.value = list
        }
    } else {
        if (uid.isNotBlank()) {
            registerQueryListener(
                db.collection("instant_requests").whereEqualTo("userId", uid).limit(limit)
            ) { snap, err ->
                if (err != null) {
                    SafeLog.warn("RealtimeActivity", "InstantRequests userId error: ${err.message}")
                    return@registerQueryListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(InstantRequestEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeInstantRequests(list)
            }
            registerQueryListener(
                db.collection("request_offers").whereEqualTo("requestOwnerId", uid).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(RequestOfferEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeRequestOffers(list)
            }
            registerQueryListener(
                db.collection("request_offers").whereEqualTo("technicianId", uid).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(RequestOfferEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeRequestOffers(list)
            }
        }
        if (normPhone.isNotBlank()) {
            registerQueryListener(
                db.collection("instant_requests").whereEqualTo("userPhone", normPhone).limit(limit)
            ) { snap, err ->
                if (err != null) {
                    SafeLog.warn("RealtimeActivity", "InstantRequests userPhone error: ${err.message}")
                    return@registerQueryListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(InstantRequestEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeInstantRequests(list)
            }
            registerQueryListener(
                db.collection("request_offers").whereEqualTo("technicianId", "prov_$normPhone").limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(RequestOfferEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeRequestOffers(list)
            }
            registerQueryListener(
                db.collection("request_offers").whereEqualTo("technicianPhone", normPhone).limit(limit)
            ) { snap, err ->
                if (err != null) return@registerQueryListener
                val list = snap?.documents?.mapNotNull { doc ->
                    runCatching { doc.toObject(RequestOfferEntity::class.java)?.copy(id = doc.id) }.getOrNull()
                }.orEmpty()
                mergeRequestOffers(list)
            }
        }
        registerQueryListener(
            db.collection("instant_requests").whereEqualTo("status", "WAITING_FOR_OFFERS").limit(limit)
        ) { snap, err ->
            if (err != null) {
                SafeLog.warn("RealtimeActivity", "InstantRequests market error: ${err.message}")
                return@registerQueryListener
            }
            val list = snap?.documents?.mapNotNull { doc ->
                runCatching { doc.toObject(InstantRequestEntity::class.java)?.copy(id = doc.id) }.getOrNull()
            }.orEmpty()
            mergeInstantRequests(list)
        }
    }
}
