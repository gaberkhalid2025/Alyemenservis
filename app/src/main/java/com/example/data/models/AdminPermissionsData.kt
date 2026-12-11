package com.example.data.models

import androidx.annotation.Keep

@Keep
enum class PermissionLevel(val arabicTitle: String, val colorHex: String) {
    BASIC("أساسي", "#10B981"),
    MEDIUM("متوسط", "#3B82F6"),
    ADVANCED("متقدم", "#F59E0B"),
    SENSITIVE("حساس", "#EF4444")
}

@Keep
enum class PermissionCategory(
    val tabKey: String,
    val arabicTitle: String,
    val iconEmoji: String,
    val expectedCount: Int
) {
    OWNER_CONTROL("OWNER_CONTROL", "التحكم الكامل والمالك (OWNER_CONTROL)", "⚙️", 45),
    REG_REQ("REG_REQ", "طلبات الانضمام والاعتماد", "⌛", 18),
    MANUAL_ADD("MANUAL_ADD", "الإضافة اليدوية", "➕", 15),
    STORES("STORES", "المحلات والمراكز التجارية", "🏪", 20),
    RESTAURANTS("RESTAURANTS", "المطاعم والكافيهات", "🍔", 18),
    MEDICAL("MEDICAL", "المراكز الطبية والعيادات", "🏥", 18),
    PROPERTIES("PROPERTIES", "العقارات والأراضي", "🏠", 18),
    JOBS("JOBS", "إعلانات الوظائف", "💼", 14),
    APPLICANTS("APPLICANTS", "المتقدمين للوظائف", "📄", 8),
    STATS("STATS", "الإحصائيات الشاملة", "📊", 10),
    BOOKINGS("BOOKINGS", "نظام الحجوزات والمواعيد", "📅", 22),
    CHATS("CHATS", "المحادثات والدردشة الفورية", "💬", 48),
    PROVIDERS("PROVIDERS", "أعضاء الدليل والتميز", "👥", 14),
    PASSWORDS_RESET("PASSWORDS_RESET", "إعادة تعيين كلمات المرور", "🔑", 8),
    BANNERS("BANNERS", "البنرات الإعلانية والتوجيه", "📢", 18),
    CATEGORIES("CATEGORIES", "تحكم الأقسام والتصنيفات", "🗂️", 12),
    CITIES("CITIES", "تحكم المدن والمحافظات", "🗺️", 7),
    COMPLAINTS("COMPLAINTS", "الشكاوى والبلاغات", "⚠️", 7),
    VIP("VIP", "ترقيات واشتراكات VIP", "🏆", 6),
    SUPERVISORS("SUPERVISORS", "المشرفين ومصفوفة الصلاحيات", "🛡️", 12),
    COLORS("COLORS", "تخصيص الألوان والمظهر", "🎨", 34),
    NOTIFICATIONS("NOTIFICATIONS", "بث وإدارة الإشعارات", "🔔", 20),
    BACKUP("BACKUP", "النسخ الاحتياطي والمزامنة", "💾", 7),
    CLEAN("CLEAN", "تنظيف وتهيئة البيانات", "🧹", 16),
    REVIEWS("REVIEWS", "إدارة التقييمات والتعليقات", "⭐", 4),
    CALLS("CALLS", "مراقبة سجلات المكالمات", "📞", 3),
    COUPONS("COUPONS", "إدارة الكوبونات والخصومات", "🎫", 8),
    BLOCKED("BLOCKED", "قائمة المحظورين المركزية", "🚫", 3),
    DELETED("DELETED", "سلة المحذوفات المركزية", "🗑️", 3),
    PAYMENTS("PAYMENTS", "المدفوعات ونظام المحافظ", "💳", 32),
    CUSTOM_TABS("CUSTOM_TABS", "التبويبات المخصصة للملفات", "📑", 7),
    GOLDEN_ICONS("GOLDEN_ICONS", "الأيقونات الذهبية والخطوط", "👑", 14),
    ADVANCED_CHAT("ADVANCED_CHAT", "الدردشات المتقدمة", "⚡", 4),
    CARD_CUSTOMIZER("CARD_CUSTOMIZER", "تخصيص أزرار وأشكال البطاقات", "🎛️", 5),
    NEW_SECTION_CREATOR("NEW_SECTION_CREATOR", "إنشاء الأقسام الجديدة", "➕", 10),
    REG_FORMS_MANAGER("REG_FORMS_MANAGER", "تخصيص استمارات التسجيل", "📋", 4),
    ROLES_PERMISSIONS("ROLES_PERMISSIONS", "الصلاحيات والأدوار", "🛡️", 6),
    MAP_CONTROLS("MAP_CONTROLS", "التحكم بشاشة الخرائط", "🗺️", 28),
    AI_ASSISTANT_PANEL("AI_ASSISTANT_PANEL", "المساعد الذكي وقاموس الصيانة", "🤖", 5),
    ADMIN_PAYMENT_PANEL("ADMIN_PAYMENT_PANEL", "بوابات الدفع والاشتراكات", "💳", 6),
    VOICE_CALLS_PANEL("VOICE_CALLS_PANEL", "إدارة المكالمات الصوتية", "🎙️", 4),
    QUICK_SERVICE("QUICK_SERVICE", "الخدمات الفورية والفنيين", "⚡", 6),
    FINANCIAL_REPORTS("FINANCIAL_REPORTS", "تقارير الأرباح والإيرادات", "📈", 5),
    STORAGE_QUOTA("STORAGE_QUOTA", "سعة التخزين والكاش", "🗄️", 4),
    SECURITY_AUDIT("SECURITY_AUDIT", "سجل التدقيق والأمان", "🛡️", 5),
    SYSTEM_SETTINGS("SYSTEM_SETTINGS", "إعدادات النظام المتقدمة", "⚙️", 6),
    AUTO_DISPATCH("AUTO_DISPATCH", "التوجيه التلقائي للطلبات", "🧭", 5),
    API_MANAGEMENT("API_MANAGEMENT", "مفاتيح والربط البرمجي API", "🔌", 5),
    MAINTENANCE_MODE("MAINTENANCE_MODE", "وضع الصيانة والطوارئ", "🚧", 4),
    DATA_MANAGEMENT("DATA_MANAGEMENT", "الإدارة الشاملة للمنشآت", "🏢", 5)
}

