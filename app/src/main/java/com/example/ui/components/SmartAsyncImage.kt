package com.example.ui.components

import android.graphics.BitmapFactory
import com.example.ui.*
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest

/**
 * 🌟 Universal Smart Image Renderer & Optimizer
 * تحسينات الأداء وتوفير البيانات:
 * 1. Memory Cache + Disk Cache Policy لتوفير استهلاك باقة الإنترنت والتحميل السريع
 * 2. Crossfade animations + Shimmer Skeleton أثناء التحميل
 * 3. Base64 fallback & Attractive placeholder graphics
 */
@Composable
fun SmartAsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    fallbackPlaceholderColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    placeholderIconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    fallbackEmoji: String = "✨"
) {
    val rawModelStr = (model as? String)?.trim() ?: ""
    val modelStr = remember(rawModelStr) {
        val httpsUrl = if (rawModelStr.startsWith("http://", ignoreCase = true)) {
            "https://" + rawModelStr.substring(7)
        } else {
            rawModelStr
        }
        com.example.utils.ImageKitUrl.thumb(httpsUrl, widthPx = 400)
    }

    val isBase64 = remember(modelStr) {
        modelStr.isNotBlank() &&
                !modelStr.startsWith("http://", ignoreCase = true) &&
                !modelStr.startsWith("https://", ignoreCase = true) &&
                !modelStr.startsWith("content://", ignoreCase = true) &&
                !modelStr.startsWith("file://", ignoreCase = true)
    }

    if (isBase64) {
        val base64Bitmap: ImageBitmap? by androidx.compose.runtime.produceState<ImageBitmap?>(
            initialValue = null,
            key1 = modelStr
        ) {
            value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.example.utils.ImageUtils.decodeBase64BitmapSafely(modelStr, maxDimensionPx = 720)?.asImageBitmap()
            }
        }

        val loadedBase64Bitmap = base64Bitmap
        if (loadedBase64Bitmap != null) {
            Image(
                bitmap = loadedBase64Bitmap,
                contentDescription = contentDescription,
                modifier = modifier,
                contentScale = contentScale
            )
        } else {
            DefaultImageFallback(
                modifier = modifier,
                fallbackColor = fallbackPlaceholderColor,
                emoji = fallbackEmoji
            )
        }
    } else if (modelStr.isNotBlank() && (modelStr.startsWith("http://", ignoreCase = true) || modelStr.startsWith("https://", ignoreCase = true) || modelStr.startsWith("content://", ignoreCase = true) || modelStr.startsWith("file://", ignoreCase = true))) {
        val context = LocalContext.current
        val imageRequest = remember(modelStr) {
            ImageRequest.Builder(context)
                .data(modelStr)
                .crossfade(true)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .networkCachePolicy(CachePolicy.ENABLED)
                .build()
        }

        SubcomposeAsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = contentScale,
            loading = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ShimmerBrush())
                )
            },
            error = {
                DefaultImageFallback(
                    modifier = Modifier.fillMaxSize(),
                    fallbackColor = fallbackPlaceholderColor,
                    emoji = fallbackEmoji
                )
            }
        )
    } else {
        DefaultImageFallback(
            modifier = modifier,
            fallbackColor = fallbackPlaceholderColor,
            emoji = fallbackEmoji
        )
    }
}

@Composable
private fun DefaultImageFallback(
    modifier: Modifier,
    fallbackColor: Color,
    emoji: String = "✨"
) {
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(
                        fallbackColor,
                        fallbackColor.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.surface
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = emoji.ifBlank { "🌟" },
            fontSize = 24.sp
        )
    }
}
