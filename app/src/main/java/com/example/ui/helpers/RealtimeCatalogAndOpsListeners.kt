package com.example.ui.helpers

import com.example.data.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

internal fun parseStoreSnapshot(doc: DocumentSnapshot): StoreEntity? = try {
    val obj = doc.toObject(StoreEntity::class.java)
    if (obj != null) {
        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
        val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
        val appr = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false
        val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
        val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true
        val rec = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true
        val ver = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true
        val blk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
        val chatDis = doc.getBoolean("isChatDisabled") == true || doc.getBoolean("chatDisabled") == true
        obj.copy(
            id = doc.id,
            isDeleted = isDel,
            isActive = act,
            isApproved = appr,
            isPinned = pin,
            isVip = vip,
            isRecommended = rec,
            isVerified = ver,
            isBlocked = blk,
            isChatDisabled = chatDis,
            updatedAt = doc.getLong("updatedAt") ?: obj.updatedAt
        )
    } else null
} catch (e: Exception) {
    android.util.Log.w("RealtimeCatalog", "Store parse fallback for ${doc.id}: ${e.message}")
    try {
        StoreEntity(
            id = doc.id,
            sectionId = doc.getString("sectionId") ?: "stores",
            name = doc.getString("name") ?: "",
            description = doc.getString("description") ?: "",
            phone = doc.getString("phone") ?: "",
            categoryId = doc.getString("categoryId") ?: "",
            cityId = doc.getString("cityId") ?: "",
            localNeighborhood = doc.getString("localNeighborhood") ?: "",
            coverImage = doc.getString("coverImage") ?: "",
            logoImage = doc.getString("logoImage") ?: "",
            rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
            numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
            isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true,
            isPinned = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true,
            latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 15.3694,
            longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 44.1910,
            isDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true,
            isApproved = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false,
            isVip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true,
            isVerified = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true,
            isRecommended = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true,
            isBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true,
            medicalLicenseNo = doc.getString("medicalLicenseNo") ?: "",
            commercialRegisterNo = doc.getString("commercialRegisterNo") ?: "",
            providerType = doc.getString("providerType") ?: "",
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    } catch (ex: Exception) {
        android.util.Log.w("RealtimeCatalog", "Store fallback parse failed for ${doc.id}: ${ex.message}")
        null
    }
}

internal fun parsePropertySnapshot(doc: DocumentSnapshot): PropertyEntity? = try {
    val obj = doc.toObject(PropertyEntity::class.java)
    if (obj != null) {
        val isDel = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true
        val act = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true
        val appr = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false
        val pin = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true
        val vip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true
        val rec = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true
        val ver = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true
        val blk = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true
        obj.copy(
            id = doc.id,
            isDeleted = isDel,
            isActive = act,
            isApproved = appr,
            isPinned = pin,
            isVip = vip,
            isRecommended = rec,
            isVerified = ver,
            isBlocked = blk,
            updatedAt = doc.getLong("updatedAt") ?: obj.updatedAt
        )
    } else null
} catch (e: Exception) {
    android.util.Log.w("RealtimeCatalog", "Property parse fallback for ${doc.id}: ${e.message}")
    try {
        PropertyEntity(
            id = doc.id,
            sectionId = doc.getString("sectionId") ?: "properties",
            title = doc.getString("title") ?: "",
            description = doc.getString("description") ?: "",
            price = doc.getDouble("price") ?: doc.getLong("price")?.toDouble() ?: 0.0,
            currency = doc.getString("currency") ?: "YER",
            type = doc.getString("type") ?: "rent",
            propertyType = doc.getString("propertyType") ?: "apartment",
            phone = doc.getString("phone") ?: "",
            cityId = doc.getString("cityId") ?: "",
            localNeighborhood = doc.getString("localNeighborhood") ?: "",
            rating = (doc.getDouble("rating") ?: doc.getLong("rating")?.toDouble() ?: 5.0).toFloat(),
            numReviews = (doc.getLong("numReviews") ?: 0L).toInt(),
            isActive = doc.getBoolean("isActive") ?: doc.getBoolean("active") ?: true,
            isPinned = doc.getBoolean("isPinned") == true || doc.getBoolean("pinned") == true,
            latitude = doc.getDouble("latitude") ?: doc.getString("latitude")?.toDoubleOrNull() ?: 15.3694,
            longitude = doc.getDouble("longitude") ?: doc.getString("longitude")?.toDoubleOrNull() ?: 44.1910,
            isDeleted = doc.getBoolean("isDeleted") == true || doc.getBoolean("deleted") == true,
            isApproved = doc.getBoolean("isApproved") ?: doc.getBoolean("approved") ?: false,
            isVip = doc.getBoolean("isVip") == true || doc.getBoolean("vip") == true,
            isVerified = doc.getBoolean("isVerified") == true || doc.getBoolean("verified") == true,
            isRecommended = doc.getBoolean("isRecommended") == true || doc.getBoolean("recommended") == true,
            isBlocked = doc.getBoolean("isBlocked") == true || doc.getBoolean("blocked") == true,
            updatedAt = doc.getLong("updatedAt") ?: 0L
        )
    } catch (ex: Exception) {
        android.util.Log.w("RealtimeCatalog", "Property fallback parse failed for ${doc.id}: ${ex.message}")
        null
    }
}

internal fun RealtimeSyncHelper.registerCatalogAndOpsRealtimeListeners(
    db: FirebaseFirestore,
    appState: AppState
) {
    // Hydrate cached stores & properties synchronously with 0 reads before delta sync runs
    val appCtx = com.example.MyApplication.instance
    val cache = appCtx?.let { LocalAppCacheManager.getShared(it) }
    if (cache != null) {
        val cachedStores = cache.readTypedCache("stores", StoreEntity::class.java)
        if (cachedStores.isNotEmpty() && appState._stores.value.isEmpty()) {
            appState._stores.value = cachedStores.filter { !it.isDeleted && it.isApproved && it.isActive && !it.isBlocked }
        }
        val cachedProps = cache.readTypedCache("properties", PropertyEntity::class.java)
        if (cachedProps.isNotEmpty() && appState._properties.value.isEmpty()) {
            appState._properties.value = cachedProps.filter { !it.isDeleted && it.isApproved && it.isActive && !it.isBlocked }
        }
    }

    val fbUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }
    val cachedClaims = try {
        val tokenTask = fbUser?.getIdToken(false)
        if (tokenTask != null && tokenTask.isSuccessful) tokenTask.result?.claims else null
    } catch (_: Exception) {
        null
    }
    val isStaffByClaims = com.example.utils.AdminSecurityManager.resolveRoleFromFirebaseClaims(cachedClaims) != null
    val emailPrefix = fbUser?.email?.substringBefore("@").orEmpty()
    val emailLower = fbUser?.email.orEmpty().trim().lowercase()
    val isKnownStaffEmail = emailLower == com.example.utils.AdminSecurityManager.OWNER_EMAIL.lowercase() ||
        emailLower == com.example.utils.AdminSecurityManager.ADMIN_EMAIL.lowercase()
    val isStaffAuth = isStaffByClaims || (fbUser != null && !fbUser.isAnonymous && isKnownStaffEmail)

    val rawEmailPhone = emailPrefix
        .removePrefix("user_")
        .removePrefix("usr_")
        .takeIf { it.any(Char::isDigit) }
        .orEmpty()
    val userPhone = (fbUser?.phoneNumber?.takeIf { it.isNotBlank() } ?: rawEmailPhone)
        .takeIf { it.isNotBlank() }
        ?.let { AppPreferenceHelper.normalizePhoneNumber(it) }
        .orEmpty()

    val ioScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    // 7. Notifications (Staff gets full stream; regular/guest users query only permitted broadcast & personal targets)
    fun parseNotifications(snapshot: com.google.firebase.firestore.QuerySnapshot?): List<NotificationEntity> {
        if (snapshot == null) return emptyList()
        return snapshot.documents.mapNotNull { doc ->
            try {
                val obj = doc.toObject(NotificationEntity::class.java)
                val finalObj = if (obj != null && obj.id.isEmpty()) obj.copy(id = doc.id) else obj
                if (finalObj != null && finalObj.isValid()) finalObj else null
            } catch (e: Exception) {
                android.util.Log.w("RealtimeCatalog", "Notification parse error: ${e.message}")
                null
            }
        }
    }

    if (isStaffAuth) {
        registerQueryListener(
            db.collection("notifications").orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
        ) { snapshot, error ->
            if (error != null) {
                android.util.Log.w("RealtimeCatalog", "Staff notifications listener error: ${error.message}")
                return@registerQueryListener
            }
            if (snapshot != null) {
                ioScope.launch {
                    val notifs = parseNotifications(snapshot)
                        .distinctBy { it.id.ifBlank { "${it.title}_${it.timestamp}" } }
                        .sortedByDescending { it.timestamp }
                    appState._notifications.value = notifs
                }
            }
        }
    } else if (fbUser != null) {
        val publicNotifs = mutableListOf<NotificationEntity>()
        val personalNotifs = mutableListOf<NotificationEntity>()
        fun publishMergedNotifs() {
            appState._notifications.value = (publicNotifs + personalNotifs)
                .distinctBy { it.id.ifBlank { "${it.title}_${it.timestamp}" } }
                .sortedByDescending { it.timestamp }
        }

        registerQueryListener(
            db.collection("notifications")
                .whereEqualTo("targetValue", "ALL")
                .whereIn("targetType", listOf("ALL", "USERS", "PUBLIC"))
                .limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
        ) { snapshot, error ->
            if (error == null && snapshot != null) {
                ioScope.launch {
                    val notifs = parseNotifications(snapshot)
                    synchronized(publicNotifs) {
                        publicNotifs.clear()
                        publicNotifs.addAll(notifs)
                        publishMergedNotifs()
                    }
                }
            }
        }

        val personalTargets = buildList {
            if (fbUser.uid.isNotBlank()) add(fbUser.uid)
            if (userPhone.isNotBlank()) {
                add(userPhone)
                add("0$userPhone")
                add("+967$userPhone")
                add("967$userPhone")
            }
            if (rawEmailPhone.isNotBlank()) add(rawEmailPhone)
        }.distinct().take(10)

        if (personalTargets.isNotEmpty()) {
            registerQueryListener(
                db.collection("notifications")
                    .whereIn("targetValue", personalTargets)
                    .limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
            ) { snapshot, error ->
                if (error == null && snapshot != null) {
                    ioScope.launch {
                        val notifs = parseNotifications(snapshot)
                        synchronized(personalNotifs) {
                            personalNotifs.clear()
                            personalNotifs.addAll(notifs)
                            publishMergedNotifs()
                        }
                    }
                }
            }
        }
    }

    // 8. Chat Channels (Staff gets all; users query only channels matching their participants / participantUids)
    fun parseChatChannels(snapshot: com.google.firebase.firestore.QuerySnapshot?): List<ChatChannelEntity> {
        if (snapshot == null) return emptyList()
        return snapshot.documents.mapNotNull { doc ->
            try {
                doc.toObject(ChatChannelEntity::class.java)?.copy(id = doc.id)?.toCanonicalChannel()?.let { ch ->
                    if (ch.lastMessage.startsWith("enc::")) {
                        val dec = try {
                            com.example.utils.ChatCryptoManager.decrypt(ch.lastMessage, ch.id)
                        } catch (_: Exception) {
                            ch.lastMessage
                        }
                        ch.copy(lastMessage = dec)
                    } else ch
                }
            } catch (e: Exception) {
                android.util.Log.w("RealtimeCatalog", "ChatChannel parse error: ${e.message}")
                null
            }
        }
    }

    if (isStaffAuth) {
        registerQueryListener(
            db.collection("chat_channels").orderBy("timestamp", Query.Direction.DESCENDING)
                .limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
        ) { snapshot, error ->
            appState._isChatChannelsLoading.value = false
            if (error != null) {
                android.util.Log.w("RealtimeCatalog", "Staff chat_channels listener error: ${error.message}")
                return@registerQueryListener
            }
            if (snapshot != null) {
                ioScope.launch {
                    val channels = parseChatChannels(snapshot)
                        .sortedByDescending { it.lastMessageTime.coerceAtLeast(it.timestamp) }
                    appState._chatChannels.value = channels
                }
            }
        }
    } else if (fbUser != null) {
        val byParticipant = mutableListOf<ChatChannelEntity>()
        val byUid = mutableListOf<ChatChannelEntity>()
        fun publishMergedChannels() {
            appState._chatChannels.value = (byParticipant + byUid)
                .distinctBy { it.id }
                .sortedByDescending { it.lastMessageTime.coerceAtLeast(it.timestamp) }
        }

        val participantCandidates = listOfNotNull(
            fbUser.uid.takeIf { it.isNotBlank() },
            userPhone.takeIf { it.isNotBlank() },
            emailPrefix.takeIf { it.isNotBlank() },
            userPhone.takeIf { it.isNotBlank() }?.let { "prov_$it" },
            userPhone.takeIf { it.isNotBlank() }?.let { "store_$it" },
            userPhone.takeIf { it.isNotBlank() }?.let { "prop_$it" },
            emailPrefix.takeIf { it.isNotBlank() }?.let { "prov_$it" },
            emailPrefix.takeIf { it.isNotBlank() }?.let { "store_$it" },
            emailPrefix.takeIf { it.isNotBlank() }?.let { "prop_$it" }
        ).distinct().take(10)

        if (participantCandidates.isNotEmpty()) {
            registerQueryListener(
                db.collection("chat_channels")
                    .whereArrayContainsAny("participants", participantCandidates)
                    .limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
            ) { snapshot, error ->
                appState._isChatChannelsLoading.value = false
                if (error == null && snapshot != null) {
                    ioScope.launch {
                        val parsed = parseChatChannels(snapshot)
                        synchronized(byParticipant) {
                            byParticipant.clear()
                            byParticipant.addAll(parsed)
                            publishMergedChannels()
                        }
                    }
                }
            }
        }

        if (fbUser.uid.isNotBlank()) {
            registerQueryListener(
                db.collection("chat_channels")
                    .whereArrayContains("participantUids", fbUser.uid)
                    .limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
            ) { snapshot, error ->
                appState._isChatChannelsLoading.value = false
                if (error == null && snapshot != null) {
                    ioScope.launch {
                        val parsed = parseChatChannels(snapshot)
                        synchronized(byUid) {
                            byUid.clear()
                            byUid.addAll(parsed)
                            publishMergedChannels()
                        }
                    }
                }
            }
        }
        if (participantCandidates.isEmpty() && fbUser.uid.isBlank()) {
            appState._isChatChannelsLoading.value = false
        }
    } else {
        appState._isChatChannelsLoading.value = false
    }

    // 9. Pending Providers (Realtime Listener 9 - Staff gets active review queue, user gets own requests)
    val pendingQuery = when {
        isStaffAuth -> db.collection("pending_providers").limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
        userPhone.isNotBlank() -> db.collection("pending_providers").whereEqualTo("phone", userPhone).limit(5)
        else -> null
    }
    if (pendingQuery != null) {
        registerQueryListener(pendingQuery) { snapshot, error ->
            if (error != null) {
                android.util.Log.e("RealtimeCatalog", "pending_providers listener error: ${error.code} ${error.message}")
                return@registerQueryListener
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    try {
                        val parsed = doc.toObject(PendingProviderEntity::class.java)
                        val resolvedTs = parsed?.timestamp?.takeIf { it > 0L }
                            ?: doc.getLong("createdAt")
                            ?: doc.getLong("submittedAt")
                            ?: 0L
                        parsed?.copy(id = doc.id, timestamp = resolvedTs)
                    } catch (e: Exception) {
                        try {
                            PendingProviderEntity(
                                id = doc.id,
                                name = doc.getString("name") ?: doc.getString("ownerName") ?: "",
                                phone = doc.getString("phone") ?: "",
                                categoryId = doc.getString("categoryId") ?: "",
                                area = doc.getString("area") ?: "",
                                localNeighborhood = doc.getString("localNeighborhood") ?: "",
                                status = doc.getString("status") ?: "PENDING",
                                reason = doc.getString("reason") ?: "",
                                profession = doc.getString("profession") ?: "",
                                providerType = doc.getString("providerType") ?: "",
                                customCategoryName = doc.getString("customCategoryName") ?: "",
                                specialization = doc.getString("specialization") ?: "",
                                passwordHash = doc.getString("passwordHash") ?: doc.getString("password") ?: "",
                                selfiePhotoBase64 = doc.getString("selfiePhotoBase64") ?: "",
                                idPhotoBase64 = doc.getString("idPhotoBase64") ?: "",
                                workPhotosBase64 = (doc.get("workPhotosBase64") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                                productAttachmentsJson = doc.getString("productAttachmentsJson") ?: "",
                                gpsCoords = doc.getString("gpsCoords") ?: "",
                                latitude = doc.getDouble("latitude") ?: 0.0,
                                longitude = doc.getDouble("longitude") ?: 0.0,
                                experienceYears = doc.getString("experienceYears") ?: "",
                                qualification = doc.getString("qualification") ?: "",
                                description = doc.getString("description") ?: "",
                                timestamp = doc.getLong("timestamp") ?: doc.getLong("createdAt") ?: 0L
                            )
                        } catch (ex: Exception) {
                            null
                        }
                    }
                }
                appState._pendingProviders.value = fetched
            }
        }
    }

    // 10. Registered Users (Realtime Listener 10 - Staff only to prevent PERMISSION_DENIED on guest startup)
    if (isStaffAuth) {
        registerQueryListener(db.collection("registered_users").limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)) { snapshot, error ->
            if (error != null) {
                android.util.Log.e("RealtimeCatalog", "registered_users listener error: ${error.code} ${error.message}")
                return@registerQueryListener
            }
            if (snapshot != null) {
                val fetched = snapshot.documents.mapNotNull { doc ->
                    val data = doc.data?.toMutableMap() ?: mutableMapOf()
                    data["id"] = doc.id
                    data
                }
                appState._registeredUsersList.value = fetched
                appState._registeredUsersCount.value = fetched.size
            }
        }
    }

    // 11. Fallback Sync from join_requests collection
    val joinReqQuery = when {
        isStaffAuth -> db.collection("join_requests").whereEqualTo("status", "PENDING").limit(RealtimeSyncHelper.REALTIME_QUERY_LIMIT)
        userPhone.isNotBlank() -> db.collection("join_requests").whereEqualTo("phone", userPhone).limit(5)
        else -> null
    }
    if (joinReqQuery != null) {
        registerQueryListener(joinReqQuery) { snapshot, error ->
            if (error != null) {
                android.util.Log.e("RealtimeCatalog", "join_requests listener error: ${error.code} ${error.message}")
                return@registerQueryListener
            }
            if (snapshot != null) {
                val currentPending = appState._pendingProviders.value.associateBy { it.id }.toMutableMap()
                var updated = false
                snapshot.documents.forEach { doc ->
                    val docId = doc.id
                    if (!currentPending.containsKey(docId)) {
                        val type = doc.getString("type") ?: "CLIENT"
                        val phone = doc.getString("phone") ?: ""
                        val name = doc.getString("fullName")
                            ?.takeIf { it.isNotBlank() }
                            ?: doc.getString("name")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("businessName")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("propertyTitle")?.takeIf { it.isNotBlank() }
                            ?: doc.getString("jobTitle")?.takeIf { it.isNotBlank() }
                            ?: "طلب انضمام جديد"
                        val city = doc.getString("city") ?: doc.getString("area") ?: ""
                        val neighborhood = doc.getString("neighborhood") ?: doc.getString("area") ?: ""
                        val catId = doc.getString("categoryId")?.takeIf { it.isNotBlank() } ?: type
                        val customCat = doc.getString("categoryName") ?: ""
                        val docStatus = doc.getString("status") ?: doc.getString("approvalStatus") ?: "PENDING"
                        val entity = PendingProviderEntity(
                            id = docId,
                            name = name,
                            phone = phone,
                            categoryId = catId,
                            customCategoryName = customCat,
                            area = city,
                            localNeighborhood = neighborhood,
                            status = docStatus,
                            reason = doc.getString("rejectionReason") ?: "",
                            profession = when (type.uppercase()) {
                                "STORE", "RESTAURANT", "MEDICAL" -> "STORE_OWNER"
                                "MALL" -> "MALL_OWNER"
                                "PROPERTY" -> "PROPERTY_OWNER"
                                "JOB" -> "JOB_POSTER"
                                "JOB_SEEKER" -> "JOB_SEEKER"
                                "CLIENT" -> "CLIENT"
                                else -> type
                            },
                            providerType = type,
                            passwordHash = doc.getString("passwordHash") ?: "",
                            selfiePhotoBase64 = doc.getString("profileImage") ?: doc.getString("logoImage") ?: "",
                            idPhotoBase64 = doc.getString("idCardImage") ?: "",
                            workPhotosBase64 = (doc.get("workImages") as? List<*>)?.mapNotNull { it as? String } ?: emptyList(),
                            timestamp = doc.getLong("submittedAt") ?: doc.getLong("createdAt") ?: 0L
                        )
                        currentPending[docId] = entity
                        updated = true
                    }
                }
                if (updated) {
                    appState._pendingProviders.value = currentPending.values.toList()
                }
            }
        }
    }
}
