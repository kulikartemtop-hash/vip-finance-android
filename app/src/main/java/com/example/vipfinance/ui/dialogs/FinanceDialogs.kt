package com.example.vipfinance.ui.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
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
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun VipIconGrid(selectedIcon: String, accentHex: String, onSelect: (String) -> Unit) {
    val accent = softLuxuryColor(accentHex)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        iconChoices.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    val active = key == selectedIcon
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (active) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface)
                            .border(
                                width = if (active) 2.dp else 1.dp,
                                color = if (active) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable { onSelect(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(vipIconVector(key), contentDescription = null, tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                    }
                }
                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun VipColorGrid(selectedHex: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        colorChoices.chunked(7).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { hex ->
                    val active = hex.equals(selectedHex, ignoreCase = true)
                    val col = softLuxuryColor(hex)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(CircleShape)
                            .background(col)
                            .border(
                                width = if (active) 3.dp else 1.dp,
                                color = if (active) Color.White else Color.White.copy(alpha = 0.25f),
                                shape = CircleShape
                            )
                            .clickable { onSelect(hex) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (active) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
                repeat(7 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
internal fun AccountDialog(
    existing: Account? = null,
    close: () -> Unit,
    save: (Account) -> Unit
) {
    var n by remember(existing?.name) { mutableStateOf(existing?.name ?: "") }
    var b by remember(existing?.balance) { mutableStateOf(existing?.balance?.toString() ?: "") }
    var t by remember(existing?.type) { mutableStateOf(existing?.type ?: "Счёт") }
    var c by remember(existing?.currency) { mutableStateOf(existing?.currency ?: "RUB") }
    var icon by remember(existing?.icon) { mutableStateOf(existing?.icon ?: if (t == "Карта") "credit_card" else "account_balance") }
    var iconColor by remember(existing?.iconColor) { mutableStateOf(existing?.iconColor ?: colorChoices.first()) }
    val balance = b.replace(',', '.').toDoubleOrNull()
    val cardAccent = softLuxuryColor(iconColor)

    VipModalDialog(
        title = if (existing != null) "Настроить счёт" else if (t == "Карта") "Новая карта" else "Новый счёт",
        subtitle = "Персональное оформление, валюта и баланс",
        iconVector = vipIconVector(icon),
        accentColor = cardAccent,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save(Account(n.trim(), balance ?: 0.0, existing?.hidden ?: false, t, c, icon, iconColor)) },
                enabled = n.isNotBlank() && balance != null,
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
        }
    ) {
        // Live Card Preview
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF131722), Color(0xFF1C2131))))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.20f)), contentAlignment = Alignment.Center) {
                        Icon(vipIconVector(icon), contentDescription = null, tint = cardAccent, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(n.ifBlank { "Название счёта" }, color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text("$t • $c", color = Color.White.copy(alpha = 0.80f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(money(balance ?: 0.0, c), color = Color.White, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            }
        }

        DialogGroup("Основные данные") {
            DialogField("Название", "Например: Tinkoff Black, Наличные", n, { n = it })
            DialogField(if (existing == null) "Начальный баланс ($c)" else "Текущий баланс ($c)", "", b, { b = it })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Счёт", "Карта", "Наличные", "Накопления")) { itemType ->
                    FilterChip(
                        selected = t == itemType,
                        onClick = {
                            t = itemType
                            if (existing == null) {
                                icon = when (itemType) {
                                    "Карта" -> "credit_card"
                                    "Наличные" -> "wallet"
                                    "Накопления" -> "savings"
                                    else -> "account_balance"
                                }
                            }
                        },
                        label = { Text(itemType) }
                    )
                }
            }
        }

        DialogGroup("Валюта") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(currencies) { x -> FilterChip(c == x, { c = x }, label = { Text(x) }) }
            }
        }

        DialogGroup("Иконка и цвет") {
            VipIconGrid(selectedIcon = icon, accentHex = iconColor, onSelect = { icon = it })
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            VipColorGrid(selectedHex = iconColor, onSelect = { iconColor = it })
        }
    }
}

