package com.example.utils

import com.example.data.RatingEntity
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

/**
 * ⭐ Reviews & Ratings Engine
 * - يربط التقييمات بالحجوزات المكتملة حصراً (COMPLETED) ويمنع التكرار (isRated = true).
 * - تقييم متعدد الأبعاد (الجودة، السرعة، الاحترافية، مناسبة السعر).
 * - التصويت على التقييمات (مفيد / غير مفيد).
 * - ردود المزودين على التقييمات وإمكانية الإبلاغ.
 * - ترشيد استهلاك Firebase بالاعتماد على الكاش المحلي.
 */
object ReviewsAndRatingsEngine {

    private val db: FirebaseFirestore
        get() = FirebaseFirestore.getInstance()

    // Local In-Memory Cache to minimize Firestore reads on Free Tier
    private val reviewsCache = java.util.concurrent.ConcurrentHashMap<String, List<RatingEntity>>()

    // 1. Multi-Dimensional Rating Criteria Model
    data class MultiDimensionalRating(
        val quality: Float = 5.0f,
        val speed: Float = 5.0f,
        val professionalism: Float = 5.0f,
        val priceFairness: Float = 5.0f
    ) {
        fun calculateOverallAverage(): Float {
            val sum = quality + speed + professionalism + priceFairness
            return (sum / 4.0f).coerceIn(1.0f, 5.0f)
        }
    }

    private fun isGuestIdentifier(userId: String): Boolean {
        val clean = userId.trim().lowercase()
        return clean.isBlank() || clean == "guest" || clean.startsWith("guest_") || clean.startsWith("usr_guest_")
    }

    private fun doesCallerOwnBooking(doc: com.google.firebase.firestore.DocumentSnapshot, userId: String): Boolean {
        val cleanUser = userId.trim()
        if (isGuestIdentifier(cleanUser)) return false
        val normUser = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(cleanUser)
        val bookingOwners = listOfNotNull(
            doc.getString("customerId"),
            doc.getString("clientId"),
            doc.getString("customerPhone"),
            doc.getString("clientPhone"),
            doc.getString("userPhone")
        ).filter { it.isNotBlank() }
        if (bookingOwners.isEmpty()) return false
        return bookingOwners.any { candidate ->
            val cleanCand = candidate.trim()
            val normCand = com.example.domain.usecases.ValidatePhoneUseCase.normalizePhone(cleanCand)
            cleanCand == cleanUser || (normUser.isNotBlank() && normCand == normUser)
        }
    }

    // 2. Verified Booking Check
    fun verifyCompletedBookingEligibility(
        userId: String,
        bookingId: String,
        onResult: (Boolean, String?) -> Unit
    ) {
        if (bookingId.isBlank()) {
            onResult(false, "عفواً، لا يمكن التقييم إلا برقم حجز مكتمل وصحيح.")
            return
        }
        if (isGuestIdentifier(userId)) {
            onResult(false, "يرجى تسجيل الدخول بحسابك أولاً لتقييم الخدمة.")
            return
        }

        db.collection("bookings")
            .document(bookingId)
            .get()
            .addOnSuccessListener { doc ->
                if (!doc.exists()) {
                    onResult(false, "الحجز غير موجود في النظام.")
                    return@addOnSuccessListener
                }

                val status = doc.getString("status") ?: ""
                val isRated = doc.getBoolean("isRated") ?: false

                if (!doesCallerOwnBooking(doc, userId)) {
                    onResult(false, "⛔ غير مصرح: لا يمكنك تقييم حجز لا يخص حسابك.")
                } else if (status != "COMPLETED") {
                    onResult(false, "لا يمكنك التقييم إلا بعد إكمال وإنجاز الخدمة فعلياً (حالة الحجز مكتمل).")
                } else if (isRated) {
                    onResult(false, "لقد قمت بتقييم هذه الخدمة مسبقاً! شكراً لمشاركتك.")
                } else {
                    onResult(true, null)
                }
            }
            .addOnFailureListener {
                onResult(false, "تعذر التحقق من حالة الحجز: ${it.localizedMessage}")
            }
    }

