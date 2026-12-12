package com.example.vipfinance.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.vipfinance.core.softLuxuryColor

@Composable
internal fun VipAmbientBackground(
    backgroundStyle: String,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val bg = MaterialTheme.colorScheme.background
    val onBg = MaterialTheme.colorScheme.onBackground

    CompositionLocalProvider(LocalContentColor provides onBg) {
        Box(modifier = modifier.fillMaxSize().background(bg)) {
            if (backgroundStyle != "minimal") {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    when (backgroundStyle) {
                        "gold_glow" -> {
                            val gold = Color(0xFFD9B85B)
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(gold.copy(alpha = 0.13f), Color.Transparent),
                                    center = Offset(w * 0.86f, h * 0.06f),
                                    radius = w * 0.85f
                                ),
                                center = Offset(w * 0.86f, h * 0.06f),
                                radius = w * 0.85f
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(primary.copy(alpha = 0.08f), Color.Transparent),
                                    center = Offset(w * 0.12f, h * 0.84f),
                                    radius = w * 0.72f
                                ),
                                center = Offset(w * 0.12f, h * 0.84f),
                                radius = w * 0.72f
                            )
                        }
                        "mesh" -> {
                            val lineColor = primary.copy(alpha = 0.045f)
                            val step = 52.dp.toPx()
                            var x = 0f
                            while (x < w) {
                                drawLine(lineColor, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                                x += step
                            }
                            var y = 0f
                            while (y < h) {
                                drawLine(lineColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                                y += step
                            }
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(primary.copy(alpha = 0.10f), Color.Transparent),
                                    center = Offset(w * 0.5f, h * 0.04f),
                                    radius = w * 0.80f
                                ),
                                center = Offset(w * 0.5f, h * 0.04f),
                                radius = w * 0.80f
                            )
                        }
                        else -> {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(primary.copy(alpha = 0.12f), Color.Transparent),
                                    center = Offset(w * 0.16f, h * 0.05f),
                                    radius = w * 0.85f
                                ),
                                center = Offset(w * 0.16f, h * 0.05f),
                                radius = w * 0.85f
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(secondary.copy(alpha = 0.09f), Color.Transparent),
                                    center = Offset(w * 0.88f, h * 0.36f),
                                    radius = w * 0.75f
                                ),
                                center = Offset(w * 0.88f, h * 0.36f),
                                radius = w * 0.75f
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(tertiary.copy(alpha = 0.07f), Color.Transparent),
                                    center = Offset(w * 0.22f, h * 0.88f),
                                    radius = w * 0.70f
                                ),
                                center = Offset(w * 0.22f, h * 0.88f),
                                radius = w * 0.70f
                            )
                        }
                    }
                }
            }
            content()
        }
    }
}

@Composable
internal fun VipCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(24.dp),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f),
    elevation: Dp = 2.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.978f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "vipCardScale"
    )
    val cardModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .let { m ->
            if (onClick != null) m.clip(shape).clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            else m
        }

    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation)
    ) {
        content()
    }
}

// Crisp Material Vector Icon inside a refined frosted luxury capsule
@Composable
internal fun VipIconBadge(
    icon: String,
    colorHex: String,
    size: Dp = 46.dp,
    cornerRadius: Dp = 15.dp
) {
    val softAccent = softLuxuryColor(colorHex)
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .background(
                Brush.linearGradient(
                    listOf(
                        softAccent.copy(alpha = 0.38f),
                        softAccent.copy(alpha = 0.18f)
                    )
                )
            )
            .border(1.dp, softAccent.copy(alpha = 0.45f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = vipIconVector(icon),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.52f)
        )
    }
}

@Composable
internal fun VipVectorBadge(
    imageVector: ImageVector,
    tint: Color,
    size: Dp = 44.dp,
    cornerRadius: Dp = 14.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(tint.copy(alpha = 0.14f))
            .border(1.dp, tint.copy(alpha = 0.34f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.50f)
        )
    }
}

@Composable
internal fun VipSectionHeader(
    eyebrow: String? = null,
    title: String,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!eyebrow.isNullOrBlank()) {
                Text(
                    text = eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (action != null) {
            Spacer(Modifier.width(8.dp))
            action()
        }
    }
}

