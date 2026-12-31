package com.example.vipfinance.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.theme.LocalVipFinish
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val good = Color(0xFF83D9BD)
private val caution = Color(0xFFFFCE8B)
private val bad = Color(0xFFFF9BA5)
private fun BankScanStatus.caption() = when (this) {
    BankScanStatus.READY -> "Проверено"
    BankScanStatus.DISABLED -> "Отключено"
    BankScanStatus.PERMISSION -> "Нет доступа"
    BankScanStatus.CONNECTING -> "Подключение"
    BankScanStatus.FAILED -> "Ошибка доступа"
}
private fun BankScanStatus.tint() = when (this) {
    BankScanStatus.READY -> good
    BankScanStatus.FAILED -> bad
    else -> caution
}
private fun BankCheckTrigger.caption() = when (this) {
    BankCheckTrigger.LAUNCH -> "При запуске"
    BankCheckTrigger.MANUAL -> "Вручную"
    BankCheckTrigger.RESUME -> "Возврат в приложение"
    BankCheckTrigger.SETTINGS -> "После настроек"
}
private fun BankDecision.caption() = when (this) {
    BankDecision.RECORDED -> "Операция добавлена"
    BankDecision.ALREADY_RECORDED -> "Уже записано"
    BankDecision.SKIPPED -> "Операция пропущена"
    BankDecision.BALANCE_ADJUSTED -> "Остаток скорректирован"
    BankDecision.BALANCE_KEPT -> "Остаток оставлен"
}
private fun timeOf(at: Long) = SimpleDateFormat("dd.MM • HH:mm", Locale.getDefault()).format(Date(at))
private fun BankCheck.partial() = status == BankScanStatus.READY && (sms.status != BankScanStatus.READY || push.status != BankScanStatus.READY)

