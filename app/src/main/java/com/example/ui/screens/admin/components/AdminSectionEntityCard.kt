package com.example.ui.screens.admin.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

/**
 * 🃏 بطاقة مخصصة لإدارة كيانات الأقسام (صور، أغلفة، أسعار، توصية، حذف)
 */
@Composable
fun AdminSectionEntityCard(
    title: String,
    phone: String,
    location: String,
    logoUrl: String,
    coverUrl: String,
    priceOrDetails: String,
    isRecommended: Boolean,
    onToggleRecommend: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (isRecommended) Color(0xFFF59E0B).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // صورة الغلاف والصورة الشخصية
            Box(modifier = Modifier.fillMaxWidth().height(80.dp).clip(RoundedCornerShape(8.dp))) {
                if (coverUrl.isNotBlank()) {
                    com.example.ui.components.SmartAsyncImage(
                        model = coverUrl,
                        contentDescription = "صورة الغلاف",
                        contentScale = ContentScale.Crop,
                        fallbackEmoji = "🏙️",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize().background(themeColors.surface))
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(topStart = 8.dp, bottomEnd = 8.dp),
                    modifier = Modifier.align(Alignment.TopStart)
                ) {
                    Text(location, fontSize = 9.5.sp, color = Color.White, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                }

                if (isRecommended) {
                    Surface(
                        color = Color(0xFFF59E0B),
                        shape = RoundedCornerShape(bottomStart = 8.dp),
                        modifier = Modifier.align(Alignment.TopEnd)
                    ) {
                        Text("⭐ موصى به", fontSize = 9.sp, color = Color.Black, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (logoUrl.isNotBlank()) {
                        com.example.ui.components.SmartAsyncImage(
                            model = logoUrl,
                            contentDescription = "صورة الحساب $title",
                            contentScale = ContentScale.Crop,
                            fallbackEmoji = title.take(1).ifBlank { "🏪" },
                            modifier = Modifier.size(36.dp).clip(CircleShape)
                        )
                    } else {
                        Box(modifier = Modifier.size(36.dp).background(themeColors.accent.copy(alpha = 0.2f), CircleShape), contentAlignment = Alignment.Center) {
                            Text(title.take(1), fontWeight = FontWeight.Bold, color = themeColors.accent)
                        }
                    }
                    Column {
                        Text(title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = themeColors.textPrimary, maxLines = 1)
                        Text(phone, fontSize = 10.5.sp, color = themeColors.accent, maxLines = 1)
                    }
                }

                // زر التوصية
                Surface(
                    color = if (isRecommended) Color(0xFFF59E0B).copy(alpha = 0.2f) else themeColors.textPrimary.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (isRecommended) Color(0xFFF59E0B) else themeColors.textSecondary.copy(alpha = 0.25f)),
                    modifier = Modifier.clickable { onToggleRecommend() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = if (isRecommended) Color(0xFFF59E0B) else themeColors.textSecondary, modifier = Modifier.size(14.dp))
                        Text(if (isRecommended) "موصى به" else "توصية", fontSize = 10.sp, color = if (isRecommended) Color(0xFFF59E0B) else themeColors.textSecondary, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(priceOrDetails, fontSize = 10.5.sp, color = themeColors.textSecondary, maxLines = 1)

            HorizontalDivider(color = themeColors.textSecondary.copy(alpha = 0.12f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onEdit,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, themeColors.accent),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("تعديل الصور والأسعار ✏️", fontSize = 10.5.sp, color = themeColors.accent)
                }

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp).background(Color(0xFFEF5350).copy(alpha = 0.15f), CircleShape)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "حذف", tint = Color(0xFFEF5350), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