@Composable
internal fun VipAnimatedProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "vipProgress"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(height))
                .background(
                    Brush.horizontalGradient(
                        listOf(color.copy(alpha = 0.78f), color)
                    )
                )
        )
    }
}

@Composable
internal fun PremiumEmptyState(
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    symbol: String = "✦",
    iconVector: ImageVector? = null
) {
    VipCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        elevation = 2.dp
    ) {
        Column(
            Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (iconVector != null) {
                    Icon(iconVector, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(26.dp))
                } else {
                    Text(
                        symbol,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(2.dp))
                Button(onClick = onAction, shape = RoundedCornerShape(16.dp)) {
                    Text(actionLabel, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun MetricCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    VipCard(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        borderColor = accent.copy(alpha = 0.28f),
        elevation = 0.dp
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(accent))
                Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, fontWeight = FontWeight.ExtraBold, color = accent, style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
internal fun FloatingVipDock(
    currentPage: String,
    onSelectTab: (String) -> Unit,
    onAddClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val primaryTabs = setOf("Главная", "Операции", "Аналитика", "Хаб")
    val isHubActive = currentPage == "Хаб" || currentPage !in primaryTabs
    val bg = MaterialTheme.colorScheme.background

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    0.0f to Color.Transparent,
                    0.35f to bg.copy(alpha = 0.94f),
                    1.0f to bg
                )
            )
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(16.dp, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTabItem("Главная", Icons.Rounded.Dashboard, currentPage == "Главная") { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Главная") }
                DockTabItem("Операции", Icons.Rounded.ReceiptLong, currentPage == "Операции") { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Операции") }

                // Center Luxury Champagne-Gold Metallic Add Button
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .shadow(10.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFFF3DC9B),
                                    MaterialTheme.colorScheme.primary,
                                    Color(0xFFA68135)
                                )
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                        .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onAddClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Добавить",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                DockTabItem("Аналитика", Icons.Rounded.DonutLarge, currentPage == "Аналитика") { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Аналитика") }
                DockTabItem("Меню", Icons.Rounded.GridView, isHubActive) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Хаб") }
            }
        }
    }
}

@Composable
private fun RowScope.DockTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tint by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "dockTint"
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(22.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun QuickActionSheet(
    onDismiss: () -> Unit,
    onExpense: () -> Unit,
    onIncome: () -> Unit,
    onTransfer: () -> Unit,
    onAccount: () -> Unit,
    onGoal: () -> Unit,
    onReminder: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("БЫСТРОЕ ДЕЙСТВИЕ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                Text("Что хотите добавить?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickSheetTile("Расход", "Новая трата", Icons.Rounded.ArrowDownward, MaterialTheme.colorScheme.error, Modifier.weight(1f)) { onDismiss(); onExpense() }
                QuickSheetTile("Доход", "Поступление", Icons.Rounded.ArrowUpward, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f)) { onDismiss(); onIncome() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickSheetTile("Перевод", "Между счетами", Icons.Rounded.SwapHoriz, MaterialTheme.colorScheme.secondary, Modifier.weight(1f)) { onDismiss(); onTransfer() }
                QuickSheetTile("Счёт / карта", "Новый кошелёк", Icons.Rounded.AddCard, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { onDismiss(); onAccount() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickSheetTile("Цель", "Накопление", Icons.Rounded.Flag, MaterialTheme.colorScheme.primary, Modifier.weight(1f)) { onDismiss(); onGoal() }
                QuickSheetTile("Напоминание", "Платёж по дате", Icons.Rounded.NotificationsActive, MaterialTheme.colorScheme.secondary, Modifier.weight(1f)) { onDismiss(); onReminder() }
            }
        }
    }
}

@Composable
private fun QuickSheetTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    VipCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = accent.copy(alpha = 0.28f),
        elevation = 0.dp,
        onClick = onClick
    ) {
        Row(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VipVectorBadge(icon, accent, size = 40.dp, cornerRadius = 12.dp)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
internal fun VipModalDialog(
    title: String,
    subtitle: String? = null,
    symbol: String = "✦",
    iconVector: ImageVector? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    onDismiss: () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 790.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 10.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.42f))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF131722),
                                    Color(0xFF1B2030),
                                    Color(0xFF221E18)
                                )
                            )
                        )
                        .padding(horizontal = 20.dp, vertical = 18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accentColor.copy(alpha = 0.22f))
                                .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(14.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (iconVector != null) {
                                Icon(iconVector, contentDescription = null, tint = Color(0xFFF7F4EC), modifier = Modifier.size(22.dp))
                            } else {
                                Text(symbol, fontSize = 20.sp, color = Color(0xFFF7F4EC), fontWeight = FontWeight.Bold)
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF7F4EC))
                            if (!subtitle.isNullOrBlank()) {
                                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB8BECA))
                            }
                        }
                        Surface(
                            modifier = Modifier.size(34.dp).clip(CircleShape).clickable(onClick = onDismiss),
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.12f),
                            contentColor = Color(0xFFF7F4EC)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Close, contentDescription = "Закрыть", tint = Color(0xFFF7F4EC), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                HorizontalDivider(color = accentColor.copy(alpha = 0.35f), thickness = 1.dp)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = footer
                )
            }
        }
    }
}

