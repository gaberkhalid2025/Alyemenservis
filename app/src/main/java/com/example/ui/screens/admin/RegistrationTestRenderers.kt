package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.*

@Composable
fun RenderDetailedSystemSection(
    title: String,
    details: List<TestDetail>?,
    onCopyError: (String) -> Unit
) {
    val context = LocalContext.current
    if (details.isNullOrEmpty()) {
        RenderEmptyPlaceholder(title)
    } else {
        val passed = details.count { it.status == "SUCCESS" }
        val failed = details.count { it.status == "FAILED" }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(title, fontWeight = FontWeight.Bold, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            text = "ناجح: $passed | فشل: $failed",
                            color = if (failed == 0) Color(0xFF10B981) else Color(0xFFEF4444),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            itemsIndexed(details) { idx, detail ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (detail.status == "SUCCESS") Color(0xFF1E3A2F) else Color(0xFF7F1D1D)
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. ${detail.testName}",
                                fontWeight = FontWeight.Bold,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (detail.status == "SUCCESS") "✅ ناجح" else "❌ فشل",
                                color = if (detail.status == "SUCCESS") Color(0xFF10B981) else Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "📄 ${detail.fileName} : Line ${detail.lineNumber} • ${detail.functionName}",
                            fontSize = 10.sp,
                            color = Color(0xFF38BDF8)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = detail.message,
                            fontSize = 11.sp,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (detail.error != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            RenderErrorDiagnosticCard(
                                err = detail.error,
                                onCopy = {
                                    onCopyError(it)
                                    Toast.makeText(context, "📋 تم نسخ تشخيص الخطأ!", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RenderErrorDiagnosticCard(
    err: TestError,
    onCopy: (String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2A1215)),
        border = BorderStroke(1.dp, Color(0xFFEF4444)),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "🚨 تشخيص الخطأ المفصل #${err.errorIndex}: ${err.testName}",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = Color(0xFFFCA5A5)
            )
            Text("• الخطوة الفاشلة: ${err.failedStep}", fontSize = 11.sp, color = Color.White)
            Text("• الملف والسطر: ${err.fileName} (Line ${err.lineNumber})", fontSize = 11.sp, color = Color(0xFF38BDF8))
            Text("• الدالة المسؤولة: ${err.functionName}", fontSize = 11.sp, color = Color(0xFF38BDF8))
            Text("• نوع الخطأ: ${err.errorType}", fontSize = 11.sp, color = Color(0xFFFBBF24))
            Text("• النص الكامل: ${err.fullMessage}", fontSize = 11.sp, color = Color.LightGray)
            Text("• المتوقع: ${err.expectedOutcome}", fontSize = 10.sp, color = Color(0xFF86EFAC))
            Text("• الفعلي: ${err.actualOutcome}", fontSize = 10.sp, color = Color(0xFFFCA5A5))
            Text("🔍 السبب المحتمل: ${err.probableCause}", fontSize = 11.sp, color = Color(0xFFFDE047))
            Text("🛠️ الحل المقترح:\n${err.suggestedFix}", fontSize = 11.sp, color = Color(0xFF6EE7B7), lineHeight = 15.sp)

            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = {
                    val text = """
                        ❌ خطأ #${err.errorIndex}: ${err.testName}
                        • الخطوة الفاشلة: ${err.failedStep}
                        • الملف المسؤول: ${err.fileName}
                        • السطر: Line ${err.lineNumber}
                        • الدالة: ${err.functionName}
                        • نوع الخطأ: ${err.errorType}
                        • الرسالة: ${err.fullMessage}
                        • السبب المحتمل: ${err.probableCause}
                        • الحل المقترح: ${err.suggestedFix}
                    """.trimIndent()
                    onCopy(text)
                },
                border = BorderStroke(1.dp, Color(0xFFF87171)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("نسخ تفاصيل هذا الخطأ والحل المقترح", fontSize = 11.sp, color = Color.White)
            }
        }
    }
}

@Composable
fun RenderSettingsDiagnosticSection(
    report: SettingsFullReport?,
    onCopyError: (String) -> Unit
) {
    if (report == null) {
        RenderEmptyPlaceholder("13. نظام الإعدادات والمزامنة (AdminSettingsEntity)")
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    text = "⚙️ أولاً: فحوصات الاتصال الحي والمزامنة اللحظية (${report.passed}/${report.totalChecks} ناجح):",
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp
                )
            }
            itemsIndexed(report.details) { idx, d ->
                Card(colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("${idx + 1}. ${d.testName}", fontWeight = FontWeight.Bold, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text(
                                text = if (d.status == "SUCCESS") "✅ ناجح" else "❌ فشل",
                                color = if (d.status == "SUCCESS") Color(0xFF10B981) else Color(0xFFEF4444),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Text("📄 ${d.fileName} : Line ${d.lineNumber} • ${d.functionName}", fontSize = 10.sp, color = Color(0xFF38BDF8))
                        Text(d.message, fontSize = 11.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                        if (d.error != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            RenderErrorDiagnosticCard(d.error, onCopyError)
                        }
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "📋 ثانياً: جدول فحص وتشخيص حقول AdminSettingsEntity (${report.fieldDiagnostics.size} حقلاً):",
                    fontWeight = FontWeight.Bold,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                    fontSize = 13.sp
                )
            }
            itemsIndexed(report.fieldDiagnostics) { idx, f ->
                val isWorking = f.status == "WORKING"
                Card(colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxWidth()) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${idx + 1}. ${f.fieldName} (${f.arabicLabel})",
                                fontWeight = FontWeight.Bold,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                                fontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (isWorking) "✅ يعمل" else "⚠️ مهجور أمنياً",
                                color = if (isWorking) Color(0xFF10B981) else Color(0xFFFBBF24),
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        }
                        Text(
                            text = "الفئة: ${f.category} | الحفظ: ${if (f.isSaved) "✅" else "➖"} | القراءة: ${if (f.isRead) "✅" else "➖"} | الواجهة: ${if (f.isAppliedInUi) "✅" else "➖"} | المزامنة اللحظية: ${if (f.isSyncedRealtime) "✅" else "➖"}",
                            fontSize = 10.sp,
                            color = Color(0xFF93C5FD)
                        )
                        Text("📍 الكود: ${f.whereUsedInCode}", fontSize = 10.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("💡 ${f.causeOrNotes}", fontSize = 10.sp, color = Color(0xFFA7F3D0))
                    }
                }
            }
        }
    }
}

@Composable
fun RenderMasterDiagnosticSummary(
    report: ComprehensiveDiagnosticReport,
    reg: FullTestReport?,
    bk: BookingFullReport?,
    inst: InstantRequestFullReport?,
    ch: ChatFullReport?,
    pay: PaymentFullReport?,
    rev: ReviewFullReport?,
    noti: NotificationFullReport?,
    rep: ReportFullReport?,
    mp: MapFullReport?,
    srh: SearchFullReport?,
    prof: ProfileFullReport?,
    perm: PermissionFullReport?,
    sett: SettingsFullReport?,
    onCopyError: (String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0xFF3B82F6))
            ) {
                Column(modifier = Modifier.padding(14.dp).fillMaxWidth()) {
                    Text(
                        text = "📊 الملخص التنفيذي لأداة الفحص الشامل والمفصل (13 نظاماً)",
                        fontWeight = FontWeight.Bold,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "إجمالي الفحوصات المشغّلة: ${report.totalChecks} | ناجح: ${report.passedCount} ✅ | فشل: ${report.failedCount} ❌ | تحذيرات: ${report.warningsCount} ⚠️",
                        fontSize = 12.sp,
                        color = if (report.failedCount == 0) Color(0xFF10B981) else Color(0xFFF87171),
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RenderSummaryRow("1. نظام التسجيل الشامل (8 أقسام)", reg != null, reg?.passed ?: 0, reg?.failed ?: 0)
                    RenderSummaryRow("2. نظام الحجوزات والتعميد", bk != null, bk?.passed ?: 0, bk?.failed ?: 0)
                    RenderSummaryRow("3. نظام الطلبات العاجلة والتفاوض", inst != null, inst?.passed ?: 0, inst?.failed ?: 0)
                    RenderSummaryRow("4. نظام المحادثات والرسائل والردود", ch != null, ch?.passed ?: 0, ch?.failed ?: 0)
                    RenderSummaryRow("5. نظام المدفوعات والعمليات والمحافظ", pay != null, pay?.passed ?: 0, pay?.failed ?: 0)
                    RenderSummaryRow("6. نظام التقييمات ومراجعة الأبعاد", rev != null, rev?.passed ?: 0, rev?.failed ?: 0)
                    RenderSummaryRow("7. نظام الإشعارات والتنبيهات الجغرافية", noti != null, noti?.passed ?: 0, noti?.failed ?: 0)
                    RenderSummaryRow("8. نظام البلاغات والشكاوى الإدارية", rep != null, rep?.passed ?: 0, rep?.failed ?: 0)
                    RenderSummaryRow("9. نظام الخريطة GPS و MapLibre GL (10 فحوصات)", mp != null, mp?.passed ?: 0, mp?.failed ?: 0)
                    RenderSummaryRow("10. نظام البحث والفلترة الذكي", srh != null, srh?.passed ?: 0, srh?.failed ?: 0)
                    RenderSummaryRow("11. نظام الملفات الشخصية (8 أنواع حسابات)", prof != null, prof?.passed ?: 0, prof?.failed ?: 0)
                    RenderSummaryRow("12. نظام صلاحيات الأدمن والمالك (38 تبويباً)", perm != null, perm?.passed ?: 0, perm?.failed ?: 0)
                    RenderSummaryRow("13. نظام الإعدادات والمزامنة اللحظية", sett != null, sett?.passed ?: 0, sett?.failed ?: 0)
                }
            }
        }

        if (report.errors.isNotEmpty()) {
            item {
                Text(
                    text = "🚨 الأخطاء المكتشفة مع رقم السطر والدالة والسبب والحل (${report.errors.size}):",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF87171),
                    fontSize = 13.sp
                )
            }
            itemsIndexed(report.errors) { _, err ->
                RenderErrorDiagnosticCard(err = err, onCopy = onCopyError)
            }
        }
    }
}

@Composable
fun RenderSummaryRow(name: String, ran: Boolean, passed: Int, failed: Int) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(name, fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f))
        if (ran) {
            Text(
                text = "ناجح: $passed | فشل: $failed",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = if (failed == 0) Color(0xFF10B981) else Color(0xFFEF4444)
            )
        } else {
            Text("لم يُشغّل بعد 💤", fontSize = 11.sp, color = Color.Gray)
        }
    }
}

@Composable
fun RenderEmptyPlaceholder(systemName: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
        Text(
            text = "لم يتم تشغيل فحص ($systemName) بعد.\nاضغط على زر 'بدء الفحص المفصل' بالأسفل لتشغيله على Firestore حياً واستخراج تقرير السطر والدالة.",
            color = Color.Gray,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
    }
}
