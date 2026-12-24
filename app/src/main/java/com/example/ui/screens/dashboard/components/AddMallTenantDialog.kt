package com.example.ui.screens.dashboard.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repositories.MallRepository
import com.example.data.repositories.MallTenantItem
import com.example.utils.VisualThemePalette
import java.util.UUID

@Composable
internal fun AddMallTenantDialog(
    maxFloors: Int,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit,
    onAdd: (MallTenantItem) -> Unit
) {
    var shopName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var unitCode by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var floorNumber by remember { mutableIntStateOf(1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = themeColors.surface,
        title = {
            Text(
                "إضافة محل لدليل المول 🏪",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = { Text("اسم المحل / العلامة التجارية") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("التصنيف (ملابس، عطور، إلكترونيات...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "الدور: ${MallRepository.defaultFloorLabel(floorNumber)}",
                        fontSize = 12.sp,
                        color = themeColors.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { if (floorNumber > 1) floorNumber-- },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("−") }
                    OutlinedButton(
                        onClick = { if (floorNumber < maxFloors) floorNumber++ },
                        modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) { Text("+") }
                }
                OutlinedTextField(
                    value = unitCode,
                    onValueChange = { unitCode = it },
                    label = { Text("رقم البوابة / المحل (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("رقم تواصل المحل (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (shopName.isNotBlank()) {
                        onAdd(
                            MallTenantItem(
                                id = UUID.randomUUID().toString().take(8),
                                floorNumber = floorNumber,
                                floorLabel = MallRepository.defaultFloorLabel(floorNumber),
                                shopName = shopName.trim(),
                                category = category.trim(),
                                unitCode = unitCode.trim(),
                                phone = phone.trim()
                            )
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                Text("حفظ المحل", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = themeColors.textSecondary) }
        }
    )
}
