package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import com.example.ui.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.utils.VisualThemePalette

/**
 * 🎨 12 Unified Dashboard & Design System Components
 * (ProfileHeaderCard, StatsMetricCard, ActionButtonBar, DataTableRow,
 *  FilterChipGroup, EmptyStateView, LoadingSkeleton, ConfirmationDialog,
 *  InputFormField, RatingDisplay, NotificationBadge, TabNavigator)
 */

// 1. ProfileHeaderCard
@Composable
fun ProfileHeaderCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    avatarEmoji: String,
    onEditClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = badgeColor.copy(alpha = 0.15f),
                border = BorderStroke(1.5.dp, badgeColor),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(avatarEmoji, fontSize = 24.sp)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = badgeColor.copy(alpha = 0.2f),
                        border = BorderStroke(0.8.dp, badgeColor)
                    ) {
                        Text(
                            text = badgeText,
                            color = badgeColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onEditClick != null) {
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("profile_edit_btn")
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "تعديل", tint = scheme.tertiary)
                }
            }
        }
    }
}

// 2. StatsMetricCard
@Composable
fun StatsMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    subValue: String? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontSize = 11.sp, color = scheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.15f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = title, tint = accentColor, modifier = Modifier.size(16.dp))
                    }
                }
            }
            Text(value, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
            if (subValue != null) {
                Text(subValue, fontSize = 10.sp, color = accentColor, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// 3. ActionButtonBar
@Composable
fun ActionButtonBar(
    actions: List<Pair<String, () -> Unit>>,
    primaryIndex: Int = 0,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        actions.forEachIndexed { index, (label, onClick) ->
            val isPrimary = index == primaryIndex
            Button(
                onClick = onClick,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("action_btn_$index"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isPrimary) scheme.primary else scheme.surfaceVariant,
                    contentColor = if (isPrimary) scheme.onPrimary else scheme.onSurface
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// 4. DataTableRow
@Composable
fun DataTableRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
            }
            Text(label, fontSize = 12.sp, color = scheme.onSurfaceVariant)
        }
        Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = valueColor)
    }
}

// 5. FilterChipGroup
@Composable
fun FilterChipGroup(
    items: List<Pair<String, String>>,
    selectedKey: String,
    onSelected: (String) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        items.forEach { (key, label) ->
            val isSelected = key == selectedKey
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) accentColor.copy(alpha = 0.2f) else scheme.surface,
                border = BorderStroke(1.dp, if (isSelected) accentColor else scheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSelected(key) }
            ) {
                Text(
                    text = label,
                    color = if (isSelected) accentColor else scheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}

// 6. EmptyStateView
@Composable
fun EmptyStateView(
    emoji: String = "📭",
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(emoji, fontSize = 48.sp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(6.dp))
        Text(subtitle, fontSize = 12.sp, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onActionClick != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onActionClick,
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(containerColor = scheme.primary, contentColor = scheme.onPrimary),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// 7. LoadingSkeleton
@Composable
fun LoadingSkeleton(
    modifier: Modifier = Modifier,
    height: Int = 80
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(height.dp),
        shape = RoundedCornerShape(14.dp),
        color = scheme.surface.copy(alpha = 0.75f),
        border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.4f))
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = scheme.primary,
                strokeWidth = 2.dp
            )
        }
    }
}

// 8. ConfirmationDialog
@Composable
fun ConfirmationDialog(
    isOpen: Boolean,
    title: String,
    message: String,
    confirmLabel: String = "تأكيد",
    cancelLabel: String = "إلغاء",
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    if (!isOpen) return
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = scheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = { Text(message, color = scheme.onSurfaceVariant, fontSize = 13.sp) },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isDestructive) Color(0xFFEF4444) else scheme.primary,
                    contentColor = if (isDestructive) Color.White else scheme.onPrimary
                )
            ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(cancelLabel, color = scheme.onSurfaceVariant)
            }
        },
        containerColor = scheme.surface,
        shape = RoundedCornerShape(16.dp)
    )
}

// 9. InputFormField
@Composable
fun InputFormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String = "",
    leadingIcon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, fontSize = 11.sp, color = scheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, fontSize = 12.sp, color = scheme.onSurfaceVariant.copy(alpha = 0.7f)) },
            leadingIcon = if (leadingIcon != null) {
                { Icon(leadingIcon, contentDescription = null, tint = scheme.tertiary, modifier = Modifier.size(18.dp)) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = scheme.background,
                unfocusedContainerColor = scheme.background,
                focusedBorderColor = scheme.primary,
                unfocusedBorderColor = scheme.outline.copy(alpha = 0.5f),
                focusedTextColor = scheme.onSurface,
                unfocusedTextColor = scheme.onSurface
            ),
            singleLine = true
        )
    }
}

// 10. RatingDisplay
@Composable
fun RatingDisplay(
    rating: Double,
    reviewCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(Icons.Default.Star, contentDescription = "تقييم", tint = Color(0xFFF59E0B), modifier = Modifier.size(14.dp))
        Text(String.format(java.util.Locale.US, "%.1f", rating), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = scheme.onSurface)
        if (reviewCount > 0) {
            Text("($reviewCount)", fontSize = 10.sp, color = scheme.onSurfaceVariant)
        }
    }
}

// 11. NotificationBadge
@Composable
fun NotificationBadge(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        modifier = modifier.testTag("notification_badge_btn")
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(Icons.Default.Notifications, contentDescription = "الإشعارات", tint = scheme.onSurface)
            if (count > 0) {
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFEF4444),
                    modifier = Modifier.size(16.dp).offset(x = 4.dp, y = (-4).dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = if (count > 99) "99+" else "$count",
                            color = Color.White,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

// 12. TabNavigator
@Composable
fun TabNavigator(
    tabs: List<Pair<String, String>>,
    selectedTab: String,
    onTabSelected: (String) -> Unit,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(scheme.background, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEach { (key, title) ->
            val isSelected = key == selectedTab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) accentColor else Color.Transparent)
                    .clickable { onTabSelected(key) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = title,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isSelected) scheme.onPrimary else scheme.onSurface
                )
            }
        }
    }
}
