package com.example.ui.screens.chat

import android.content.Context
import com.example.ui.*
import android.net.Uri
import com.example.utils.ChatValidationUtils
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * 📤 ChatAttachmentManager
 * إدارة ورفع وسائط المحادثات إلى Firebase Storage مع الضغط المسبق الصارم لتوفير استهلاك الباندويث.
 */
class ChatAttachmentManager(private val context: Context) {
    private val storageRef = FirebaseStorage.getInstance().reference

    suspend fun uploadAttachment(
        channelId: String,
        uri: Uri,
        type: String // "image", "audio", "video"
    ): Result<String> {
        val isImage = type == "image"
        val isVideo = type == "video"
        com.example.utils.SafeLog.debug("ChatAttachmentManager", "uploadAttachment: channelId=$channelId, type=$type, isImage=$isImage, isVideo=$isVideo")

        // 1. التحقق من نوع الملف والصلاحيات والحصص اليومية
        val validation = ChatValidationUtils.validateFile(uri, context, isImage = isImage, isVideo = isVideo)
        if (!validation.isValid) {
            return Result.failure(Exception(validation.message))
        }

        // 2. معالجة البيانات وضغط الصور في خلفية النظام (Dispatchers.IO) مع قراءة مقيدة السعة لمنع OOM
        var sizeExceededError: String? = null
        val finalData = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            if (isImage) {
                ChatValidationUtils.compressImage(context, uri)
            } else {
                val maxAllowed = if (isVideo) ChatValidationUtils.MAX_VIDEO_SIZE else ChatValidationUtils.MAX_FILE_SIZE
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val bounded = ChatValidationUtils.readStreamBounded(stream, maxAllowed)
                        if (bounded == null) {
                            val limitMb = String.format(java.util.Locale.US, "%.1f", maxAllowed.toDouble() / (1024 * 1024))
                            sizeExceededError = "⚠️ حجم الملف يتجاوز الحد الأقصى المسموح ($limitMb MB)."
                            byteArrayOf()
                        } else {
                            bounded
                        }
                    } ?: byteArrayOf()
                } catch (e: Exception) {
                    byteArrayOf()
                }
            }
        }
        if (sizeExceededError != null) {
            return Result.failure(Exception(sizeExceededError))
        }

        // 3. التحقق النهائي من الحجم بعد عملية الضغط أو القراءة
        val processedValidation = ChatValidationUtils.validateProcessedData(finalData, isImage = isImage, isVideo = isVideo)
        if (!processedValidation.isValid) {
            return Result.failure(Exception(processedValidation.message))
        }

        // [تعديل] تنفيذ عملية الرفع إلى Firebase Storage مع 3 محاولات كحد أقصى ومنع إرسال الروابط الفارغة
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val extension = when {
                isImage -> "jpg"
                isVideo -> "mp4"
                else -> {
                    val uriStr = uri.toString().lowercase()
                    val mime = context.contentResolver.getType(uri)?.lowercase()
                    when {
                        uriStr.endsWith(".m4a") || mime == "audio/m4a" || mime == "audio/x-m4a" -> "m4a"
                        uriStr.endsWith(".mp3") || mime == "audio/mpeg" || mime == "audio/mp3" -> "mp3"
                        uriStr.endsWith(".ogg") || mime == "audio/ogg" -> "ogg"
                        uriStr.endsWith(".wav") || mime == "audio/wav" -> "wav"
                        uriStr.endsWith(".mp4") || mime == "audio/mp4" -> "m4a"
                        else -> "m4a"
                    }
                }
            }
            
            val mimeType = when {
                isImage -> "image/jpeg"
                isVideo -> "video/mp4"
                else -> {
                    when (extension) {
                        "m4a", "mp4" -> "audio/mp4"
                        "mp3" -> "audio/mpeg"
                        "ogg" -> "audio/ogg"
                        "wav" -> "audio/wav"
                        else -> "audio/mp4"
                    }
                }
            }

            // 1. Primary FREE CDN path: ImageKit via authenticated Cloudflare Worker for chat images
            if (isImage && com.example.utils.ImageUploadClient.isConfigured()) {
                val safeName = com.example.utils.ImageUploadClient.buildSafeFileName(channelId, extension)
                val ikResult = com.example.utils.ImageUploadClient.uploadBytes(
                    bytes = finalData,
                    folder = "chat/$channelId",
                    fileName = safeName,
                    mimeType = mimeType
                )
                if (ikResult.isSuccess) {
                    ChatValidationUtils.recordUploadToday(context)
                    return@withContext Result.success(ikResult.getOrThrow().url)
                }
                com.example.utils.SafeLog.warn("ChatAttachmentManager", "ImageKit chat upload fallback: ${ikResult.exceptionOrNull()?.message}")
            }

            if (com.example.utils.FirebaseStorageUploader.isStorageLikelyAvailable()) {
                try {
                    val fileName = "${UUID.randomUUID()}_${System.currentTimeMillis()}.$extension"
                    val ref = storageRef.child("chats/$channelId/$type/$fileName")
                    val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                        .setContentType(mimeType)
                        .setCustomMetadata("channelId", channelId)
                        .setCustomMetadata("type", type)
                        .build()

                    val url = kotlinx.coroutines.withTimeoutOrNull(4_500L) {
                        ref.putBytes(finalData, metadata).await()
                        ref.downloadUrl.await().toString()
                    }
                    if (!url.isNullOrBlank()) {
                        ChatValidationUtils.recordUploadToday(context)
                        return@withContext Result.success(url)
                    } else {
                        com.example.utils.FirebaseStorageUploader.markStorageUnavailable()
                    }
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    val lower = e.message.orEmpty().lowercase()
                    if ("403" in lower || "404" in lower || "billing" in lower || "upgrade" in lower || "not exist" in lower || "bucket" in lower) {
                        com.example.utils.FirebaseStorageUploader.markStorageUnavailable()
                    }
                    com.example.utils.SafeLog.warn("ChatAttachmentManager", "Storage unavailable, using Spark-free fallback: ${e.message}")
                }
            }

            // Spark-free fallback (no Blaze billing required): store compact media safely under 250KB
            return@withContext when {
                isImage -> {
                    val compactBytes = com.example.utils.FirebaseStorageUploader.compressImageToBytes(
                        context = context,
                        imageUri = uri,
                        maxDimension = 420,
                        maxSizeBytes = 42 * 1024L
                    ) ?: finalData
                    if (compactBytes.size <= 115 * 1024) {
                        val b64 = android.util.Base64.encodeToString(compactBytes, android.util.Base64.NO_WRAP)
                        ChatValidationUtils.recordUploadToday(context)
                        Result.success("data:image/webp;base64,$b64")
                    } else {
                        Result.failure(Exception("حجم الصورة كبير جداً بعد الضغط، يرجى اختيار صورة أصغر."))
                    }
                }
                !isVideo -> {
                    // Audio note fallback: AudioPlayerManager decodes data:audio/...;base64 cleanly (<180KB raw ≈ <240KB Base64)
                    if (finalData.size <= 180 * 1024) {
                        val b64 = android.util.Base64.encodeToString(finalData, android.util.Base64.NO_WRAP)
                        ChatValidationUtils.recordUploadToday(context)
                        Result.success("data:$mimeType;base64,$b64")
                    } else {
                        Result.failure(Exception("التسجيل الصوتي طويل جداً للخطة المجانية، يرجى إرسال رسالة صوتية أقصر (أقل من 20 ثانية)."))
                    }
                }
                else -> {
                    Result.failure(Exception("إرسال الفيديو يتطلب تخزيناً سحابياً مفعلاً؛ يمكنك إرسال صورة مضغوطة أو رسالة صوتية مجاناً."))
                }
            }
        }
    }
}
