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
        android.util.Log.d("ChatAttachmentManager", "uploadAttachment: channelId=$channelId, type=$type, isImage=$isImage, isVideo=$isVideo")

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

            var uploadAttempt = 0
            var lastException: Exception? = null
            while (uploadAttempt < 3) {
                uploadAttempt++
                try {
                    
                    val fileName = "${UUID.randomUUID()}_${System.currentTimeMillis()}.$extension"
                    val ref = storageRef.child("chats/$channelId/$type/$fileName")
                    val metadata = com.google.firebase.storage.StorageMetadata.Builder()
                        .setContentType(mimeType)
                        .setCustomMetadata("channelId", channelId)
                        .setCustomMetadata("type", type)
                        .build()

                    android.util.Log.d("ChatAttachmentManager", "Uploading ${finalData.size / 1024} KB to Firebase at ${ref.path} (attempt $uploadAttempt)...")
                    ref.putBytes(finalData, metadata).await()
                    
                    val url = ref.downloadUrl.await().toString()
                    if (url.isBlank()) throw Exception("رابط التحميل فارغ")
                    
                    // تسجيل استهلاك الحصة اليومية بعد نجاح الرفع
                    ChatValidationUtils.recordUploadToday(context)
                    
                    return@withContext Result.success(url)
                } catch (ce: kotlinx.coroutines.CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    lastException = e
                    android.util.Log.e("ChatAttachmentManager", "Firebase Upload Attempt $uploadAttempt Error", e)
                    if (uploadAttempt < 3) {
                        kotlinx.coroutines.delay(800L * uploadAttempt)
                    }
                }
            }
            // [إصلاح نهائي] منع إرسال Base64 data URL كحل نهائي وتغيير الحالة إلى FAILED عند الفشل بعد 3 محاولات
            Result.failure(Exception("تعذر رفع الملف إلى السيرفر بعد 3 محاولات: ${lastException?.localizedMessage ?: "خطأ في الشبكة"}"))
        }
    }
}

