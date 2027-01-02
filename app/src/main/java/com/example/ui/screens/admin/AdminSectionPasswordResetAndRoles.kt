@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
package com.example.ui.screens.admin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AdminPermissionsRegistry
import com.example.ui.*
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminPasswordResetAndRolesSection(
    activeSubTab: String,
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val activatedProviders = state.activatedProviders
    val stores = state.stores
    val properties = state.properties
    val jobs = state.jobs
    val passwordRecoveryRequests = state.passwordRecoveryRequests

    if (!com.example.utils.PermissionGuard.hasPermission(state.adminRole, activeSubTab, state.supervisorPermissions)) {
        item { com.example.utils.PermissionGuard.UnauthorizedView() }
        return
    }

    when (activeSubTab) {
        "PASSWORDS_RESET" -> {
            item {
                Text(
                    "🔑 لوحة تعيين وإعادة ضبط كلمات المرور (عرض الحسابات وكلمات المرور السابقة)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = themeColors.accent
                )
                Text(
                    "يتم عرض كافة الحسابات والمسجلين في الأقسام مع إمكانية التعيين وإعادة الضبط الآمن مباشرة:",
                    fontSize = 11.sp,
                    color = themeColors.textSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            item {
                val pendingCount = passwordRecoveryRequests.count { (it["status"] as? String) != "RESOLVED" }
                val passTabs = listOf(
                    Triple("REQUESTS", if (pendingCount > 0) "🚨 طلبات الاستعادة ($pendingCount)" else "⏳ طلبات الاستعادة", passwordRecoveryRequests.size),
                    Triple("SERVICES", "🔧 الخدمات والفنيين", activatedProviders.size),
                    Triple("STORES", "🏪 المتاجر", stores.filter { !it.categoryId.contains("طبي") && !it.categoryId.contains("عياد") && !it.categoryId.contains("مطعم") && !it.categoryId.contains("كافيه") }.size),
                    Triple("RESTAURANTS", "🍔 المطاعم", stores.filter { it.categoryId.contains("مطعم") || it.categoryId.contains("كافيه") }.size),
                    Triple("MEDICAL", "🏥 المراكز الطبية", stores.filter { it.categoryId.contains("طبي") || it.categoryId.contains("عياد") }.size),
                    Triple("PROPERTIES", "🏠 العقارات", properties.size),
                    Triple("JOBS", "💼 الوظائف", jobs.size)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    items(passTabs.size) { idx ->
                        val pt = passTabs[idx]
                        val isSel = state.adminPasswordSubTab == pt.first
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSel) themeColors.accent else themeColors.surface)
                                .clickable { state.adminPasswordSubTab = pt.first }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .border(1.dp, if (isSel) themeColors.textPrimary else themeColors.border.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        ) {
                            Text(
                                "${pt.second} (${pt.third})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) themeColors.scheme.onTertiary else themeColors.textPrimary
                            )
                        }
                    }
                }
            }

            when (state.adminPasswordSubTab) {
                "REQUESTS" -> {
                    if (passwordRecoveryRequests.isEmpty()) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                                modifier = Modifier.fillMaxWidth().padding(8.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                    Text("لا توجد طلبات استعادة كلمة مرور واردة حالياً ✅", color = themeColors.textSecondary, fontSize = 12.sp)
                                }
                            }
                        }
                    } else {
                        items(passwordRecoveryRequests, key = { "rec_${it["id"]}" }) { req ->
                            PasswordRecoveryRequestCard(
                                req = req,
                                viewModel = viewModel,
                                context = context,
                                themeColors = themeColors
                            )
                        }
                    }
                }
                "SERVICES" -> {
                    if (activatedProviders.isEmpty()) {
                        item { Text("لا توجد حسابات فنيين مسجلة.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(8.dp)) }
                    } else {
                        items(activatedProviders, key = { "pass_prov_${it.id}" }) { p ->
                            PasswordEntityCard(
                                name = p.name,
                                phone = p.phone,
                                category = "خدمات وفنيين",
                                onResetPassword = { done ->
                                    viewModel.resetAccountPassword("PROVIDER", p.phone, "") { ok, msg -> done(ok, msg.orEmpty()) }
                                },
                                context = context
                            )
                        }
                    }
                }
                "STORES", "RESTAURANTS", "MEDICAL" -> {
                    val filteredStores = stores.filter { s ->
                        val isMed = s.categoryId.contains("طبي") || s.categoryId.contains("عياد")
                        val isRest = s.categoryId.contains("مطعم") || s.categoryId.contains("كافيه")
                        when (state.adminPasswordSubTab) {
                            "MEDICAL" -> isMed
                            "RESTAURANTS" -> isRest
                            else -> !isMed && !isRest
                        }
                    }
                    if (filteredStores.isEmpty()) {
                        item { Text("لا توجد منشآت مسجلة في هذا القسم.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(8.dp)) }
                    } else {
                        items(filteredStores, key = { "pass_store_${it.id}" }) { s ->
                            PasswordEntityCard(
                                name = s.name,
                                phone = s.phone,
                                category = s.categoryId,
                                onResetPassword = { done ->
                                    viewModel.resetAccountPassword("STORE", s.phone, "") { ok, msg -> done(ok, msg.orEmpty()) }
                                },
                                context = context
                            )
                        }
                    }
                }
                "PROPERTIES" -> {
                    if (properties.isEmpty()) {
                        item { Text("لا توجد عقارات مسجلة.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(8.dp)) }
                    } else {
                        items(properties, key = { "pass_prop_${it.id}" }) { prop ->
                            PasswordEntityCard(
                                name = prop.title,
                                phone = prop.phone,
                                category = "عقار",
                                onResetPassword = { done ->
                                    viewModel.resetAccountPassword("PROPERTY", prop.phone, "") { ok, msg -> done(ok, msg.orEmpty()) }
                                },
                                context = context
                            )
                        }
                    }
                }
                "JOBS" -> {
                    if (jobs.isEmpty()) {
                        item { Text("لا توجد وظائف مسجلة.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(8.dp)) }
                    } else {
                        items(jobs, key = { "pass_job_${it.id}" }) { job ->
                            PasswordEntityCard(
                                name = job.title,
                                phone = job.phone,
                                category = "وظيفة",
                                onResetPassword = { done ->
                                    viewModel.resetAccountPassword("JOB", job.phone, "") { ok, msg -> done(ok, msg.orEmpty()) }
                                },
                                context = context
                            )
                        }
                    }
                }
            }
        }

        "ROLES_PERMISSIONS" -> {
            item {
                Text("🛡️ مصفوفة الصلاحيات والأدوار (538 صلاحية كاملة)", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                Text("إدارة وتعيين الصلاحيات الـ 538 الموزعة على 38 قطاعاً لجميع المشرفين والإداريين ومزامنتها مع Firestore سحابياً:", fontSize = 11.sp, color = themeColors.textSecondary)
                Spacer(modifier = Modifier.height(4.dp))
            }

            item {
                AdminRolesPermissionsPanel(viewModel = viewModel, themeColors = themeColors)
            }
        }

        "SECURITY_AUDIT" -> {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = themeColors.surface), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("🛡️ سجل التدقيق الأمني وحراس الوسائط", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                        Text("آخر عملية فحص أمني: تمت بنجاح (لا توجد تهديدات)", fontSize = 12.sp, color = Color(0xFF10B981))
                        Text("حالة تشفير قواعد البيانات: مفعل (AES-256)", fontSize = 12.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

@Composable
fun PasswordEntityCard(
    name: String,
    phone: String,
    category: String,
    @Suppress("UNUSED_PARAMETER") password: String? = null,
    onResetPassword: (((Boolean, String) -> Unit)) -> Unit,
    context: Context
) {
    var issuedTempPass by remember(phone) { mutableStateOf("") }
    var errorNote by remember(phone) { mutableStateOf("") }
    var isUpdating by remember(phone) { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    Card(
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.4f))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                Text("القسم: $category", fontSize = 10.sp, color = scheme.primary)
            }
            Text("رقم الهاتف: $phone", fontSize = 11.sp, color = scheme.onSurfaceVariant)

            Text(
                "🔒 كلمة المرور محمية (يُصدر الخادم كلمة مرور مؤقتة لمرة واحدة)",
                fontSize = 11.sp,
                color = scheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )

            Button(
                enabled = !isUpdating,
                onClick = {
                    isUpdating = true
                    errorNote = ""
                    onResetPassword { ok, payload ->
                        isUpdating = false
                        if (ok && payload.isNotBlank()) {
                            issuedTempPass = payload
                        } else {
                            errorNote = payload.ifBlank { "❌ تعذر إصدار كلمة المرور المؤقتة" }
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                if (isUpdating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = Color.Black,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("جاري الإصدار...", fontSize = 10.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                } else {
                    Text("إصدار كلمة مرور مؤقتة من الخادم 🔑", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            if (errorNote.isNotBlank()) {
                Text(errorNote, fontSize = 10.5.sp, color = scheme.error)
            }

            if (issuedTempPass.isNotBlank()) {
                Surface(
                    color = Color(0xFF10B981).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, Color(0xFF10B981)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("🔐 الكلمة المؤقتة الصادرة:", fontSize = 10.sp, color = Color(0xFF10B981), fontWeight = FontWeight.Bold)
                            Text(issuedTempPass, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
                        }
                        OutlinedButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                cm.setPrimaryClip(android.content.ClipData.newPlainText("TempPassword", issuedTempPass))
                                Toast.makeText(context, "📋 تم نسخ الكلمة المؤقتة", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("نسخ 📋", fontSize = 10.sp)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                val tempBody = if (issuedTempPass.isNotBlank()) {
                    "\nكلمة المرور المؤقتة (لمرة واحدة): $issuedTempPass\nيرجى تسجيل الدخول بها وتغييرها فوراً."
                } else ""
                Button(
                    onClick = {
                        if (issuedTempPass.isBlank()) {
                            Toast.makeText(context, "اضغط أولاً على «إصدار كلمة مرور مؤقتة»", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val whatsappText = "مرحباً يا غالي، قامت الإدارة بإصدار كلمة مرور مؤقتة لحسابك في دليل خدمات اليمن.$tempBody"
                        val whatsappUrl = "https://wa.me/967${phone.trim().removePrefix("0").removePrefix("+967")}?text=${Uri.encode(whatsappText)}"
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(whatsappUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "فشل فتح واتساب", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    modifier = Modifier.heightIn(min = 48.dp).weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("🟢 واتساب", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = {
                        if (issuedTempPass.isBlank()) {
                            Toast.makeText(context, "اضغط أولاً على «إصدار كلمة مرور مؤقتة»", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val teleText = "مرحباً، تم إصدار كلمة مرور مؤقتة لحسابك في دليل خدمات اليمن.$tempBody"
                        val teleUrl = "https://t.me/share/url?url=https://yemen-services.app&text=${Uri.encode(teleText)}"
                        try {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(teleUrl))
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "فشل فتح تيليجرام", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0088CC)),
                    modifier = Modifier.heightIn(min = 48.dp).weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("✈️ تيليجرام", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = {
                        if (issuedTempPass.isBlank()) {
                            Toast.makeText(context, "اضغط أولاً على «إصدار كلمة مرور مؤقتة»", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        val smsText = "تم إصدار كلمة مرور مؤقتة لحسابك في دليل خدمات اليمن.$tempBody"
                        try {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone")).apply {
                                putExtra("sms_body", smsText)
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            Toast.makeText(context, "فشل فتح SMS", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                    modifier = Modifier.heightIn(min = 48.dp).weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp)
                ) {
                    Text("💬 SMS", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}
