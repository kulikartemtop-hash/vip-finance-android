package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
internal fun SimulatorScreen(
    accounts: List<Account>,
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>
) {
    val currentCapital = remember(accounts, currency, auto, rates) {
        accounts.filter { !it.hidden }.sumOf { conv(it.balance, it.currency, currency, auto, rates) }
    }
    val now = System.currentTimeMillis()
    val last90 = now - 90L * 86_400_000L
    val baseMonthlyIncome = remember(transactions, currency, auto, rates) {
        val sum = transactions.filter { it.income && it.operationType != "transfer" && it.timestamp in last90..now }
            .sumOf { conv(it.amount, it.currency, currency, auto, rates) }
        (sum / 3.0).coerceAtLeast(0.0)
    }
    val baseMonthlyExpense = remember(transactions, currency, auto, rates) {
        val sum = transactions.filter { !it.income && it.operationType != "transfer" && it.timestamp in last90..now }
            .sumOf { conv(it.amount, it.currency, currency, auto, rates) }
        (sum / 3.0).coerceAtLeast(0.0)
    }

    var expenseCutPct by remember { mutableFloatStateOf(15f) }
    var extraIncome by remember { mutableFloatStateOf(0f) }
    var extraExpense by remember { mutableFloatStateOf(0f) }

    val baseNet = baseMonthlyIncome - baseMonthlyExpense
    val simExpense = baseMonthlyExpense * (1.0 - expenseCutPct / 100.0) + extraExpense
    val simIncome = baseMonthlyIncome + extraIncome
    val simNet = simIncome - simExpense

    val basePoints = remember(currentCapital, baseNet) { (0..12).map { m -> currentCapital + baseNet * m } }
    val simPoints = remember(currentCapital, simNet) { (0..12).map { m -> currentCapital + simNet * m } }
    val yearEndSim = simPoints.last()
    val yearDelta = yearEndSim - basePoints.last()
    val chartMuted = ObsidianTokens.MutedBeige
    val chartAccent = ObsidianTokens.Gold
    val chartDeep = ObsidianTokens.GoldDeep

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
                border = BorderStroke(1.2.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
            ) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(ObsidianTokens.ShellTop, ObsidianTokens.ShellMid, ObsidianTokens.ShellBottom))).padding(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("WHAT-IF СИМУЛЯТОР • ЧЕРЕЗ 12 МЕСЯЦЕВ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                        Text(money(yearEndSim, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricCard("Выгода за год", (if (yearDelta >= 0) "+" else "") + money(yearDelta, currency), if (yearDelta >= 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                            MetricCard("Поток / мес.", (if (simNet >= 0) "+" else "") + money(simNet, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        }

                        // Live 12-Month Dual Trajectory Chart
                        Canvas(modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 8.dp)) {
                            val allVals = basePoints + simPoints
                            val minV = allVals.minOrNull() ?: 0.0
                            val maxV = (allVals.maxOrNull() ?: 1.0).let { if (it <= minV) minV + 100.0 else it }
                            val range = maxV - minV

                            fun pointAt(idx: Int, v: Double): Offset {
                                val x = size.width * (idx / 12f)
                                val y = size.height - ((v - minV) / range).toFloat() * (size.height - 16.dp.toPx()) - 8.dp.toPx()
                                return Offset(x, y)
                            }

                            // Subtle horizontal guide lines
                            repeat(3) { i ->
                                val y = size.height * (i + 1) / 4f
                                drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                            }

                            // Baseline dashed curve
                            val basePath = Path()
                            basePoints.forEachIndexed { idx, v ->
                                val p = pointAt(idx, v)
                                if (idx == 0) basePath.moveTo(p.x, p.y) else basePath.lineTo(p.x, p.y)
                            }
                            drawPath(
                                path = basePath,
                                color = chartMuted.copy(alpha = 0.55f),
                                style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
                            )

                            // Simulated glowing gold curve + gradient fill
                            val simPath = Path()
                            val fillPath = Path()
                            simPoints.forEachIndexed { idx, v ->
                                val p = pointAt(idx, v)
                                if (idx == 0) {
                                    simPath.moveTo(p.x, p.y)
                                    fillPath.moveTo(p.x, size.height)
                                    fillPath.lineTo(p.x, p.y)
                                } else {
                                    simPath.lineTo(p.x, p.y)
                                    fillPath.lineTo(p.x, p.y)
                                }
                            }
                            fillPath.lineTo(size.width, size.height)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(listOf(chartAccent.copy(alpha = 0.28f), Color.Transparent))
                            )
                            drawPath(
                                path = simPath,
                                brush = Brush.horizontalGradient(listOf(chartDeep, chartAccent, ObsidianTokens.Mint)),
                                style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
                            )
                            val endPt = pointAt(12, yearEndSim)
                            drawCircle(ObsidianTokens.Mint, radius = 5.dp.toPx(), center = endPt)
                        }

                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("— — Текущий тренд", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                            Text("━━ Новый сценарий", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Настройте сценарий «Что если?»", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)

                    Column {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("Сократить расходы", fontWeight = FontWeight.SemiBold)
                            Text("−${expenseCutPct.roundToInt()}%", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.ExtraBold)
                        }
                        Slider(value = expenseCutPct, onValueChange = { expenseCutPct = it }, valueRange = 0f..50f)
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("Дополнительный доход / мес.", fontWeight = FontWeight.SemiBold)
                            Text("+${money(extraIncome.toDouble(), currency)}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold)
                        }
                        Slider(value = extraIncome, onValueChange = { extraIncome = (it / 1000f).roundToInt() * 1000f }, valueRange = 0f..150000f)
                    }

                    Column {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                            Text("Новая регулярная трата / мес.", fontWeight = FontWeight.SemiBold)
                            Text("−${money(extraExpense.toDouble(), currency)}", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.ExtraBold)
                        }
                        Slider(value = extraExpense, onValueChange = { extraExpense = (it / 500f).roundToInt() * 500f }, valueRange = 0f..50000f)
                    }

                    OutlinedButton(
                        onClick = { expenseCutPct = 0f; extraIncome = 0f; extraExpense = 0f },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("Сбросить слайдеры") }
                }
            }
        }
    }
}
