package com.example.ui.screens.admin

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.*
import com.example.utils.PermissionGuard
import com.example.utils.VisualThemePalette

internal fun LazyListScope.adminProvidersManagementTab(
    state: AdminPanelState,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette
) {
    val context = state.context
    val categories = state.categories
    val activatedProviders = state.activatedProviders

    item {
        Text("🏅 ترقية الفنيين وأعضاء دليل الدليل الشامل", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = themeColors.accent)
        Text("البحث والتحكم في شارات الفنيين والأوسمة والتحكم المستقل والحذف:", fontSize = 11.sp, color = themeColors.textSecondary)
        Spacer(modifier = Modifier.height(4.dp))
    }

    item {
        OutlinedTextField(
            value = state.activeProvidersSearchQuery,
            onValueChange = { state.activeProvidersSearchQuery = it },
            label = { Text("البحث في دليل الفنيين المعتمدين...") },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = themeColors.textPrimary, unfocusedTextColor = themeColors.textPrimary),
            trailingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = themeColors.accent) }
        )

        val missingApprovedCount = activatedProviders.count {
            it.subscriptionStatus.equals("APPROVED", ignoreCase = true) && !it.isApproved
        }
        if (missingApprovedCount > 0) {
            Button(
                onClick = {
                    val targets = activatedProviders.filter {
                        it.subscriptionStatus.equals("APPROVED", ignoreCase = true) && !it.isApproved
                    }
                    val db = com.google.firebase.firestore.FirebaseFirestore.getInstance()
                    val batch = db.batch()
                    val now = System.currentTimeMillis()
                    targets.forEach { prov ->
                        batch.update(
                            db.collection("providers").document(prov.id),
                            mapOf("isApproved" to true, "updatedAt" to now)
                        )
                    }
                    batch.commit()
                        .addOnSuccessListener {
                            val ids = targets.map { it.id }.toSet()
                            viewModel.homeViewModel._providers.value = viewModel.homeViewModel._providers.value.map {
                                if (it.id in ids) it.copy(isApproved = true, updatedAt = now) else it
                            }
                            com.example.data.sync.FirestoreDeltaSyncManager.bumpVersion(db, "providers")
                            Toast.makeText(context, "✅ تم تفعيل isApproved لـ ${targets.size} فني معتمد قديم", Toast.LENGTH_LONG).show()
                        }
                        .addOnFailureListener { err ->
                            Toast.makeText(context, "❌ تعذر تحديث الفنيين: ${err.localizedMessage ?: "خطأ صلاحيات"}", Toast.LENGTH_LONG).show()
                        }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp).heightIn(min = 48.dp)
            ) {
                Text("تفعيل isApproved للمعتمدين القدامى ($missingApprovedCount)", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    val filteredProviders = activatedProviders.filter {
        it.name.contains(state.activeProvidersSearchQuery, ignoreCase = true) ||
            it.phone.contains(state.activeProvidersSearchQuery, ignoreCase = true) ||
            it.area.contains(state.activeProvidersSearchQuery, ignoreCase = true)
    }

    items(filteredProviders, key = { it.id }) { p ->
        Card(
            colors = CardDefaults.cardColors(containerColor = themeColors.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(p.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = themeColors.textPrimary)
                        val catName = if (p.categoryId == "other" && p.customCategoryName.isNotEmpty()) p.customCategoryName else (categories.find { it.id == p.categoryId }?.name ?: "خدمات عامة")
                        Text("المهنة: $catName | المنطقة: ${p.area}", fontSize = 11.sp, color = themeColors.textSecondary)
                    }
                    IconButton(
                        onClick = {
                            if (PermissionGuard.hasPermission(state.adminRole, "PROV_DELETE", state.supervisorPermissions)) {
                                viewModel.removeProvider(p.id)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية حذف الفنيين", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "حذف الفني نهائياً", tint = Color.Red, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val onVipToggle: (Boolean) -> Unit = { checked ->
                            val key = if (checked) "PROV_GRANT_VIP" else "PROV_REVOKE_VIP"
                            if (PermissionGuard.hasPermission(state.adminRole, key, state.supervisorPermissions)) {
                                viewModel.pinProvider(p.id, checked)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية تعديل شارة VIP", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onVipToggle(!p.isVip) }
                        ) {
                            Checkbox(
                                checked = p.isVip,
                                onCheckedChange = onVipToggle,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFD97706)),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("VIP ذهبي", fontSize = 10.sp, color = Color.White, maxLines = 1)
                        }

                        val onVerifyToggle: (Boolean) -> Unit = { checked ->
                            val key = if (checked) "PROV_VERIFY" else "PROV_UNVERIFY"
                            if (PermissionGuard.hasPermission(state.adminRole, key, state.supervisorPermissions)) {
                                viewModel.verifyProviderBadge(p.id, checked)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية توثيق الفنيين", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onVerifyToggle(!p.isVerified) }
                        ) {
                            Checkbox(
                                checked = p.isVerified,
                                onCheckedChange = onVerifyToggle,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF3B82F6)),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("موثق حساب", fontSize = 10.sp, color = Color.White, maxLines = 1)
                        }

                        val onRecToggle: (Boolean) -> Unit = { checked ->
                            val key = if (checked) "PROV_RECOMMEND" else "PROV_UNRECOMMEND"
                            if (PermissionGuard.hasPermission(state.adminRole, key, state.supervisorPermissions)) {
                                viewModel.recommendProvider(p.id, checked)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية توصية الفنيين", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onRecToggle(!p.isRecommended) }
                        ) {
                            Checkbox(
                                checked = p.isRecommended,
                                onCheckedChange = onRecToggle,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFEC4899)),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("موصى به", fontSize = 10.sp, color = Color.White, maxLines = 1)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val onChatToggle: (Boolean) -> Unit = { checked ->
                            val key = if (checked) "PROV_DISABLE_CHAT" else "PROV_ENABLE_CHAT"
                            if (PermissionGuard.hasPermission(state.adminRole, key, state.supervisorPermissions)) {
                                viewModel.setProviderChatDisabled(p.id, checked)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية التحكم بدردشة الفني", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onChatToggle(!p.isChatDisabled) }
                        ) {
                            Checkbox(
                                checked = p.isChatDisabled,
                                onCheckedChange = onChatToggle,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFEF4444)),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إيقاف الدردشة 🔇", fontSize = 9.sp, color = Color.LightGray, maxLines = 1)
                        }

                        val onNotifToggle: (Boolean) -> Unit = { checked ->
                            if (PermissionGuard.hasPermission(state.adminRole, "PROV_EDIT", state.supervisorPermissions)) {
                                viewModel.setProviderNotificationsDisabled(p.id, checked)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية التحكم بإشعارات الفني", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onNotifToggle(!p.isNotificationsDisabled) }
                        ) {
                            Checkbox(
                                checked = p.isNotificationsDisabled,
                                onCheckedChange = onNotifToggle,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFFEF4444)),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("إيقاف الإشعارات 🔕", fontSize = 9.sp, color = Color.LightGray, maxLines = 1)
                        }

                        val onPayToggle: (Boolean) -> Unit = { checked ->
                            if (PermissionGuard.hasPermission(state.adminRole, "PROV_LINK_PAYMENT", state.supervisorPermissions)) {
                                viewModel.setProviderPaymentRequired(p.id, checked)
                            } else {
                                Toast.makeText(context, "🔒 ليس لديك صلاحية ربط الدفع للفنيين", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { onPayToggle(!p.isPaymentRequired) }
                        ) {
                            Checkbox(
                                checked = p.isPaymentRequired,
                                onCheckedChange = onPayToggle,
                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981)),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("ربط بالدفع 💳", fontSize = 9.sp, color = Color.LightGray, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
