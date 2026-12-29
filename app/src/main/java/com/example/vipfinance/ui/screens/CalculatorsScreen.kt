package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.money
import com.example.vipfinance.ui.components.*
import kotlin.math.pow

@Composable
internal fun CalculatorsScreen(currency: String) {
    var tab by remember { mutableStateOf("Вклад") }

    // Deposit state
    var depPrincipal by remember { mutableStateOf("100000") }
    var depRate by remember { mutableStateOf("18") }
    var depMonths by remember { mutableStateOf("12") }
    var depMonthly by remember { mutableStateOf("10000") }
    var depCompound by remember { mutableStateOf(true) }

    // Loan state
    var loanAmount by remember { mutableStateOf("500000") }
    var loanRate by remember { mutableStateOf("22") }
    var loanMonths by remember { mutableStateOf("36") }
    var extraMonthly by remember { mutableStateOf("5000") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
            ) {
                Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Вклад", "Кредит", "Досрочное").forEach { item ->
                        val active = tab == item
                        val bg by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else Color.Transparent, label = "calcTabBg")
                        val fg by animateColorAsState(if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, label = "calcTabFg")
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(bg).clickable { tab = item }.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(item, color = fg, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge) }
                    }
                }
            }
        }

        if (tab == "Вклад") {
            val p0 = depPrincipal.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val rAnnual = depRate.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 200.0) ?: 0.0
            val nMonths = depMonths.toIntOrNull()?.coerceIn(1, 360) ?: 12
            val monthlyAdd = depMonthly.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val monthlyRate = rAnnual / 100.0 / 12.0

            var balance = p0
            var totalInterest = 0.0
            repeat(nMonths) {
                val interest = balance * monthlyRate
                totalInterest += interest
                if (depCompound) balance += interest
                balance += monthlyAdd
            }
            val totalInvested = p0 + monthlyAdd * nMonths
            val finalTotal = if (depCompound) balance else totalInvested + totalInterest
            val profitRatio = if (finalTotal > 0.0) (totalInterest / finalTotal).toFloat() else 0f

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
                    border = BorderStroke(1.2.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
                ) {
                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF111019), Color(0xFF1A1924), Color(0xFF211C14)))).padding(20.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("ИТОГОВАЯ СУММА ВКЛАДА", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                            Text(money(finalTotal, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricCard("Вложено", money(totalInvested, currency), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                                MetricCard("Доход %", "+${money(totalInterest, currency)}", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                            }
                            VipAnimatedProgressBar(progress = profitRatio, color = MaterialTheme.colorScheme.tertiary, height = 8.dp)
                            Text("Доля чистого дохода: ${(profitRatio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                        }
                    }
                }
            }

            item {
                VipCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(depPrincipal, { depPrincipal = it }, label = { Text("Начальная сумма ($currency)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(depRate, { depRate = it }, label = { Text("Ставка % годовых") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                            OutlinedTextField(depMonths, { depMonths = it.filter(Char::isDigit) }, label = { Text("Срок (мес.)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(depMonthly, { depMonthly = it }, label = { Text("Пополнение в месяц ($currency)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Капитализация процентов", fontWeight = FontWeight.Bold)
                                Text("Сложный процент (начисление на проценты)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = depCompound, onCheckedChange = { depCompound = it })
                        }
                    }
                }
            }
        } else {
            val principal = loanAmount.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(1.0) ?: 1.0
            val annualRate = loanRate.replace(',', '.').toDoubleOrNull()?.coerceIn(0.0, 200.0) ?: 0.0
            val months = loanMonths.toIntOrNull()?.coerceIn(1, 360) ?: 12
            val mRate = annualRate / 100.0 / 12.0
            val annuity = if (mRate > 0.0) {
                val factor = (1.0 + mRate).pow(months.toDouble())
                principal * (mRate * factor) / (factor - 1.0)
            } else principal / months.toDouble()
            val totalPayment = annuity * months
            val overpayment = (totalPayment - principal).coerceAtLeast(0.0)

            // Early repayment simulation
            val extra = extraMonthly.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            var rem = principal
            var earlyMonths = 0
            var earlyInterest = 0.0
            while (rem > 0.01 && earlyMonths < months * 2) {
                val interest = rem * mRate
                earlyInterest += interest
                val pay = minOf(rem + interest, annuity + extra)
                rem = (rem + interest - pay).coerceAtLeast(0.0)
                earlyMonths++
            }
            val savedInterest = (overpayment - earlyInterest).coerceAtLeast(0.0)
            val savedMonths = (months - earlyMonths).coerceAtLeast(0)

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
                    border = BorderStroke(1.2.dp, ObsidianTokens.Gold.copy(alpha = 0.45f))
                ) {
                    Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF111019), Color(0xFF1A1924), Color(0xFF211C14)))).padding(20.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (tab == "Кредит") {
                                Text("ЕЖЕМЕСЯЧНЫЙ ПЛАТЁЖ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text(money(annuity, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricCard("Всего выплат", money(totalPayment, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                    MetricCard("Переплата", money(overpayment, currency), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                                }
                            } else {
                                Text("ЭКОНОМИЯ ПРИ ДОСРОЧНОМ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Mint, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text(money(savedInterest, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.Mint)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MetricCard("Срок короче на", "$savedMonths мес.", MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                    MetricCard("Новый срок", "$earlyMonths мес.", MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            item {
                VipCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(loanAmount, { loanAmount = it }, label = { Text("Сумма кредита ($currency)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(loanRate, { loanRate = it }, label = { Text("Ставка % годовых") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                            OutlinedTextField(loanMonths, { loanMonths = it.filter(Char::isDigit) }, label = { Text("Срок (мес.)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                        }
                        if (tab == "Досрочное") {
                            OutlinedTextField(extraMonthly, { extraMonthly = it }, label = { Text("Доп. платёж каждый месяц ($currency)") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}