@Composable
internal fun CategoryDialog(existing: Category?, initialKind: String, close: () -> Unit, save: (Category) -> Unit) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing?.id) { mutableStateOf(existing?.kind ?: initialKind) }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "category") }
    var color by remember(existing?.id) { mutableStateOf(existing?.color ?: colorChoices.first()) }
    val accent = softLuxuryColor(color)

    VipModalDialog(
        title = if (existing == null) "Новая категория" else "Редактировать категорию",
        subtitle = "Выберите иконку, цвет и тип операции",
        iconVector = vipIconVector(icon),
        accentColor = accent,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save(Category(id = existing?.id ?: System.currentTimeMillis(), name = name.trim(), kind = kind, icon = icon, color = color)) },
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
        }
    ) {
        // Live Preview Card
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            shape = RoundedCornerShape(20.dp),
            color = accent.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                VipIconBadge(icon = icon, colorHex = color, size = 48.dp, cornerRadius = 15.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (name.isBlank()) "Предпросмотр категории" else name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                    Text(if (kind == "income") "↗ Категория дохода" else "↘ Категория расхода", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        DialogGroup("Параметры") {
            DialogField("Название категории", "Например: Кофейни, Фриланс, Спорт", name, { name = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = kind == "expense", onClick = { kind = "expense" }, label = { Text("↘ Расход") }, modifier = Modifier.weight(1f))
                FilterChip(selected = kind == "income", onClick = { kind = "income" }, label = { Text("↗ Доход") }, modifier = Modifier.weight(1f))
            }
        }

        DialogGroup("Иконка") {
            VipIconGrid(selectedIcon = icon, accentHex = color, onSelect = { icon = it })
        }

        DialogGroup("Цвет акцента") {
            VipColorGrid(selectedHex = color, onSelect = { color = it })
        }
    }
}

@Composable
internal fun BudgetDialog(
    accounts: List<Account>,
    categories: List<Category>,
    c: String,
    editing: Budget?,
    close: () -> Unit,
    save: (Budget) -> Unit
) {
    var n by remember(editing?.id) { mutableStateOf(editing?.name ?: "") }
    var lim by remember(editing?.id) { mutableStateOf(editing?.limit?.toString() ?: "") }
    val expenseCategories = categories.filter { it.kind == "expense" }
    var cat by remember(editing?.id, expenseCategories) {
        mutableStateOf(
            editing?.category?.takeIf { saved -> expenseCategories.any { it.name == saved } }
                ?: if (editing == null) expenseCategories.firstOrNull()?.name.orEmpty() else ""
        )
    }
    var acc by remember(editing?.id) { mutableStateOf(editing?.accountName ?: "") }
    var per by remember(editing?.id) { mutableStateOf(editing?.period ?: "Месяц") }
    var budgetCurrency by remember(editing?.id) { mutableStateOf(editing?.currency ?: c) }
    val parsedLimit = lim.replace(" ", "").replace(",", ".").toDoubleOrNull() ?: 0.0

    VipModalDialog(
        title = if (editing == null) "Новый бюджет" else "Изменить бюджет",
        subtitle = "Установите лимит и период контроля",
        iconVector = Icons.Rounded.PieChart,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save(Budget(id = editing?.id ?: System.currentTimeMillis(), name = n.trim(), category = cat, accountName = acc, limit = parsedLimit, currency = budgetCurrency, period = per)) },
                enabled = n.isNotBlank() && parsedLimit > 0 && expenseCategories.any { it.name == cat },
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text(if (editing == null) "Создать" else "Сохранить", fontWeight = FontWeight.Bold) }
        }
    ) {
        DialogGroup("Название и лимит") {
            DialogField("Название", "Например: Продукты на месяц", n, { n = it })
            DialogField("Лимит ($budgetCurrency)", "", lim, { lim = it })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(currencies) { code -> FilterChip(budgetCurrency == code, { budgetCurrency = code }, label = { Text(code) }) }
            }
        }

        DialogGroup("Период") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Неделя", "Месяц", "3 месяца", "6 месяцев", "Год")) { value ->
                    FilterChip(per == value, { per = value }, label = { Text(value) })
                }
            }
        }

        DialogGroup("Категория расхода") {
            if (expenseCategories.isEmpty()) {
                Text("Сначала добавьте категорию расходов в разделе «Категории».", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(expenseCategories) { z ->
                        FilterChip(cat == z.name, { cat = z.name }, label = { Text("${iconText(z.icon)} ${z.name}") })
                    }
                }
            }
        }

        DialogGroup("Счёт / карта") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(acc.isBlank(), { acc = "" }, label = { Text("Все счета") }) }
                items(accounts) { z -> FilterChip(acc == z.name, { acc = z.name }, label = { Text("${iconText(z.icon)} ${z.name}") }) }
            }
        }
    }
}