@Composable
internal fun DialogGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.9.sp
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
        }
    }
}

@Composable
internal fun DialogField(
    label: String,
    supporting: String,
    value: String,
    onValueChange: (String) -> Unit,
    minLines: Int = 1
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            supportingText = if (supporting.isNotBlank()) ({ Text(supporting) }) else null,
            modifier = Modifier.fillMaxWidth(),
            singleLine = minLines == 1,
            minLines = minLines,
            maxLines = if (minLines == 1) 1 else 3,
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
internal fun PinLock(
    biometricEnabled: Boolean = false,
    onBiometricRequest: (() -> Unit)? = null,
    result: (String) -> Boolean
) {
    val haptic = LocalHapticFeedback.current
    var value by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf("") }
    var shakeTrigger by remember { mutableIntStateOf(0) }
    val shakeOffset = remember { Animatable(0f) }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && onBiometricRequest != null) {
            onBiometricRequest()
        }
    }

    LaunchedEffect(shakeTrigger) {
        if (shakeTrigger > 0) {
            listOf(-18f, 18f, -14f, 14f, -8f, 8f, 0f).forEach { target ->
                shakeOffset.animateTo(target, animationSpec = tween(42))
            }
        }
    }

    fun submit(pin: String) {
        if (!result(pin)) {
            errorMessage = "Неверный PIN-код"
            shakeTrigger++
            value = ""
        }
    }

    VipAmbientBackground("gold_glow") {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF171B26))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFFE2C166), modifier = Modifier.size(28.dp))
                }
                Text("VIP Finance", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                Text("Введите PIN-код для доступа", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.graphicsLayer { translationX = shakeOffset.value },
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val dotCount = maxOf(4, value.length)
                    repeat(dotCount.coerceAtMost(6)) { index ->
                        val filled = index < value.length
                        val dotColor by animateColorAsState(
                            targetValue = if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            label = "pinDot"
                        )
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(if (filled) dotColor else Color.Transparent)
                                .border(2.dp, dotColor, CircleShape)
                        )
                    }
                }
                if (errorMessage.isNotBlank()) {
                    Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                }
                if (biometricEnabled && onBiometricRequest != null) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBiometricRequest()
                        },
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Войти по биометрии", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BACK", "0", "OK")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        row.forEach { key ->
                            val isAction = key == "BACK" || key == "OK"
                            val enabled = when (key) {
                                "OK" -> value.length >= 4
                                "BACK" -> value.isNotEmpty()
                                else -> value.length < 6
                            }
                            Surface(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = enabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        errorMessage = ""
                                        when (key) {
                                            "BACK" -> if (value.isNotEmpty()) value = value.dropLast(1)
                                            "OK" -> submit(value)
                                            else -> if (value.length < 6) value += key
                                        }
                                    },
                                shape = CircleShape,
                                color = when {
                                    key == "OK" && enabled -> MaterialTheme.colorScheme.primary
                                    isAction -> MaterialTheme.colorScheme.surfaceVariant
                                    else -> MaterialTheme.colorScheme.surface
                                },
                                contentColor = if (key == "OK" && enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    when (key) {
                                        "BACK" -> Icon(Icons.Rounded.Backspace, contentDescription = "Удалить", modifier = Modifier.size(22.dp))
                                        "OK" -> Icon(Icons.Rounded.Check, contentDescription = "Войти", modifier = Modifier.size(26.dp))
                                        else -> Text(key, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}
