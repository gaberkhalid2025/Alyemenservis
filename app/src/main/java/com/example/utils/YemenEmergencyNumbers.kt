package com.example.utils

/**
 * المصدر الموحّد لأرقام الطوارئ العامة في اليمن (وفقاً للمركز الوطني للمعلومات).
 * ملاحظة: قد تختلف بعض الأرقام الفرعية بحسب المحافظة، لذا يُنصح دائماً بالتحقق محلياً.
 */
object YemenEmergencyNumbers {
    const val CIVIL_DEFENSE = "191"
    const val ELECTRICITY = "177"
    const val WATER = "171"
    const val AMBULANCE = "195"
    const val POLICE_OPERATIONS = "199"

    const val DISCLAIMER = "ملاحظة: قد تختلف بعض الأرقام الفرعية حسب المحافظة؛ يُنصح بالتحقق من الجهة المحلية عند الحاجة."

    fun formattedList(): String = buildString {
        appendLine("🚨 أرقام الطوارئ الرسمية في اليمن:")
        appendLine("- الدفاع المدني والإطفاء: *$CIVIL_DEFENSE*")
        appendLine("- طوارئ الكهرباء: *$ELECTRICITY*")
        appendLine("- طوارئ المياه والصرف الصحي: *$WATER*")
        appendLine("- الإسعاف: *$AMBULANCE*")
        appendLine("- عمليات الشرطة والنجدة: *$POLICE_OPERATIONS*")
        appendLine()
        append(DISCLAIMER)
    }

    fun inlineSummary(): String =
        "الدفاع المدني $CIVIL_DEFENSE، الكهرباء $ELECTRICITY، المياه $WATER، الإسعاف $AMBULANCE، الشرطة والنجدة $POLICE_OPERATIONS ($DISCLAIMER)"
}
