package com.example.ui.viewmodels

import android.content.Intent
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import androidx.lifecycle.viewModelScope
import com.example.utils.DateFormatter
import com.example.utils.ReportExporter
import com.example.utils.safeStartActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

internal fun exportComplaintsToCsvInternal(vm: SettingsViewModel) {
    val ctx = vm.appContext
    val reportsList = vm.appState.reports.value
    if (ctx == null) {
        vm.mainViewModel.triggerNotification("❌ تعذر الوصول إلى سياق التطبيق للتصدير")
        return
    }
    vm.viewModelScope.launch(Dispatchers.IO) {
        try {
            val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val ts = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd_HHmmss")
            val file = File(exportDir, "Complaints_Report_$ts.csv")
            fun esc(v: Any?): String {
                var s = v?.toString().orEmpty().replace("\"", "\"\"")
                if (s.isNotEmpty() && s[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) s = "'$s"
                return "\"$s\""
            }
            file.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write("\uFEFF")
                writer.write(listOf(esc("المعرف"), esc("المرسل"), esc("الهاتف"), esc("النوع"), esc("التفاصيل"), esc("الحالة"), esc("التاريخ")).joinToString(",") + "\n")
                reportsList.forEach { r ->
                    writer.write(
                        listOf(
                            esc(r.id), esc(r.reporterName), esc(r.reporterPhone),
                            esc(r.targetType.ifBlank { r.reason }),
                            esc(r.explanation.ifBlank { r.content }.ifBlank { r.reason }),
                            esc(r.status),
                            esc(DateFormatter.formatDateTime(r.timestamp))
                        ).joinToString(",") + "\n"
                    )
                }
            }
            withContext(Dispatchers.Main) {
                ReportExporter.shareExportedFile(ctx, file, "تقرير البلاغات والشكاوى (CSV)")
                vm.mainViewModel.triggerNotification("📁 تم تصدير ${reportsList.size} بلاغاً بصيغة CSV")
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                vm.mainViewModel.triggerNotification("❌ فشل تصدير ملف CSV: ${e.localizedMessage ?: "خطأ"}")
            }
        }
    }
}

internal fun exportComplaintsToPdfInternal(vm: SettingsViewModel) {
    val ctx = vm.appContext
    val reportsList = vm.appState.reports.value
    if (ctx == null) {
        vm.mainViewModel.triggerNotification("❌ تعذر الوصول إلى سياق التطبيق للتصدير")
        return
    }
    vm.viewModelScope.launch(Dispatchers.IO) {
        try {
            val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val ts = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd_HHmmss")
            val file = File(exportDir, "Complaints_Report_$ts.pdf")
            val pdfDoc = PdfDocument()
            val titlePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = 15f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val bodyPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = 11f
                color = Color.DKGRAY
            }
            val contentWidth = 515
            var pageNumber = 1
            var page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
            var y = 44f

            fun drawRtlBlock(canvas: android.graphics.Canvas, text: String, paint: TextPaint, topY: Float): Float {
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setLineSpacing(2f, 1.15f)
                    .build()
                canvas.save()
                canvas.translate(40f, topY)
                layout.draw(canvas)
                canvas.restore()
                return layout.height.toFloat()
            }

            y += drawRtlBlock(page.canvas, "تقرير البلاغات والشكاوى - صفحة $pageNumber", titlePaint, y) + 14f
            if (reportsList.isEmpty()) {
                drawRtlBlock(page.canvas, "لا توجد بلاغات مسجلة حالياً.", bodyPaint, y)
            } else {
                reportsList.forEachIndexed { idx, r ->
                    val detailsText = r.explanation.ifBlank { r.content }.ifBlank { r.reason }.take(120)
                    val typeLabel = r.targetType.ifBlank { r.reason }
                    val line = "${idx + 1}. [${r.status}] $typeLabel - ${r.reporterName} (${r.reporterPhone}): $detailsText"
                    val blockLayout = StaticLayout.Builder.obtain(line, 0, line.length, bodyPaint, contentWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setTextDirection(TextDirectionHeuristics.RTL)
                        .setLineSpacing(2f, 1.15f)
                        .build()
                    if (y + blockLayout.height > 790f) {
                        pdfDoc.finishPage(page)
                        pageNumber++
                        page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(595, 842, pageNumber).create())
                        y = 44f
                        y += drawRtlBlock(page.canvas, "تقرير البلاغات والشكاوى - صفحة $pageNumber", titlePaint, y) + 14f
                    }
                    page.canvas.save()
                    page.canvas.translate(40f, y)
                    blockLayout.draw(page.canvas)
                    page.canvas.restore()
                    y += blockLayout.height + 10f
                }
            }
            pdfDoc.finishPage(page)
            file.outputStream().use { pdfDoc.writeTo(it) }
            pdfDoc.close()
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "تقرير البلاغات والشكاوى (PDF)")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val shared = ctx.safeStartActivity(
                    Intent.createChooser(intent, "مشاركة تقرير البلاغات PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "لا يوجد تطبيق متاح لمشاركة ملف PDF"
                )
                if (shared) {
                    vm.mainViewModel.triggerNotification("📃 تم إنشاء ومشاركة تقرير البلاغات PDF")
                }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                vm.mainViewModel.triggerNotification("❌ فشل تصدير PDF: ${e.localizedMessage ?: "خطأ"}")
            }
        }
    }
}

