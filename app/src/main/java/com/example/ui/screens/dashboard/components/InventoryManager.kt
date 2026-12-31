package com.example.ui.screens.dashboard.components

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.background
import com.example.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette
import com.example.data.repositories.InventoryItem
import com.example.ui.screens.dashboard.viewmodels.DashboardExtensionsViewModel
import com.example.ui.theme.*
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModel
import java.util.UUID

/**
 * 📦 InventoryManager (إدارة المخزون وتتبع الكميات والتنبيهات)
 * تتبع الكميات المتوفرة، التنبيه بنفاد المخزون (Low Stock Alert)، ورمز الباركود/SKU.
 */
@Composable
fun InventoryManager(
    ownerId: String = "",
    viewModel: DashboardExtensionsViewModel = viewModel(
        key = "dash_ext_$ownerId",
        factory = object : ViewModelProvider.Factory { override fun <T : ViewModel> create(modelClass: Class<T>): T { return DashboardExtensionsViewModel(ownerId) as T } }
    ),
    themeColors: VisualThemePalette,
    modifier: Modifier = Modifier
) {
    val inventoryList by viewModel.inventory.collectAsStateWithLifecycle()

    var showAddItemDialog by remember { mutableStateOf(false) }
    var newItemName by remember { mutableStateOf("") }
    var newItemSku by remember { mutableStateOf("") }
    var newItemQty by remember { mutableStateOf("10") }
    var newItemPrice by remember { mutableStateOf("15000") }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = themeColors.accent)
                    Text(
                        text = tr("إدارة المخزون والمنتجات", "Inventory & Stock Manager"),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = themeColors.textPrimary
                    )
                }

                Button(
                    onClick = { showAddItemDialog = true },
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusPriceSky, contentColor = StatusChipDarkContainer),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(tr("إضافة صنف", "Add Item"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Summary metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val totalItems = inventoryList.sumOf { it.quantity }
                val lowStockCount = inventoryList.count { it.quantity <= it.minThreshold }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = themeColors.background.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("إجمالي القطع", "Total Units"), fontSize = 11.sp, color = themeColors.textSecondary)
                        Text("$totalItems", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (lowStockCount > 0) StatusError.copy(alpha = 0.16f) else themeColors.background.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(tr("أصناف منخفضة", "Low Stock"), fontSize = 11.sp, color = if (lowStockCount > 0) StatusError else themeColors.textSecondary)
                        Text("$lowStockCount", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = if (lowStockCount > 0) StatusError else themeColors.textPrimary)
                    }
                }
            }

            // Items List
            inventoryList.forEach { item ->
                val isLowStock = item.quantity <= item.minThreshold
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = themeColors.background.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = item.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = themeColors.textPrimary
                                )
                                if (isLowStock) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = StatusError.copy(alpha = 0.22f)
                                    ) {
                                        Text(
                                            text = if (item.quantity == 0) tr("نفد المخزون", "Out of Stock") else tr("مخزون منخفض", "Low Stock"),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusError,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tr("رمز الصنف SKU: ${item.sku} • السعر: ${item.price.toInt()} ريال", "SKU: ${item.sku} • Price: ${item.price.toInt()} YER"),
                                fontSize = 11.sp,
                                color = themeColors.textSecondary
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            IconButton(
                                onClick = {
                                    if (item.quantity > 0) {
                                        val newQty = item.quantity - 1
                                        viewModel.updateInventoryQuantity(item.id, newQty, newQty > 0)
                                    }
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowDown, contentDescription = tr("إنقاص الكمية", "Decrease quantity"), tint = themeColors.textPrimary, modifier = Modifier.size(20.dp))
                            }

                            Text(
                                text = "${item.quantity}",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isLowStock) StatusError else themeColors.accent
                            )

                            IconButton(
                                onClick = {
                                    val newQty = item.quantity + 1
                                    viewModel.updateInventoryQuantity(item.id, newQty, true)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.KeyboardArrowUp, contentDescription = tr("زيادة الكمية", "Increase quantity"), tint = themeColors.textPrimary, modifier = Modifier.size(20.dp))
                            }

                            IconButton(
                                onClick = {
                                    viewModel.deleteInventoryItem(item.id)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = tr("حذف الصنف", "Delete item"), tint = StatusError, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddItemDialog) {
        val cleanName = newItemName.trim()
        val parsedQty = newItemQty.trim().toIntOrNull()
        val parsedPrice = newItemPrice.trim().toDoubleOrNull()
        val canSave = cleanName.isNotBlank() &&
            parsedQty != null && parsedQty >= 0 &&
            parsedPrice != null && parsedPrice.isFinite() && parsedPrice >= 0.0

        AlertDialog(
            onDismissRequest = { showAddItemDialog = false },
            title = { Text(tr("إضافة صنف جديد للمخزون", "Add New Inventory Item")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newItemName,
                        onValueChange = { newItemName = it },
                        label = { Text(tr("اسم الصنف أو المنتج", "Item or Product Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newItemSku,
                        onValueChange = { newItemSku = it },
                        label = { Text(tr("رمز التخزين SKU / الباركود", "Storage SKU / Barcode")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newItemQty,
                        onValueChange = { newItemQty = it },
                        label = { Text(tr("الكمية المتوفرة", "Available Quantity")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = newItemPrice,
                        onValueChange = { newItemPrice = it },
                        label = { Text(tr("السعر الفردي (ريال)", "Unit Price (YER)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = canSave,
                    onClick = {
                        if (canSave && parsedQty != null && parsedPrice != null) {
                            val itemId = UUID.randomUUID().toString()
                            val cleanSku = newItemSku.trim()
                            val newItem = InventoryItem(
                                id = itemId,
                                ownerId = ownerId,
                                sku = if (cleanSku.isBlank()) "SKU-${UUID.randomUUID().toString().take(8).uppercase()}" else cleanSku,
                                name = cleanName,
                                quantity = parsedQty,
                                minThreshold = 5,
                                price = parsedPrice,
                                inStock = parsedQty > 0
                            )
                            viewModel.addInventoryItem(newItem)

                            showAddItemDialog = false
                            newItemName = ""
                            newItemSku = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusPriceSky, contentColor = StatusChipDarkContainer),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إضافة", "Add"), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showAddItemDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(tr("إلغاء", "Cancel"), color = themeColors.textPrimary, maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
