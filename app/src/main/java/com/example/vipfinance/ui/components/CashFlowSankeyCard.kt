package com.example.vipfinance.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.ui.theme.LocalVipFinish

private data class Ribbon(val band: CashFlowBand, val x1: Float, val x2: Float,
    val y1: Float, val y2: Float, val thickness: Float, val color: Color)

private fun ribbonLayout(graph: CashFlowGraph, size: Size, nodeWidth: Float, gap: Float,
    colors: Map<String, Color>): List<Ribbon> {
    if (graph.totalMinor.signum() <= 0 || size.height <= 0 || size.width <= nodeWidth * 4) return emptyList()
    val maxBands = maxOf(graph.left.count { it.minor.signum() > 0 }, graph.right.count { it.minor.signum() > 0 })
    val coreHeight = (size.height - 2 * gap - (maxBands - 1).coerceAtLeast(0) * gap).coerceAtLeast(1f)
    val centerTop = (size.height - coreHeight) / 2f
    val centerX = size.width / 2f
    fun side(bands: List<CashFlowBand>, left: Boolean): List<Ribbon> {
        val nonzero = bands.filter { it.minor.signum() > 0 }
        var edgeY = (size.height - coreHeight - (nonzero.size - 1).coerceAtLeast(0) * gap) / 2f
        var centerY = centerTop
        var used = 0f
        return nonzero.mapIndexed { i, band ->
            val h = if (i == nonzero.lastIndex) (coreHeight - used).coerceAtLeast(0f)
                else cashFlowFraction(band.minor, graph.totalMinor) * coreHeight
            val ribbon = if (left) Ribbon(band, nodeWidth, centerX - nodeWidth / 2f, edgeY, centerY, h, colors.getValue(band.key))
                else Ribbon(band, centerX + nodeWidth / 2f, size.width - nodeWidth, centerY, edgeY, h, colors.getValue(band.key))
            edgeY += h + gap; centerY += h; used += h
            ribbon
        }
    }
    return side(graph.left, true) + side(graph.right, false)
}

private fun ribbonShape(r: Ribbon): Path {
    val dx = (r.x2 - r.x1) * .48f
    return Path().apply {
        moveTo(r.x1, r.y1)
        cubicTo(r.x1 + dx, r.y1, r.x2 - dx, r.y2, r.x2, r.y2)
        lineTo(r.x2, r.y2 + r.thickness)
        cubicTo(r.x2 - dx, r.y2 + r.thickness, r.x1 + dx, r.y1 + r.thickness, r.x1, r.y1 + r.thickness)
        close()
    }
}

/** X control points are identical for all bands. Solve the monotonic cubic X
 * and use the exact same cubic Y when locating a tapped ribbon. */
private fun ribbonContains(r: Ribbon, p: Offset): Boolean {
    if (p.x < r.x1 || p.x > r.x2 || r.thickness <= 0f) return false
    val x = (p.x - r.x1) / (r.x2 - r.x1)
    var lo = 0f; var hi = 1f
    repeat(14) {
        val t = (lo + hi) / 2f
        val u = 1 - t
        val curveX = 3 * u * u * t * .48f + 3 * u * t * t * .52f + t * t * t
        if (curveX < x) lo = t else hi = t
    }
    val t = (lo + hi) / 2f
    val y = r.y1 + (r.y2 - r.y1) * (t * t * (3 - 2 * t))
    return p.y in y..(y + r.thickness)
}