@Composable
private fun BankMetalCard(content: @Composable ColumnScope.() -> Unit) {
    val finish = LocalVipFinish.current
    val accent by animateColorAsState(finish.accent, tween(420), label = "bankAccent")
    val highlight by animateColorAsState(finish.highlight, tween(420), label = "bankHighlight")
    val top by animateColorAsState(finish.cardStops.first(), tween(420), label = "bankTop")
    val middle by animateColorAsState(finish.cardStops[1], tween(420), label = "bankMiddle")
    val bottom by animateColorAsState(finish.cardStops.last(), tween(420), label = "bankBottom")
    val shape = RoundedCornerShape(26.dp)
    Column(Modifier.fillMaxWidth().clip(shape)
        .background(Brush.linearGradient(listOf(top, middle, bottom)))
        .border(1.dp, Brush.linearGradient(listOf(highlight.copy(alpha = .65f), accent.copy(alpha = .12f), highlight.copy(alpha = .32f))), shape)
        .padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}
@Composable
private fun BankStatusPill(label: String, tint: Color) {
    Surface(shape = RoundedCornerShape(50), color = tint.copy(alpha = .14f)) {
        Text(label, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), color = tint,
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}
@Composable
internal fun BankCenterOverview(
    access: BankAccess, history: BankCheckHistory, alerts: List<BankAlert>, hours: Int,
    checking: Boolean, hidden: Boolean, onRefresh: () -> Unit, onReview: () -> Unit,
    onSettings: () -> Unit, onPushSettings: () -> Unit
) {
    val finish = LocalVipFinish.current
    val text = finish.text
    val muted = finish.muted
    val operations = alerts.count { !it.operationResolved && it.amount != null }
    val balances = alerts.count { !it.balanceResolved && it.balance != null }
    val last = history.checks.firstOrNull()
    val pushStatus = when {
        !access.pushEnabled -> BankScanStatus.PERMISSION
        !access.pushConnected -> if (checking) BankScanStatus.CONNECTING else BankScanStatus.FAILED
        else -> BankScanStatus.READY
    }
    val smsStatus = when {
        !access.smsEnabled -> BankScanStatus.DISABLED
        !access.smsRead -> BankScanStatus.PERMISSION
        else -> BankScanStatus.READY
    }
    BankMetalCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            VipVectorBadge(Icons.Rounded.AccountBalance, finish.highlight, size = 42.dp)
            Column(Modifier.weight(1f)) {
                Text("БАНКОВСКАЯ СВЕРКА", color = finish.highlight, fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp, style = MaterialTheme.typography.labelLarge)
                Text("Центр контроля", color = text, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
            }
            Text("VIP", color = finish.highlight, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Последняя проверка", color = muted, style = MaterialTheme.typography.labelSmall)
                Text(last?.let { timeOf(it.at) } ?: "Ещё не было", color = text, fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium)
                Text("Период: последние $hours ч.", color = muted, style = MaterialTheme.typography.bodySmall)
            }
            if (checking) CircularProgressIndicator(Modifier.size(22.dp), color = finish.highlight, strokeWidth = 2.dp)
            else if (last != null) BankStatusPill(if (last.partial()) "Частично" else last.status.caption(), if (last.partial()) caution else last.status.tint())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BankCount("Операции", if (hidden) "••" else operations.toString(), "ожидают решения", Modifier.weight(1f))
            BankCount("Остатки", if (hidden) "••" else balances.toString(), "ожидают сверки", Modifier.weight(1f))
        }
        HorizontalDivider(color = finish.accent.copy(alpha = .20f))
        Text("ИСТОЧНИКИ", color = finish.highlight, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Push-уведомления", fontWeight = FontWeight.Bold, color = text)
                Text("Только доступные уведомления", color = muted, style = MaterialTheme.typography.labelSmall)
            }
            BankStatusPill(when {
                pushStatus == BankScanStatus.READY -> "Доступ есть"
                access.pushEnabled && !access.pushConnected && !checking -> "Нет соединения"
                else -> pushStatus.caption()
            }, pushStatus.tint())
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("SMS и электронные чеки", fontWeight = FontWeight.Bold, color = text)
                Text(if (access.smsEnabled && !access.smsRead && access.smsReceive) "Только новые SMS" else "История при разрешении Android",
                    color = muted, style = MaterialTheme.typography.labelSmall)
            }
            BankStatusPill(if (smsStatus == BankScanStatus.READY) "Доступ есть" else smsStatus.caption(), smsStatus.tint())
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedButton(onClick = onPushSettings, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Доступ Push", maxLines = 1)
            }
            OutlinedButton(onClick = onSettings, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp)) {
                Text("Настройки SMS", maxLines = 1)
            }
        }
        Button(onClick = onRefresh, enabled = !checking, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (checking) "Проверяю..." else "Проверить сейчас")
        }
        if (last != null && !hidden) Text("Распознано: SMS ${last.sms.recognized} · Push ${last.push.recognized}. Не число уникальных трат.",
            color = muted, style = MaterialTheme.typography.labelSmall)
        OutlinedButton(onClick = onReview, enabled = alerts.isNotEmpty() && !hidden && !checking, modifier = Modifier.fillMaxWidth()) {
            Text(if (hidden) "Операции скрыты" else "Проверить операции (${alerts.size})")
        }
        Text("Только локальные уведомления и SMS. Никаких прямых запросов к банку. Операции и остатки — только по подтверждению.",
            color = muted, style = MaterialTheme.typography.labelSmall)
    }
}
@Composable
private fun BankCount(title: String, count: String, subtitle: String, modifier: Modifier) {
    val finish = LocalVipFinish.current
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = .13f))
        .border(1.dp, finish.accent.copy(alpha = .18f), RoundedCornerShape(16.dp)).padding(11.dp)) {
        Text(title, color = finish.muted, style = MaterialTheme.typography.labelMedium)
        Text(count, color = finish.text, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        Text(subtitle, color = finish.muted, style = MaterialTheme.typography.labelSmall)
    }
}
@Composable
internal fun BankCenterQueue(alerts: List<BankAlert>, hidden: Boolean, onReview: () -> Unit) {
    val finish = LocalVipFinish.current
    BankMetalCard {
        Text("Ожидают подтверждения", color = finish.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        when {
            hidden -> Text("Приватный режим. Откройте видимость баланса для сверки.", color = finish.muted)
            alerts.isEmpty() -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = good)
                Text("Нет ожидающих решений", color = finish.muted, style = MaterialTheme.typography.bodyMedium)
            }
            else -> {
                alerts.take(4).forEach { a ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(a.bank + if (a.card.isNotBlank()) " •••• ${a.card}" else "", color = finish.text,
                                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(timeOf(a.timestamp) + " • " + a.sources.joinToString(" + "), color = finish.muted,
                                style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        BankStatusPill(if (!a.operationResolved) "Операция" else "Остаток", finish.highlight)
                    }
                    HorizontalDivider(color = finish.accent.copy(alpha = .10f))
                }
                if (alerts.size > 4) Text("И ещё ${alerts.size - 4}", color = finish.muted)
                TextButton(onClick = onReview, modifier = Modifier.fillMaxWidth()) { Text("К подтверждениям") }
            }
        }
    }
}
@Composable
internal fun BankCenterHistory(history: BankCheckHistory, hidden: Boolean) {
    val finish = LocalVipFinish.current
    var expanded by remember { mutableStateOf(false) }
    BankMetalCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.History, null, tint = finish.highlight)
            Column(Modifier.weight(1f)) {
                Text("История проверок", color = finish.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text("До 60 проверок · последние 30 дней", color = finish.muted, style = MaterialTheme.typography.labelSmall)
            }
        }
        if (history.checks.isEmpty()) Text("История появится после первой проверки.", color = finish.muted)
        history.checks.take(if (expanded) 60 else 3).forEach { entry ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${timeOf(entry.at)} • ${entry.hours} ч.", color = finish.text, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge)
                    Text(entry.trigger.caption(), color = finish.muted, style = MaterialTheme.typography.labelSmall)
                    if (!hidden) Text("Операции ${entry.operations} · остатки ${entry.balances}", color = finish.muted, style = MaterialTheme.typography.labelSmall)
                    Text("SMS: ${entry.sms.status.caption()} · Push: ${entry.push.status.caption()}", color = finish.muted,
                        style = MaterialTheme.typography.labelSmall)
                }
                BankStatusPill(if (entry.partial()) "Частично" else entry.status.caption(), if (entry.partial()) caution else entry.status.tint())
            }
            HorizontalDivider(color = finish.accent.copy(alpha = .12f))
        }
        if (history.checks.size > 3) TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(if (expanded) "Свернуть историю" else "Все проверки (${history.checks.size})")
        }
    }
}
@Composable
internal fun BankCenterDecisions(history: BankCheckHistory) {
    val finish = LocalVipFinish.current
    var expanded by remember { mutableStateOf(false) }
    BankMetalCard {
        Text("История решений", color = finish.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text("Только результат, без сумм и текста уведомлений.", color = finish.muted, style = MaterialTheme.typography.labelSmall)
        if (history.decisions.isEmpty()) Text("Подтверждённых решений пока нет.", color = finish.muted)
        history.decisions.take(if (expanded) 60 else 4).forEach { event ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(event.decision.caption(), color = finish.text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    Text(timeOf(event.at), color = finish.muted, style = MaterialTheme.typography.labelSmall)
                }
                Icon(Icons.Rounded.CheckCircle, null, tint = good, modifier = Modifier.size(19.dp))
            }
            HorizontalDivider(color = finish.accent.copy(alpha = .12f))
        }
        if (history.decisions.size > 4) TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Text(if (expanded) "Свернуть решения" else "Все решения (${history.decisions.size})")
        }
    }
}
