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
                            .background(if (active) accent.copy(alpha = 0.25f) else ObsidianTokens.FieldBg)
                            .border(
                                width = if (active) 1.8.dp else 1.dp,
                                color = if (active) ObsidianTokens.Gold else Color.White.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(13.dp)
                            )
                            .clickable { onSelect(key) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            vipIconVector(key),
                            contentDescription = null,
                            tint = if (active) ObsidianTokens.WarmWhite else ObsidianTokens.MutedBeige,
                            modifier = Modifier.size(20.dp)
                        )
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
                                width = if (active) 2.5.dp else 1.dp,
                                color = if (active) ObsidianTokens.WarmWhite else Color.White.copy(alpha = 0.22f),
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
    otherNames: List<String>,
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
    val duplicateName = isDuplicateAccountName(n, otherNames)
    val cardAccent = softLuxuryColor(iconColor)

    VipModalDialog(
        title = if (existing != null) "Настроить счёт" else if (t == "Карта") "Новая карта" else "Новый счёт",
        subtitle = "Персональное оформление, валюта и баланс",
        badge = "КОШЕЛЁК",
        iconVector = vipIconVector(icon),
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = "Сохранить",
                icon = Icons.Rounded.Check,
                enabled = n.isNotBlank() && !duplicateName && balance != null && balance.isFinite(),
                modifier = Modifier.weight(1.4f),
                onClick = { save(Account(n.trim(), balance ?: 0.0, existing?.hidden ?: false, t, c, icon, iconColor)) }
            )
        }
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF131722), Color(0xFF1C2131))))
                .border(1.dp, cardAccent.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                .padding(16.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipIconBadge(icon, iconColor, size = 44.dp, cornerRadius = 14.dp)
                    Column {
                        Text(n.ifBlank { "Название счёта" }, color = ObsidianTokens.WarmWhite, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                        Text("$t • $c", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Text(money(balance ?: 0.0, c), color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            }
        }

        DialogGroup("Основные данные") {
            DialogField("Название", "Например: Тинькофф, Наличные", n, { n = it })
            if (duplicateName) Text("Счёт с таким названием уже существует", color = ObsidianTokens.Coral, style = MaterialTheme.typography.labelSmall)
            DialogField(if (existing == null) "Начальный баланс ($c)" else "Текущий баланс ($c)", "", b, { b = it })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Счёт", "Карта", "Наличные", "Накопления")) { itemType ->
                    ObsidianChip(
                        label = itemType,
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
                        }
                    )
                }
            }
        }

        DialogGroup("Валюта") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(currencies) { x -> ObsidianChip(label = x, selected = c == x, onClick = { c = x }) }
            }
        }

        DialogGroup("Иконка и цвет") {
            VipIconGrid(selectedIcon = icon, accentHex = iconColor, onSelect = { icon = it })
            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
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
        badge = "КАТЕГОРИЯ",
        iconVector = vipIconVector(icon),
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = "Сохранить",
                icon = Icons.Rounded.Check,
                enabled = name.isNotBlank(),
                modifier = Modifier.weight(1.4f),
                onClick = { save(Category(id = existing?.id ?: System.currentTimeMillis(), name = name.trim(), kind = kind, icon = icon, color = color)) }
            )
        }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
            shape = RoundedCornerShape(20.dp),
            color = ObsidianTokens.SurfaceInner,
            border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
        ) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                VipIconBadge(icon = icon, colorHex = color, size = 48.dp, cornerRadius = 15.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(if (name.isBlank()) "Предпросмотр категории" else name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = ObsidianTokens.WarmWhite)
                    Text(if (kind == "income") "Категория дохода" else "Категория расхода", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                }
            }
        }

        DialogGroup("Параметры") {
            DialogField("Название категории", "Например: Кофейни, Фриланс, Спорт", name, { name = it })
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianChip("Расход", selected = kind == "expense", icon = Icons.Rounded.ArrowDownward, accent = ObsidianTokens.Coral, modifier = Modifier.weight(1f), onClick = { kind = "expense" })
                ObsidianChip("Доход", selected = kind == "income", icon = Icons.Rounded.ArrowUpward, accent = ObsidianTokens.Mint, modifier = Modifier.weight(1f), onClick = { kind = "income" })
            }
        }

        DialogGroup("Иконка") { VipIconGrid(selectedIcon = icon, accentHex = color, onSelect = { icon = it }) }
        DialogGroup("Цвет акцента") { VipColorGrid(selectedHex = color, onSelect = { color = it }) }
    }
}

