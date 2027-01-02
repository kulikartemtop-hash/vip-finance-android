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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.ui.graphics.asImageBitmap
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
import com.example.vipfinance.ui.theme.LocalVipFinish
import com.example.vipfinance.VipStyles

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
                            val gold = primary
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
    // Static ledger cards must not allocate a press interaction, animator and
    // graphics layer for every row. Keep the exact premium spring for buttons.
    val cardModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val pressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (pressed) 0.978f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
            label = "vipCardScale"
        )
        modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }.clip(shape).clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
    } else modifier
    val borderBrush = remember(borderColor) { Brush.linearGradient(listOf(
        borderColor, borderColor.copy(alpha = borderColor.alpha * .35f), borderColor)) }

    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        border = BorderStroke(1.dp, borderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation)
    ) {
        content()
    }
}

@Composable
internal fun VipStaggeredAppear(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(225, delayMillis = (index * 28).coerceIn(0, 112),
            easing = FastOutSlowInEasing))
    }
    Box(
        modifier = modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 10.dp.toPx()
        }
    ) {
        content()
    }
}

// Unified 4-Color Obsidian & Champagne Gold Icon Badge (no rainbow clutter)
@Composable
internal fun VipIconBadge(
    icon: String,
    colorHex: String,
    size: Dp = 46.dp,
    cornerRadius: Dp = 15.dp
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.18f),
                        accent.copy(alpha = 0.06f)
                    )
                )
            )
            .border(1.dp, accent.copy(alpha = 0.36f), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = vipIconVector(icon),
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(size * 0.50f)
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
    val primaryTabs = setOf("Главная", "Операции", "Бюджеты", "Хаб")
    val isHubActive = currentPage == "Хаб" || currentPage !in primaryTabs
    val bg = MaterialTheme.colorScheme.background
    val finish = LocalVipFinish.current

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
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(finish.accent.copy(.48f),
                MaterialTheme.colorScheme.outline.copy(.32f), finish.accent.copy(.28f))))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(finish.highlight.copy(.07f), Color.Transparent)))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DockTabItem("Главная", Icons.Rounded.Dashboard, currentPage == "Главная") { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Главная") }
                DockTabItem("Операции", Icons.Rounded.ReceiptLong, currentPage == "Операции") { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Операции") }

                // A single entrance glow. Once settled the dock has no idle animation.
                val haloScale = remember { Animatable(.86f) }
                LaunchedEffect(haloScale) {
                    haloScale.animateTo(1.05f, tween(290))
                    haloScale.animateTo(1f, tween(220))
                }
                Box(
                    modifier = Modifier.size(60.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .graphicsLayer { scaleX = haloScale.value; scaleY = haloScale.value }
                            .clip(CircleShape)
                            .background(ObsidianTokens.Gold.copy(alpha = 0.16f))
                    )
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .raisedButton(CircleShape, true) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAddClick()
                            }
                            .background(
                                Brush.linearGradient(
                                    finish.buttonStops
                                )
                            )
                            .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Добавить",
                            tint = finish.buttonText,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                DockTabItem("Бюджеты", Icons.Rounded.DonutLarge, currentPage == "Бюджеты") { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onSelectTab("Бюджеты") }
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
    val pillBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent,
        label = "dockPillBg"
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.06f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dockScale"
    )
    Column(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(pillBg)
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
        BasicText(
            label,
            modifier = Modifier.padding(horizontal = 3.dp),
            style = MaterialTheme.typography.labelSmall.copy(
                color = tint, letterSpacing = 0.sp,
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
            ),
            autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 12.sp),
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
    onReminder: () -> Unit,
    onSplitBill: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.ShellMid,
        contentColor = ObsidianTokens.WarmWhite,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(ObsidianTokens.Gold.copy(.05f), Color.Transparent)))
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
                QuickSheetTile("Разделить чек", "С друзьями", Icons.Rounded.Groups, ObsidianTokens.Gold, Modifier.weight(1f)) { onDismiss(); onSplitBill() }
                QuickSheetTile("Цель", "Накопление", Icons.Rounded.Flag, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f)) { onDismiss(); onGoal() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickSheetTile("Напоминание", "Push по дате", Icons.Rounded.NotificationsActive, MaterialTheme.colorScheme.secondary, Modifier.weight(1f)) { onDismiss(); onReminder() }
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
        containerColor = ObsidianTokens.SurfaceInner,
        contentColor = ObsidianTokens.WarmWhite,
        borderColor = accent.copy(alpha = 0.36f),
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
    accentColor: Color = ObsidianTokens.Gold,
    badge: String = "VIP PRIVATE",
    onDismiss: () -> Unit,
    footer: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val resolvedAccent = when (accentColor) {
        MaterialTheme.colorScheme.error -> ObsidianTokens.Coral
        else -> accentColor
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianDialogSurface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.94f)
                .heightIn(max = 790.dp),
            accentGlow = resolvedAccent
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                ObsidianDialogHeader(
                    badge = badge,
                    title = title,
                    subtitle = subtitle,
                    icon = iconVector ?: Icons.Rounded.AutoAwesome,
                    accent = resolvedAccent,
                    onClose = onDismiss
                )
                HorizontalDivider(color = resolvedAccent.copy(alpha = 0.22f), thickness = 1.dp)
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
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
            color = ObsidianTokens.Gold,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.1.sp
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = ObsidianTokens.SurfaceInner,
            contentColor = ObsidianTokens.WarmWhite,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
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
    ObsidianTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        supporting = supporting,
        minLines = minLines
    )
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


