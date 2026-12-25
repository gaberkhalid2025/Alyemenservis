package com.example.ui.screens.admin

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import com.example.ui.*
import com.example.utils.SecurityCryptoUtils
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminVipSubscriptionsTab(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val activatedProviders = state.activatedProviders

    if (!com.example.utils.PermissionGuard.hasPermission(state.adminRole, "VIP", state.supervisorPermissions)) {
        item { com.example.utils.PermissionGuard.UnauthorizedView() }
        return
    }

    item {
        Text("💳 لوحة التحكم باشتراكات الفنيين والتجديد", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("إدارة فترات الصلاحية وشارات الإعلانات، وبث إشعارات التحذير قبل الانتهاء بـ 48 ساعة:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(6.dp))
    }

    item {
        Button(
            onClick = {
                val fortyEightHoursMs = 48L * 60 * 60 * 1000
                val now = System.currentTimeMillis()
                val batchTargets = activatedProviders.mapNotNull { p ->
                    val timeLeft = p.subscriptionExpiry - now
                    if (timeLeft > 0 && timeLeft <= fortyEightHoursMs && p.phone.isNotBlank()) {
                        Triple(
                            "تنبيه هام بفترة تجديد الاشتراك",
                            "عزيزنا الفني المعتمد ${p.name}، يرجى التنويه بأن اشتراكك الفني ينتهي خلال أقل من 48 ساعة. يرجى تجديد الاشتراك فوراً لتفادي تجميد حسابك.",
                            p.phone
                        )
                    } else null
                }
                val sentCount = viewModel.addNotificationsBatch(batchTargets, notificationType = "VIP_EXPIRY")
                if (sentCount > 0) {
                    Toast.makeText(context, "تم بث تنبيهات بوش تلقائية لعدد ($sentCount) فنيين اشتراكهم ينتهي خلال 48 ساعة!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "لم يتم العثور على أي فنيين اقترب انتهاء اشتراكهم (تحت 48 ساعة) في السجلات حالياً.", Toast.LENGTH_LONG).show()
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
        ) {
            Text("🚨 بث تلقائي لتنبيهات 48 ساعة لجميع الفنيين المستهدفين", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(10.dp))
    }

    items(activatedProviders, key = { it.id }) { p ->
        val timeLeft = p.subscriptionExpiry - System.currentTimeMillis()
        val daysLeft = (timeLeft / (24L * 60 * 60 * 1000)).toInt()
        val hoursLeft = ((timeLeft % (24L * 60 * 60 * 1000)) / (60L * 60 * 1000)).toInt()

        val timeString = if (timeLeft < 0) {
            "منتهي الصلاحية ❌"
        } else if (daysLeft > 0) {
            "متبقي $daysLeft يوم و$hoursLeft ساعة"
        } else {
            "متبقي $hoursLeft ساعة فقط ⚠️"
        }

        val isNearExpiry = timeLeft > 0 && timeLeft <= (48L * 60 * 60 * 1000)

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, if (isNearExpiry) Color.Red else themeColors.accent.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(p.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(
                        text = timeString,
                        fontSize = 11.sp,
                        color = if (timeLeft < 0) Color.Red else if (isNearExpiry) Color.Yellow else Color.Green,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text("رقم الهاتف: ${p.phone}", fontSize = 11.sp, color = themeColors.textSecondary)
                Text("حالة الاشتراك الفني: ${p.subscriptionStatus}", fontSize = 11.sp, color = themeColors.accent)

                Text("🔒 كلمة المرور محمية ومشفرة (لا تُعرض)", fontSize = 11.sp, color = themeColors.textSecondary)
                val issuedMarker = state.issuedVipTempPasswords[p.id]

                Button(
                    onClick = {
                        val tempPass = SecurityCryptoUtils.generateStrongTempPassword(10)
                        viewModel.adminResolvePasswordReset(context, p.phone, tempPass) { ok ->
                            if (ok) {
                                state.issuedVipTempPasswords[p.id] = "ISSUED"
                                Toast.makeText(context, "✅ تم إصدار كلمة مرور مؤقتة آمنة وإرسالها مشفرة لحساب ${p.name}", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "❌ تعذر تحديث كلمة المرور المؤقتة", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("🔄 إصدار كلمة مرور مؤقتة جديدة", color = themeColors.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }

                if (!issuedMarker.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("✅ تم توليد كلمة مرور مؤقتة آمنة (مشفرة ومخفية — يراها الفني داخل التطبيق فقط):", fontSize = 11.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                val whatsappText = "مرحباً يا غالي، تم إصدار كلمة مرور مؤقتة آمنة لحسابك الفني في دليل خدمات اليمن. يرجى فتح التطبيق والدخول إلى شاشة استعادة كلمة المرور لتفعيلها بأمان."
                                val whatsappUrl = "https://wa.me/967${p.phone.trim().removePrefix("0").removePrefix("+967")}?text=${Uri.encode(whatsappText)}"
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(whatsappUrl))
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "فشل فتح واتساب", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("🟢 واتساب", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                val smsText = "تم إصدار كلمة مرور مؤقتة آمنة لحسابك في دليل خدمات اليمن. افتح التطبيق قسم الاستعادة لتفعيلها."
                                try {
                                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${p.phone}")).apply {
                                        putExtra("sms_body", smsText)
                                    }
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    Toast.makeText(context, "فشل فتح SMS", Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("💬 SMS", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                viewModel.addNotification(
                                    title = "🔑 كلمة مرور مؤقتة لحسابك",
                                    message = "تم إصدار كلمة مرور مؤقتة لحسابك الفني عبر الإدارة. استخدم ميزة استعادة كلمة المرور داخل التطبيق لتفعيلها بأمان.",
                                    targetType = "USER",
                                    targetValue = p.phone
                                )
                                Toast.makeText(context, "تم إرسال إشعار آمن للفني دون كشف كلمة المرور", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF8B5CF6)),
                            modifier = Modifier.heightIn(min = 48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("📱 إشعار", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = {
                            viewModel.extendProviderSubscription(p.id, 30L * 24 * 60 * 60 * 1000)
                            Toast.makeText(context, "تم تجديد اشتراك ${p.name} لمدة 30 يوماً بنجاح", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("تجديد 30 يوم 🟢", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            viewModel.addNotification(
                                title = "تنبيه هام بانتهاء صلاحية الاشتراك",
                                message = "عزيزنا الفني ${p.name}، نود تذكيرك بأن اشتراكك ينتهي خلال 48 ساعة فقط. الرجاء المسارعة بالتجديد للاستمرار بظهور اسمك للزبائن في التطبيق.",
                                targetType = "USER",
                                targetValue = p.phone
                            )
                            Toast.makeText(context, "تم إرسال إشعار بوش يدوي ينبه الفني بالفترة المحددة بـ 48 ساعة", Toast.LENGTH_SHORT).show()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("تنبيه بـ 48 ساعة 🔔", color = Color.White, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
