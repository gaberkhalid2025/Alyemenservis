package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.BookingEntity
import com.example.ui.*
import com.example.utils.VisualThemePalette
import com.example.utils.getAreaCoords
import com.example.utils.getDistance
import com.example.utils.getProviderCoords
import java.util.Locale

@Composable
internal fun AdminBookingRedirectDialog(
    booking: BookingEntity,
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val providersList = state.activatedProviders

    val nearestProvider = remember(booking, providersList) {
        val userCoords = getAreaCoords(booking.customerArea)
        providersList.minByOrNull { tech ->
            val techCoords = getProviderCoords(tech)
            getDistance(userCoords.first, userCoords.second, techCoords.first, techCoords.second)
        }
    }

    var selectedTargetType by remember { mutableStateOf("SPECIFIC") }
    var selectedOtherProviderId by remember { mutableStateOf("") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = { state.redirectingBookingObj = null }) {
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.5.dp, themeColors.accent),
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("🔄 توجيه الحجز إلى مسؤول جديد", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)

                Text("العميل: ${booking.customerName} - الحي: ${booking.customerArea}", fontSize = 11.sp, color = themeColors.textSecondary)
                Text("الفني الحالي: ${booking.providerName}", fontSize = 11.sp, color = themeColors.accent)

                HorizontalDivider(color = Color.Gray.copy(alpha = 0.3f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { selectedTargetType = "ADMIN" }
                    ) {
                        RadioButton(selected = (selectedTargetType == "ADMIN"), onClick = { selectedTargetType = "ADMIN" })
                        Text("المدير (الأدمن) 👑", fontSize = 12.sp, color = Color.White)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { selectedTargetType = "SPECIFIC" }
                    ) {
                        RadioButton(selected = (selectedTargetType == "SPECIFIC"), onClick = { selectedTargetType = "SPECIFIC" })
                        Text("الفني المذكور: ${booking.providerName} 👷", fontSize = 12.sp, color = Color.White)
                    }

                    nearestProvider?.let { np ->
                        val userCoords = getAreaCoords(booking.customerArea)
                        val techCoords = getProviderCoords(np)
                        val distance = getDistance(userCoords.first, userCoords.second, techCoords.first, techCoords.second)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { selectedTargetType = "NEAREST" }
                        ) {
                            RadioButton(selected = (selectedTargetType == "NEAREST"), onClick = { selectedTargetType = "NEAREST" })
                            Text("الفني الأقرب للمستخدم: ${np.name} (يبعد ${String.format(Locale.US, "%.1f", distance)} كم) 📍", fontSize = 12.sp, color = Color.White)
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable { selectedTargetType = "OTHER" }
                    ) {
                        RadioButton(selected = (selectedTargetType == "OTHER"), onClick = { selectedTargetType = "OTHER" })
                        Text("توجيه لفني آخر من الدليل 🔎", fontSize = 12.sp, color = Color.White)
                    }
                }

                if (selectedTargetType == "OTHER") {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        val selectedProvName = providersList.find { it.id == selectedOtherProviderId }?.name ?: "اختر الفني الآخر..."
                        Button(
                            onClick = { dropdownExpanded = true },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedProvName, color = Color.White, fontSize = 11.sp)
                        }

                        DropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false },
                            modifier = Modifier.background(themeColors.surface).fillMaxWidth(0.8f)
                        ) {
                            providersList.forEach { prov ->
                                DropdownMenuItem(
                                    text = { Text(prov.name + " (${prov.customCategoryName.ifBlank { "فني" }})", color = themeColors.textPrimary, fontSize = 11.sp) },
                                    onClick = {
                                        selectedOtherProviderId = prov.id
                                        dropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val targetProvider = when (selectedTargetType) {
                                "ADMIN" -> Pair("admin", "إدارة الدليل")
                                "SPECIFIC" -> Pair(booking.providerId, booking.providerName)
                                "NEAREST" -> Pair(nearestProvider?.id ?: "admin", nearestProvider?.name ?: "إدارة الدليل")
                                "OTHER" -> {
                                    val op = providersList.find { it.id == selectedOtherProviderId }
                                    Pair(op?.id ?: "admin", op?.name ?: "إدارة الدليل")
                                }
                                else -> Pair(booking.providerId, booking.providerName)
                            }

                            val updatedB = booking.copy(
                                providerId = targetProvider.first,
                                providerName = targetProvider.second
                            )
                            viewModel.updateBooking(updatedB)

                            viewModel.addNotification(
                                title = "🔄 تم تعديل وتوجيه حجزك",
                                message = "عزيزي العميل، تم توجيه حجزك رقم ${booking.id} بنجاح ومسؤولية تنفيذ الخدمة انتقلت إلى: ${targetProvider.second}.",
                                targetType = "USER",
                                targetValue = booking.customerPhone
                            )

                            if (targetProvider.first != "admin") {
                                val targetPhone = providersList.find { it.id == targetProvider.first }?.phone ?: ""
                                viewModel.addNotification(
                                    title = "📅 تم توجيه حجز جديد لك",
                                    message = "تم توجيه حجز جديد لك من الإدارة.\nالعميل: ${booking.customerName}\nالهاتف: ${booking.customerPhone}\nالمنطقة: ${booking.customerArea}\nالخدمة: ${booking.serviceType}\nيرجى التواصل معه مباشرة للتنسيق.",
                                    targetType = "PROVIDER",
                                    targetValue = targetPhone,
                                    customerPhone = booking.customerPhone,
                                    customerName = booking.customerName
                                )
                            }

                            state.redirectingBookingObj = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("توجيه 🔄", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = { state.redirectingBookingObj = null },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("إلغاء", color = Color.White, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