@Composable
internal fun DebtDialog(close: () -> Unit, save: (Debt) -> Unit) {
    var p by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(false) }
    var interest by remember { mutableStateOf(false) }
    var rate by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.replace(',', '.').toDoubleOrNull()
    val rateValue = rate.replace(',', '.').toDoubleOrNull() ?: 0.0

    VipModalDialog(
        title = "Новый долг",
        subtitle = "Учёт обязательств и сроков возврата",
        iconVector = Icons.Rounded.SwapHoriz,
        accentColor = if (mine) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save(Debt(person = p.trim(), amount = amount ?: 0.0, mine = mine, interest = interest, interestRate = rateValue, dueDate = due.trim(), note = note.trim())) },
                enabled = p.isNotBlank() && amount != null && amount > 0 && (!interest || rateValue >= 0),
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
        }
    ) {
        DialogGroup("Направление и сумма") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(mine, { mine = true }, label = { Text("Я должен") }, modifier = Modifier.weight(1f))
                FilterChip(!mine, { mine = false }, label = { Text("Мне должны") }, modifier = Modifier.weight(1f))
            }
            DialogField("Человек / организация", "", p, { p = it })
            DialogField("Сумма (RUB)", "", amountText, { amountText = it })
        }
        DialogGroup("Проценты и срок") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Начислять проценты", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Switch(interest, { interest = it })
            }
            if (interest) DialogField("Надбавка (% от суммы)", "", rate, { rate = it })
            DialogField("Срок погашения", "Формат: дд.мм.гггг", due, { due = it })
            DialogField("Заметка", "Необязательно", note, { note = it })
        }
    }
}