@Keep
data class AdminPermissionItem(
    val id: String,
    val key: String,
    val name: String,
    val description: String,
    val targetGroup: String,
    val scope: String,
    val level: PermissionLevel,
    val category: PermissionCategory
)

internal fun MutableList<AdminPermissionItem>.addPermissionGroup(
    cat: PermissionCategory,
    level: PermissionLevel,
    items: List<Pair<String, Pair<String, String>>>
) {
    items.forEachIndexed { index, (key, info) ->
        val (title, desc) = info
        add(
            AdminPermissionItem(
                id = "${cat.tabKey}_${index + 1}",
                key = key,
                name = title,
                description = desc,
                targetGroup = cat.arabicTitle,
                scope = "لوحة تحكم الأدمن -> ${cat.arabicTitle}",
                level = level,
                category = cat
            )
        )
    }
}

object AdminPermissionsRegistry {

    val allPermissions: List<AdminPermissionItem> by lazy {
        mutableListOf<AdminPermissionItem>().apply {
            addCorePermissions()
            addOpsPermissions()
            addExtendedPermissions()
        }
    }

    fun getByCategory(category: PermissionCategory): List<AdminPermissionItem> {
        return allPermissions.filter { it.category == category }
    }

    fun search(query: String): List<AdminPermissionItem> {
        if (query.isBlank()) return allPermissions
        val q = query.trim().lowercase()
        return allPermissions.filter {
            it.name.lowercase().contains(q) ||
                it.key.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.targetGroup.lowercase().contains(q)
        }
    }

    fun getByKey(key: String): AdminPermissionItem? {
        return allPermissions.find { it.key == key }
    }
}
