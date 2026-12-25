package com.example.ui.screens.dashboard

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import androidx.compose.foundation.layout.*
import com.example.ui.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.screens.dashboard.components.UnifiedEmptyState
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.ui.screens.dashboard.viewmodels.OffersViewModel
import com.example.utils.VisualThemePalette
import com.example.data.SpecialOfferEntity

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast

@Composable
fun TabOffersCoupons(
    storeId: String = "",
    themeColors: VisualThemePalette,
    viewModel: OffersViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    LaunchedEffect(storeId) {
        if (storeId.isNotBlank()) {
            viewModel.loadOffersForEntity(storeId)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { event ->
            if (event is DashboardEvent.ShowToast) {
                Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
        }
    }
    val offersList by viewModel.offers.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var editingOffer by remember { mutableStateOf<SpecialOfferEntity?>(null) }
    var itemToDelete by remember { mutableStateOf<SpecialOfferEntity?>(null) }

    var titleInput by remember { mutableStateOf("") }
    var descInput by remember { mutableStateOf("") }
    var discountInput by remember { mutableStateOf("") }
    var codeInput by remember { mutableStateOf("") }

    val displayedOffers = remember(offersList, storeId) {
        if (storeId.isNotBlank()) {
            offersList.filter { it.providerId == storeId || it.providerId.isBlank() }
        } else {
            offersList
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🏷️ العروض والتخفيضات والكوبونات (${displayedOffers.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = {
                    editingOffer = null
                    titleInput = ""
                    descInput = ""
                    discountInput = ""
                    codeInput = ""
                    showAddDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "إضافة عرض ➕",
                    fontSize = 12.sp,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (displayedOffers.isEmpty()) {
            UnifiedEmptyState(
                title = "لا توجد عروض ترويجية نشطة حالياً",
                description = "يمكنك إضافة عروض خصم أو كود خصم لجذب المزيد من العملاء.",
                iconText = "🏷️",
                actionLabel = "إضافة عرض جديد ➕",
                onActionClick = { showAddDialog = true },
                themeColors = themeColors
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(displayedOffers, key = { it.id }) { offer ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(text = offer.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                    if (offer.description.isNotBlank()) {
                                        Text(text = offer.description, fontSize = 11.sp, color = themeColors.textSecondary)
                                    }
                                    if (offer.couponCode.isNotBlank()) {
                                        Text(text = "كود الخصم: ${offer.couponCode}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                                    }
                                }
                                Surface(
                                    color = if (offer.isEnabled) Color(0xFFEF4444) else Color.Gray,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = if (offer.isEnabled) "خصم %${offer.discountPercent}" else "متوقف %${offer.discountPercent}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Switch(
                                        checked = offer.isEnabled,
                                        onCheckedChange = { enabled ->
                                            viewModel.updateOffer(offer.copy(isEnabled = enabled))
                                        }
                                    )
                                    Text(
                                        text = if (offer.isEnabled) "نشط ✅" else "موقوف ⏸️",
                                        fontSize = 11.sp,
                                        color = if (offer.isEnabled) Color(0xFF10B981) else themeColors.textSecondary
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            editingOffer = offer
                                            titleInput = offer.title
                                            descInput = offer.description
                                            discountInput = offer.discountPercent.toString()
                                            codeInput = offer.couponCode
                                            showAddDialog = true
                                        },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "تعديل العرض",
                                            tint = themeColors.accent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { itemToDelete = offer },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Delete,
                                            contentDescription = "حذف العرض",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val target = itemToDelete
    if (target != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("تأكيد حذف العرض 🗑️", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary) },
            text = {
                Text(
                    "هل أنت متأكد من رغبتك في حذف العرض '${target.title}'؟ لن يتمكن العملاء من استخدامه بعد الحذف.",
                    fontSize = 12.sp,
                    color = themeColors.textSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteOffer(target.id)
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("حذف نهائي", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { itemToDelete = null }) {
                    Text("إلغاء", color = themeColors.textSecondary, maxLines = 1, softWrap = false)
                }
            },
            containerColor = themeColors.surface
        )
    }

    if (showAddDialog) {
        val currentEdit = editingOffer
        AlertDialog(
            onDismissRequest = {
                showAddDialog = false
                editingOffer = null
            },
            title = {
                Text(
                    if (currentEdit != null) "تعديل العرض أو الكوبون ✏️" else "إضافة عرض أو كوبون خصم جديد",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("عنوان العرض (مثال: خصم الصيف)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = descInput,
                        onValueChange = { descInput = it },
                        label = { Text("وصف العرض / الشروط") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = discountInput,
                        onValueChange = { discountInput = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("نسبة الخصم %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = codeInput,
                        onValueChange = { codeInput = it.uppercase().take(16) },
                        label = { Text("كود الكوبون (اختياري)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val disc = discountInput.trim().toIntOrNull()
                        if (titleInput.isBlank()) {
                            Toast.makeText(context, "يرجى إدخال عنوان العرض أولاً", Toast.LENGTH_SHORT).show()
                        } else if (disc == null || disc !in 1..99) {
                            Toast.makeText(context, "نسبة الخصم يجب أن تكون رقماً بين 1 و 99%", Toast.LENGTH_SHORT).show()
                        } else {
                            if (currentEdit != null) {
                                val updatedOffer = currentEdit.copy(
                                    providerId = currentEdit.providerId.ifBlank { storeId },
                                    title = titleInput.trim(),
                                    description = descInput.trim(),
                                    discountPercent = disc,
                                    couponCode = codeInput.trim().uppercase()
                                )
                                viewModel.updateOffer(updatedOffer)
                            } else {
                                val newOffer = SpecialOfferEntity(
                                    id = java.util.UUID.randomUUID().toString(),
                                    providerId = storeId,
                                    title = titleInput.trim(),
                                    description = descInput.trim(),
                                    discountPercent = disc,
                                    couponCode = codeInput.trim().uppercase(),
                                    isEnabled = true
                                )
                                viewModel.addOffer(newOffer)
                            }
                            editingOffer = null
                            titleInput = ""
                            descInput = ""
                            discountInput = ""
                            codeInput = ""
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text(if (currentEdit != null) "حفظ التعديلات" else "إضافة العرض", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAddDialog = false
                    editingOffer = null
                }) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
            }
        )
    }
}