@Composable
internal fun CashFlowSankeyCard(
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    hidden: Boolean,
    onOpenOperations: (String, Set<Long>) -> Unit
) {
    val results = remember(transactions, currency, auto, rates) { calculateCashFlowGraphs(transactions, currency, auto, rates) }
    var selectedCurrency by remember(results) { mutableStateOf(results.graphs.firstOrNull()?.currency) }
    val graph = results.graphs.firstOrNull { it.currency == selectedCurrency }
    var selectedKey by remember(graph, hidden) { mutableStateOf<String?>(null) }
    val theme = MaterialTheme.colorScheme
    val finish = LocalVipFinish.current
    VipCard(modifier = Modifier.fillMaxWidth(), borderColor = theme.primary.copy(alpha = .30f)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            VipSectionHeader(eyebrow = "SANKEY", title = "Денежные потоки",
                subtitle = "Источники доходов → распределение расходов")
            if (hidden) {
                Text("Суммы скрыты", color = theme.onSurfaceVariant)
                return@Column
            }
            if (results.nativeCurrencyMode) {
                Text("Валюты показаны отдельно: конвертация отключена или нет полного курса.",
                    style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    results.graphs.forEach { g ->
                        FilterChip(selected = g.currency == selectedCurrency, onClick = { selectedCurrency = g.currency },
                            label = { Text(g.currency) })
                    }
                }
            }
            if (graph == null || graph.totalMinor.signum() <= 0) {
                Text("Нет учтённых денежных потоков за выбранный период.", color = theme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                return@Column
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Входящий поток", style = MaterialTheme.typography.labelMedium, color = theme.onSurfaceVariant)
                    Text(cashFlowMoney(graph.incomeMinor, graph.currency), color = theme.tertiary,
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Исходящий поток", style = MaterialTheme.typography.labelMedium, color = theme.onSurfaceVariant)
                    Text(cashFlowMoney(graph.expenseMinor, graph.currency), color = theme.error,
                        fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                }
            }
            val bands = graph.left + graph.right
            val colors = remember(graph, theme.primary, theme.tertiary, theme.error, finish.accent) {
                buildMap {
                    graph.left.forEachIndexed { index, band ->
                        put(band.key, if (band.kind == CashFlowKind.SHORTFALL) theme.error
                            else lerp(theme.tertiary, theme.primary, (index % 5) * .16f))
                    }
                    graph.right.forEachIndexed { index, band ->
                        put(band.key, if (band.kind == CashFlowKind.SURPLUS) theme.tertiary
                            else lerp(theme.primary, theme.error, (index % 5) * .17f))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Поступления", color = theme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                Text("Поток", color = theme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                Text("Распределение", color = theme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Canvas(Modifier.fillMaxWidth().height(188.dp)
                .clip(RoundedCornerShape(14.dp)).background(theme.surfaceVariant.copy(alpha = .38f))
                .semantics { contentDescription = "Диаграмма Sankey: денежные потоки, выберите также поток в легенде" }
                .pointerInput(graph, colors) {
                    detectTapGestures { point ->
                        val node = 8.dp.toPx()
                        val ribbons = ribbonLayout(graph, Size(size.width.toFloat(), size.height.toFloat()), node, 7.dp.toPx(), colors)
                        val edge = if (point.x <= node) Offset(node, point.y)
                            else if (point.x >= size.width - node) Offset(size.width - node, point.y) else point
                        val chosen = ribbons.firstOrNull { ribbonContains(it, edge) }
                        selectedKey = chosen?.band?.key
                    }
                }) {
                val node = 8.dp.toPx()
                val ribbons = ribbonLayout(graph, size, node, 7.dp.toPx(), colors)
                val centerX = size.width / 2f
                ribbons.forEach { r ->
                    val opacity = when { selectedKey == null -> .64f; selectedKey == r.band.key -> .96f; else -> .16f }
                    val central = theme.primary.copy(alpha = opacity * .70f)
                    val edge = r.color.copy(alpha = opacity)
                    drawPath(ribbonShape(r), Brush.horizontalGradient(
                        if (r.x2 < centerX) listOf(edge, central) else listOf(central, edge), startX = r.x1, endX = r.x2))
                    val edgeX = if (r.x2 < centerX) 0f else size.width - node
                    val edgeY = if (r.x2 < centerX) r.y1 else r.y2
                    drawRect(r.color.copy(alpha = (opacity + .12f).coerceAtMost(1f)),
                        topLeft = Offset(edgeX, edgeY), size = Size(node, r.thickness))
                }
                val left = ribbons.filter { it.x2 < centerX }
                if (left.isNotEmpty()) drawRect(theme.primary, Offset(centerX - node / 2, left.first().y2),
                    Size(node, left.sumOf { it.thickness.toDouble() }.toFloat()))
            }
            Text("Толщина потоков соответствует суммам. Нажмите на ленту или строку.",
                style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
            val chosen = bands.firstOrNull { it.key == selectedKey }
            if (chosen != null) {
                val residual = chosen.kind == CashFlowKind.SURPLUS || chosen.kind == CashFlowKind.SHORTFALL
                Surface(shape = RoundedCornerShape(16.dp), color = theme.primaryContainer.copy(alpha = .35f)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Выбрано: ${chosen.label}", fontWeight = FontWeight.ExtraBold, color = theme.onSurface)
                        Text(cashFlowMoney(chosen.minor, graph.currency), style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold, color = theme.onSurface)
                        if (residual) Text(if (chosen.kind == CashFlowKind.SHORTFALL)
                            "Расходы выше доходов. Это разница периода, а не новый долг или указание источника покрытия."
                            else "Доходы выше расходов. Это разница периода, а не подтверждённое пополнение копилки.",
                            style = MaterialTheme.typography.bodySmall, color = theme.onSurfaceVariant)
                        else Text("Операций: ${chosen.operationIds.size}", style = MaterialTheme.typography.labelMedium,
                            color = theme.onSurfaceVariant)
                        TextButton(onClick = { onOpenOperations(cashFlowDrilldownCaption(chosen), chosen.operationIds) },
                            enabled = chosen.operationIds.isNotEmpty()) {
                            Text(if (residual) "Все операции расчёта" else "Открыть операции")
                        }
                    }
                }
            }
            FlowLegend("Источники", graph.left, graph.currency, colors, selectedKey) { selectedKey = it }
            FlowLegend("Направления", graph.right, graph.currency, colors, selectedKey) { selectedKey = it }
            Text("Переводы между своими счетами и будущие платежи не учитываются. Суммы округлены до сотых с сохранением итогов.",
                style = MaterialTheme.typography.labelSmall, color = theme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FlowLegend(title: String, bands: List<CashFlowBand>, currency: String,
    colors: Map<String, Color>, selected: String?, onSelect: (String) -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        bands.forEach { band ->
            val active = band.key == selected
            val shape = RoundedCornerShape(12.dp)
            Row(Modifier.fillMaxWidth().clip(shape)
                .background(if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .38f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .28f))
                .border(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = .65f) else Color.Transparent, shape)
                .selectable(selected = active, onClick = { onSelect(band.key) }, role = Role.RadioButton)
                .heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(colors.getValue(band.key)))
                Text(band.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                Text(cashFlowMoney(band.minor, currency), style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
