package com.example.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// نظام التصميم الزجاجي الموحّد للخرائط والملاحة (متوافق مع الثيم الزيتوني الذهبي الفاخر)
object MapUi {
    val Bg = OliveObsidianBackground
    val Surface = OliveSurfaceCard.copy(alpha = 0.94f)
    val SurfaceTop = OliveMedallionFill.copy(alpha = 0.96f)
    val SurfaceSolid = OliveSurfaceCard
    val Border = OliveGoldBorder.copy(alpha = 0.42f)
    val BorderGlow = OliveGoldAccent.copy(alpha = 0.58f)
    val Accent = OliveGoldBright
    val RoyalTop = OliveGoldBright
    val RoyalMid = OliveGoldPrimary
    val RoyalDeep = Color(0xFFB3791F)
    val RoyalShadow = Color(0xFF4F360D)
    val RedTop = Color(0xFFF87171)
    val RedMid = Color(0xFFEF4444)
    val RedDeep = Color(0xFFB91C1C)
    val Ok = OliveGoldAccent
    val Warn = OliveGoldBright
    val Danger = Color(0xFFEF4444)
    val TextPrimary = OliveTextIvory
    val TextSecondary = OliveTextSand
    val TextMuted = OliveTextSand.copy(alpha = 0.78f)
    val RadiusL = 20.dp
    val RadiusM = 16.dp
    val RadiusS = 12.dp
    val Gap = 8.dp
    val Pad = 12.dp

    val RoyalGemBrush: Brush
        get() = Brush.verticalGradient(listOf(RoyalTop, RoyalMid, RoyalDeep))

    val RedGemBrush: Brush
        get() = Brush.verticalGradient(listOf(RedTop, RedMid, RedDeep))

    val GlassPanelBrush: Brush
        get() = Brush.verticalGradient(listOf(SurfaceTop, Surface))

    val GlassRimBrush: Brush
        get() = Brush.verticalGradient(
            listOf(
                OliveGoldBright.copy(alpha = 0.35f),
                OliveGoldBorder.copy(alpha = 0.16f),
                Color.White.copy(alpha = 0.05f)
            )
        )
}

/** أرقام وإحداثيات تُرسم دائماً LTR داخل نص RTL (يمنع انكسار «54 م» وانعكاس الأرقام). */
@Composable
fun LtrText(
    text: String,
    color: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
    maxLines: Int = 1
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(text, color = color, fontSize = fontSize, fontWeight = fontWeight, maxLines = maxLines, softWrap = false, modifier = modifier)
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MapUi.RadiusM),
    content: @Composable BoxScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .clip(shape)
            .background(scheme.surface.copy(alpha = 0.96f))
            .border(BorderStroke(1.dp, scheme.outline.copy(alpha = 0.65f)), shape),
        content = content
    )
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
    tint: Color? = null,
    size: Dp = 48.dp
) {
    val scheme = MaterialTheme.colorScheme
    val fg = tint ?: if (active) scheme.tertiary else scheme.onSurface
    val bg = if (active) scheme.surfaceVariant else scheme.surface.copy(alpha = 0.95f)
    val borderCol = if (active) scheme.tertiary.copy(alpha = 0.72f) else scheme.outline.copy(alpha = 0.55f)
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderCol, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun RoyalBlueGemButton(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    shape: Shape = CircleShape,
    content: @Composable BoxScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(scheme.tertiary, scheme.primary)))
            .border(1.2.dp, scheme.tertiary.copy(alpha = 0.85f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
        content = content
    )
}

@Composable
fun RedGemButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val shape = RoundedCornerShape(MapUi.RadiusS)
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(MapUi.RedMid)
            .border(1.dp, Color.White.copy(alpha = 0.25f), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp)) }
        Text(text, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
    }
}

/** كبسولة حالة صغيرة (لافتة اتصال، GPS ضعيف...). لون واحد وظيفي. */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .widthIn(max = 270.dp)
            .clip(RoundedCornerShape(50))
            .background(scheme.surface.copy(alpha = 0.96f))
            .border(1.dp, color.copy(alpha = 0.72f), RoundedCornerShape(50))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        icon?.let { Icon(it, null, tint = color, modifier = Modifier.size(14.dp)) }
        Text(
            text = text,
            color = scheme.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
        )
    }
}