@Composable
internal fun BudgetDialog(
    accounts: List<Account>,
    categories: List<Category>,
    transactions: List<Transaction>,
    c: String,
    auto: Boolean,
    rates: Map<String, Double>,
    editing: Budget?,
    close: () -> Unit,
    save: (Budget) -> Unit
) {
    var n by remember(editing?.id) { mutableStateOf(editing?.name ?: "") }
    var lim by remember(editing?.id) { mutableStateOf(editing?.limit?.toString() ?: "") }
    val expenseCategories = categories.filter { it.kind == "expense" }
    var cat by remember(editing?.id, expenseCategories) {
        mutableStateOf(editing?.category?.takeIf { saved -> expenseCategories.any { it.name == saved } } ?: expenseCategories.firstOrNull()?.name.orEmpty())
    }
    // Existing unedited budgets keep their old category behavior. An edit opts in
    // to smart matching unless the owner has explicitly chosen category mode.
    var matchingMode by remember(editing?.id) {
        mutableStateOf(if (editing?.matchingMode == BUDGET_MATCH_CATEGORY) BUDGET_MATCH_CATEGORY else BUDGET_MATCH_SMART)
    }
    var acc by remember(editing?.id) { mutableStateOf(editing?.accountName ?: "") }
    var per by remember(editing?.id) { mutableStateOf(editing?.period ?: "Месяц") }
    var budgetCurrency by remember(editing?.id) { mutableStateOf(editing?.currency ?: c) }
    var rollover by remember(editing?.id) { mutableStateOf(editing?.rolloverStartMonth?.let { it > 0 } == true) }
    val hasCurrentTransfer = editing?.let { allocationAdjustment(it, System.currentTimeMillis()) != 0.0 } == true
    val parsedLimit = lim.replace(" ", "").replace(",", ".").toDoubleOrNull() ?: 0.0
    val smart = matchingMode == BUDGET_MATCH_SMART
    val validCriteria = if (smart) budgetKeywords(n).isNotEmpty() else expenseCategories.any { it.name == cat }
    val rawDraft = Budget(
        id = editing?.id ?: 0L, name = n.trim(), category = if (smart) "" else cat,
        accountName = acc, limit = parsedLimit, currency = budgetCurrency, period = per, matchingMode = matchingMode
    )
    val draft = configureBudgetAllocation(editing, rawDraft, rollover && per == "Месяц")
    val allocation = budgetAllocation(draft, transactions, auto, rates)
    val compatibleTransfer = !hasCurrentTransfer || (per == editing?.period && budgetCurrency == editing?.currency)
    val matched = remember(n, cat, matchingMode, acc, per, transactions) {
        if (validCriteria) budgetMatchingTransactions(draft, transactions) else emptyList()
    }
    val spent = matched.sumOf { conv(it.amount, it.currency, budgetCurrency, auto, rates) }

    VipModalDialog(
        title = if (editing == null) "Новый бюджет" else "Изменить бюджет",
        subtitle = "Лимит учитывает уже совершённые расходы за выбранный период",
        badge = "БЮДЖЕТ",
        iconVector = Icons.Rounded.PieChart,
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = if (editing == null) "Создать" else "Сохранить",
                icon = Icons.Rounded.Check,
                enabled = n.isNotBlank() && parsedLimit.isFinite() && parsedLimit > 0 && validCriteria && compatibleTransfer && allocation.effective.isFinite() && allocation.effective >= 0,
                modifier = Modifier.weight(1.4f),
                onClick = { save(draft.copy(id = editing?.id ?: System.currentTimeMillis())) }
            )
        }
    ) {
        DialogGroup("Название и лимит") {
            DialogField("Название", "Например: Корм коту или здоровье", n, { n = it })
            DialogField("Лимит ($budgetCurrency)", "", lim, { lim = it })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(currencies) { code -> ObsidianChip(code, selected = budgetCurrency == code, onClick = { budgetCurrency = code }) }
            }
        }
        DialogGroup("Как учитывать расходы") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ObsidianChip("По названию", selected = smart, modifier = Modifier.weight(1f), onClick = { matchingMode = BUDGET_MATCH_SMART })
                ObsidianChip("По категории", selected = !smart, modifier = Modifier.weight(1f), onClick = { matchingMode = BUDGET_MATCH_CATEGORY })
            }
            if (smart) {
                Text("Умный подбор ищет слова из названия в описании, комментариях, тегах и категориях расходов. Учитываются все категории и выбранный счёт.", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.bodySmall)
                if (n.isNotBlank() && !validCriteria) {
                    Text("Уточните название расхода или выберите «По категории».", color = ObsidianTokens.Coral, style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Text("Будут учтены все расходы выбранной категории.", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.bodySmall)
            }
        }
        DialogGroup("Период") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Неделя", "Месяц", "3 месяца", "6 месяцев", "Год")) { value ->
                    ObsidianChip(value, selected = per == value, onClick = { per = value })
                }
            }
        }
        if (per == "Месяц") DialogGroup("Накопительный бюджет") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Переносить остаток на следующий месяц", Modifier.weight(1f), color = ObsidianTokens.WarmWhite)
                Switch(checked = rollover, onCheckedChange = { rollover = it })
            }
            Text("Перенос начинается с текущего месяца. При смене условий подбора накопление начинается заново. Деньги на счетах не меняются.", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.bodySmall)
            if (rollover) Text("Перенос из прошлых месяцев: ${if (allocation.known) money(allocation.carry, budgetCurrency) else "нет курса валют"}", style = MaterialTheme.typography.bodySmall)
            if (allocation.adjustment != 0.0) Text("Перераспределение: ${money(allocation.adjustment, budgetCurrency)}", style = MaterialTheme.typography.bodySmall)
        }
        if (!compatibleTransfer) Text("В этом месяце средства перераспределены. Валюту и период можно изменить в следующем месяце.", color = ObsidianTokens.Coral)
        if (!smart) DialogGroup("Категория расхода") {
            if (expenseCategories.isEmpty()) {
                Text("Сначала добавьте категорию расходов.", color = ObsidianTokens.Coral, style = MaterialTheme.typography.bodySmall)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(expenseCategories) { z ->
                        ObsidianChip(z.name, selected = cat == z.name, icon = vipIconVector(z.icon), onClick = { cat = z.name })
                    }
                }
            }
        }
        DialogGroup("Счёт / карта") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { ObsidianChip("Все счета", selected = acc.isBlank(), onClick = { acc = "" }) }
                items(accounts) { z -> ObsidianChip(z.name, selected = acc == z.name, icon = vipIconVector(z.icon), onClick = { acc = z.name }) }
            }
        }
        DialogGroup("Уже учтено за период") {
            Text("Найдено операций: ${matched.size}", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Уже потрачено", color = ObsidianTokens.WarmWhite, fontWeight = FontWeight.SemiBold)
                Text(money(spent, budgetCurrency), color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
            }
            if (parsedLimit > 0 && parsedLimit.isFinite()) {
                val available = allocation.effective - spent
                Text("Доступный лимит: ${if (allocation.known) money(allocation.effective, budgetCurrency) else "—"}", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelMedium)
                Text(
                    if (!available.isFinite()) "Остаток недоступен" else if (available < 0) "Превышение: ${money(-available, budgetCurrency)}" else "Осталось: ${money(available, budgetCurrency)}",
                    color = if (available < 0) ObsidianTokens.Coral else ObsidianTokens.Mint, style = MaterialTheme.typography.labelMedium
                )
            }
            if (matched.isEmpty()) {
                Text("Совпадающих расходов пока нет. Новые подходящие операции будут считаться автоматически.", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.bodySmall)
            } else {
                matched.take(4).forEach { t ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title.ifBlank { t.category }, color = ObsidianTokens.WarmWhite, style = MaterialTheme.typography.labelMedium)
                            Text(SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(t.timestamp)), color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
                        }
                        Text(money(conv(t.amount, t.currency, budgetCurrency, auto, rates), budgetCurrency), color = ObsidianTokens.Gold, style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (matched.size > 4) Text("И ещё ${matched.size - 4} операций", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
                Text("Операции не дублируются — бюджет только рассчитывает их сумму.", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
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
        badge = "ОБЯЗАТЕЛЬСТВО",
        iconVector = Icons.Rounded.SwapHoriz,
        accentColor = if (mine) MaterialTheme.colorScheme.error else ObsidianTokens.Gold,
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = "Сохранить",
                icon = Icons.Rounded.Check,
                enabled = p.isNotBlank() && amount != null && amount > 0 && (!interest || rateValue >= 0),
                modifier = Modifier.weight(1.4f),
                onClick = { save(Debt(person = p.trim(), amount = amount ?: 0.0, mine = mine, interest = interest, interestRate = rateValue, dueDate = due.trim(), note = note.trim())) }
            )
        }
    ) {
        DialogGroup("Направление и сумма") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ObsidianChip("Я должен", selected = mine, accent = ObsidianTokens.Coral, modifier = Modifier.weight(1f), onClick = { mine = true })
                ObsidianChip("Мне должны", selected = !mine, accent = ObsidianTokens.Mint, modifier = Modifier.weight(1f), onClick = { mine = false })
            }
            DialogField("Человек / организация", "", p, { p = it })
            DialogField("Сумма (RUB)", "", amountText, { amountText = it })
        }
        DialogGroup("Проценты и срок") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Начислять проценты", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, color = ObsidianTokens.WarmWhite)
                Switch(
                    checked = interest,
                    onCheckedChange = { interest = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF1A1304), checkedTrackColor = ObsidianTokens.Gold)
                )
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
        badge = "ПЛАТЁЖ",
        iconVector = Icons.Rounded.Payments,
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton("Погасить", icon = Icons.Rounded.Check, enabled = value > 0, modifier = Modifier.weight(1.4f)) {
                save(debt.copy(paid = newPaid))
            }
        }
    ) {
        DialogGroup("Внесение платежа") {
            Text("Осталось к оплате: ${money((total - debt.paid).coerceAtLeast(0.0), "RUB")}", fontWeight = FontWeight.Bold, color = ObsidianTokens.Gold)
            DialogField("Сумма погашения", "", amount, { amount = it })
            if (value > 0) {
                Text("После операции останется: ${money((total - newPaid).coerceAtLeast(0.0), "RUB")}", color = ObsidianTokens.Mint, fontWeight = FontWeight.SemiBold)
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
        badge = "НАКОПЛЕНИЕ",
        iconVector = Icons.Rounded.Flag,
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = if (initial == null) "Создать" else "Сохранить",
                icon = Icons.Rounded.Check,
                enabled = n.isNotBlank() && value > 0,
                modifier = Modifier.weight(1.4f),
                onClick = { save((initial ?: Goal(name = n, target = 0.0, currency = c)).copy(name = n.trim(), target = value, deadline = d.trim())) }
            )
        }
    ) {
        DialogGroup("Цель и сумма") {
            DialogField("Название цели", "Например: Автомобиль, Отпуск, Подушка", n, { n = it })
            DialogField("Целевая сумма ($c)", "", t, { t = it })
            if (initial != null) {
                Text("Уже накоплено: ${money(initial.saved, initial.currency)}", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Mint)
            }
        }
        DialogGroup("Срок достижения") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(listOf("Без срока" to "", "1 неделя" to "+7", "1 месяц" to "+1m", "3 месяца" to "+3m", "6 месяцев" to "+6m", "1 год" to "+1y")) { (label, key) ->
                    ObsidianChip(label, selected = d == goalDeadlineFromPreset(key), onClick = { d = goalDeadlineFromPreset(key) })
                }
            }
            ObsidianGlassButton(
                text = if (d.isBlank()) "Выбрать точную дату" else "Дата: $d",
                icon = Icons.Rounded.CalendarMonth,
                accent = ObsidianTokens.Gold,
                modifier = Modifier.fillMaxWidth(),
                onClick = { showPicker = true }
            )
            if (d.isNotBlank()) {
                TextButton(onClick = { d = "" }) { Text("Сбросить срок", color = ObsidianTokens.MutedBeige) }
            }
        }
    }

    if (showPicker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = parsedDate)
        VipModalDialog(
            title = "Выбрать точную дату", badge = "КАЛЕНДАРЬ", iconVector = Icons.Rounded.CalendarMonth,
            onDismiss = { showPicker = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = { showPicker = false })
                ObsidianGoldButton("Выбрать", modifier = Modifier.weight(1f), enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let {
                            d = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(it))
                            showPicker = false
                        }
                    })
            }
        ) {
            com.example.vipfinance.ui.theme.VIPFinanceTheme(
                theme = "dark", style = com.example.vipfinance.ui.theme.LocalVipFinish.current.key
            ) {
                DatePicker(
                    state = state, modifier = Modifier.fillMaxWidth(),
                    title = null, showModeToggle = true,
                    colors = DatePickerDefaults.colors(containerColor = Color.Transparent)
                )
            }
        }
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
    val factor = source?.let { rateFactor(goal.currency, it.currency, rates) }
    val debit = factor?.let { value * it } ?: Double.POSITIVE_INFINITY
    val enough = source != null && debit.isFinite() && debit > 0.0 && debit <= source.balance + 0.000001
    val newSaved = goal.saved + value

    VipModalDialog(
        title = "Пополнить цель",
        subtitle = goal.name,
        badge = "ПОПОЛНЕНИЕ",
        iconVector = Icons.Rounded.Savings,
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = "Пополнить",
                icon = Icons.Rounded.Check,
                enabled = source != null && value > 0 && value <= remaining && enough,
                modifier = Modifier.weight(1.4f),
                onClick = { source?.let { save(goal.copy(saved = newSaved), it, debit) } }
            )
        }
    ) {
        DialogGroup("Счёт списания") {
            Text("Накоплено: ${money(goal.saved, goal.currency)} • Осталось: ${money(remaining, goal.currency)}", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                items(accounts.filter { !it.hidden }) { a ->
                    ObsidianChip(a.name, selected = accountName == a.name, icon = vipIconVector(a.icon), onClick = { accountName = a.name })
                }
            }
            source?.let { Text("Доступно: ${money(it.balance, it.currency)}", style = MaterialTheme.typography.labelMedium, color = ObsidianTokens.Gold) }
        }
        DialogGroup("Сумма пополнения") {
            DialogField("Сколько добавить (${goal.currency})", "", amount, { amount = it })
            if (value > 0) {
                Text(
                    "После пополнения: ${money(newSaved, goal.currency)} • списание: ${money(debit, source?.currency ?: goal.currency)}",
                    color = if (enough && value <= remaining) ObsidianTokens.Mint else ObsidianTokens.Coral,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (value > remaining && value > 0) Text("Сумма больше остатка цели.", color = ObsidianTokens.Coral, style = MaterialTheme.typography.bodySmall)
            if (factor == null && source != null) Text("Нет актуального курса для пополнения между валютами.", color = ObsidianTokens.Coral, style = MaterialTheme.typography.bodySmall)
            else if (!enough && value > 0) Text("На выбранном счёте недостаточно средств.", color = ObsidianTokens.Coral, style = MaterialTheme.typography.bodySmall)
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
        badge = "НАПОМИНАНИЕ",
        iconVector = Icons.Rounded.NotificationsActive,
        onDismiss = close,
        footer = {
            ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
            ObsidianGoldButton(
                text = "Сохранить",
                icon = Icons.Rounded.Check,
                enabled = n.isNotBlank() && d.isNotBlank(),
                modifier = Modifier.weight(1.4f),
                onClick = { save(Reminder(title = n.trim(), date = d.trim(), repeat = rep)) }
            )
        }
    ) {
        DialogGroup("Детали напоминания") {
            DialogField("Что напомнить", "Например: Оплата интернета, Аренда", n, { n = it })
            DialogField("Дата", "Формат: дд.мм.гггг", d, { d = it })
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("Один раз", "Еженедельно", "Ежемесячно")) { x ->
                    ObsidianChip(x, selected = rep == x, onClick = { rep = x })
                }
            }
        }
    }
}


