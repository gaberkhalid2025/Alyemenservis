package com.example

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryEntity
import com.example.ui.*
import com.example.utils.AdminSecurityManager
import com.example.utils.VisualThemePalette

internal fun defaultCategoriesForSection(sectionId: String): List<CategoryEntity> {
    return when (sectionId) {
        "restaurants" -> listOf(
            CategoryEntity("sub_rest_1", "مطاعم يمنية وشرقية", "🍲", 1, parentId = "restaurants"),
            CategoryEntity("sub_rest_2", "وجبات سريعة وبرجر", "🍔", 2, parentId = "restaurants"),
            CategoryEntity("sub_rest_3", "كافيهات ومشروبات", "☕", 3, parentId = "restaurants"),
            CategoryEntity("sub_rest_4", "حلويات ومخابز", "🍰", 4, parentId = "restaurants"),
            CategoryEntity("sub_rest_5", "مشويات وأسماك", "🥩", 5, parentId = "restaurants")
        )
        "medical", "2" -> listOf(
            CategoryEntity("sub_med_1", "عيادات وأطباء", "🩺", 1, parentId = "medical"),
            CategoryEntity("sub_med_2", "صيدليات ومستلزمات", "💊", 2, parentId = "medical"),
            CategoryEntity("sub_med_3", "مختبرات تحاليل", "🔬", 3, parentId = "medical"),
            CategoryEntity("sub_med_4", "مراكز علاج طبيعي", "🧘", 4, parentId = "medical"),
            CategoryEntity("sub_med_5", "مستشفيات ومراكز تخصصية", "🏥", 5, parentId = "medical")
        )
        "centers" -> listOf(
            CategoryEntity("sub_center_1", "مراكز تجميل وصالونات", "✂️", 1, parentId = "centers"),
            CategoryEntity("sub_center_2", "مراكز طبية وتخصصية", "🏥", 2, parentId = "centers"),
            CategoryEntity("sub_center_3", "مراكز تعليم وتدريب", "🎓", 3, parentId = "centers"),
            CategoryEntity("sub_center_4", "أندية وصالات رياضية", "🏋️", 4, parentId = "centers")
        )
        "realestate" -> listOf(
            CategoryEntity("sub_prop_1", "شقق للإيجار والبيع", "🏢", 1, parentId = "realestate"),
            CategoryEntity("sub_prop_2", "فلل وقصور", "🏰", 2, parentId = "realestate"),
            CategoryEntity("sub_prop_3", "أراضي ومخططات", "🏞️", 3, parentId = "realestate"),
            CategoryEntity("sub_prop_4", "مكاتب ومحلات تجارية", "🏪", 4, parentId = "realestate"),
            CategoryEntity("sub_prop_5", "شاليهات واستراحات", "🏊", 5, parentId = "realestate")
        )
        "jobs" -> listOf(
            CategoryEntity("sub_job_1", "وظائف هندسية وتقنية", "💻", 1, parentId = "jobs"),
            CategoryEntity("sub_job_2", "وظائف طبية وصحية", "🩺", 2, parentId = "jobs"),
            CategoryEntity("sub_job_3", "مبيعات وتسويق", "📈", 3, parentId = "jobs"),
            CategoryEntity("sub_job_4", "محاسبة وإدارة", "📑", 4, parentId = "jobs"),
            CategoryEntity("sub_job_5", "حرف وخدمات مهنية", "🔧", 5, parentId = "jobs")
        )
        else -> listOf( // "stores"
            CategoryEntity("sub_store_1", "ملابس وأزياء", "👔", 1, parentId = "stores"),
            CategoryEntity("sub_store_2", "إلكترونيات وهواتف", "📱", 2, parentId = "stores"),
            CategoryEntity("sub_store_3", "أجهزة منزلية وكهربائية", "📺", 3, parentId = "stores"),
            CategoryEntity("sub_store_4", "سوبرماركت ومواد غذائية", "🛒", 4, parentId = "stores"),
            CategoryEntity("sub_store_5", "عطور ومستحضرات تجميل", "💄", 5, parentId = "stores")
        )
    }
}

