package com.example.vipfinance.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.vipfinance.BudgetLevel
import com.example.vipfinance.BudgetUsage

/** Semantic finance colors are independent of the finish; contrast follows the actual surface. */
internal fun budgetStatusColor(level: BudgetLevel, darkSurface: Boolean): Color =
    when (level) {
        BudgetLevel.NORMAL -> if (darkSurface) Color(0xFF70DDC2) else Color(0xFF08745A)
        BudgetLevel.CAUTION -> if (darkSurface) Color(0xFFFFD27B) else Color(0xFF855000)
        BudgetLevel.URGENT -> if (darkSurface) Color(0xFFFFAB73) else Color(0xFFA33F0A)
        BudgetLevel.EXHAUSTED, BudgetLevel.EXCEEDED -> if (darkSurface) Color(0xFFFF9DA9) else Color(0xFFA5273D)
        BudgetLevel.INVALID -> if (darkSurface) Color(0xFFBAC2CD) else Color(0xFF535D69)
    }

@Composable
internal fun budgetStatusColor(usage: BudgetUsage, hidden: Boolean, darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() <= .5f): Color =
    if (hidden) if (darkSurface) budgetStatusColor(BudgetLevel.INVALID, true) else MaterialTheme.colorScheme.onSurfaceVariant
    else budgetStatusColor(usage.level, darkSurface)

@Composable
internal fun BudgetStatusBadge(
    usage: BudgetUsage,
    hidden: Boolean,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() <= .5f,
    hiddenLabel: String = "Прогресс скрыт"
) {
    val tint = budgetStatusColor(usage, hidden, darkSurface)
    val symbol = if (hidden) Icons.Rounded.Lock else when (usage.level) {
        BudgetLevel.NORMAL -> Icons.Rounded.CheckCircle
        BudgetLevel.CAUTION -> Icons.Rounded.Info
        BudgetLevel.URGENT -> Icons.Rounded.Warning
        BudgetLevel.EXHAUSTED, BudgetLevel.EXCEEDED -> Icons.Rounded.Error
        BudgetLevel.INVALID -> Icons.Rounded.Info
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Icon(symbol, contentDescription = null, modifier = Modifier.size(16.dp), tint = tint)
        Text(if (hidden) hiddenLabel else usage.statusLabel, color = tint,
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Fixed scale markers distinguish 75% and 90%; overflow is in the text, not an oversized track. */
@Composable
internal fun BudgetProgressIndicator(
    usage: BudgetUsage,
    hidden: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 9.dp,
    darkSurface: Boolean = MaterialTheme.colorScheme.surface.luminance() <= .5f
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val conceal = hidden || !usage.valid
    val color = budgetStatusColor(usage, hidden, darkSurface)
    // Keep a single canvas node through privacy toggles: real Compose gap-buffer
    // recomposition can fail when replacing several child nodes inside a lazy list.
    // The animation's old value is never drawn in concealed mode.
    val animated by animateFloatAsState(if (conceal) 0f else usage.progress, tween(650, easing = FastOutSlowInEasing), label = "budgetUsage")
    Canvas(modifier.fillMaxWidth().height(height)
        .semantics {
            if (conceal) {
                contentDescription = if (hidden) "Прогресс бюджета скрыт" else usage.statusLabel
            } else {
                progressBarRangeInfo = ProgressBarRangeInfo(usage.progress, 0f..1f)
                contentDescription = "Прогресс бюджета: ${usage.percentLabel}, ${usage.statusLabel}"
            }
        }) {
        drawRoundRect(track, cornerRadius = CornerRadius(size.height / 2f))
        if (!conceal) {
            val width = size.width * animated
            if (width > 0f) drawRoundRect(color, size = Size(width, size.height),
                cornerRadius = CornerRadius(minOf(size.height, width) / 2f))
            listOf(.75f, .90f).forEach { position ->
                val x = size.width * position
                // Keep ticks distinguishable on both the filled and empty parts of the track.
                val marker = if (animated >= position) if (darkSurface) Color.Black.copy(alpha=.48f) else Color.White.copy(alpha=.62f)
                    else if (darkSurface) Color.White.copy(alpha=.28f) else Color.Black.copy(alpha=.35f)
                drawLine(marker, Offset(x, size.height * .18f), Offset(x, size.height * .82f), strokeWidth = 1.5.dp.toPx())
            }
        }
    }
}
