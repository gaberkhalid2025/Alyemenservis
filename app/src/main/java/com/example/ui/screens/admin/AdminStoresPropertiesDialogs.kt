package com.example.ui.screens.admin

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PropertyEntity
import com.example.data.StoreEntity
import com.example.ui.MainViewModel
import com.example.utils.EntityIdGenerator
import com.example.utils.VisualThemePalette

@Composable
internal fun AdminAddStoreDialog(
    context: Context,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    var sName by remember { mutableStateOf("") }
    var sPhone by remember { mutableStateOf("") }
    var sCity by remember { mutableStateOf("صنعاء") }
    var sCategory by remember { mutableStateOf("تجاري ومحلات") }
    var sAddress by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("➕ إضافة متجر أو مركز تجاري", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = themeColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = sName, onValueChange = { sName = it }, label = { Text("اسم المتجر / المركز") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = sPhone,
                    onValueChange = { sPhone = it },
                    label = { Text("رقم الهاتف والتواصل") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = sCity, onValueChange = { sCity = it }, label = { Text("المدينة / المحافظة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sAddress, onValueChange = { sAddress = it }, label = { Text("الحي والشارع") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sCategory, onValueChange = { sCategory = it }, label = { Text("النشاط والتصنيف") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (sName.isBlank()) {
                        Toast.makeText(context, "يرجى كتابة اسم المتجر", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val cleanPhone = sPhone.filter { it.isDigit() }
                    if (sPhone.isNotBlank() && cleanPhone.length < 9) {
                        Toast.makeText(context, "يرجى إدخال رقم هاتف صحيح (9 أرقام على الأقل)", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val newStore = StoreEntity(
                        id = EntityIdGenerator.generateStoreId(),
                        name = sName.trim(),
                        phone = sPhone.trim(),
                        cityId = sCity.trim(),
                        localNeighborhood = sAddress.trim(),
                        sectionId = "stores",
                        categoryId = "stores",
                        description = sCategory.trim(),
                        isApproved = true,
                        isActive = true
                    )
                    viewModel.adminViewModel.saveStore(newStore)
                    onDismiss()
                    Toast.makeText(context, "تمت إضافة المتجر بنجاح 🏪", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                Text("إضافة وحفظ ➕", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = themeColors.textSecondary) }
        },
        containerColor = themeColors.surface
    )
}

@Composable
internal fun AdminAddPropertyDialog(
    context: Context,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    var pTitle by remember { mutableStateOf("") }
    var pPhone by remember { mutableStateOf("") }
    var pCity by remember { mutableStateOf("صنعاء") }
    var pPrice by remember { mutableStateOf("") }
    var pType by remember { mutableStateOf("شقة للإيجار") }
    var pDesc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("➕ إضافة عقار أو أرض جديدة", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = themeColors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = pTitle, onValueChange = { pTitle = it }, label = { Text("عنوان العقار (مثال: شقة مفروشة راقية)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = pPhone,
                    onValueChange = { pPhone = it },
                    label = { Text("رقم التواصل") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = pCity, onValueChange = { pCity = it }, label = { Text("المدينة / المحافظة") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pType, onValueChange = { pType = it }, label = { Text("النوع (شقة، فيلا، أرض، محل، مكتب)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = pPrice,
                    onValueChange = { pPrice = it },
                    label = { Text("السعر أو الإيجار") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(value = pDesc, onValueChange = { pDesc = it }, label = { Text("تفاصيل ومواصفات العقار") }, modifier = Modifier.fillMaxWidth().height(70.dp))
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pTitle.isBlank()) {
                        Toast.makeText(context, "يرجى كتابة عنوان العقار", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val cleanPhone = pPhone.filter { it.isDigit() }
                    if (pPhone.isNotBlank() && cleanPhone.length < 9) {
                        Toast.makeText(context, "يرجى إدخال رقم هاتف صحيح (9 أرقام على الأقل)", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val parsedPrice = if (pPrice.isBlank()) 0.0 else (pPrice.trim().toDoubleOrNull() ?: -1.0)
                    if (pPrice.isNotBlank() && parsedPrice <= 0.0) {
                        Toast.makeText(context, "يرجى إدخال سعر رقمي صالح أكبر من صفر", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    val newProp = PropertyEntity(
                        id = EntityIdGenerator.generatePropertyId(),
                        title = pTitle.trim(),
                        phone = pPhone.trim(),
                        cityId = pCity.trim(),
                        type = pType.trim(),
                        price = parsedPrice,
                        description = pDesc.trim(),
                        isApproved = true,
                        isActive = true
                    )
                    viewModel.adminViewModel.saveProperty(newProp)
                    onDismiss()
                    Toast.makeText(context, "تمت إضافة العقار بنجاح 🏠", Toast.LENGTH_SHORT).show()
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
            ) {
                Text("إضافة وحفظ ➕", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء", color = themeColors.textSecondary) }
        },
        containerColor = themeColors.surface
    )
}
