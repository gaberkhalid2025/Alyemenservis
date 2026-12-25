package com.example.ui.screens.home

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.MainViewModel
import com.example.ui.appStrings
import com.example.ui.isEnglish
import com.example.ui.tr
import com.example.ui.trText
import com.example.utils.VisualThemePalette

/**
 * 🚧 ComingSoonServiceScreen
 * شاشة مخصصة لخدمات (التوصيل والخدمات المنزلية)
 * تعرض شارة "سيتم توفير هذه الخدمات قريبا" بتصميم عصري راقٍ
 */
@Composable
fun ComingSoonServiceScreen(
    serviceName: String,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onBackClick: () -> Unit
) {
    BackHandler { onBackClick() }

    val context = LocalContext.current
    val isEn = isEnglish()
    val isDelivery = serviceName.contains("توصيل") || serviceName.contains("Delivery", ignoreCase = true)
    val serviceEmoji = if (isDelivery) "🛵" else "🏠"
    val serviceTitle = if (isDelivery) {
        tr("خدمات التوصيل والشحن السريع", "Fast Delivery & Shipping")
    } else {
        tr("الخدمات المنزلية والإنشائية", "Home & Maintenance Services")
    }
    val serviceDesc = if (isDelivery) {
        tr(
            "نعمل حالياً على بناء أسطول مناديب وكباتن توصيل معتمدين لتغطية كافة أحياء صنعاء وعدن وبقية المحافظات اليمنية بأسرع وقت وأقل تكلفة.",
            "We are building a fleet of verified delivery couriers to cover Sana'a, Aden, and all Yemen governorates quickly and affordably."
        )
    } else {
        tr(
            "يجري حالياً تجهيز باقات الصيانة المنزلية الشاملة وتنظيف المنازل والخزانات ومكافحة الحشرات وفق أعلى معايير الجودة والضمان.",
            "We are preparing comprehensive home maintenance, cleaning, tank sanitation, and pest control packages with quality guarantees."
        )
    }

    // Pulsing animation for badge
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scale"
    )

    val prefs = remember { context.getSharedPreferences("coming_soon_alerts", android.content.Context.MODE_PRIVATE) }
    val serviceKey = if (isDelivery) "delivery" else "home_services"
    var hasSubscribedAlert by remember { mutableStateOf(prefs.getBoolean("subscribed_$serviceKey", false)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .size(48.dp)
                    .background(themeColors.surface, CircleShape)
                    .border(BorderStroke(1.dp, themeColors.border), CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = appStrings.back,
                    tint = themeColors.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = serviceTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                color = themeColors.textPrimary
            )
        }

        Spacer(modifier = Modifier.weight(0.4f))

        // Central Card with Glassmorphic design
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = themeColors.surface,
                border = BorderStroke(1.dp, themeColors.border),
                shadowElevation = 12.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Big Animated Icon Container
                    Box(
                        modifier = Modifier
                            .size(90.dp)
                            .shadow(16.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = if (isDelivery) {
                                        listOf(Color(0xFFF97316), Color(0xFFE11D48))
                                    } else {
                                        listOf(Color(0xFF10B981), Color(0xFF0D9488))
                                    }
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = serviceEmoji,
                            fontSize = 44.sp
                        )
                    }

                    // Prominent Required Badge
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFF59E0B).copy(alpha = 0.15f),
                        border = BorderStroke(1.dp, Color(0xFFF59E0B)),
                        modifier = Modifier.scale(pulseScale)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("⏳", fontSize = 12.sp)
                            Text(
                                text = tr("سيتم توفير هذه الخدمات قريبا", "Coming soon!"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF59E0B)
                            )
                        }
                    }

                    Text(
                        text = serviceTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = themeColors.textPrimary,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = serviceDesc,
                        fontSize = 12.5.sp,
                        color = themeColors.textSecondary,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // "إشعارني فور الإطلاق" Button
                    Button(
                        onClick = {
                            if (!hasSubscribedAlert) {
                                hasSubscribedAlert = true
                                prefs.edit().putBoolean("subscribed_$serviceKey", true).apply()
                                val uid = viewModel.authViewModel.getOrGenerateUserId()
                                val phone = viewModel.currentUserPhone.value
                                val subId = "${serviceKey}_${uid}"
                                runCatching {
                                    com.google.firebase.firestore.FirebaseFirestore.getInstance()
                                        .collection("coming_soon_subscribers")
                                        .document(subId)
                                        .set(
                                            mapOf(
                                                "serviceKey" to serviceKey,
                                                "serviceName" to serviceTitle,
                                                "userId" to uid,
                                                "phone" to phone,
                                                "subscribedAt" to System.currentTimeMillis()
                                            )
                                        )
                                }
                                Toast.makeText(
                                    context,
                                    trText("🔔 تم تسجيل اهتمامك وحفظه بنجاح! سنقوم بإشعارك فور إطلاق الخدمة.", "🔔 Interest saved! We'll notify you at launch.", isEn),
                                    Toast.LENGTH_LONG
                                ).show()
                            } else {
                                Toast.makeText(
                                    context,
                                    trText("✅ تنبيه الإطلاق مفعل بالفعل لحسابك.", "✅ Launch alert is already enabled.", isEn),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasSubscribedAlert) Color(0xFF10B981) else themeColors.accent
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        val notifyContentColor = if (hasSubscribedAlert) Color.White else themeColors.scheme.onTertiary
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                tint = notifyContentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (hasSubscribedAlert) tr("✅ تم تفعيل التنبيه بنجاح", "✅ Alert Enabled") else tr("إشعارني فور الإطلاق 🔔", "Notify Me at Launch 🔔"),
                                fontSize = 13.sp,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = FontWeight.Bold,
                                color = notifyContentColor
                            )
                        }
                    }

                    // Return to Home Button
                    OutlinedButton(
                        onClick = onBackClick,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = themeColors.textPrimary),
                        border = BorderStroke(1.dp, themeColors.border),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = tr("العودة للرئيسية 🏠", "Back to Home 🏠"),
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.weight(0.6f))
    }
}
