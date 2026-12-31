package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StoreEntity
import com.example.ui.*
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusChipDarkContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfoStrong
import com.example.ui.theme.StatusSelectedGreenContainer
import com.example.ui.theme.StatusSky
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusVipGold
import com.example.utils.ChatTypeResolver
import com.example.utils.safeStartActivity
import java.util.Locale

@Composable
internal fun StoreCardCoverHeader(
    store: StoreEntity,
    isOpen: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        if (store.coverImage.isNotBlank()) {
            SmartAsyncImage(
                model = store.coverImage,
                contentDescription = store.name,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(StatusChipDarkContainer, StatusInfoStrong)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = OnColorLight.copy(alpha = 0.85f),
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = store.name,
                        color = OnColorLight,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // طبقة تدرج ناعمة لزيادة وضوح الشارات
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.25f)
                        )
                    )
                )
        )

        // شارة حالة المحل الحالية (أعلى اليمين)
        Surface(
            color = if (isOpen) StatusSelectedGreenContainer.copy(alpha = 0.92f) else StatusError.copy(alpha = 0.92f),
            shape = RoundedCornerShape(8.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(0.6.dp, if (isOpen) StatusSuccess else OnColorLight.copy(alpha = 0.7f)),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp)
        ) {
            Text(
                text = if (isOpen) tr("🟢 مفتوح الآن", "🟢 Open now") else tr("🔴 مغلق مؤقتاً", "🔴 Closed"),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = OnColorLight,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }

        // شارة التقييم الذهبية البارزة (أعلى اليسار)
        Surface(
            color = Color.Black.copy(alpha = 0.82f),
            shape = RoundedCornerShape(8.dp),
            shadowElevation = 2.dp,
            border = BorderStroke(0.6.dp, StatusVipGold),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = tr("التقييم", "Rating"),
                    tint = StatusVipGold,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = if (store.rating <= 0f && store.numReviews == 0) tr("جديد ✨", "New ✨") else String.format(Locale.US, "%.1f", store.rating),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = StatusVipGold
                )
            }
        }
    }
}

@Composable
internal fun StoreCardActionButtons(
    store: StoreEntity,
    viewModel: MainViewModel,
    onClick: () -> Unit,
    onChatClick: (() -> Unit)?
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (store.phone.isNotBlank()) {
            Button(
                onClick = {
                    context.safeStartActivity(
                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${store.phone}")),
                        trText("تعذر فتح تطبيق الاتصال", "Could not open dialer", isEn)
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = null,
                        tint = OnColorLight,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = tr("اتصال", "Call"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = OnColorLight,
                        softWrap = false
                    )
                }
            }
        }

        Button(
            onClick = {
                if (onChatClick != null) {
                    onChatClick()
                } else {
                    viewModel.openDirectChat(
                        targetUserId = store.id,
                        targetUserName = store.name,
                        targetUserPhoto = store.logoImage,
                        relatedEntityId = store.id,
                        relatedEntityType = ChatTypeResolver.forStore(
                            sectionId = store.sectionId,
                            categoryId = store.categoryId,
                            name = store.name
                        )
                    )
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = StatusSky),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ChatBubbleOutline,
                    contentDescription = null,
                    tint = OnColorLight,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = tr("محادثة", "Chat"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnColorLight,
                    softWrap = false
                )
            }
        }

        Button(
            onClick = onClick,
            colors = ButtonDefaults.buttonColors(containerColor = StatusChipDarkContainer),
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            modifier = Modifier
                .weight(1.15f)
                .heightIn(min = 48.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ShoppingCart,
                    contentDescription = null,
                    tint = StatusVipGold,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = when (store.sectionId.lowercase()) {
                        "restaurants" -> tr("قائمة الطعام", "Menu")
                        "medical" -> tr("المركز والمواعيد", "Center & Booking")
                        else -> tr("تصفح والطلب", "Browse & Order")
                    },
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = OnColorLight,
                    softWrap = false
                )
            }
        }
    }
}
