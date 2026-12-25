package com.example.ui.screens.home.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import com.example.ui.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CategoryEntity
import com.example.data.ProviderEntity
import com.example.ui.MainViewModel
import com.example.ui.ProviderCard
import com.example.ui.components.ProviderListSkeleton
import com.example.utils.VisualThemePalette

/**
 * 🔧 ProvidersSectionView - عرض واختيار الفنيين ومقدمي الخدمات
 */
@Composable
fun ProvidersSectionView(
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    displayProviders: List<ProviderEntity>,
    isProvidersLoading: Boolean,
    categories: List<CategoryEntity>,
    selectedCategoryId: String?,
    onCategorySelected: (String?) -> Unit,
    providersLimit: Int,
    onLoadMore: () -> Unit,
    onChatOpen: (String) -> Unit,
    searchQuery: String = "",
    isFilterActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isEn = isEnglish()
    val hasActiveSearchOrFilter = searchQuery.isNotBlank() || isFilterActive ||
        (!selectedCategoryId.isNullOrBlank() && selectedCategoryId != "ALL" && selectedCategoryId != "الكل")

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Categories Horizontal Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val isAll = selectedCategoryId.isNullOrEmpty()
            Surface(
                onClick = { onCategorySelected(null) },
                shape = RoundedCornerShape(16.dp),
                color = if (isAll) themeColors.accent else themeColors.surface,
                border = BorderStroke(1.dp, if (isAll) themeColors.accent else themeColors.border)
            ) {
                Text(
                    tr("⭐ كل الأقسام", "⭐ All Categories"),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isAll) themeColors.scheme.onTertiary else themeColors.textPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            categories.forEach { cat ->
                val isSelected = selectedCategoryId == cat.id
                Surface(
                    onClick = { onCategorySelected(cat.id) },
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) themeColors.accent else themeColors.surface,
                    border = BorderStroke(1.dp, if (isSelected) themeColors.accent else themeColors.border)
                ) {
                    Text(
                        "${cat.icon.ifBlank { "🔧" }} ${if (isEn && cat.nameEn.isNotBlank()) cat.nameEn else localizeServiceName(cat.name, isEn)}",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isSelected) themeColors.scheme.onTertiary else themeColors.textPrimary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Providers List Section
        if (isProvidersLoading) {
            ProviderListSkeleton()
        } else if (displayProviders.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                border = BorderStroke(1.dp, themeColors.border),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (hasActiveSearchOrFilter) "🔍" else "🛠️",
                            fontSize = 24.sp
                        )
                    }

                    if (hasActiveSearchOrFilter) {
                        Text(
                            text = tr("لا توجد نتائج مطابقة لبحثك", "No matching results found"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (searchQuery.isNotBlank()) tr("لم نجد أي فنيين يطابقون \"$searchQuery\". جرب كلمات أخرى أو تغيير القسم.", "No technicians matched \"$searchQuery\". Try different keywords or another category.") else tr("لا توجد نتائج تطابق الفلاتر المحددة حالياً.", "No results match your selected filters."),
                            fontSize = 11.5.sp,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = {
                                viewModel.updateSearchQuery("")
                                onCategorySelected(null)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(tr("إعادة ضبط البحث والتصنيف 🔄", "Reset Search & Category 🔄"), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text(
                            text = tr("دليل الفنيين ومقدمي الخدمات المعتمدين", "Verified Technicians & Service Providers"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = tr("يجري تحديث واعتماد فنيين جدد في منطقتك. يمكنك التسجيل وتقديم خدماتك كفني معتمد، أو تصفح المحلات والمطاعم المتاحة.", "New technicians are being verified in your area. Register to offer your services, or browse available stores and restaurants."),
                            fontSize = 11.sp,
                            color = Color(0xFF94A3B8),
                            textAlign = TextAlign.Center,
                            lineHeight = 17.sp
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Button(
                                onClick = {
                                    viewModel.setTargetRegistrationType("provider")
                                    viewModel.navigateTo(AppScreens.REGISTER_FORM)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(tr("سجل كفني الآن 🌟", "Join as Provider 🌟"), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { viewModel.setActiveBrowserTab("المحلات والمتاجر") },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(tr("تصفح المتاجر 🏪", "Browse Stores 🏪"), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        } else {
            val limitedProviders = displayProviders.take(providersLimit)
            limitedProviders.forEach { provider ->
                ProviderCard(
                    provider = provider,
                    themeColors = themeColors,
                    viewModel = viewModel,
                    onChatOpen = onChatOpen
                )
            }

            if (displayProviders.size > providersLimit) {
                Button(
                    onClick = onLoadMore,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.surface),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(42.dp)
                ) {
                    Text(tr("عرض المزيد من الفنيين (${displayProviders.size - providersLimit} متبقي) ⬇️", "Load More Technicians (${displayProviders.size - providersLimit} left) ⬇️"), color = themeColors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
