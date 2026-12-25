package com.example.ui.screens.entities

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SpecialOfferEntity
import com.example.data.StoreEntity
import com.example.domain.entities.DoctorItem
import com.example.ui.AppScreens
import com.example.ui.MainViewModel
import com.example.ui.navigateToScreen
import com.example.utils.VisualThemePalette

@Composable
internal fun StoreOffersSection(
    activeOffers: List<SpecialOfferEntity>,
    discountedProductsCount: Int = 0
) {
    if (activeOffers.isEmpty() && discountedProductsCount <= 0) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (activeOffers.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                border = BorderStroke(1.dp, Color(0xFFFCD34D))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.LocalOffer, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                    Text(
                        "🔥 خصومات متوفرة على $discountedProductsCount ${if (discountedProductsCount == 1) "صنف" else "أصناف"} بالمتجر!",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF92400E)
                    )
                }
            }
        } else {
            activeOffers.forEach { offer ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFFBEB)),
                    border = BorderStroke(1.dp, Color(0xFFFCD34D))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "🏷️ ${offer.title.ifBlank { "عرض خاص" }}${if (offer.discountPercent > 0) " - خصم ${offer.discountPercent}%" else ""}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E)
                        )
                        if (offer.description.isNotBlank()) {
                            Text(offer.description, fontSize = 10.5.sp, color = Color(0xFFB45309))
                        }
                        if (offer.couponCode.isNotBlank()) {
                            Text("الكود: ${offer.couponCode}", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun StoreDoctorsListSection(
    store: StoreEntity,
    doctors: List<DoctorItem>,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("👨‍⚕️ أطباء المركز والعيادات (${doctors.size})", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        doctors.forEach { doc ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, themeColors.border)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("د. ${doc.name}", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        if (doc.specialty.isNotBlank()) {
                            Text("التخصص: ${doc.specialty}", fontSize = 11.5.sp, color = Color(0xFF06B6D4))
                        }
                        if (doc.workingHours.isNotBlank()) {
                            Text("الدوام: ${doc.workingHours}", fontSize = 11.sp, color = themeColors.textSecondary)
                        }
                    }
                    Button(
                        onClick = {
                            viewModel.selectedStore = store
                            viewModel.navigateToScreen(AppScreens.CREATE_BOOKING)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("احجز 📅", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
