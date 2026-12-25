package com.example.ui.screens.dashboard

import androidx.compose.foundation.background
import com.example.ui.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.entities.GalleryAlbumEntity
import com.example.ui.components.SmartAsyncImage
import com.example.ui.screens.dashboard.components.UnifiedEmptyState
import com.example.ui.screens.dashboard.components.UnifiedImagePicker
import com.example.utils.VisualThemePalette

@Composable
fun TabGalleryAlbums(
    albums: List<GalleryAlbumEntity>,
    themeColors: VisualThemePalette,
    onAddPhoto: (imageUrl: String) -> Unit,
    onDeletePhoto: (id: String) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<GalleryAlbumEntity?>(null) }
    var newPhotoUrl by remember { mutableStateOf("") }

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
                text = "📸 معرض الصور والأعمال (${albums.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = themeColors.textPrimary,
                maxLines = 2,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { showAddDialog = true },
                colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    "إضافة صورة 📸",
                    fontSize = 12.sp,
                    color = Color.Black,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (albums.isEmpty()) {
            UnifiedEmptyState(
                title = "معرض الصور فارغ",
                description = "أضف صوراً لأعمالك السابقة لجذب ثقة العملاء.",
                iconText = "📸",
                actionLabel = "رفع صورة جديدة 📸",
                onActionClick = { showAddDialog = true },
                themeColors = themeColors
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                items(albums, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = themeColors.surface)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            SmartAsyncImage(
                                model = item.imageUrls.firstOrNull() ?: "",
                                contentDescription = item.title,
                                modifier = Modifier.fillMaxSize()
                            )
                            IconButton(
                                onClick = { itemToDelete = item },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(48.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.Black.copy(alpha = 0.65f))
                                ) {
                                    Text(text = "🗑️", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("إضافة صورة جديدة للمعرض", fontSize = 14.sp, fontWeight = FontWeight.Bold) },
            text = {
                UnifiedImagePicker(
                    currentImageUrl = newPhotoUrl,
                    label = "اختر صورة العمل من المعرض",
                    themeColors = themeColors,
                    onImageSelected = { newPhotoUrl = it }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPhotoUrl.isNotBlank()) {
                            onAddPhoto(newPhotoUrl)
                            newPhotoUrl = ""
                            showAddDialog = false
                        } else {
                            android.widget.Toast.makeText(context, "⚠️ يرجى اختيار أو رفع صورة أولاً", android.widget.Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent)
                ) {
                    Text("حفظ الصورة", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text("إلغاء", maxLines = 1, softWrap = false)
                }
            }
        )
    }

    // حوار تأكيد الحذف لمنع الحذف العشوائي
    if (itemToDelete != null) {
        AlertDialog(
            onDismissRequest = { itemToDelete = null },
            title = { Text("تأكيد الحذف", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary) },
            text = { Text("هل أنت متأكد من رغبتك في حذف هذه الصورة من معرض الأعمال؟ لا يمكن التراجع عن هذا الإجراء.", color = themeColors.textSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        itemToDelete?.let { onDeletePhoto(it.id) }
                        itemToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("نعم، احذف", color = Color.White, fontWeight = FontWeight.Bold)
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
}
