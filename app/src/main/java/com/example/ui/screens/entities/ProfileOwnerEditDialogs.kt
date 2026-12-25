package com.example.ui.screens.entities

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.data.*
import com.example.ui.*
import com.example.ui.components.InteractiveMapLocationPickerDialog
import com.example.ui.components.ManualCoordinateDialog
import com.example.utils.LandmarkAddress
import com.example.utils.OfflineYemenGazetteer
import com.example.utils.VisualThemePalette
import kotlinx.coroutines.launch

@Composable
internal fun ProfileEditPhotosDialog(
    entityId: String,
    collectionName: String,
    provider: ProviderEntity?,
    store: StoreEntity?,
    property: PropertyEntity?,
    context: Context,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            var avatarUrl by remember {
                mutableStateOf(
                    provider?.profileImage ?: store?.logoImage ?: ""
                )
            }
            var coverUrl by remember {
                mutableStateOf(
                    provider?.coverImage ?: store?.coverImage ?: property?.images?.firstOrNull() ?: ""
                )
            }
            var isUploadingAvatar by remember { mutableStateOf(false) }
            var isUploadingCover by remember { mutableStateOf(false) }
            var isSaving by remember { mutableStateOf(false) }
            val coroutineScope = rememberCoroutineScope()

            LaunchedEffect(isSaving) {
                if (isSaving) {
                    kotlinx.coroutines.delay(15_000L)
                    isSaving = false
                }
            }

            val avatarPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri: android.net.Uri? ->
                if (uri != null) {
                    coroutineScope.launch {
                        isUploadingAvatar = true
                        val path = "avatars/${System.currentTimeMillis()}_$entityId.webp"
                        val result = com.example.utils.FirebaseStorageUploader.uploadImageToStorage(context, uri, path)
                        isUploadingAvatar = false
                        result.onSuccess { url ->
                            avatarUrl = url
                            Toast.makeText(context, "تم رفع الصورة الشخصية بنجاح ✅", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "فشل الرفع: ${err.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            val coverPicker = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri: android.net.Uri? ->
                if (uri != null) {
                    coroutineScope.launch {
                        isUploadingCover = true
                        val path = "covers/${System.currentTimeMillis()}_$entityId.webp"
                        val result = com.example.utils.FirebaseStorageUploader.uploadImageToStorage(context, uri, path)
                        isUploadingCover = false
                        result.onSuccess { url ->
                            coverUrl = url
                            Toast.makeText(context, "تم رفع صورة الغلاف بنجاح ✅", Toast.LENGTH_SHORT).show()
                        }.onFailure { err ->
                            Toast.makeText(context, "فشل الرفع: ${err.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("📸 تغيير الصورة الشخصية وصورة الغلاف", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = avatarUrl,
                        onValueChange = { avatarUrl = it },
                        label = { Text("الصورة الشخصية / الشعار", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                    Button(
                        onClick = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingAvatar,
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        if (isUploadingAvatar) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black)
                        } else {
                            Text("اختر 📷", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = coverUrl,
                        onValueChange = { coverUrl = it },
                        label = { Text("صورة الغلاف (Banner)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = themeColors.textPrimary,
                            unfocusedTextColor = themeColors.textPrimary,
                            focusedLabelColor = themeColors.accent,
                            unfocusedLabelColor = themeColors.textSecondary
                        )
                    )
                    Button(
                        onClick = { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !isUploadingCover,
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.height(54.dp)
                    ) {
                        if (isUploadingCover) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black)
                        } else {
                            Text("اختر 🖼️", fontSize = 11.sp, color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = !isSaving && !isUploadingAvatar && !isUploadingCover,
                        onClick = {
                            if (isUploadingAvatar || isUploadingCover) {
                                Toast.makeText(context, "يرجى الانتظار حتى يكتمل رفع الصورة", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            isSaving = true
                            viewModel.updateEntityImages(
                                collection = collectionName,
                                id = entityId,
                                profileImg = avatarUrl.trim(),
                                coverImg = coverUrl.trim()
                            ) { ok, err ->
                                isSaving = false
                                if (ok) {
                                    Toast.makeText(context, "✅ تم حفظ الصور بنجاح", Toast.LENGTH_SHORT).show()
                                    onDismiss()
                                } else {
                                    Toast.makeText(
                                        context,
                                        "❌ ${err ?: "تعذر حفظ الصور"}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                "حفظ 💾",
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                fontSize = 13.sp
                            )
                        }
                    }
                    OutlinedButton(
                        enabled = !isSaving,
                        onClick = onDismiss,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text("إلغاء", color = themeColors.textPrimary, maxLines = 1, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