@Composable
internal fun DebtProgressDialog(debt: Debt?, close: () -> Unit, save: (Debt) -> Unit) {
    if (debt == null) { close(); return }
    var amount by remember { mutableStateOf("") }
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
    val total = debt.totalDue()
    val newPaid = (debt.paid + value).coerceAtMost(total)

    VipModalDialog(
        title = "Погашение долга",
        subtitle = debt.person,
        iconVector = Icons.Rounded.Payments,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save(debt.copy(paid = newPaid)) },
                enabled = value > 0,
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Погасить", fontWeight = FontWeight.Bold) }
        }
    ) {
        DialogGroup("Внесение платежа") {
            Text("Осталось к оплате: ${money((total - debt.paid).coerceAtLeast(0.0), "RUB")}", fontWeight = FontWeight.Bold)
            DialogField("Сумма погашения", "", amount, { amount = it })
            if (value > 0) {
                Text("После операции останется: ${money((total - newPaid).coerceAtLeast(0.0), "RUB")}", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalDialog(c: String, initial: Goal?, close: () -> Unit, save: (Goal) -> Unit) {
    var n by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var t by remember(initial?.id) { mutableStateOf(initial?.target?.toString() ?: "") }
    var d by remember(initial?.id) { mutableStateOf(normalizeGoalDeadline(initial?.deadline ?: "")) }
    var showPicker by remember { mutableStateOf(false) }
    val value = t.replace(',', '.').toDoubleOrNull() ?: 0.0
    val parsedDate = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(d)?.time }.getOrNull()

    VipModalDialog(
        title = if (initial == null) "Новая цель" else "Изменить цель",
        subtitle = "Поставьте финансовую цель и срок",
        iconVector = Icons.Rounded.Flag,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save((initial ?: Goal(name = n, target = 0.0, currency = c)).copy(name = n.trim(), target = value, deadline = d.trim())) },
                enabled = n.isNotBlank() && value > 0,
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text(if (initial == null) "Создать" else "Сохранить", fontWeight = FontWeight.Bold) }
        }
    ) {
        DialogGroup("Цель и сумма") {
            DialogField("Название цели", "Например: Автомобиль, Отпуск, Подушка", n, { n = it })
            DialogField("Целевая сумма ($c)", "", t, { t = it })
            if (initial != null) {
                Text("Уже накоплено: ${money(initial.saved, initial.currency)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        DialogGroup("Срок достижения") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(listOf("Без срока" to "", "1 неделя" to "+7", "1 месяц" to "+1m", "3 месяца" to "+3m", "6 месяцев" to "+6m", "1 год" to "+1y")) { (label, key) ->
                    FilterChip(d == goalDeadlineFromPreset(key), { d = goalDeadlineFromPreset(key) }, label = { Text(label) })
                }
            }
            OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Text(if (d.isBlank()) "📅 Выбрать точную дату" else "📅 Дата: $d")
            }
            if (d.isNotBlank()) TextButton(onClick = { d = "" }) { Text("Сбросить срок") }
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = parsedDate)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let {
                        d = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(it))
                        showPicker = false
                    }
                }) { Text("Выбрать") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Отмена") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
internal fun GoalProgressDialog(goal: Goal?, accounts: List<Account>, rates: Map<String, Double>, close: () -> Unit, save: (Goal, Account, Double) -> Unit) {
    if (goal == null) { close(); return }
    var amount by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf(accounts.firstOrNull { !it.hidden }?.name.orEmpty()) }
    val source = accounts.firstOrNull { it.name == accountName && !it.hidden }
    val value = amount.replace(',', '.').toDoubleOrNull() ?: 0.0
    val remaining = (goal.target - goal.saved).coerceAtLeast(0.0)
    val debit = source?.let { ExchangeRates.convert(value, goal.currency, it.currency, rates) } ?: Double.POSITIVE_INFINITY
    val enough = source != null && debit <= source.balance + 0.000001
    val newSaved = goal.saved + value

    VipModalDialog(
        title = "Пополнить цель",
        subtitle = goal.name,
        iconVector = Icons.Rounded.Flag,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { source?.let { save(goal.copy(saved = newSaved), it, debit) } },
                enabled = source != null && value > 0 && value <= remaining && enough,
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Пополнить", fontWeight = FontWeight.Bold) }
        }
    ) {
        DialogGroup("Счёт списания") {
            Text("Накоплено: ${money(goal.saved, goal.currency)} • Осталось: ${money(remaining, goal.currency)}", style = MaterialTheme.typography.bodySmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(accounts.filter { !it.hidden }) { a ->
                    FilterChip(accountName == a.name, { accountName = a.name }, label = { Text("${iconText(a.icon)} ${a.name}") })
                }
            }
            source?.let { Text("Доступно на счёте: ${money(it.balance, it.currency)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
        }
        DialogGroup("Сумма пополнения") {
            DialogField("Сколько добавить (${goal.currency})", "", amount, { amount = it })
            if (value > 0) {
                Text(
                    "После пополнения: ${money(newSaved, goal.currency)} • списание: ${money(debit, source?.currency ?: goal.currency)}",
                    color = if (enough && value <= remaining) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (value > remaining && value > 0) Text("Сумма больше остатка цели.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            if (!enough && value > 0) Text("На выбранном счёте недостаточно средств.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun ReminderDialog(close: () -> Unit, save: (Reminder) -> Unit) {
    var n by remember { mutableStateOf("") }
    var d by remember { mutableStateOf("") }
    var rep by remember { mutableStateOf("Один раз") }

    VipModalDialog(
        title = "Новое напоминание",
        subtitle = "Запланируйте платёж или задачу",
        iconVector = Icons.Rounded.NotificationsActive,
        onDismiss = close,
        footer = {
            TextButton(onClick = close, modifier = Modifier.weight(1f)) { Text("Отмена", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { save(Reminder(title = n.trim(), date = d.trim(), repeat = rep)) },
                enabled = n.isNotBlank() && d.isNotBlank(),
                modifier = Modifier.weight(1.4f),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
        }
    ) {
        DialogGroup("Детали напоминания") {
            DialogField("Что напомнить", "Например: Оплата интернета, Аренда", n, { n = it })
            DialogField("Дата", "Формат: дд.мм.гггг", d, { d = it })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Один раз", "Еженедельно", "Ежемесячно")) { x ->
                    FilterChip(rep == x, { rep = x }, label = { Text(x) })
                }
            }
        }
    }
}
