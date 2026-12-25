package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminColorPalettesSection(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val settingsState = state.settingsState
    val colorPalettesList = state.colorPalettesList

    item {
        Spacer(modifier = Modifier.height(10.dp))
        Text("🎨 نظام الألوان والسمات المتعددة المتزامن فورياً", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        var newPaletteName by rememberSaveable { mutableStateOf("") }
        var newPalettePrimary by rememberSaveable { mutableStateOf("#059669") }
        var newPaletteSecondary by rememberSaveable { mutableStateOf("#115E59") }

        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("أضف ستايل لوني مخصص ومثبت بالدليل:", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)

                OutlinedTextField(
                    value = newPaletteName,
                    onValueChange = { newPaletteName = it },
                    label = { Text("اسم لوحة الألوان (مثال: الشتاء المتجمد)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPalettePrimary,
                        onValueChange = { newPalettePrimary = it },
                        label = { Text("اللون الأساسي (Primary)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )

                    OutlinedTextField(
                        value = newPaletteSecondary,
                        onValueChange = { newPaletteSecondary = it },
                        label = { Text("اللون الثانوي (Secondary)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary)
                    )
                }

                Button(
                    onClick = {
                        if (!PermissionGuard.hasPermission(state.adminRole, "SUP_ADD_PALETTE", state.supervisorPermissions)) {
                            Toast.makeText(context, "🔒 ليس لديك صلاحية إضافة لوحات الألوان", Toast.LENGTH_SHORT).show()
                            return@Button
                        }
                        if (newPaletteName.trim().isNotEmpty() && newPalettePrimary.trim().isNotEmpty() && newPaletteSecondary.trim().isNotEmpty()) {
                            viewModel.addColorPalette(newPaletteName.trim(), newPalettePrimary.trim(), newPaletteSecondary.trim())
                            newPaletteName = ""
                        } else {
                            Toast.makeText(context, "الرجاء تعبئة الاسم والألوان الستة عشرية بالكامل!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("حقن وإضافة بالدليل المتكامل للألوان", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                }
            }
        }
    }

    if (colorPalettesList.isNotEmpty()) {
        item {
            Text("🌈 لوحات الألوان والسمات المضافة حديثاً بالدليل:", fontSize = 12.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }

        items(colorPalettesList, key = { it.id }) { pal ->
            Card(
                colors = CardDefaults.cardColors(containerColor = themeColors.surface),
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(try { Color(android.graphics.Color.parseColor(pal.primaryHex)) } catch (e: Exception) { Color.Gray })
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(try { Color(android.graphics.Color.parseColor(pal.secondaryHex)) } catch (e: Exception) { Color.DarkGray })
                        )

                        Column {
                            Text(pal.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("رئيسي: ${pal.primaryHex} | ثانوي: ${pal.secondaryHex}", fontSize = 9.sp, color = themeColors.textSecondary)
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = {
                                if (!PermissionGuard.hasPermission(state.adminRole, "SUP_APPLY_PALETTE", state.supervisorPermissions)) {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية تطبيق لوحات الألوان", Toast.LENGTH_SHORT).show()
                                    return@IconButton
                                }
                                val updatedSettings = settingsState.copy(
                                    activeThemeId = "CUSTOM_THEME",
                                    customPrimaryHex = pal.primaryHex,
                                    customSecondaryHex = pal.secondaryHex,
                                    customBackgroundHex = pal.backgroundHex,
                                    customSurfaceHex = pal.surfaceHex
                                )
                                viewModel.saveCustomSettingsState(updatedSettings)
                                Toast.makeText(context, "🌈 تم تطبيق هذا السطح اللوني الآن ومزامنته فوراً!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Check, contentDescription = "تطبيق فوري", tint = Color.Green, modifier = Modifier.size(20.dp))
                        }

                        IconButton(
                            onClick = {
                                if (PermissionGuard.hasPermission(state.adminRole, "SUP_DELETE_PALETTE", state.supervisorPermissions)) {
                                    viewModel.deleteColorPalette(pal.id)
                                } else {
                                    Toast.makeText(context, "🔒 ليس لديك صلاحية حذف لوحات الألوان", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف اللون", tint = Color.Red, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }
    }
}
