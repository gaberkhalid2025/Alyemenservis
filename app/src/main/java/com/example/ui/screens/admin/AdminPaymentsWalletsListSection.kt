package com.example.ui.screens.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.InternalWalletEntity
import com.example.ui.MainViewModel
import com.example.ui.deletePaymentWallet
import com.example.ui.saveInternalWallet
import com.example.ui.togglePaymentWalletVisibility
import com.example.ui.updatePaymentWallet
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminPaymentsWalletsListSection(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val internalWallets = state.internalWallets
    val paymentWallets = state.paymentWallets

    // 2. Internal Digital Wallets System for Providers, Stores & Restaurants
    item {
        Spacer(modifier = Modifier.height(8.dp))
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🏦 نظام المحافظ الرقمية الداخلية للمحلات والمزودين", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                    Button(
                        onClick = {
                            val newW = InternalWalletEntity(
                                id = com.example.utils.EntityIdGenerator.generate("WAL"),
                                ownerName = "محل/فني جديد",
                                ownerPhone = "770000000",
                                ownerType = "STORE",
                                balance = 0.0
                            )
                            viewModel.saveInternalWallet(newW)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("➕ إنشاء محفظة جديدة", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Text("إدارة الأرصدة، شحن وتفريغ رصيد الفنيين والمطاعم والمحلات وسجل المعاملات المباشر:", fontSize = 11.sp, color = Color.LightGray)

                if (internalWallets.isEmpty()) {
                    Text("⚠️ لا توجد محافظ داخلية حتى الآن. انقر 'إنشاء محفظة جديدة' للبدء.", fontSize = 11.sp, color = Color.Gray, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        internalWallets.forEach { w ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.7f)),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${w.ownerName} (${w.ownerType})", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                                        Text("📱 رقم التواصل: ${w.ownerPhone}", fontSize = 10.sp, color = themeColors.textSecondary)
                                        Text("💰 الرصيد الحالي: ${w.balance} ريال يمني 🇾🇪", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
                                    }
                                    Button(
                                        onClick = {
                                            state.selectedWalletForTx = w
                                            state.txTypeInput = "DEPOSIT"
                                            state.txAmountInput = "1000"
                                            state.txNoteInput = "شحن رصيد بواسطة الإدارة"
                                            state.showWalletTxDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text("إيداع / سحب 💸", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 3. Payment Wallets List & Actions
    item {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📱 المحافظ الجوالية المتاحة للعملاء", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
            Button(
                onClick = {
                    state.editingWalletObj = null
                    state.walletNumberInput = ""
                    state.walletAccountNameInput = ""
                    state.walletAccountNameArInput = ""
                    state.walletDescriptionInput = ""
                    state.walletInstructionsInput = ""
                    state.walletIsDefaultInput = false
                    state.walletDisplayOrderInput = "0"
                    state.walletMinTransferInput = "0"
                    state.walletMaxTransferInput = "100000"
                    state.walletStatusInput = "active"
                    state.showAddWalletDialog = true
                },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text("➕ إضافة محفظة", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
    }

    if (paymentWallets.isEmpty()) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
            ) {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    Text("⚠️ لا توجد أي محافظ جوالية مضافة حالياً. يرجى إضافة محفظة دفع لاستقبال أموال العملاء.", fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
    } else {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                paymentWallets.forEach { wallet ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                        border = BorderStroke(1.dp, if (wallet.isDefault) themeColors.accent else themeColors.accent.copy(alpha = 0.15f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val providerName = when (wallet.provider) {
                                    "jeeb" -> "محفظة جيب 📱"
                                    "alKarimi" -> "الكريمي ام فلوس 🏦"
                                    "jawaly" -> "محفظة جوالي 📲"
                                    "yemenMobile" -> "يمن موبايل كاش 🇾🇪"
                                    "mtc" -> "محفظة MTC ⚡"
                                    "sabafon" -> "سبأ كاش 📞"
                                    "youssef" -> "محفظة يوسف 👤"
                                    else -> "محفظة تحويل أخرى 🌐"
                                }
                                Text(providerName, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (wallet.isDefault) {
                                        Box(
                                            modifier = Modifier
                                                .background(themeColors.accent.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text("الافتراضية ⭐", color = themeColors.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                when (wallet.currency) {
                                                    "USD" -> Color(0xFF3B82F6).copy(alpha = 0.2f)
                                                    "SAR" -> Color(0xFFF59E0B).copy(alpha = 0.2f)
                                                    else -> Color(0xFF10B981).copy(alpha = 0.2f)
                                                },
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            when (wallet.currency) {
                                                "USD" -> "💵 دولار USD"
                                                "SAR" -> "🇸🇦 ريال سعودي"
                                                else -> "🇾🇪 ريال يمني"
                                            },
                                            color = Color.White,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .background(
                                                if (wallet.status == "active") Color(0xFF10B981).copy(alpha = 0.2f) else Color.Red.copy(alpha = 0.2f),
                                                RoundedCornerShape(4.dp)
                                            )
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            if (wallet.status == "active") "نشطة 🟢" else "موقفة 🚫",
                                            color = if (wallet.status == "active") Color(0xFF10B981) else Color.Red,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }

                            Text("رقم المحفظة / الحساب: ${wallet.walletNumber}", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("اسم صاحب الحساب: ${wallet.accountNameAr.ifBlank { wallet.accountName }}", fontSize = 11.sp, color = themeColors.textSecondary)
                            Text(
                                "النوع: ${when (wallet.walletType) { "DEPOSIT" -> "📥 إيداع فقط"; "WITHDRAWAL" -> "📤 سحب فقط"; else -> "🔄 إيداع وسحب" }} | الرؤية للمستخدم: ${if (wallet.isVisibleToUsers) "👁️ ظاهرة" else "🙈 مخفية"}",
                                fontSize = 10.sp,
                                color = themeColors.accent
                            )
                            if (wallet.description.isNotEmpty()) {
                                Text("الوصف: ${wallet.description}", fontSize = 10.sp, color = Color.Gray)
                            }

                            HorizontalDivider(color = Color.White.copy(alpha = 0.05f), modifier = Modifier.padding(vertical = 4.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        onClick = {
                                            state.editingWalletObj = wallet
                                            state.walletProviderInput = wallet.provider
                                            state.walletNumberInput = wallet.walletNumber
                                            state.walletAccountNameInput = wallet.accountName
                                            state.walletAccountNameArInput = wallet.accountNameAr
                                            state.walletDescriptionInput = wallet.description
                                            state.walletInstructionsInput = wallet.instructions
                                            state.walletTypeInput = wallet.walletType
                                            state.walletCurrencyInput = wallet.currency
                                            state.walletIsVisibleInput = wallet.isVisibleToUsers
                                            state.walletIsDefaultInput = wallet.isDefault
                                            state.walletDisplayOrderInput = wallet.displayOrder.toString()
                                            state.walletMinTransferInput = wallet.minTransferAmount.toString()
                                            state.walletMaxTransferInput = wallet.maxTransferAmount.toString()
                                            state.walletStatusInput = wallet.status
                                            state.showAddWalletDialog = true
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Blue.copy(alpha = 0.6f)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp)
                                    ) {
                                        Text("تعديل ✏️", color = Color.White, fontSize = 9.sp)
                                    }

                                    Button(
                                        onClick = { viewModel.togglePaymentWalletVisibility(wallet.id, wallet.isVisibleToUsers) },
                                        colors = ButtonDefaults.buttonColors(containerColor = if (wallet.isVisibleToUsers) Color.DarkGray else Color(0xFF059669)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp)
                                    ) {
                                        Text(if (wallet.isVisibleToUsers) "إخفاء 🙈" else "إظهار 👁️", color = Color.White, fontSize = 9.sp)
                                    }

                                    Button(
                                        onClick = { viewModel.updatePaymentWallet(wallet.copy(isDefault = true)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp),
                                        enabled = !wallet.isDefault
                                    ) {
                                        Text("افتراضية ⭐", color = Color.White, fontSize = 9.sp)
                                    }

                                    Button(
                                        onClick = {
                                            viewModel.updatePaymentWallet(wallet.copy(status = if (wallet.status == "active") "suspended" else "active"))
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.DarkGray),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 1.dp)
                                    ) {
                                        Text(if (wallet.status == "active") "تعطيل ⛔" else "تنشيط 🟢", color = Color.White, fontSize = 9.sp)
                                    }
                                }

                                IconButton(
                                    onClick = { viewModel.deletePaymentWallet(wallet.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Text("🗑️", fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
