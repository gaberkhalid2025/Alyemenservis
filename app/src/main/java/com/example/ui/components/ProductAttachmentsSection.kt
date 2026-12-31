package com.example.ui

import com.example.utils.*
import com.example.ui.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusPriceSky
import com.example.ui.theme.StatusSuccess
import com.example.utils.VisualThemePalette
import com.example.data.ProductAttachment
import java.util.UUID

private fun resolveAttachmentSize(context: Context, uri: Uri): Long {
    return try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (idx >= 0 && cursor.moveToFirst() && !cursor.isNull(idx)) {
                cursor.getLong(idx)
            } else -1L
        }?.takeIf { it > 0L }
            ?: context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }?.takeIf { it > 0L }
            ?: 0L
    } catch (_: Exception) {
        0L
    }
}

private fun openAttachmentExternal(context: Context, att: ProductAttachment, actionHint: String, isEn: Boolean) {
    val rawUrl = att.url.trim()
    if (rawUrl.isBlank()) {
        Toast.makeText(context, trText("لا يوجد رابط صالح لهذا الملف", "No valid link for this file", isEn), Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val safeUrl = if (rawUrl.startsWith("http://", ignoreCase = true)) {
            "https://" + rawUrl.substring(7)
        } else {
            rawUrl
        }
        val uri = Uri.parse(safeUrl)
        val mime = att.mimeType.takeIf { it.isNotBlank() && it != "*/*" } ?: when (att.type.uppercase()) {
            "PDF" -> "application/pdf"
            "IMAGE" -> "image/*"
            "EXCEL", "CSV" -> "text/csv"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.safeStartActivity(
            Intent.createChooser(intent, "$actionHint: ${att.fileName}"),
            trText("لا يوجد تطبيق مناسب لفتح ${att.fileName}", "No compatible app to open ${att.fileName}", isEn)
        )
    } catch (_: Exception) {
        Toast.makeText(context, trText("تعذر فتح الملف: ${att.fileName}", "Unable to open file: ${att.fileName}", isEn), Toast.LENGTH_SHORT).show()
    }
}

@Composable
fun ProductAttachmentsSection(
    attachments: List<ProductAttachment>,
    onAttachmentsChanged: (List<ProductAttachment>) -> Unit,
    mode: String, // "REGISTRATION", "MANAGEMENT", "VISITOR_VIEW"
    themeColors: VisualThemePalette,
    departmentType: String = "GENERAL"
) {
    val context = LocalContext.current
    val isEn = isEnglish()
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedType by remember { mutableStateOf("PDF") }
    var customFileName by remember { mutableStateOf("") }

    val handlePickedAttachment: (Uri?) -> Unit = { uri ->
        uri?.let {
            if ("content".equals(uri.scheme, ignoreCase = true)) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (ignoredErr: Exception) { com.example.utils.SafeLog.warnHandled("ProductAttachmentsSection", ignoredErr) }
            }
            val name = customFileName.ifBlank { "document_${System.currentTimeMillis()}.${selectedType.lowercase()}" }
            val resolvedSize = resolveAttachmentSize(context, uri)
            val newAtt = ProductAttachment(
                id = UUID.randomUUID().toString(),
                type = selectedType,
                url = uri.toString(),
                fileName = name,
                size = resolvedSize,
                mimeType = when (selectedType) {
                    "PDF" -> "application/pdf"
                    "IMAGE" -> "image/jpeg"
                    else -> "*/*"
                }
            )
            onAttachmentsChanged(attachments + newAtt)
            showAddDialog = false
            Toast.makeText(context, trText("تم إرفاق الملف بنجاح 📁", "File attached successfully 📁", isEn), Toast.LENGTH_SHORT).show()
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        handlePickedAttachment(uri)
    }

    val imageAttachmentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        handlePickedAttachment(uri)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (mode) {
                "REGISTRATION" -> {
                    val titleText = when (departmentType.uppercase()) {
                        "MEDICAL" -> tr("🏥 المستندات والشهادات الطبية (اختياري)", "🏥 Medical certificates & documents (optional)")
                        "RESTAURANT" -> tr("🍽️ قائمة الوجبات أو المنيو (اختياري)", "🍽️ Restaurant menu (optional)")
                        "PROPERTY" -> tr("🏢 عقود أو صكوك العقارات (اختياري)", "🏢 Property contracts & deeds (optional)")
                        "STORE" -> tr("🛍️ كاتالوج المنتجات (اختياري)", "🛍️ Product catalog (optional)")
                        else -> tr("📁 المستندات والملفات التعريفية (اختياري)", "📁 Supporting documents (optional)")
                    }
                    Text(
                        titleText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                    Text(
                        tr(
                            "يمكنك إرفاق ملف PDF أو صور توضيحية لتعزيز ملفك لدى العملاء.",
                            "Attach a PDF or illustrative images to strengthen your profile."
                        ),
                        fontSize = 10.sp,
                        color = themeColors.textSecondary
                    )

                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(tr("👉 [+ رفع ملف]", "👉 [+ Upload file]"), color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Text(
                        tr("📌 الملفات المرفوعة (${attachments.size}):", "📌 Uploaded files (${attachments.size}):"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )

                    if (attachments.isEmpty()) {
                        Text(tr("(لا يوجد ملفات بعد)", "(No files yet)"), fontSize = 9.5.sp, color = themeColors.textSecondary)
                    } else {
                        attachments.forEach { att ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(themeColors.secondary.copy(alpha = 0.45f))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        when (att.type) {
                                            "EXCEL", "CSV" -> "📊"
                                            "PDF" -> "📄"
                                            "IMAGE" -> "🖼️"
                                            else -> "📋"
                                        },
                                        fontSize = 14.sp
                                    )
                                    Column {
                                        Text(att.fileName, fontSize = 10.sp, color = themeColors.textPrimary, fontWeight = FontWeight.Bold)
                                        Text("${att.type} - ${(att.size / 1024)}KB", fontSize = 8.5.sp, color = themeColors.textSecondary)
                                    }
                                }
                                IconButton(
                                    onClick = { onAttachmentsChanged(attachments.filter { it.id != att.id }) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = tr("حذف", "Delete"), tint = StatusError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                "MANAGEMENT" -> {
                    Text(
                        tr("📦 إدارة مرفقات المنتجات", "📦 Manage product attachments"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                    Text(
                        tr(
                            "قم بإضافة/تعديل/حذف ملفات منتجاتك. هذه الملفات ستظهر للزوار في صفحة ملفك الشخصي.",
                            "Add, edit, or delete your product files. These appear to visitors on your profile."
                        ),
                        fontSize = 10.sp,
                        color = themeColors.textSecondary
                    )

                    Button(
                        onClick = { showAddDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(tr("📁 [+ رفع ملف جديد]", "📁 [+ Upload new file]"), color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Text(
                        tr("📂 ملفاتي الحالية (${attachments.size}):", "📂 My files (${attachments.size}):"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )

                    if (attachments.isEmpty()) {
                        Text(
                            tr(
                                "لا توجد ملفات مرفوعة حالياً. اضغط على الزر أعلاه لإضافة المنيو أو الكتالوج.",
                                "No files uploaded yet. Tap above to add a menu or catalog."
                            ),
                            fontSize = 10.sp,
                            color = themeColors.textSecondary
                        )
                    } else {
                        attachments.forEach { att ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(themeColors.secondary.copy(alpha = 0.45f))
                                    .padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        when (att.type) {
                                            "EXCEL", "CSV" -> "📊"
                                            "PDF" -> "📄"
                                            "IMAGE" -> "🖼️"
                                            else -> "📋"
                                        },
                                        fontSize = 16.sp
                                    )
                                    Column {
                                        Text(att.fileName, fontSize = 11.sp, color = themeColors.textPrimary, fontWeight = FontWeight.Bold)
                                        Text("${att.type} • ${att.size / 1024}KB", fontSize = 9.sp, color = themeColors.textSecondary)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            openAttachmentExternal(context, att, trText("عرض الملف", "View file", isEn), isEn)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Text(tr("[👁️ عرض]", "[👁️ View]"), fontSize = 9.5.sp, color = themeColors.accent)
                                    }
                                    TextButton(
                                        onClick = {
                                            openAttachmentExternal(context, att, trText("تحميل الملف", "Download file", isEn), isEn)
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Text(tr("[📥 تحميل]", "[📥 Save]"), fontSize = 9.5.sp, color = StatusPriceSky)
                                    }
                                    TextButton(
                                        onClick = { onAttachmentsChanged(attachments.filter { it.id != att.id }) },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                    ) {
                                        Text(tr("[🗑️ حذف]", "[🗑️ Del]"), fontSize = 9.5.sp, color = StatusError)
                                    }
                                }
                            }
                        }
                    }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.secondary.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("⚠️ ملاحظة:", "⚠️ Note:"), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                            Text(tr("• ملفات Excel/JSON ستظهر كجدول قابل للتصفح في ملفك الشخصي.", "• Excel/JSON files appear as browsable tables on your profile."), fontSize = 9.5.sp, color = themeColors.textSecondary)
                            Text(tr("• ملفات PDF ستظهر كملف قابل للتحميل.", "• PDF files appear as downloadable documents."), fontSize = 9.5.sp, color = themeColors.textSecondary)
                            Text(tr("• الصور ستظهر في معرض الصور الخاص بمنتجاتك.", "• Images appear in your product gallery."), fontSize = 9.5.sp, color = themeColors.textSecondary)
                        }
                    }
                }

                "VISITOR_VIEW" -> {
                    Text(
                        tr("🛒 منتجاتنا/خدماتنا", "🛒 Products & Services"),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.accent
                    )
                    Text(tr("تعرف على قائمة منتجاتنا/خدماتنا:", "Browse our product/service files:"), fontSize = 10.sp, color = themeColors.textSecondary)

                    val pdfs = attachments.filter { it.type == "PDF" }
                    val excels = attachments.filter { it.type == "EXCEL" || it.type == "CSV" }
                    val images = attachments.filter { it.type == "IMAGE" }

                    if (pdfs.isNotEmpty() || excels.isNotEmpty()) {
                        Text(tr("📄 الكتالوجات والملفات:", "📄 Catalogs & Files:"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        pdfs.forEach { p ->
                            Button(
                                onClick = {
                                    openAttachmentExternal(context, p, trText("تحميل المنيو (PDF)", "Download PDF", isEn), isEn)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.secondary.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("👉 [PDF] (${p.fileName} - ${(p.size / 1024)}KB)", fontSize = 10.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
                            }
                        }
                        excels.forEach { ex ->
                            Button(
                                onClick = {
                                    openAttachmentExternal(context, ex, trText("تحميل قائمة الأسعار", "Download price list", isEn), isEn)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = themeColors.secondary.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 2.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("👉 [Excel] (${ex.fileName} - ${(ex.size / 1024)}KB)", fontSize = 10.sp, color = StatusSuccess, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (attachments.isEmpty()) {
                        Text(
                            tr("لا توجد ملفات أو مرفقات مضافة حالياً من قبل صاحب المنشأة.", "No files or attachments added by the owner yet."),
                            fontSize = 10.sp,
                            color = themeColors.textSecondary
                        )
                    }

                    if (images.isNotEmpty()) {
                        Text(tr("🖼️ معرض صور المنتجات:", "🖼️ Product gallery:"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(images, key = { it.id }) { img ->
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(themeColors.secondary)
                                        .clickable { openAttachmentExternal(context, img, trText("معاينة الصورة", "Preview image", isEn), isEn) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    com.example.ui.components.SmartAsyncImage(
                                        model = img.url,
                                        contentDescription = img.fileName,
                                        modifier = Modifier.fillMaxSize(),
                                        fallbackEmoji = "🖼️"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            containerColor = themeColors.surface,
            title = { Text(tr("📁 رفع مرفق جديد", "📁 Upload new attachment"), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("اختر صيغة وصنف الملف المطلوب رفعه:", "Select the file format to upload:"), fontSize = 11.sp, color = themeColors.textSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "EXCEL" to "📊 Excel",
                            "PDF" to "📄 PDF",
                            "IMAGE" to tr("🖼️ صورة", "🖼️ Image"),
                            "JSON" to "📋 JSON"
                        ).forEach { (type, lbl) ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { selectedType = type },
                                modifier = Modifier.heightIn(min = 48.dp),
                                label = { Text(lbl, fontSize = 10.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = customFileName,
                        onValueChange = { customFileName = it },
                        label = { Text(tr("اسم الملف (مثال: menu.pdf أو prices.xlsx)", "File name (e.g. menu.pdf or prices.xlsx)")) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedType == "IMAGE") {
                            imageAttachmentPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        } else {
                            val mime = when (selectedType) {
                                "PDF" -> "application/pdf"
                                "EXCEL", "CSV" -> "*/*"
                                else -> "*/*"
                            }
                            filePicker.launch(mime)
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text(tr("اختر من هاتفك 📱", "Choose from device 📱"), color = themeColors.scheme.onTertiary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء", "Cancel"), color = themeColors.textSecondary, maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
