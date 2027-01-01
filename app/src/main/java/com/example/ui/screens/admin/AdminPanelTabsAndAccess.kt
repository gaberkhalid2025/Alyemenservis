@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.example.ui.screens.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.AdminPermissionsRegistry
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

private val legacyManagePermissionTabAliases: Map<String, Set<String>> = mapOf(
    "MANAGE_REQUESTS" to setOf("REG_REQ"),
    "MANAGE_PROVIDERS" to setOf("PROVIDERS", "MANUAL_ADD"),
    "MANAGE_BOOKINGS" to setOf("BOOKINGS"),
    "MANAGE_RESTAURANTS" to setOf("RESTAURANTS"),
    "MANAGE_NOTIFICATIONS" to setOf("NOTIFICATIONS"),
    "MANAGE_BANNERS" to setOf("BANNERS"),
    "MANAGE_REG_FORMS" to setOf("REG_FORMS_MANAGER"),
    "MANAGE_QUICK_SERVICE" to setOf("QUICK_SERVICE"),
    "MANAGE_ADVANCED_CHAT" to setOf("ADVANCED_CHAT", "CHATS"),
    "MANAGE_THEMES" to setOf("COLORS"),
    "MANAGE_NEW_SECTIONS" to setOf("NEW_SECTION_CREATOR"),
    "MANAGE_MAP" to setOf("MAP_CONTROLS"),
    "MANAGE_STORES" to setOf("STORES"),
    "MANAGE_MALLS" to setOf("STORES"),
    "MANAGE_MEDICAL" to setOf("MEDICAL"),
    "MANAGE_PROPERTIES" to setOf("PROPERTIES"),
    "MANAGE_JOBS" to setOf("JOBS", "APPLICANTS"),
    "MANAGE_CUSTOM_TABS" to setOf("CUSTOM_TABS")
)

internal fun isFullOwnerRole(role: String): Boolean {
    return role.trim().uppercase() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN")
}

fun hasAdminTabAccess(
    tabKey: String,
    adminRole: String,
    supervisorPermissions: List<String>
): Boolean {
    val role = adminRole.trim().uppercase()
    if (role == "GUEST") return false

    if (tabKey == "BACKDOOR" || tabKey == "SUPERVISORS") return isFullOwnerRole(role)

    if (isFullOwnerRole(role)) return true

    if (com.example.security.AdminPermissionResolver.hasAccess(supervisorPermissions, tabKey)) {
        return true
    }

    if (PermissionGuard.hasPermission(role, tabKey, supervisorPermissions)) return true

    val matchesLegacyAlias = supervisorPermissions.any { permKey ->
        legacyManagePermissionTabAliases[permKey]?.contains(tabKey) == true
    }
    if (matchesLegacyAlias) return true

    val hasGranularPermissionInTabCategory = AdminPermissionsRegistry.allPermissions.any { item ->
        item.category.tabKey == tabKey && item.key in supervisorPermissions
    }
    if (hasGranularPermissionInTabCategory) return true

    return when (tabKey) {
        "APPLICANTS" -> hasAdminTabAccess("JOBS", role, supervisorPermissions)
        "PASSWORDS_RESET" -> supervisorPermissions.any { it == "PASSWORDS_RESET" || it.startsWith("PASS_") }
        else -> false
    }
}

