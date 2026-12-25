package com.example

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CityEntity
import com.example.ui.*
import com.example.utils.*

@Composable
internal fun PropertyTypeAndCityPickers(
    propertyType: String,
    onPropertyTypeChange: (String) -> Unit,
    cities: List<CityEntity>,
    selectedCityId: String,
    onCityChange: (String) -> Unit,
    themeColors: VisualThemePalette
) {
    Text("نوع المنشأة العقارية:", fontSize = 11.sp, color = themeColors.textSecondary)
    Box {
        var expanded by remember { mutableStateOf(false) }
        val pTypes = mapOf(
            "apartment" to "شقة سكينة",
            "house" to "بيت مستقل/فيلا",
            "land" to "أرض عقارية",
            "shop" to "محل تجاري/دكان"
        )
        Button(
            onClick = { expanded = true },
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(pTypes[propertyType] ?: "شقة سكينة", color = Color.White)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            pTypes.forEach { (key, value) ->
                DropdownMenuItem(
                    text = { Text(value) },
                    onClick = { onPropertyTypeChange(key); expanded = false }
                )
            }
        }
    }

    Text("المحافظة اليمنية:", fontSize = 11.sp, color = themeColors.textSecondary)
    Box {
        var expanded by remember { mutableStateOf(false) }
        val currentCityName = cities.find { it.id == selectedCityId }?.nameAr ?: "اختر المحافظة"
        Button(
            onClick = { expanded = true },
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(currentCityName, color = Color.White)
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            cities.forEach { city ->
                DropdownMenuItem(
                    text = { Text(city.nameAr) },
                    onClick = { onCityChange(city.id); expanded = false }
                )
            }
        }
    }
}

@Composable
internal fun PropertyPhotosGallerySection(
    propPhotosList: List<String>,
    isUnlimited: Boolean,
    currentMaxPhotos: Int,
    themeColors: VisualThemePalette,
    onRemovePhoto: (Int) -> Unit,
    onAddPhotosClick: () -> Unit
) {
    val limitText = if (isUnlimited) "عدد غير محدود" else "$currentMaxPhotos"
    Text("📸 معرض صور العقار الملحق (${propPhotosList.size}/$limitText):", fontSize = 11.sp, color = themeColors.textSecondary)
    if (propPhotosList.isNotEmpty()) {
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth().height(75.dp)
        ) {
            items(propPhotosList.size) { index ->
                val photo = propPhotosList[index]
                val bMap = rememberBase64Bitmap(photo)
                Box(modifier = Modifier.size(70.dp)) {
                    if (bMap != null) {
                        Image(
                            bitmap = bMap,
                            contentDescription = "صورة العقار ${index + 1}",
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
    if (isUnlimited || propPhotosList.size < currentMaxPhotos) {
        Button(
            onClick = onAddPhotosClick,
            colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("📷 إضافة صور عقارية إضافية للمجموعة", fontSize = 10.sp, color = Color.White)
        }
    }
}
