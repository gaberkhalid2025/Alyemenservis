package com.example.ui.screens.entities

import androidx.lifecycle.compose.collectAsStateWithLifecycle

import android.content.Context
import com.example.ui.*
import com.example.utils.safeStartActivity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.MainViewModel
import com.example.ui.theme.OnColorDark
import com.example.ui.theme.OnColorLight
import com.example.ui.theme.StatusAccentCyan
import com.example.ui.theme.StatusAccentIndigo
import com.example.ui.theme.StatusAccentPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusInfoStrong
import com.example.ui.theme.StatusNeutralDark
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.utils.VisualThemePalette
import androidx.compose.runtime.*
import androidx.compose.material3.*

@Composable
fun ProfileActions(
    entityId: String,
    entityName: String,
    entityPhone: String,
    entityType: ProfileEntityType,
    isOwner: Boolean,
    viewModel: MainViewModel,
    themeColors: VisualThemePalette,
    onOpenChat: (String) -> Unit,
    onRequestBooking: () -> Unit,
    onOrderProduct: () -> Unit,
    onEditProfile: () -> Unit,
    onEditProducts: () -> Unit,
    onEditGallery: () -> Unit
) {
    val context = LocalContext.current
    val currentUserId by viewModel.currentUserId.collectAsStateWithLifecycle()
    var showGuestDialog by remember { mutableStateOf(false) }

    if (showGuestDialog) {
        com.example.ui.screens.register.GuestRegistrationDialog(
            viewModel = viewModel,
            themeColors = themeColors,
            onDismiss = { showGuestDialog = false },
            onRegisterCompleted = { _, _, _, _ -> showGuestDialog = false }
        )
    }

    val handleOpenChat = {
        if (com.example.utils.AuthSessionHelper.isGuestUserId(currentUserId)) {
            showGuestDialog = true
        } else {
            viewModel.openDirectChat(
                targetUserId = entityId.ifBlank { entityPhone },
                targetUserName = entityName,
                targetUserPhoto = "",
                relatedEntityId = entityId,
                relatedEntityType = entityType.name
            )
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = themeColors.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = BorderStroke(1.dp, themeColors.accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isOwner) {
                // Owner management actions
                Button(
                    onClick = onEditProfile,
                    colors = ButtonDefaults.buttonColors(containerColor = themeColors.primary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.profile_action_edit_account), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                }

                if (entityType == ProfileEntityType.STORE || entityType == ProfileEntityType.RESTAURANT || entityType == ProfileEntityType.MEDICAL) {
                    Button(
                        onClick = onEditProducts,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(
                                if (entityType == ProfileEntityType.MEDICAL) R.string.profile_action_manage_services
                                else R.string.profile_action_manage_products
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = OnColorLight
                        )
                    }
                } else if (entityType == ProfileEntityType.TECHNICIAN || entityType == ProfileEntityType.REAL_ESTATE) {
                    Button(
                        onClick = onEditGallery,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusAccentPurple),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.profile_action_portfolio), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                    }
                }
            } else {
                // Regular customer actions
                // Dynamic Primary Action
                when (entityType) {
                    ProfileEntityType.STORE, ProfileEntityType.RESTAURANT -> {
                        // Floating action pill replacement for STORE & RESTAURANT
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOrderProduct,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (entityType == ProfileEntityType.STORE) StatusSuccess else StatusWarning
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1.5f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    stringResource(
                                        if (entityType == ProfileEntityType.STORE) R.string.profile_action_order_goods
                                        else R.string.profile_action_book_table_order
                                    ),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = OnColorLight
                                )
                            }
                            Button(
                                onClick = handleOpenChat,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.MailOutline, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.profile_action_chat), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                            }
                            if (entityPhone.isNotBlank()) {
                                val dialerErr = stringResource(R.string.profile_error_open_dialer)
                                Button(
                                    onClick = {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$entityPhone"))
                                        context.safeStartActivity(intent, dialerErr)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusInfo),
                                    shape = RoundedCornerShape(24.dp),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Default.Phone, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.profile_action_call), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                                }
                            }
                        }
                    }
                    ProfileEntityType.TECHNICIAN -> {
                        val dialerErr = stringResource(R.string.profile_error_open_dialer)
                        Button(
                            onClick = onRequestBooking,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.2f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.profile_action_book), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }

                        Button(
                            onClick = {
                                if (entityPhone.isNotBlank()) {
                                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$entityPhone"))
                                    context.safeStartActivity(intent, dialerErr)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAccentIndigo),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Phone, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.profile_action_call), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }

                        Button(
                            onClick = handleOpenChat,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusInfoStrong),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.MailOutline, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.profile_action_chat), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }
                    }
                    ProfileEntityType.MEDICAL -> {
                        Button(
                            onClick = handleOpenChat,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.MailOutline, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.profile_action_chat_emoji), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }
                        Button(
                            onClick = onRequestBooking,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.Favorite, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.profile_action_book_medical), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }
                    }
                    ProfileEntityType.REAL_ESTATE -> {
                        Button(
                            onClick = handleOpenChat,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.MailOutline, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.profile_action_chat_emoji), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }
                        Button(
                            onClick = onRequestBooking,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAccentPurple),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.profile_action_property_viewing), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }
                    }
                    ProfileEntityType.JOB -> {
                        val waErr = stringResource(R.string.profile_error_open_whatsapp)
                        val waMessage = stringResource(R.string.profile_job_whatsapp_message, entityName)
                        Button(
                            onClick = {
                                val cleanPhone = com.example.ui.helpers.AppPreferenceHelper.normalizePhoneNumber(entityPhone)
                                if (cleanPhone.isNotBlank()) {
                                    val waNum = if (cleanPhone.startsWith("967")) cleanPhone else "967$cleanPhone"
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$waNum?text=${Uri.encode(waMessage)}"))
                                    context.safeStartActivity(intent, waErr)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusAccentCyan),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.AccountBox, contentDescription = null, tint = OnColorDark, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.profile_action_submit_cv), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorDark)
                        }
                    }
                    ProfileEntityType.GENERAL -> {
                        Button(
                            onClick = handleOpenChat,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusNeutralDark),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Default.MailOutline, contentDescription = null, tint = OnColorLight, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.profile_action_chat_emoji), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorLight)
                        }
                        Button(
                            onClick = onRequestBooking,
                            colors = ButtonDefaults.buttonColors(containerColor = themeColors.accent),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1.3f).heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.profile_action_request_service), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = OnColorDark)
                        }
                    }
                }
            }
        }
    }
}