fun buildAdminTabsForRole(
    adminRole: String,
    supervisorPermissions: List<String>
): List<Triple<String, String, String>> {
    val totalPermsCount = AdminPermissionsRegistry.allPermissions.size
    val baseTabs = listOf(
        Triple("REG_REQ", "2️⃣ ⌛ طلبات الانضمام والاعتماد", "OPERATIONS"),
        Triple("MANUAL_ADD", "3️⃣ ➕ الإضافة اليدوية", "ENTITIES"),
        Triple("STORES", "4️⃣ 🏪 المحلات والمراكز التجارية", "ENTITIES"),
        Triple("RESTAURANTS", "5️⃣ 🍔 المطاعم والكافيهات", "ENTITIES"),
        Triple("MEDICAL", "6️⃣ 🏥 المراكز الطبية والعيادات", "ENTITIES"),
        Triple("PROPERTIES", "7️⃣ 🏠 العقارات والأراضي", "ENTITIES"),
        Triple("JOBS", "8️⃣ 💼 إعلانات الوظائف", "ENTITIES"),
        Triple("APPLICANTS", "9️⃣ 📄 المتقدمين للوظائف", "OPERATIONS"),
        Triple("STATS", "🔟 📊 الإحصائيات الشاملة", "SYSTEM"),
        Triple("BOOKINGS", "1️⃣1️⃣ 📅 نظام الحجوزات والطلبات", "OPERATIONS"),
        Triple("CHATS", "1️⃣2️⃣ 💬 رقابة وإدارة المحادثات", "OPERATIONS"),
        Triple("PROVIDERS", "1️⃣3️⃣ 👥 أعضاء الدليل والتميز", "ENTITIES"),
        Triple("PASSWORDS_RESET", "1️⃣4️⃣ 🔑 إعادة تعيين كلمات المرور", "SECURITY"),
        Triple("BANNERS", "1️⃣5️⃣ 📢 البنرات الإعلانية والتوجيه", "CUSTOMIZATION"),
        Triple("CATEGORIES", "1️⃣6️⃣ 🗂️ تحكم الأقسام والتصنيفات", "ENTITIES"),
        Triple("CITIES", "1️⃣7️⃣ 🗺️ تحكم المدن والمحافظات", "SYSTEM"),
        Triple("COMPLAINTS", "1️⃣8️⃣ ⚠️ الشكاوى والبلاغات", "OPERATIONS"),
        Triple("VIP", "1️⃣9️⃣ 🏆 ترقيات واشتراكات VIP", "OPERATIONS"),
        Triple("SUPERVISORS", "2️⃣0️⃣ 🛡️ المشرفين ومصفوفة الصلاحيات ($totalPermsCount)", "SECURITY"),
        Triple("COLORS", "2️⃣1️⃣ 🎨 تخصيص الألوان والمظهر", "CUSTOMIZATION"),
        Triple("NOTIFICATIONS", "2️⃣2️⃣ 🔔 بث وإدارة الإشعارات", "OPERATIONS"),
        Triple("BACKUP", "2️⃣3️⃣ 💾 النسخ الاحتياطي والمزامنة", "SYSTEM"),
        Triple("CLEAN", "2️⃣4️⃣ 🧹 تنظيف وتهيئة البيانات", "SYSTEM"),
        Triple("REVIEWS", "2️⃣5️⃣ ⭐ إدارة التقييمات والتعليقات", "OPERATIONS"),
        Triple("CALLS", "2️⃣6️⃣ 📞 مراقبة سجلات المكالمات", "OPERATIONS"),
        Triple("COUPONS", "2️⃣7️⃣ 🎫 إدارة الكوبونات والخصومات", "OPERATIONS"),
        Triple("BLOCKED", "2️⃣8️⃣ 🚫 قائمة المحظورين المركزية", "SECURITY"),
        Triple("DELETED", "2️⃣9️⃣ 🗑️ سلة المحذوفات المركزية", "SYSTEM"),
        Triple("PAYMENTS", "3️⃣0️⃣ 💳 المدفوعات ونظام المحافظ", "OPERATIONS"),
        Triple("CUSTOM_TABS", "3️⃣1️⃣ 📑 التبويبات المخصصة للملفات", "CUSTOMIZATION"),
        Triple("GOLDEN_ICONS", "3️⃣2️⃣ 👑 الأيقونات الذهبية والخطوط", "CUSTOMIZATION"),
        Triple("ADVANCED_CHAT", "3️⃣3️⃣ ⚡ الدردشات المتقدمة", "OPERATIONS"),
        Triple("CARD_CUSTOMIZER", "3️⃣4️⃣ 🎛️ تخصيص أزرار وأشكال البطاقات", "CUSTOMIZATION"),
        Triple("NEW_SECTION_CREATOR", "3️⃣5️⃣ ➕ إنشاء الأقسام الجديدة", "ENTITIES"),
        Triple("REG_FORMS_MANAGER", "3️⃣6️⃣ 📋 تخصيص استمارات وشروط التسجيل", "CUSTOMIZATION"),
        Triple("ROLES_PERMISSIONS", "3️⃣7️⃣ 🛡️ الصلاحيات والأدوار ($totalPermsCount)", "SECURITY"),
        Triple("MAP_CONTROLS", "3️⃣8️⃣ 🗺️ التحكم بشاشة الخرائط", "CUSTOMIZATION"),
        Triple("AI_ASSISTANT_PANEL", "3️⃣9️⃣ 🤖 المساعد الذكي وقاموس الصيانة", "CUSTOMIZATION"),
        Triple("ADMIN_PAYMENT_PANEL", "4️⃣0️⃣ 💳 المدفوعات والاشتراكات والربط الشامل", "SYSTEM"),
        Triple("VOICE_CALLS_PANEL", "4️⃣1️⃣ 🎙️ إدارة المكالمات الصوتية", "SYSTEM"),
        Triple("QUICK_SERVICE", "⚡ الخدمات الفورية والفنيين", "OPERATIONS"),
        Triple("FINANCIAL_REPORTS", "📈 تقارير الأرباح", "SYSTEM"),
        Triple("STORAGE_QUOTA", "🗄️ سعة التخزين والكاش", "SYSTEM"),
        Triple("SECURITY_AUDIT", "🛡️ سجل الأمان", "SECURITY"),
        Triple("SYSTEM_SETTINGS", "⚙️ إعدادات النظام", "SYSTEM"),
        Triple("AUTO_DISPATCH", "🧭 التوجيه التلقائي", "OPERATIONS"),
        Triple("API_MANAGEMENT", "🔌 مفاتيح API", "SYSTEM"),
        Triple("MAINTENANCE_MODE", "🚧 وضع الصيانة", "SYSTEM"),
        Triple("DATA_MANAGEMENT", "🏢 الإدارة الشاملة للمنشآت", "ENTITIES")
    )

    val filteredByRole = baseTabs.filter { tab ->
        hasAdminTabAccess(tab.first, adminRole, supervisorPermissions)
    }.toMutableList()

    if (isFullOwnerRole(adminRole.trim().uppercase())) {
        filteredByRole.add(0, Triple("BACKDOOR", "1️⃣ 👑 لوحة المالك المتقدمة", "SECURITY"))
    }
    return filteredByRole
}

