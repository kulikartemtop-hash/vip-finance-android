package com.example.vipfinance.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import com.example.vipfinance.ui.theme.VIPFinanceTheme
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.ui.theme.LocalVipFinish

// Legacy component names retained so every editor and dialog shares the selected finish.
internal object ObsidianTokens {
    val GoldLight: Color @Composable get() = LocalVipFinish.current.highlight
    val Gold: Color @Composable get() = LocalVipFinish.current.accent
    val GoldDeep: Color @Composable get() = LocalVipFinish.current.deep
    val Mint = Color(0xFF7CE6D5)
    val Coral = Color(0xFFFF7A7A)
    val Sapphire = Color(0xFF7CA7FF)

    val ShellTop: Color @Composable get() = LocalVipFinish.current.shellTop
    val ShellMid: Color @Composable get() = LocalVipFinish.current.shellMid
    val ShellBottom: Color @Composable get() = LocalVipFinish.current.shellBottom
    val SurfaceInner: Color @Composable get() = LocalVipFinish.current.inner
    val FieldBg: Color @Composable get() = LocalVipFinish.current.field
    val WarmWhite: Color @Composable get() = LocalVipFinish.current.text
    val MutedBeige: Color @Composable get() = LocalVipFinish.current.muted
    val Hairline = Color(0x26FFFFFF)
}

@Composable
internal fun ObsidianDialogSurface(
    modifier: Modifier = Modifier,
    accentGlow: Color = ObsidianTokens.Gold,
    content: @Composable BoxScope.() -> Unit
) {
    val finish = LocalVipFinish.current
    val enter = remember { Animatable(0f) }
    LaunchedEffect(enter) { enter.animateTo(1f, tween(190)) }
    Surface(
        modifier = modifier.graphicsLayer {
            alpha = enter.value
            translationY = 12.dp.toPx() * (1f - enter.value)
            scaleX = .975f + .025f * enter.value
            scaleY = scaleX
        },
        shape = RoundedCornerShape(28.dp),
        color = ObsidianTokens.ShellMid,
        contentColor = ObsidianTokens.WarmWhite,
        border = BorderStroke(1.dp, Brush.linearGradient(listOf(
            finish.highlight.copy(.67f), accentGlow.copy(.26f), Color.White.copy(.07f), accentGlow.copy(.37f)))),
        tonalElevation = 0.dp,
        shadowElevation = 24.dp
    ) {
        // The shell is intentionally a dark premium panel in every app brightness mode.
        // A matching local scheme keeps Material input/calendar/semantic colors legible inside it.
        VIPFinanceTheme(theme = "dark", style = LocalVipFinish.current.key) {
        CompositionLocalProvider(LocalContentColor provides ObsidianTokens.WarmWhite) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ObsidianTokens.ShellTop,
                                ObsidianTokens.ShellMid,
                                ObsidianTokens.ShellBottom
                            )
                        )
                    )
            ) {
                Canvas(Modifier.matchParentSize()) {
                    drawRect(Brush.verticalGradient(listOf(Color.White.copy(.065f), Color.Transparent),
                        endY = 110.dp.toPx()))
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(accentGlow.copy(alpha = 0.11f), Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f),
                            radius = size.width * 0.78f
                        ),
                        center = Offset(size.width * 0.5f, 0f),
                        radius = size.width * 0.78f
                    )
                }
                content()
            }
        }
        }
    }
}

@Composable
internal fun ObsidianDialogHeader(
    badge: String,
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    accent: Color = ObsidianTokens.Gold,
    onClose: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = accent.copy(alpha = 0.14f),
                contentColor = accent,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.50f))
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (icon != null) {
                        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    }
                    Text(
                        badge.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.3.sp
                    )
                }
            }
            Surface(
                modifier = Modifier.size(40.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose),
                shape = CircleShape,
                color = ObsidianTokens.SurfaceInner,
                contentColor = ObsidianTokens.WarmWhite,
                border = BorderStroke(1.dp, ObsidianTokens.Hairline)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = ObsidianTokens.WarmWhite, modifier = Modifier.size(17.dp))
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = ObsidianTokens.WarmWhite
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.MutedBeige
                )
            }
        }
        if (extraContent != null) {
            extraContent()
        }
    }
}

