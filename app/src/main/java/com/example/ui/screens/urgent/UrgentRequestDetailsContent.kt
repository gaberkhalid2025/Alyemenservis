package com.example.ui.screens.urgent

import androidx.compose.foundation.background
import com.example.ui.*
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.models.InstantRequestEntity
import com.example.ui.components.UrgentTimerComponent

/**
 * ⚡ UrgentRequestDetailsContent
 * Renders the main details body, urgency status badge, maximum budget, location, description, and timer.
 */
@Composable
fun UrgentRequestDetailsContent(
    request: InstantRequestEntity,
    modifier: Modifier = Modifier,
    themeColors: com.example.utils.VisualThemePalette? = null
) {
    val surfaceColor = themeColors?.surface ?: Color.White
    val borderColor = themeColors?.border ?: Color(0xFFFFCDD2)
    val titleColor = themeColors?.textPrimary ?: Color(0xFFB71C1C)
    val secondaryColor = themeColors?.textSecondary ?: Color.Gray
    val bodyColor = themeColors?.textPrimary ?: Color(0xFF1E293B)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = surfaceColor,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.serviceTitle.ifBlank { "طلب خدمة عاجلة" },
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        color = titleColor
                    )
                    Text(
                        text = "رمز الطلب: ${request.requestCode}",
                        fontSize = 12.sp,
                        color = secondaryColor
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFD32F2F).copy(alpha = 0.14f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "عاجل (30 دقيقة) ⚡",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEF4444)
                    )
                }
            }

            UrgentTimerComponent(
                expiresAt = request.expiresAt
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "📍 ${request.userCity} - ${request.userNeighborhood}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = secondaryColor
                )

                Text(
                    text = "السعر المقترح: ${com.example.utils.formatCurrencyYer(request.acceptedPrice)}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF10B981)
                )
            }

            if (request.description.isNotBlank()) {
                Text(
                    text = "تفاصيل المشكلة والطلب:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = secondaryColor
                )
                Text(
                    text = request.description,
                    fontSize = 13.sp,
                    color = bodyColor
                )
            }
        }
    }
}