@Composable
fun AdminDashboardTopBar(
    adminRole: String,
    themeColors: VisualThemePalette,
    onLogout: () -> Unit,
    onRefreshListeners: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showUnverifiedBanner by remember {
        mutableStateOf(
            adminRole.trim().uppercase() in setOf("OWNER", "SUPER_ADMIN", "MAIN_ADMIN", "ADMIN") &&
                com.example.utils.AdminSecurityManager.isCurrentStaffEmailUnverified()
        )
    }
    var bannerBusy by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "🔐 لوحة التحكم الرئيسية",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.accent
            )
            val roleLabel = when (adminRole.trim().uppercase()) {
                "OWNER", "SUPER_ADMIN", "MAIN_ADMIN" -> "👑 مالك التطبيق (صلاحيات كاملة)"
                "ADMIN" -> "🛡️ مدير النظام"
                "SUPERVISOR" -> "👮 مشرف (صلاحيات مخصصة)"
                else -> adminRole
            }
            Text(roleLabel, fontSize = 10.sp, color = themeColors.textSecondary)
        }
        Button(
            onClick = onLogout,
            colors = ButtonDefaults.buttonColors(containerColor = Color.Red.copy(alpha = 0.8f)),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            Text("تسجيل خروج", color = Color.White, fontSize = 11.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
    if (showUnverifiedBanner) {
        val currentEmail = remember {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        }
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFFF59E0B).copy(alpha = 0.16f)),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "⚠️ بريد الإدارة ($currentEmail) غير موثّق بعد في Firebase. بدونه سيرفض الخادم عرض طلبات الاستعادة/الانضمام أو حفظ الصور وتغيير كلمات المرور. التوثيق يتم لمرة واحدة فقط من بريدك.",
                    color = Color(0xFFFDE68A),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        enabled = !bannerBusy,
                        onClick = {
                            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                            if (user == null) return@Button
                            bannerBusy = true
                            user.sendEmailVerification()
                                .addOnSuccessListener {
                                    bannerBusy = false
                                    android.widget.Toast.makeText(
                                        context,
                                        "📩 تم إرسال رابط التوثيق إلى $currentEmail",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                                .addOnFailureListener { err ->
                                    bannerBusy = false
                                    android.widget.Toast.makeText(
                                        context,
                                        "تعذر الإرسال: ${err.localizedMessage ?: "حاول لاحقاً"}",
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("إعادة إرسال الرابط", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        enabled = !bannerBusy,
                        onClick = {
                            val user = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
                            if (user == null) return@OutlinedButton
                            bannerBusy = true
                            user.reload().addOnCompleteListener {
                                user.getIdToken(true).addOnCompleteListener {
                                    bannerBusy = false
                                    if (user.isEmailVerified) {
                                        showUnverifiedBanner = false
                                        onRefreshListeners()
                                        android.widget.Toast.makeText(
                                            context,
                                            "✅ تم توثيق البريد وتفعيل صلاحيات الإدارة بالكامل!",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    } else {
                                        android.widget.Toast.makeText(
                                            context,
                                            "لا يزال البريد غير موثّق. افتح الرابط في بريدك أولاً ثم حاول مجدداً.",
                                            android.widget.Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }
                            }
                        },
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFF59E0B)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text("تحققت الآن ✓", color = Color(0xFFFDE68A), fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(10.dp))
}

@Composable
fun AdminNavigationTabsBar(
    allTabs: List<Triple<String, String, String>>,
    selectedGroupFilter: String,
    activeSubTab: String,
    themeColors: VisualThemePalette,
    onGroupSelected: (String) -> Unit,
    onTabSelected: (String) -> Unit
) {
    val filteredTabs = remember(selectedGroupFilter, allTabs) {
        if (selectedGroupFilter == "ALL") allTabs
        else allTabs.filter { it.third == selectedGroupFilter }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val groups = listOf(
            "ALL" to "🌟 كل الأقسام (${allTabs.size})",
            "ENTITIES" to "🏢 المنشآت والأقسام",
            "OPERATIONS" to "⚡ العمليات والحجوزات",
            "SECURITY" to "🛡️ الأمان والمشرفين",
            "CUSTOMIZATION" to "🎨 التخصيص والمظهر",
            "SYSTEM" to "⚙️ النظام والبيانات"
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(horizontal = 2.dp)
        ) {
            items(groups) { (gKey, gLabel) ->
                val isGrpSel = selectedGroupFilter == gKey
                FilterChip(
                    selected = isGrpSel,
                    onClick = { onGroupSelected(gKey) },
                    label = {
                        Text(
                            gLabel,
                            fontSize = 10.sp,
                            fontWeight = if (isGrpSel) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = themeColors.accent,
                        selectedLabelColor = Color.Black,
                        containerColor = themeColors.surface,
                        labelColor = Color.White
                    )
                )
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 4.dp)
        ) {
            items(filteredTabs, key = { it.first }) { tab ->
                val isSel = activeSubTab == tab.first
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(if (isSel) themeColors.accent else themeColors.surface)
                        .clickable { onTabSelected(tab.first) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .border(
                            if (isSel) 2.dp else 1.dp,
                            if (isSel) Color.White else themeColors.accent.copy(alpha = 0.25f),
                            RoundedCornerShape(30.dp)
                        )
                ) {
                    Text(
                        text = tab.second,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = if (isSel) themeColors.scheme.onTertiary else themeColors.textPrimary
                    )
                }
            }
        }
    }
}