@Composable
internal fun VipGoldCelebrationOverlay(
    visible: Boolean,
    title: String,
    subtitle: String,
    onDismiss: () -> Unit
) {
    if (!visible) return
    val progress = remember { Animatable(0f) }
    val finish = LocalVipFinish.current
    val pieces = remember(finish) {
        List(44) { i ->
            val x = ((i * 37 + 11) % 94 + 3) / 100f
            val delayFrac = (i % 7) * 0.04f
            val speed = 0.65f + (i % 5) * 0.14f
            val size = 5f + (i % 4) * 2.5f
            val col = when (i % 3) {
                0 -> finish.highlight
                1 -> finish.accent
                else -> ObsidianTokens.Mint
            }
            Triple(Triple(x, delayFrac, speed), size, col)
        }
    }

    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(2200, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay(900L)
        onDismiss()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.72f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val p = progress.value
                pieces.forEach { (pos, sz, col) ->
                    val local = ((p - pos.second) / (1f - pos.second)).coerceIn(0f, 1f)
                    if (local > 0f) {
                        val px = size.width * pos.first + kotlin.math.sin(local * 9.0).toFloat() * 24f
                        val py = -20f + size.height * 1.05f * local * pos.third
                        val alpha = (1f - local).coerceIn(0f, 1f)
                        drawCircle(col.copy(alpha = alpha), radius = sz.dp.toPx() / 2f, center = Offset(px, py))
                    }
                }
            }
            ObsidianDialogSurface(modifier = Modifier.fillMaxWidth(0.86f), accentGlow = ObsidianTokens.Gold) {
                Column(
                    Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(ObsidianTokens.GoldLight, ObsidianTokens.Gold, ObsidianTokens.GoldDeep))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = Color(0xFF1A1304), modifier = Modifier.size(34.dp))
                    }
                    Text("ПОЗДРАВЛЯЕМ!", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
                    Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite, textAlign = TextAlign.Center)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = ObsidianTokens.MutedBeige, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    ObsidianGoldButton("Отлично", icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                }
            }
        }
    }
}

@Composable
internal fun VipReceiptImageViewerDialog(
    receiptPath: String,
    onDismiss: () -> Unit
) {
    val bitmap = remember(receiptPath) {
        runCatching { android.graphics.BitmapFactory.decodeFile(receiptPath)?.asImageBitmap() }.getOrNull()
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianDialogSurface(modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 760.dp)) {
            Column(Modifier.fillMaxWidth()) {
                ObsidianDialogHeader(
                    badge = "ДОКУМЕНТ",
                    title = "Фото чека / гарантии",
                    icon = Icons.Rounded.ReceiptLong,
                    onClose = onDismiss
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp, max = 540.dp).padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        androidx.compose.foundation.Image(
                            bitmap = bitmap,
                            contentDescription = "Фото чека",
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)),
                            contentScale = androidx.compose.ui.layout.ContentScale.Fit
                        )
                    } else {
                        Text("Файл чека не найден на устройстве.", color = ObsidianTokens.MutedBeige)
                    }
                }
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                    ObsidianGlassButton("Закрыть", modifier = Modifier.fillMaxWidth(), onClick = onDismiss)
                }
            }
        }
    }
}
