package com.example.ui.screens.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PropertyEntity
import com.example.data.ProviderEntity
import com.example.data.StoreEntity
import com.example.ui.components.SmartAsyncImage
import com.example.ui.tr
import com.example.utils.VisualThemePalette

@Composable
fun FavoriteProviderCard(
    provider: ProviderEntity,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    onRemoveFavorite: () -> Unit,
    onCall: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SmartAsyncImage(
                model = provider.profileImage.ifEmpty { provider.coverImage },
                contentDescription = provider.name,
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(provider.name, fontWeight = FontWeight.Bold, color = themeColors.textPrimary, fontSize = 13.5.sp)
                Text(provider.profession.ifEmpty { provider.area }, color = themeColors.textSecondary, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(String.format(java.util.Locale.US, "%.1f", provider.rating), color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("📍 ${provider.localNeighborhood.ifEmpty { provider.area }}", color = themeColors.textSecondary, fontSize = 10.sp)
                }
            }

            IconButton(
                onClick = onCall,
                modifier = Modifier
                    .size(48.dp)
                    .background(com.example.ui.theme.EmeraldGreen.copy(alpha = 0.15f), CircleShape)
            ) {
                Icon(Icons.Default.Phone, contentDescription = tr("اتصال", "Call"), tint = com.example.ui.theme.EmeraldGreen, modifier = Modifier.size(18.dp))
            }

            IconButton(
                onClick = onRemoveFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f), CircleShape)
            ) {
                Icon(Icons.Default.Favorite, contentDescription = tr("إزالة من المفضلة", "Remove favorite"), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FavoriteStoreCard(
    store: StoreEntity,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    onRemoveFavorite: () -> Unit,
    onCall: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, com.example.ui.theme.EmeraldGreen.copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SmartAsyncImage(
                model = store.logoImage.ifEmpty { store.coverImage },
                contentDescription = store.name,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(store.name, fontWeight = FontWeight.Bold, color = themeColors.textPrimary, fontSize = 13.5.sp)
                Text(store.description, color = themeColors.textSecondary, fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(String.format(java.util.Locale.US, "%.1f", store.rating), color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("📍 ${store.localNeighborhood.ifEmpty { store.cityId }}", color = themeColors.textSecondary, fontSize = 10.sp)
                }
            }

            if (store.phone.isNotEmpty()) {
                IconButton(
                    onClick = onCall,
                    modifier = Modifier
                        .size(48.dp)
                        .background(com.example.ui.theme.EmeraldGreen.copy(alpha = 0.15f), CircleShape)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = tr("اتصال", "Call"), tint = com.example.ui.theme.EmeraldGreen, modifier = Modifier.size(18.dp))
                }
            }

            IconButton(
                onClick = onRemoveFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f), CircleShape)
            ) {
                Icon(Icons.Default.Favorite, contentDescription = tr("إزالة من المفضلة", "Remove favorite"), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
fun FavoritePropertyCard(
    property: PropertyEntity,
    themeColors: VisualThemePalette,
    onClick: () -> Unit,
    onRemoveFavorite: () -> Unit,
    onCall: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.25f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SmartAsyncImage(
                model = property.images.firstOrNull() ?: "",
                contentDescription = property.title,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(10.dp))
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(property.title, fontWeight = FontWeight.Bold, color = themeColors.textPrimary, fontSize = 13.5.sp)
                Text("${property.price.toInt()} ${property.currency} • ${property.propertyType}", color = themeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, contentDescription = null, tint = themeColors.accent, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(String.format(java.util.Locale.US, "%.1f", property.rating), color = themeColors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("📍 ${property.localNeighborhood.ifEmpty { property.cityId }}", color = themeColors.textSecondary, fontSize = 10.sp)
                }
            }

            if (property.phone.isNotEmpty()) {
                IconButton(
                    onClick = onCall,
                    modifier = Modifier
                        .size(48.dp)
                        .background(com.example.ui.theme.EmeraldGreen.copy(alpha = 0.15f), CircleShape)
                ) {
                    Icon(Icons.Default.Phone, contentDescription = tr("اتصال", "Call"), tint = com.example.ui.theme.EmeraldGreen, modifier = Modifier.size(18.dp))
                }
            }

            IconButton(
                onClick = onRemoveFavorite,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f), CircleShape)
            ) {
                Icon(Icons.Default.Favorite, contentDescription = tr("إزالة من المفضلة", "Remove favorite"), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            }
        }
    }
}