    // 3. Submit Verified Multi-Dimensional Rating
    fun submitVerifiedReview(
        bookingId: String,
        userId: String,
        userName: String,
        userPhone: String = "",
        targetId: String,
        targetType: String = "PROVIDER",
        comment: String,
        ratings: MultiDimensionalRating,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (bookingId.isBlank()) {
            onError("عفواً، لا يمكن التقييم إلا برقم حجز مكتمل وصحيح.")
            return
        }
        if (isGuestIdentifier(userId)) {
            onError("يرجى تسجيل الدخول بحسابك أولاً لتقييم الخدمة.")
            return
        }
        val fbUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (fbUser == null || fbUser.isAnonymous) {
            onError("يرجى تسجيل الدخول بحساب موثق لإرسال التقييم.")
            return
        }

        val reviewId = EntityIdGenerator.generateReviewId()
        val overallAvg = ratings.calculateOverallAverage()
        val ratingEntity = RatingEntity(
            id = reviewId,
            targetId = targetId,
            targetType = targetType,
            userId = userId,
            userName = userName.ifEmpty { "عميل معتمد" },
            userPhone = userPhone,
            bookingId = bookingId,
            rating = overallAvg,
            qualityRating = ratings.quality,
            speedRating = ratings.speed,
            professionalismRating = ratings.professionalism,
            priceFairnessRating = ratings.priceFairness,
            comment = comment.trim(),
            isApproved = true,
            timestamp = System.currentTimeMillis()
        )

        val bookingRef = db.collection("bookings").document(bookingId)
        val ratingRef = db.collection("ratings").document(reviewId)
        db.runTransaction { tx ->
            val doc = tx.get(bookingRef)
            if (!doc.exists()) {
                throw IllegalStateException("الحجز غير موجود في النظام.")
            }
            if (!doesCallerOwnBooking(doc, userId)) {
                throw IllegalStateException("⛔ غير مصرح: لا يمكنك تقييم حجز لا يخص حسابك.")
            }
            val status = doc.getString("status") ?: ""
            val isRated = doc.getBoolean("isRated") ?: false
            if (status != "COMPLETED") {
                throw IllegalStateException("لا يمكنك التقييم إلا بعد إكمال وإنجاز الخدمة فعلياً (حالة الحجز مكتمل).")
            }
            if (isRated) {
                throw IllegalStateException("لقد قمت بتقييم هذه الخدمة مسبقاً! شكراً لمشاركتك.")
            }
            tx.set(ratingRef, ratingEntity)
            tx.update(bookingRef, mapOf("isRated" to true, "ratingId" to reviewId))
            null
        }.addOnSuccessListener {
            reviewsCache.remove(targetId)
            recalculateRatingOnSpark(targetId, targetType)
            onSuccess()
        }.addOnFailureListener {
            onError(it.localizedMessage ?: "فشل حفظ التقييم")
        }
    }

