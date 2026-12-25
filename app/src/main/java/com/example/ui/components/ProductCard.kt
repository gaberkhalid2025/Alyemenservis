package com.example.ui

import androidx.compose.foundation.BorderStroke
import com.example.ui.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.*
import com.example.utils.VisualThemePalette
import androidx.compose.ui.graphics.ImageBitmap
import com.example.rememberBase64Bitmap

/**
 * 📦 Product Item Card Component with Inline Price Editing for Owner/Admin
 */
@Composable
fun ProductListItemCard(
    product: ProductEntity,
    isOwnerOrAdmin: Boolean,
    themeColors: VisualThemePalette,
    viewModel: MainViewModel,
    isMedical: Boolean = false,
    isRestaurant: Boolean = false,
    onOrderClick: () -> Unit
) {
    val context = LocalContext.current
    var editingPrice by remember(product.price) { mutableStateOf(product.price.toString()) }
    var isPriceEditing by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.35f)),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.2f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Product Image Thumbnail
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.DarkGray),
                contentAlignment = Alignment.Center
            ) {
                val fallbackEmoji = when {
                    isMedical -> "🏥"
                    isRestaurant -> "🍔"
                    else -> "📦"
                }
                com.example.ui.components.SmartAsyncImage(
                    model = product.imageUrl,
                    contentDescription = product.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    fallbackEmoji = fallbackEmoji
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = product.name,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (product.isOffer || product.discountPercent > 0) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFEF4444), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("🔥 خصم", fontSize = 8.sp, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (product.oldPrice > 0 && product.oldPrice > product.price) {
                        Box(
                            modifier = Modifier
                                .background(Color(0xFFFFD700), RoundedCornerShape(4.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text("🏷️ أرخص سعر", fontSize = 8.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (product.description.isNotEmpty()) {
                    Text(
                        text = product.description,
                        fontSize = 10.sp,
                        color = themeColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Price display or Inline Price Editor
                if (isOwnerOrAdmin && isPriceEditing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        OutlinedTextField(
                            value = editingPrice,
                            onValueChange = { editingPrice = it },
                            modifier = Modifier.width(100.dp).heightIn(min = 48.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = themeColors.textPrimary,
                                unfocusedTextColor = themeColors.textPrimary
                            )
                        )
                        Button(
                            onClick = {
                                val pVal = editingPrice.trim().toDoubleOrNull()
                                if (pVal == null || pVal <= 0.0) {
                                    android.widget.Toast.makeText(context, "يرجى إدخال سعر صحيح أكبر من صفر", android.widget.Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                viewModel.saveProduct(product.copy(price = pVal))
                                isPriceEditing = false
                                android.widget.Toast.makeText(context, "✅ تم تحديث سعر السلعة!", android.widget.Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("💾 حفظ", fontSize = 10.sp, color = Color.White)
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🔽 ${com.example.utils.formatCurrencyYer(product.price)}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF10B981)
                        )
                        if (isOwnerOrAdmin) {
                            Text(
                                text = "✏️ تعديل",
                                fontSize = 10.sp,
                                color = Color.Cyan,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { isPriceEditing = true }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Order Action Button
            Button(
                onClick = onOrderClick,
                colors = ButtonDefaults.buttonColors(containerColor = if (isMedical) Color(0xFF0284C7) else themeColors.accent),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                val btnText = when {
                    isMedical -> "📅 حجز موعد"
                    isRestaurant -> "🍽️ طلب الوجبة"
                    else -> "🛒 شراء"
                }
                Text(btnText, color = if (isMedical) Color.White else themeColors.scheme.onTertiary, fontSize = 10.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
            }
        }
    }
}
