package com.example.ui.helpers

import java.util.UUID

internal data class JoinRequestMeta(
    val requestType: String,
    val requestProfession: String,
    val adminNotifTitle: String,
    val entityLabel: String,
    val userEntityLabel: String
)

internal fun resolveJoinRequestMeta(catId: String, customCategoryName: String): JoinRequestMeta {
    val requestType = when (catId.uppercase()) {
        "STORE" -> "STORE"
        "MALL" -> "MALL"
        "RESTAURANT" -> "RESTAURANT"
        "MEDICAL" -> "MEDICAL"
        "PROPERTY" -> "PROPERTY"
        "JOB" -> "JOB"
        "JOB_SEEKER" -> "JOB_SEEKER"
        "CLIENT" -> "CLIENT"
        else -> if (catId.contains("وظيف", ignoreCase = true) ||
            customCategoryName.contains("باحث", ignoreCase = true) ||
            customCategoryName.contains("متقدم", ignoreCase = true)
        ) "JOB_SEEKER" else "PROVIDER"
    }
    val requestProfession = when (requestType) {
        "MALL" -> "MALL_OWNER"
        "STORE", "RESTAURANT", "MEDICAL" -> "STORE_OWNER"
        "PROPERTY" -> "PROPERTY_OWNER"
        "JOB" -> "JOB_POSTER"
        "JOB_SEEKER" -> "JOB_SEEKER"
        "CLIENT" -> "CLIENT"
        else -> "PROVIDER"
    }
    val adminNotifTitle = when (requestType) {
        "STORE" -> "🏪 طلب انضمام متجر جديد"
        "MALL" -> "🏬 طلب انضمام مول / مركز تجاري جديد"
        "RESTAURANT" -> "🍔 طلب انضمام مطعم / كافيه جديد"
        "MEDICAL" -> "🏥 طلب انضمام مركز طبي جديد"
        "PROPERTY" -> "🏠 طلب إضافة عقار جديد"
        "JOB" -> "💼 طلب إعلان وظيفة جديدة"
        "JOB_SEEKER" -> "💼 طلب انضمام متقدم للوظائف"
        "CLIENT" -> "👤 طلب تسجيل حساب عميل جديد"
        else -> "🔧 طلب انضمام فني جديد"
    }
    val entityLabel = when (requestType) {
        "STORE" -> "متجر / محل تجاري"
        "MALL" -> "مول / مركز تجاري"
        "RESTAURANT" -> "مطعم / كافيه"
        "MEDICAL" -> "مركز طبي / عيادة"
        "PROPERTY" -> "عقار"
        "JOB" -> "إعلان وظيفي"
        "JOB_SEEKER" -> "متقدم للوظيفة"
        "CLIENT" -> "عميل / مستخدم عادي"
        else -> "مهني / فني"
    }
    val userEntityLabel = when (requestType) {
        "STORE" -> "متجر / محل تجاري"
        "MALL" -> "مول / مركز تجاري"
        "RESTAURANT" -> "مطعم / كافيه"
        "MEDICAL" -> "مركز طبي / عيادة"
        "PROPERTY" -> "عقار"
        "JOB" -> "إعلان وظيفة"
        "JOB_SEEKER" -> "متقدم للوظيفة"
        "CLIENT" -> "حساب عميل"
        else -> "فني / مهني"
    }
    return JoinRequestMeta(requestType, requestProfession, adminNotifTitle, entityLabel, userEntityLabel)
}