@Composable
internal fun StoreGalleryAndMediaSection(
    showStoresPhotosOption: Boolean,
    isUnlimited: Boolean,
    currentMaxPhotos: Int,
    storePhotosList: List<String>,
    onRemovePhoto: (Int) -> Unit,
    onAddPhotosClick: () -> Unit,
    adminRole: String,
    customMaxPhotosInput: String,
    onCustomMaxPhotosChange: (String) -> Unit,
    logoImageBase64: String,
    onPickLogoClick: () -> Unit,
    coverImageBase64: String,
    onPickCoverClick: () -> Unit,
    pdfUriText: String,
    onPickPdfClick: () -> Unit,
    themeColors: VisualThemePalette
) {
    // Multiple Images Upload
    if (showStoresPhotosOption) {
        val limitText = if (isUnlimited) "عدد غير محدود" else "$currentMaxPhotos"
        Text("📸 معرض صور المتجر والمنتجات (${storePhotosList.size}/$limitText):", fontSize = 11.sp, color = themeColors.textSecondary)
        if (storePhotosList.isNotEmpty()) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().height(75.dp)
            ) {
                items(storePhotosList.size) { index ->
                    val photo = storePhotosList[index]
                    val bMap = rememberBase64Bitmap(photo)
                    Box(modifier = Modifier.size(70.dp)) {
                        if (bMap != null) {
                            Image(
                                bitmap = bMap,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize().background(Color.Gray), contentAlignment = Alignment.Center) {
                                Text("📸", fontSize = 20.sp)
                            }
                        }
                        IconButton(
                            onClick = { onRemovePhoto(index) },
                            modifier = Modifier.align(Alignment.TopEnd).size(48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(20.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "حذف الصورة", tint = Color.White, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }
        }
        if (isUnlimited || storePhotosList.size < currentMaxPhotos) {
            Button(
                onClick = onAddPhotosClick,
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("📷 إضافة صور إضافية للمعرض", fontSize = 10.sp, color = Color.White)
            }
        }
    }

    if (AdminSecurityManager.isStaffRole(adminRole)) {
        Spacer(modifier = Modifier.height(10.dp))
        Text("⚙️ لوحة تحكم الإدارة (خاص بالأدمن):", fontSize = 11.sp, color = themeColors.accent, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = customMaxPhotosInput,
            onValueChange = onCustomMaxPhotosChange,
            label = { Text("الحد الأقصى للصور (اكتب 999 لصور غير محدودة)", fontSize = 11.sp) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = themeColors.textPrimary,
                unfocusedTextColor = themeColors.textPrimary
            )
        )
    }

    // Logo and Cover Upload Buttons
    Text("📷 الشعار وصورة غلاف المتجر الرئيسي:", fontSize = 11.sp, color = themeColors.textSecondary)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            onClick = onPickLogoClick,
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(
                text = if (logoImageBase64.isEmpty()) "📷 رفع الشعار" else "✅ تم تغيير الشعار",
                fontSize = 10.sp,
                color = Color.White
            )
        }

        Button(
            onClick = onPickCoverClick,
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp)
        ) {
            Text(
                text = if (coverImageBase64.isEmpty()) "🖼️ رفع صورة الغلاف" else "✅ تم تغيير الغلاف",
                fontSize = 10.sp,
                color = Color.White
            )
        }
    }

    // PDF Upload Section
    Text("📄 ملفات PDF المرفقة (قوائم الأسعار، عروض السلع والمطعم):", fontSize = 11.sp, color = themeColors.textSecondary)
    Button(
        onClick = onPickPdfClick,
        colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = if (pdfUriText.isEmpty()) "📄 إرفاق ملف PDF للسلع والخدمات من الهاتف" else "✅ تم إرفاق ملف الـ PDF بنجاح",
            fontSize = 11.sp,
            color = Color.White
        )
    }
}