internal fun exportPerformanceReportToPdfInternal(vm: SettingsViewModel) {
    val ctx = vm.appContext
    if (ctx == null) {
        vm.mainViewModel.triggerNotification("❌ تعذر الوصول إلى سياق التطبيق للتصدير")
        return
    }
    val provCount = vm.mainViewModel.homeViewModel._providers.value.size
    val storeCount = vm.mainViewModel.adminViewModel._stores.value.size
    val bookingList = vm.mainViewModel.bookingViewModel._bookings.value
    val completedCount = bookingList.count { it.status == "COMPLETED" }
    vm.viewModelScope.launch(Dispatchers.IO) {
        try {
            val exportDir = File(ctx.cacheDir, "exports").apply { mkdirs() }
            val ts = DateFormatter.formatCustom(System.currentTimeMillis(), "yyyyMMdd_HHmmss")
            val file = File(exportDir, "Performance_Report_$ts.pdf")
            val pdfDoc = PdfDocument()
            val titlePaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = 16f
                isFakeBoldText = true
                color = Color.BLACK
            }
            val bodyPaint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
                textSize = 12f
                color = Color.DKGRAY
            }
            val page = pdfDoc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            val canvas = page.canvas
            var y = 48f
            fun drawRtlLine(text: String, paint: TextPaint, gap: Float) {
                val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, 515)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setTextDirection(TextDirectionHeuristics.RTL)
                    .setLineSpacing(2f, 1.2f)
                    .build()
                canvas.save()
                canvas.translate(40f, y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height + gap
            }
            drawRtlLine("تقرير أداء شبكة الفنيين والمنصة - دليل خدمات اليمن", titlePaint, 16f)
            drawRtlLine("التاريخ: ${DateFormatter.formatDateTime(System.currentTimeMillis())}", bodyPaint, 10f)
            drawRtlLine("إجمالي مقدمي الخدمات: $provCount", bodyPaint, 10f)
            drawRtlLine("إجمالي المتاجر والمنشآت: $storeCount", bodyPaint, 10f)
            drawRtlLine("إجمالي الحجوزات: ${bookingList.size} | المكتملة: $completedCount", bodyPaint, 10f)
            pdfDoc.finishPage(page)
            file.outputStream().use { pdfDoc.writeTo(it) }
            pdfDoc.close()
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/pdf"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "تقرير أداء المنصة PDF")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val shared = ctx.safeStartActivity(
                    Intent.createChooser(intent, "مشاركة تقرير الأداء PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    "لا يوجد تطبيق متاح لمشاركة ملف PDF"
                )
                if (shared) {
                    vm.mainViewModel.triggerNotification("📊 تم إنشاء ومشاركة تقرير أداء المنصة PDF")
                }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                vm.mainViewModel.triggerNotification("❌ فشل تصدير تقرير الأداء: ${e.localizedMessage ?: "خطأ"}")
            }
        }
    }
}