    private fun recalculateRatingOnSpark(targetId: String, targetType: String) {
        if (targetId.isBlank()) return
        val colName = when {
            targetType.equals("PROPERTY", ignoreCase = true) -> "properties"
            targetType.equals("STORE", ignoreCase = true) ||
                targetType.equals("RESTAURANT", ignoreCase = true) ||
                targetType.equals("MEDICAL", ignoreCase = true) -> "stores"
            else -> "providers"
        }
        db.collection("ratings").whereEqualTo("targetId", targetId).limit(200).get()
            .addOnSuccessListener { snap ->
                val ratings = snap.documents.mapNotNull { it.toObject(RatingEntity::class.java) }
                if (ratings.isEmpty()) return@addOnSuccessListener
                val count = ratings.size
                val avg = (ratings.map { it.rating }.sum() / count).coerceIn(1.0f, 5.0f)
                db.collection(colName).document(targetId).update(
                    mapOf(
                        "rating" to avg,
                        "averageRating" to avg,
                        "numReviews" to count,
                        "reviewsCount" to count,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
            }
    }

    // 4. Submit Provider Reply
    fun submitProviderReply(
        reviewId: String,
        replyText: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (replyText.isBlank()) {
            onError("الرجاء كتابة نص الرد أولاً")
            return
        }
        val fbUser = runCatching { com.google.firebase.auth.FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (fbUser == null || fbUser.isAnonymous) {
            onError("⛔ غير مصرح: يجب تسجيل الدخول للرد على التقييمات")
            return
        }

        db.collection("ratings")
            .document(reviewId)
            .update(
                mapOf(
                    "reply" to replyText.trim(),
                    "replyTimestamp" to System.currentTimeMillis(),
                    "repliedByUid" to fbUser.uid
                )
            )
            .addOnSuccessListener {
                reviewsCache.clear()
                onSuccess()
            }
            .addOnFailureListener { onError(it.localizedMessage ?: "فشل حفظ الرد") }
    }

    fun getCachedReviews(targetId: String): List<RatingEntity>? = reviewsCache[targetId]

    fun loadTargetReviews(
        targetId: String,
        forceRefresh: Boolean = false,
        onResult: (List<RatingEntity>) -> Unit
    ) {
        if (!forceRefresh) {
            reviewsCache[targetId]?.let { cached ->
                onResult(cached)
                return
            }
        }
        db.collection("ratings")
            .whereEqualTo("targetId", targetId)
            .limit(50)
            .get()
            .addOnSuccessListener { snap ->
                val list = snap.documents
                    .mapNotNull { it.toObject(RatingEntity::class.java) }
                    .sortedByDescending { it.timestamp }
                if (reviewsCache.size > 200) reviewsCache.clear()
                reviewsCache[targetId] = list
                onResult(list)
            }
            .addOnFailureListener {
                onResult(reviewsCache[targetId] ?: emptyList())
            }
    }

    // 5. Vote Review as Helpful / Unhelpful
    fun voteReviewHelpful(
        reviewId: String,
        userId: String,
        isHelpful: Boolean,
        onSuccess: (newHelpful: Int, newUnhelpful: Int) -> Unit,
        onError: (String) -> Unit
    ) {
        if (userId.isBlank()) {
            onError("يجب تسجيل الدخول للتصويت على التقييم")
            return
        }

        val ref = db.collection("ratings").document(reviewId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            if (!snap.exists()) throw IllegalStateException("التقييم غير موجود")
            if (snap.getString("userId") == userId) throw IllegalStateException("لا يمكنك التصويت على تقييمك")
            val helpful = (snap.get("helpfulUserIds") as? List<*>)?.filterIsInstance<String>()?.toMutableList() ?: mutableListOf()
            val unhelpful = (snap.get("unhelpfulUserIds") as? List<*>)?.filterIsInstance<String>()?.toMutableList() ?: mutableListOf()
            if (isHelpful) {
                if (!helpful.remove(userId)) {
                    helpful.add(userId)
                    unhelpful.remove(userId)
                }
            } else {
                if (!unhelpful.remove(userId)) {
                    unhelpful.add(userId)
                    helpful.remove(userId)
                }
            }
            tx.update(ref, mapOf(
                "helpfulUserIds" to helpful,
                "unhelpfulUserIds" to unhelpful,
                "helpfulCount" to helpful.size,
                "unhelpfulCount" to unhelpful.size
            ))
            helpful.size to unhelpful.size
        }.addOnSuccessListener { (h, u) ->
            onSuccess(h, u)
        }.addOnFailureListener {
            onError(it.localizedMessage ?: "فشل تحديث التصويت")
        }
    }

    // 6. Report Abusive Review
    fun reportAbusiveReview(
        reviewId: String,
        reporterUserId: String,
        reason: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (reason.isBlank()) {
            onError("الرجاء تحديد سبب الإبلاغ")
            return
        }

        val reportId = EntityIdGenerator.generate("REP")
        val reportPayload = hashMapOf<String, Any?>(
            "id" to reportId,
            "reviewId" to reviewId,
            "reporterUserId" to reporterUserId,
            "reason" to reason.trim(),
            "status" to "PENDING",
            "timestamp" to System.currentTimeMillis()
        )

        db.collection("review_reports")
            .document(reportId)
            .set(reportPayload)
            .addOnSuccessListener {
                db.collection("ratings").document(reviewId).update(
                    mapOf(
                        "isReported" to true,
                        "reportReason" to reason.trim()
                    )
                )
                onSuccess()
            }
            .addOnFailureListener { onError(it.localizedMessage ?: "فشل إرسال البلاغ") }
    }
}