// Offset, light and shadow move together without changing touch bounds or row layout.
@Composable
internal fun Modifier.raisedButton(shape: Shape, enabled: Boolean, onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed && enabled) 1f else 0f,
        animationSpec = tween(if (pressed) 70 else 145), label = "buttonDepth")
    val indication = LocalIndication.current
    return graphicsLayer {
        this.shape = shape
        shadowElevation = if (enabled) (5f - 4f * depth) * density else 0f
        scaleX = 1f - .027f * depth
        scaleY = scaleX
        translationY = depth * density
        clip = true
    }.clickable(interactionSource = interaction, indication = indication,
        enabled = enabled, role = Role.Button, onClick = onClick)
}

@Composable
internal fun ObsidianGoldButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    danger: Boolean = false,
    onClick: () -> Unit
) {
    val bgBrush = when {
        !enabled -> Brush.verticalGradient(listOf(ObsidianTokens.SurfaceInner, ObsidianTokens.FieldBg))
        danger -> Brush.linearGradient(listOf(Color(0xFFB13445), Color(0xFF992939), Color(0xFF7E182D)))
        else -> Brush.linearGradient(LocalVipFinish.current.buttonStops)
    }
    val textColor = when {
        !enabled -> ObsidianTokens.MutedBeige.copy(.68f)
        danger -> Color.White
        else -> LocalVipFinish.current.buttonText
    }
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .raisedButton(RoundedCornerShape(16.dp), enabled, onClick)
            .background(bgBrush)
            .background(Brush.verticalGradient(listOf(Color.White.copy(.08f), Color.Transparent, Color.Black.copy(.06f))))
            .border(
                width = 1.dp,
                color = if (enabled) Color.White.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
                shape = RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
            }
            Text(text, color = textColor, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
internal fun ObsidianGlassButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = ObsidianTokens.WarmWhite,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .raisedButton(RoundedCornerShape(16.dp), enabled, onClick),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianTokens.SurfaceInner,
        contentColor = accent,
        border = BorderStroke(1.dp, if (accent == ObsidianTokens.WarmWhite) ObsidianTokens.Hairline else accent.copy(alpha = 0.40f))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier
            .background(Brush.verticalGradient(listOf(Color.White.copy(.085f), Color.Transparent)))
            .padding(horizontal = 8.dp, vertical = 9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                }
                Text(text, color = accent, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

@Composable
internal fun ObsidianChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accent: Color = ObsidianTokens.Gold
) {
    val bg by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.18f) else ObsidianTokens.FieldBg,
        label = "obsChipBg"
    )
    val borderCol by animateColorAsState(
        targetValue = if (selected) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.12f),
        label = "obsChipBorder"
    )
    val textCol by animateColorAsState(
        targetValue = if (selected) ObsidianTokens.WarmWhite else ObsidianTokens.MutedBeige,
        label = "obsChipText"
    )
    Surface(
        modifier = modifier
            .height(38.dp)
            .clip(RoundedCornerShape(13.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(13.dp),
        color = bg,
        contentColor = textCol,
        border = BorderStroke(if (selected) 1.2.dp else 1.dp, borderCol)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = if (selected) accent else ObsidianTokens.MutedBeige, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
            }
            Text(
                label,
                color = textCol,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun ObsidianTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supporting: String = "",
    placeholder: String = "",
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder.isNotBlank()) ({ Text(placeholder, color = ObsidianTokens.MutedBeige.copy(alpha = 0.6f)) }) else null,
        supportingText = if (supporting.isNotBlank()) ({ Text(supporting, color = ObsidianTokens.MutedBeige) }) else null,
        modifier = modifier.fillMaxWidth(),
        singleLine = minLines == 1,
        minLines = minLines,
        maxLines = if (minLines == 1) 1 else 3,
        shape = RoundedCornerShape(16.dp),
        visualTransformation = visualTransformation,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = ObsidianTokens.FieldBg,
            unfocusedContainerColor = ObsidianTokens.FieldBg,
            focusedBorderColor = ObsidianTokens.Gold,
            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
            focusedLabelColor = ObsidianTokens.Gold,
            unfocusedLabelColor = ObsidianTokens.MutedBeige,
            focusedTextColor = ObsidianTokens.WarmWhite,
            unfocusedTextColor = ObsidianTokens.WarmWhite,
            cursorColor = ObsidianTokens.Gold
        )
    )
}
