package com.example.ui.screens.home.sections

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.components.SmartAsyncImage
import com.example.ui.isEnglish
import com.example.ui.localizeServiceName
import com.example.ui.tr
import com.example.ui.theme.CairoFontFamily
import com.example.ui.theme.TajawalFontFamily
import com.example.utils.VisualThemePalette

/**
 * 🎨 CategoryGridSection
 * - SECTION 4: Bespoke 4x2 Quick Category Grid (8 high-craft cards with 14px radius, 34px gradient icon box)
 * - SECTION 5: Golden Partner Call-to-Action (Dark emerald-gold gradient border, gold foil button)
 * - SECTION 6: Verified Technicians & Service Providers (Avatars, rating 4.9★, completed orders, Call/WhatsApp/Chat)
 */
@Composable
fun CategoryGridSection(
    onSelectSection: (String) -> Unit,
    onSelectTechnicianSubCategory: (String) -> Unit,
    topRatedProviders: List<ProviderEntity>,
    topRatedStores: List<StoreEntity>,
    onProviderClick: (ProviderEntity) -> Unit,
    onStoreClick: (StoreEntity) -> Unit,
    onJoinAsProviderClick: () -> Unit,
    themeColors: VisualThemePalette,
    onOpenChat: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showTechniciansSubGrid by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        if (showTechniciansSubGrid) {
            // شبكة التخصصات الفرعية للفنيين (2-column sub-categories)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("🛠️ اختر تخصص الفني المطلوب", "🛠️ Choose Technician Specialty"),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CairoFontFamily,
                            color = themeColors.textPrimary
                        )
                        IconButton(
                            onClick = { showTechniciansSubGrid = false },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = tr("إغلاق", "Close"), tint = themeColors.textSecondary)
                        }
                    }

                    val isEn = isEnglish()
                    val subCats = listOf(
                        Triple("كهرباء", "⚡", Brush.linearGradient(listOf(Color(0xFFD97706), Color(0xFFEA580C)))),
                        Triple("سباكة", "🔧", Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF0D9488)))),
                        Triple("تكييف وتبريد", "❄️", Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF06B6D4)))),
                        Triple("نجارة وألمنيوم", "🪚", Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF6366F1))))
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (i in subCats.indices step 2) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (j in 0..1) {
                                    if (i + j < subCats.size) {
                                        val (name, icon, bgBrush) = subCats[i + j]
                                        val displayName = when (name) {
                                            "نجارة وألمنيوم" -> if (isEn) "Carpentry & Metal" else name
                                            else -> localizeServiceName(name, isEn)
                                        }
                                        Surface(
                                            onClick = {
                                                showTechniciansSubGrid = false
                                                onSelectTechnicianSubCategory(name)
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            color = themeColors.background,
                                            border = BorderStroke(1.dp, themeColors.border),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(64.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(bgBrush),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(icon, fontSize = 16.sp)
                                                }
                                                Text(
                                                    text = displayName,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = CairoFontFamily,
                                                    color = themeColors.textPrimary,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // -------------------------------------------------------------
            // SECTION 4: BESPOKE 4x2 QUICK CATEGORY GRID
            // -------------------------------------------------------------
            val categories = listOf(
                // Row 1
                CategoryItemData(
                    title = tr("المتاجر", "Stores"),
                    icon = "🏪",
                    gradient = Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF7C3AED))),
                    id = "stores"
                ),
                CategoryItemData(
                    title = tr("المطاعم", "Food"),
                    icon = "🍔",
                    gradient = Brush.linearGradient(listOf(Color(0xFFE11D48), Color(0xFFF97316))),
                    id = "restaurants"
                ),
                CategoryItemData(
                    title = tr("المراكز الطبية", "Medical"),
                    icon = "🏥",
                    gradient = Brush.linearGradient(listOf(Color(0xFF0D9488), Color(0xFF2DD4BF))),
                    id = "medical"
                ),
                CategoryItemData(
                    title = tr("العقارات", "Real Estate"),
                    icon = "🏠",
                    gradient = Brush.linearGradient(listOf(Color(0xFF059669), Color(0xFF10B981))),
                    id = "properties"
                ),
                // Row 2
                CategoryItemData(
                    title = tr("الوظائف", "Jobs"),
                    icon = "💼",
                    gradient = Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF6366F1))),
                    id = "jobs"
                ),
                CategoryItemData(
                    title = tr("الفنيون", "Pros"),
                    icon = "🛠️",
                    gradient = Brush.linearGradient(listOf(Color(0xFFD97706), Color(0xFFEA580C))),
                    id = "technicians"
                ),
                CategoryItemData(
                    title = tr("خدمات منزلية", "Home Care"),
                    icon = "🧹",
                    gradient = Brush.linearGradient(listOf(Color(0xFF0284C7), Color(0xFF0D9488))),
                    id = "home_services"
                ),
                CategoryItemData(
                    title = tr("نقل وتوصيل", "Delivery"),
                    icon = "🚗",
                    gradient = Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFF8B5CF6))),
                    id = "delivery"
                )
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                for (row in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (col in 0..3) {
                            val index = row * 4 + col
                            val cat = categories[index]
                            Surface(
                                onClick = {
                                    when (cat.id) {
                                        "technicians" -> showTechniciansSubGrid = true
                                        "delivery" -> onSelectSection("delivery")
                                        "home_services" -> onSelectSection("home_services")
                                        else -> onSelectSection(cat.id)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = themeColors.surface,
                                border = BorderStroke(1.dp, themeColors.border),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(86.dp)
                                    .shadow(4.dp, RoundedCornerShape(14.dp))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    // Circular bronze-gold medallion keeping exact icon position
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(themeColors.secondary)
                                            .border(0.9.dp, themeColors.accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = cat.icon, fontSize = 18.sp)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = cat.title,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = CairoFontFamily,
                                        color = themeColors.textPrimary,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // -------------------------------------------------------------
        // SECTION 5: GOLDEN PARTNER CALL-TO-ACTION (بانر الانضمام الذهبي)
        // -------------------------------------------------------------
        Surface(
            onClick = onJoinAsProviderClick,
            shape = RoundedCornerShape(20.dp),
            color = themeColors.surface,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.horizontalGradient(listOf(themeColors.border.copy(alpha = 0.45f), themeColors.accent, themeColors.border.copy(alpha = 0.45f)))
            ),
            modifier = Modifier
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(20.dp), spotColor = themeColors.accent.copy(alpha = 0.25f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                themeColors.surface,
                                themeColors.secondary,
                                themeColors.surface
                            )
                        )
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr(
                                "انضم كشريك أو مزود خدمة معتمد في دليل اليمن 🌟",
                                "Join as a verified partner or service provider 🌟"
                            ),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = CairoFontFamily,
                            color = themeColors.accent
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = tr(
                                "وسّع نطاق عملك واستقبل آلاف الطلبات والحجوزات اليومية في جميع محافظات اليمن.",
                                "Grow your business and receive daily bookings and orders across all Yemen governorates."
                            ),
                            fontSize = 10.5.sp,
                            fontFamily = TajawalFontFamily,
                            color = themeColors.textSecondary,
                            lineHeight = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Metallic Action Button: "سجل نشاطك الآن"
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Transparent,
                        border = BorderStroke(0.8.dp, themeColors.textPrimary.copy(alpha = 0.7f))
                    ) {
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 40.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(themeColors.primary, themeColors.accent, themeColors.primary)
                                    )
                                )
                                .padding(horizontal = 13.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tr("سجل نشاطك الآن", "List Now"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = CairoFontFamily,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                color = themeColors.scheme.onPrimary
                            )
                        }
                    }
                }
            }
        }

    }
}


private data class CategoryItemData(
    val title: String,
    val icon: String,
    val gradient: Brush,
    val id: String
)