internal fun buildPendingProviderMap(
    requestDocId: String,
    currentAuthUid: String,
    name: String,
    cleanPhone: String,
    catId: String,
    area: String,
    neighborhood: String,
    gpsCoords: String,
    parsedLat: Double,
    parsedLng: Double,
    encSelfie: String,
    encIdCard: String,
    finalWorkPhotos: List<String>,
    customCategoryName: String,
    securedPasswordHash: String,
    productAttachmentsJson: String,
    requestProfession: String,
    parsedExp: String,
    parsedQual: String,
    parsedDesc: String
): Map<String, Any> = mapOf(
    "id" to requestDocId,
    "uid" to currentAuthUid,
    "ownerId" to currentAuthUid,
    "name" to name,
    "phone" to cleanPhone,
    "categoryId" to catId,
    "area" to area,
    "localNeighborhood" to neighborhood,
    "gpsCoords" to gpsCoords,
    "latitude" to parsedLat,
    "longitude" to parsedLng,
    "status" to "PENDING",
    "selfiePhotoBase64" to encSelfie,
    "idPhotoBase64" to encIdCard,
    "workPhotosBase64" to finalWorkPhotos,
    "customCategoryName" to customCategoryName,
    "password" to "",
    "passwordHash" to securedPasswordHash,
    "productAttachmentsJson" to productAttachmentsJson,
    "profession" to requestProfession,
    "providerType" to requestProfession,
    "experienceYears" to parsedExp,
    "qualification" to parsedQual,
    "description" to parsedDesc
)

internal fun buildJoinRequestMap(
    requestDocId: String,
    currentAuthUid: String,
    requestType: String,
    name: String,
    cleanPhone: String,
    securedPasswordHash: String,
    area: String,
    neighborhood: String,
    gpsCoords: String,
    parsedLat: Double,
    parsedLng: Double,
    catId: String,
    customCategoryName: String,
    finalSelfie: String,
    finalIdCard: String,
    finalWorkPhotos: List<String>,
    parsedExp: String,
    parsedQual: String,
    parsedDesc: String
): Map<String, Any> {
    val now = System.currentTimeMillis()
    return mapOf(
        "id" to requestDocId,
        "uid" to currentAuthUid,
        "userId" to currentAuthUid,
        "type" to requestType,
        "status" to "PENDING",
        "approvalStatus" to "PENDING",
        "fullName" to name,
        "phone" to cleanPhone,
        "password" to "",
        "passwordHash" to securedPasswordHash,
        "city" to area,
        "area" to neighborhood,
        "neighborhood" to neighborhood,
        "gpsCoords" to gpsCoords,
        "latitude" to parsedLat,
        "longitude" to parsedLng,
        "categoryId" to catId,
        "categoryName" to customCategoryName.ifBlank { catId },
        "businessName" to (if (requestType in listOf("STORE", "MALL", "RESTAURANT", "MEDICAL")) name else ""),
        "ownerName" to name,
        "propertyTitle" to (if (requestType == "PROPERTY") (if (customCategoryName.isNotBlank()) "$customCategoryName ($name)" else "مكتب/عقار ($name)") else ""),
        "jobTitle" to (if (requestType == "JOB") customCategoryName.ifBlank { name } else ""),
        "companyName" to (if (requestType == "JOB") name else ""),
        "profileImage" to finalSelfie,
        "idCardImage" to finalIdCard,
        "workImages" to finalWorkPhotos,
        "experienceYears" to parsedExp,
        "qualification" to parsedQual,
        "description" to parsedDesc,
        "submittedAt" to now,
        "createdAt" to now,
        "updatedAt" to now
    )
}

internal fun buildAdminJoinNotification(
    meta: JoinRequestMeta,
    name: String,
    area: String,
    currentAuthUid: String,
    savedDocId: String
): Pair<String, Map<String, Any>> {
    val nowNotif = System.currentTimeMillis()
    val adminNotifId = UUID.randomUUID().toString()
    val adminNotif = mapOf(
        "id" to adminNotifId,
        "title" to meta.adminNotifTitle,
        "message" to "قدم $name طلب تسجيل جديد كـ (${meta.entityLabel}) في مدينة/منطقة $area.",
        "targetType" to "ADMIN_ONLY",
        "targetValue" to "ADMIN",
        "targetAudience" to "ADMIN_ONLY",
        "senderId" to currentAuthUid,
        "notificationType" to "JOIN_REQUEST",
        "relatedRequestId" to savedDocId,
        "isRead" to false,
        "fcmSent" to false,
        "timestamp" to nowNotif,
        "createdAt" to nowNotif
    )
    return adminNotifId to adminNotif
}
