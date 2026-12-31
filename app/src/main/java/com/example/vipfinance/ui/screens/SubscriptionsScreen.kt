package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun SubscriptionsScreen(
    subscriptions: List<Subscription>,
    accounts: List<Account>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    onAdd: (Subscription) -> Unit,
    onToggleActive: (Subscription) -> Unit,
    onDelete: (Subscription) -> Unit,
    onChargeNow: (Subscription) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }

    val activeSubs = remember(subscriptions) { subscriptions.filter { it.active } }
    val monthlyTotal = remember(activeSubs, currency, auto, rates) {
        activeSubs.sumOf { sub ->
            val converted = conv(sub.amount, sub.currency, currency, auto, rates)
            subscriptionMonthlyEquivalent(sub, converted)
        }
    }
    val yearlyTotal = monthlyTotal * 12.0

    fun daysUntil(dateStr: String): Long? {
        val ts = parseDateEnd(dateStr) ?: return null
        return (ts - System.currentTimeMillis()) / 86_400_000L
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF12141E), contentColor = Color(0xFFF4EFE6)),
                border = BorderStroke(1.2.dp, Color(0xFFD9B86C).copy(alpha = 0.45f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(Color(0xFF11121B), Color(0xFF1A1B29), Color(0xFF231E16))))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("РАДАР ПОДПИСОК • В МЕСЯЦ", style = MaterialTheme.typography.labelSmall, color = Color(0xFFD9B86C), fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text(money(monthlyTotal, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = Color(0xFFF4EFE6))
                            }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    showAddDialog = true
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Добавить", fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MetricCard("В год", money(yearlyTotal, currency), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                            MetricCard("Активных", activeSubs.size.toString(), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (subscriptions.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Подписок пока нет",
                    description = "Добавьте Яндекс Плюс, Telegram Premium, VPN, спортзал или связь — приложение посчитает годовую нагрузку и напомнит о списании.",
                    actionLabel = "Добавить подписку",
                    onAction = { showAddDialog = true },
                    iconVector = Icons.Rounded.Subscriptions
                )
            }
        } else {
            items(subscriptions, key = { it.id }) { sub ->
                val days = daysUntil(sub.nextDate)
                val badgeText = when {
                    !sub.active -> "На паузе"
                    days == null -> subscriptionPeriodLabel(sub)
                    days < 0 -> "Просрочено"
                    days == 0L -> "Списание сегодня"
                    days == 1L -> "Завтра"
                    else -> "Через $days дн."
                }
                val badgeColor = when {
                    !sub.active -> MaterialTheme.colorScheme.onSurfaceVariant
                    days != null && days <= 2 -> MaterialTheme.colorScheme.error
                    else -> MaterialTheme.colorScheme.primary
                }

                VipCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    borderColor = if (sub.active) badgeColor.copy(alpha = 0.30f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
                ) {
                    Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            VipIconBadge(icon = sub.icon, colorHex = sub.color, size = 46.dp, cornerRadius = 14.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(sub.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${subscriptionPeriodLabel(sub)} • ${sub.accountName.ifBlank { "Любой счёт" }}" + if (sub.nextDate.isNotBlank()) " • ${sub.nextDate}" else "",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(money(sub.amount, sub.currency), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                Surface(shape = RoundedCornerShape(8.dp), color = badgeColor.copy(alpha = 0.16f)) {
                                    Text(badgeText, Modifier.padding(horizontal = 8.dp, vertical = 3.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = badgeColor)
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Switch(checked = sub.active, onCheckedChange = { onToggleActive(sub) })
                                Text(if (sub.active) "Активна" else "Пауза", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onChargeNow(sub)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) { Text("Списать", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                                IconButton(onClick = { onDelete(sub) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var amountText by remember { mutableStateOf("") }
        var period by remember { mutableStateOf("Месяц") }
        var intervalText by remember { mutableStateOf("1") }
        var acc by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
        var showDatePicker by remember { mutableStateOf(false) }
        var nextDate by remember {
            mutableStateOf(
                SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(
                    Calendar.getInstance().apply { add(Calendar.MONTH, 1) }.time
                )
            )
        }
        val amount = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
        val intervalCount = intervalText.toIntOrNull()?.takeIf { it in 1..MAX_SUBSCRIPTION_INTERVAL }
        val subCurrency = accounts.firstOrNull { it.name == acc }?.currency ?: currency

        VipModalDialog(
            title = "Новая подписка",
            subtitle = "Контроль регулярных списаний",
            badge = "ПОДПИСКА",
            iconVector = Icons.Rounded.Subscriptions,
            onDismiss = { showAddDialog = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showAddDialog = false }
                ObsidianGoldButton(
                    text = "Добавить",
                    icon = Icons.Rounded.Check,
                    enabled = name.isNotBlank() && amount.isFinite() && amount > 0.0 && intervalCount != null && subscriptionDate(nextDate) != null,
                    modifier = Modifier.weight(1.4f)
                ) {
                    onAdd(
                        Subscription(
                            name = name.trim(),
                            amount = amount,
                            currency = subCurrency,
                            accountName = acc,
                            period = period,
                            nextDate = nextDate.trim(),
                            intervalCount = intervalCount ?: 1
                        )
                    )
                    showAddDialog = false
                }
            }
        ) {
            DialogGroup("Сервис и стоимость") {
                DialogField("Название", "Telegram Premium, Яндекс Плюс, VPN, Спортзал", name, { name = it })
                DialogField("Сумма ($subCurrency)", "", amountText, { amountText = it })
            }
            DialogGroup("Периодичность") {
                DialogField("Каждые (число)", "От 1 до 999", intervalText, { intervalText = it.filter(Char::isDigit).take(3) })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("День", "Неделя", "Месяц", "Год")) { p ->
                        ObsidianChip(p, selected = period == p, onClick = { period = p })
                    }
                }
                if (intervalCount == null) Text("Укажите интервал от 1 до 999", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
            DialogGroup("Счёт и дата списания") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(accounts) { a -> ObsidianChip(a.name, selected = acc == a.name, icon = vipIconVector(a.icon), onClick = { acc = a.name }) }
                }
                ObsidianGlassButton(
                    text = "Дата списания: $nextDate",
                    icon = Icons.Rounded.CalendarMonth,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { showDatePicker = true }
                )
            }
        }
        if (showDatePicker) {
            SubscriptionDatePicker(
                currentDate = nextDate,
                onDismiss = { showDatePicker = false },
                onSelect = { nextDate = it; showDatePicker = false }
            )
        }
    }
}
