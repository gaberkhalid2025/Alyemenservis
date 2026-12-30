package com.example.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

object ImageUtils {
    private fun decodeUriSafely(context: Context, uri: Uri, maxDimensionPx: Int): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            } ?: return null

            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            var sampleSize = 1
            if (srcW > maxDimensionPx || srcH > maxDimensionPx) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while ((halfW / sampleSize) >= maxDimensionPx || (halfH / sampleSize) >= maxDimensionPx) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        } catch (oom: OutOfMemoryError) {
            com.example.utils.SafeLog.error("ImageUtils", "OOM decoding uri bitmap: ${oom.message}")
            null
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("ImageUtils", "decodeUriSafely failed: ${e.message}")
            null
        }
    }

    fun uriToBase64(
        context: Context,
        uri: Uri,
        maxWidth: Int = 600,
        quality: Int = 60
    ): String {
        return try {
            val targetMax = maxWidth.coerceAtMost(600)
            val originalBitmap = decodeUriSafely(context, uri, targetMax) ?: return ""
            val finalQuality = quality.coerceAtMost(60)

            val ratio = originalBitmap.width.toFloat() / originalBitmap.height.coerceAtLeast(1).toFloat()
            val targetWidth = minOf(targetMax, originalBitmap.width).coerceAtLeast(1)
            val targetHeight = (targetWidth / ratio).toInt().coerceIn(1, 600)

            val scaledBitmap = Bitmap.createScaledBitmap(originalBitmap, targetWidth, targetHeight, true)

            val outputStream = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, finalQuality, outputStream)

            if (scaledBitmap != originalBitmap) {
                if (!originalBitmap.isRecycled) originalBitmap.recycle()
            }
            if (!scaledBitmap.isRecycled) scaledBitmap.recycle()

            val bytes = outputStream.toByteArray()
            if (bytes.size > 1.5 * 1024 * 1024) {
                // Hard cap 1.5MB
                return ""
            }

            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            com.example.utils.SafeLog.warn("ImageUtils", "uriToBase64 failed: ${e.message}")
            ""
        }
    }

    fun uriToCompressedBase64(context: Context, uri: Uri, maxWidth: Int = 600, maxHeight: Int = 600, quality: Int = 60): String {
        return uriToBase64(context, uri, maxWidth, quality)
    }

    suspend fun compressAndOptimizeImage(
        context: Context,
        uri: Uri,
        maxWidth: Int = 800,
        maxHeight: Int = 800,
        quality: Int = 80,
        maxSizeKB: Int = 200
    ): String {
        return withContext(Dispatchers.IO) {
            try {
                val bitmap = decodeUriSafely(context, uri, maxOf(maxWidth, maxHeight)) ?: return@withContext ""
                
                val scaledBitmap = if (bitmap.width > maxWidth || bitmap.height > maxHeight) {
                    val ratio = minOf(maxWidth.toFloat() / bitmap.width, maxHeight.toFloat() / bitmap.height)
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * ratio).toInt().coerceAtLeast(1),
                        (bitmap.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap
                
                var currentQuality = quality
                var compressedBytes: ByteArray
                var outputStream: ByteArrayOutputStream
                
                do {
                    outputStream = ByteArrayOutputStream()
                    scaledBitmap.compress(Bitmap.CompressFormat.JPEG, currentQuality, outputStream)
                    compressedBytes = outputStream.toByteArray()
                    currentQuality -= 10
                } while (compressedBytes.size > maxSizeKB * 1024 && currentQuality >= 20)
                
                if (scaledBitmap != bitmap) {
                    if (!bitmap.isRecycled) bitmap.recycle()
                }
                if (!scaledBitmap.isRecycled) scaledBitmap.recycle()

                Base64.encodeToString(compressedBytes, Base64.DEFAULT)
            } catch (e: Exception) {
                com.example.utils.SafeLog.warn("ImageUtils", "compressAndOptimizeImage failed: ${e.message}")
                ""
            }
        }
    }

    /**
     * Safely decodes a Base64 (or data URI) image with inSampleSize downsampling and OOM guard.
     */
    fun decodeBase64BitmapSafely(raw: String?, maxDimensionPx: Int = 720): Bitmap? {
        if (raw.isNullOrBlank()) return null
        return try {
            val cleanBase64 = if (raw.contains(",")) raw.substringAfter(",") else raw
            val trimmed = cleanBase64.trim()
            if (trimmed.isEmpty()) return null
            val bytes = Base64.decode(trimmed, Base64.DEFAULT)
            if (bytes.isEmpty()) return null

            val boundsOpts = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            var sampleSize = 1
            if (srcW > maxDimensionPx || srcH > maxDimensionPx) {
                val halfW = srcW / 2
                val halfH = srcH / 2
                while ((halfW / sampleSize) >= maxDimensionPx || (halfH / sampleSize) >= maxDimensionPx) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        } catch (oom: OutOfMemoryError) {
            com.example.utils.SafeLog.error("ImageUtils", "OOM decoding Base64 image: ${oom.message}")
            null
        } catch (e: Exception) {
            com.example.utils.SafeLog.debug("ImageUtils", "decodeBase64BitmapSafely failed: ${e.message}")
            null
        }
    }
}

object ImageOptimizationUtils {
    suspend fun compressAndOptimizeImage(
        context: Context,
        uri: Uri,
        maxWidth: Int = 800,
        maxHeight: Int = 800,
        quality: Int = 80,
        maxSizeKB: Int = 200
    ): String {
        return ImageUtils.compressAndOptimizeImage(context, uri, maxWidth, maxHeight, quality, maxSizeKB)
    }
}

fun convertGenericUriToBase64(context: Context, uri: Uri): String {
    return ImageUtils.uriToBase64(context, uri)
}

fun convertBitmapToBase64(bitmap: Bitmap): String {
    return try {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 75, outputStream)
        Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        ""
    }
}

fun compressAndResizeImageUri(context: Context, uri: Uri, maxDimension: Int = 800, quality: Int = 70): String {
    return ImageUtils.uriToBase64(context, uri, maxDimension, quality)
}
