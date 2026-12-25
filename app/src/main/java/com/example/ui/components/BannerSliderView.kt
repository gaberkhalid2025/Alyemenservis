package com.example.ui.components

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BannerEntity
import com.example.utils.VisualThemePalette

@Composable
fun BannerSliderView(banners: List<BannerEntity>, themeColors: VisualThemePalette, onBannerClick: (String) -> Unit) {
    val effectiveBanners = remember(banners) {
        if (banners.isNotEmpty()) banners else listOf(
            BannerEntity(id = "b1", title = "أقوى عروض وتخفيضات المتاجر والمحلات في اليمن 🛍️", redirectCategory = "المحلات والمتاجر", type = "TEXT"),
            BannerEntity(id = "b2", title = "أشهى وجبات ومطاعم اليمن بتوصيل سريع فوري 🍔", redirectCategory = "المطاعم والكافيهات", type = "TEXT"),
            BannerEntity(id = "b3", title = "احجز موعدك الطبي لدى أفضل المراكز والعيادات التخصصية 🏥", redirectCategory = "المراكز الطبية", type = "TEXT"),
            BannerEntity(id = "b4", title = "فرص عقارية وشقق سكنية ومكاتب للإيجار والبيع 🏠", redirectCategory = "العقارات", type = "TEXT")
        )
    }

    var currentIndex by remember { mutableStateOf(0) }
    val activeBanner = effectiveBanners.getOrNull(currentIndex) ?: effectiveBanners.first()

    LaunchedEffect(currentIndex, effectiveBanners.size) {
        if (effectiveBanners.isNotEmpty()) {
            val durationSec = if (activeBanner.duration > 0) activeBanner.duration else 5
            kotlinx.coroutines.delay(durationSec * 1000L)
            currentIndex = (currentIndex + 1) % effectiveBanners.size
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(136.dp)
            .clickable { onBannerClick(activeBanner.redirectCategory) },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, themeColors.border),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val safeBannerUrl = if (activeBanner.url.startsWith("http://", ignoreCase = true)) {
                "https://" + activeBanner.url.substring(7)
            } else {
                activeBanner.url
            }
            when (activeBanner.type.uppercase()) {
                "IMAGE" -> {
                    if (safeBannerUrl.isNotEmpty()) {
                        if (safeBannerUrl.startsWith("data:image") || safeBannerUrl.length > 200) {
                            val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
                                initialValue = null,
                                key1 = safeBannerUrl
                            ) {
                                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                                    com.example.utils.ImageUtils.decodeBase64BitmapSafely(safeBannerUrl, maxDimensionPx = 960)?.asImageBitmap()
                                }
                            }
                            val loadedBanner = bitmap
                            if (loadedBanner != null) {
                                Image(
                                    painter = BitmapPainter(loadedBanner),
                                    contentDescription = activeBanner.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                SmartAsyncImage(
                                    model = safeBannerUrl,
                                    contentDescription = activeBanner.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                    fallbackEmoji = "📢"
                                )
                            }
                        } else {
                            SmartAsyncImage(
                                model = safeBannerUrl,
                                contentDescription = activeBanner.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                fallbackEmoji = "📢"
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, themeColors.background.copy(alpha = 0.88f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = activeBanner.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary
                            )
                            if (activeBanner.redirectCategory.isNotEmpty()) {
                                Text(
                                    text = "اضغط للانتقال: ${activeBanner.redirectCategory} ←",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = themeColors.accent
                                )
                            }
                        }
                    } else {
                        BannerTextFallback(activeBanner = activeBanner, themeColors = themeColors)
                    }
                }
                "VIDEO" -> {
                    if (safeBannerUrl.isNotEmpty()) {
                        key(safeBannerUrl) {
                            AndroidView(
                                factory = { ctx ->
                                    android.widget.VideoView(ctx).apply {
                                        tag = safeBannerUrl
                                        setVideoURI(android.net.Uri.parse(safeBannerUrl))
                                        setOnPreparedListener { mp ->
                                            mp.isLooping = true
                                            mp.setVolume(0f, 0f)
                                            start()
                                        }
                                        setOnErrorListener { _, _, _ -> true }
                                    }
                                },
                                update = { videoView ->
                                    if (videoView.tag != safeBannerUrl) {
                                        videoView.tag = safeBannerUrl
                                        videoView.setVideoURI(android.net.Uri.parse(safeBannerUrl))
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(Color.Transparent, themeColors.background.copy(alpha = 0.88f))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("🎬 فيديو مميز", fontSize = 9.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = activeBanner.title,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = themeColors.textPrimary
                            )
                        }
                    } else {
                        BannerTextFallback(activeBanner = activeBanner, themeColors = themeColors)
                    }
                }
                else -> {
                    BannerTextFallback(activeBanner = activeBanner, themeColors = themeColors)
                }
            }

            if (effectiveBanners.size > 1) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    effectiveBanners.indices.forEach { index ->
                        val isSelected = index == currentIndex
                        Box(
                            modifier = Modifier
                                .width(if (isSelected) 16.dp else 5.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSelected) themeColors.accent else themeColors.textSecondary.copy(alpha = 0.4f)
                                )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun BannerTextFallback(activeBanner: BannerEntity, themeColors: VisualThemePalette) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    listOf(
                        themeColors.surface,
                        themeColors.secondary,
                        themeColors.surface
                    )
                )
            )
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Info, contentDescription = "إعلان ممتاز", tint = themeColors.accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "إعلان رسمي دليل خدمات اليمن",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = activeBanner.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (activeBanner.redirectCategory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "🔗 الانتقال لقسم: ${activeBanner.redirectCategory}",
                    fontSize = 9.sp,
                    color = themeColors.accent.copy(alpha = 0.9f),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
