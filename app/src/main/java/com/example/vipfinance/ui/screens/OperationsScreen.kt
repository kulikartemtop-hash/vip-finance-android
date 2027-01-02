package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun Operations(
    ts: List<Transaction>,
    accounts: List<Account>,
    filter: String?,
    setFilter: (String?) -> Unit,
    add: () -> Unit,
    remove: (Transaction) -> Unit,
    edit: (Transaction) -> Unit,
    c: String,
    auto: Boolean,
    r: Map<String, Double>,
    search: String,
    setSearch: (String) -> Unit,
    tagSearch: String,
    setTagSearch: (String) -> Unit,
    newest: Boolean,
    setNewest: (Boolean) -> Unit,
    typeFilter: String,
    setTypeFilter: (String) -> Unit,
    categoryFilter: String,
    setCategoryFilter: (String) -> Unit,
    fromDate: String,
    setFromDate: (String) -> Unit,
    toDate: String,
    setToDate: (String) -> Unit,
    categories: List<String>,
    repeat: (Transaction) -> Unit,
    compact: Boolean,
    setCompact: (Boolean) -> Unit,
    hideBalances: Boolean,
    drilldownCaption: String? = null,
    onClearDrilldown: () -> Unit = {},
    onBackToChart: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var filtersOpen by remember { mutableStateOf(false) }
    var viewingReceiptPath by remember { mutableStateOf<String?>(null) }
    val incomeTotal = remember(ts, c, auto, r) { ts.filter { it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) } }
    val expenseTotal = remember(ts, c, auto, r) { ts.filter { !it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) } }
    val incomeText = historyAmount(incomeTotal, c, "", hideBalances)
    val expenseText = historyAmount(expenseTotal, c, "", hideBalances)
    val ordered = remember(ts, newest) { if (newest) ts.sortedByDescending { it.timestamp } else ts.sortedBy { it.timestamp } }
    val locale = Locale.getDefault()
    val zone = java.util.TimeZone.getDefault()

    Column(Modifier.fillMaxSize().animateContentSize(), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
        if (drilldownCaption != null) {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("ИЗ ГРАФИКА", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelSmall)
                    Text(if (hideBalances) "Выборка скрыта" else drilldownCaption, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onBackToChart, modifier = Modifier.weight(1f)) { Text("Назад к графику") }
                        TextButton(onClick = onClearDrilldown, modifier = Modifier.weight(1f)) { Text("Очистить выборку") }
                    }
                }
            }
        }
        VipCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(if (compact) 10.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 12.dp)) {
                val historyActions: @Composable () -> Unit = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(filtersOpen, { filtersOpen = !filtersOpen }, label = { Text(if (filtersOpen) "Скрыть" else "Фильтры") })
                        Button(onClick = add, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = "Добавить", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    if (maxWidth < 320.dp) {
                        // On small displays a horizontal header squeezes the title
                        // into one or two letters per line and leaves no usable list.
                        // Stack controls and keep the count short so history remains visible.
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("ИСТОРИЯ ДВИЖЕНИЯ", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Операции", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${ts.size} записей", style = MaterialTheme.typography.bodySmall, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            historyActions()
                        }
                    } else {
                        VipSectionHeader(
                            eyebrow = "История движения",
                            title = "Операции",
                            subtitle = if (compact) "${ts.size} записей" else "${ts.size} записей • свайп влево — удалить, вправо — повторить",
                            action = historyActions
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (compact) {
                        CompactTotal("Доходы", incomeText, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        CompactTotal("Расходы", expenseText, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    } else {
                        MetricCard("Доходы", incomeText, MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                        MetricCard("Расходы", expenseText, MaterialTheme.colorScheme.error, Modifier.weight(1f))
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip(!compact, { setCompact(false) }, label = { Text("Обычный") })
                    FilterChip(compact, { setCompact(true) }, label = { Text("Компактный") })
                }
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            listOf("Все", "Доход", "Расход", "Перевод").forEach { kind ->
                FilterChip(selected = typeFilter == kind, onClick = { setTypeFilter(kind) }, label = { Text(kind) })
            }
        }

        if (filtersOpen) {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 340.dp).padding(14.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(search, setSearch, label = { Text("Поиск операций") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(tagSearch, setTagSearch, label = { Text("Поиск по тегу") }, placeholder = { Text("например: Авто") }, singleLine = true, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
                    Text("Счёт", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        FilterChip(filter == null, { setFilter(null) }, label = { Text("Все") })
                        accounts.forEach { a -> FilterChip(filter == a.name, { setFilter(a.name) }, label = { Text(a.name) }) }
                    }
                    Text("Категория", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        FilterChip(categoryFilter == "Все", { setCategoryFilter("Все") }, label = { Text("Все") })
                        categories.distinct().forEach { v -> FilterChip(categoryFilter == v, { setCategoryFilter(v) }, label = { Text(v) }) }
                    }
                    Text("Период", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(fromDate, setFromDate, label = { Text("С даты") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp))
                        OutlinedTextField(toDate, setToDate, label = { Text("По дату") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.weight(1f), singleLine = true, shape = RoundedCornerShape(14.dp))
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val today = Calendar.getInstance()
                        val fmt = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
                        FilterChip(fromDate == fmt.format(today.time) && toDate == fmt.format(today.time), { val d = fmt.format(today.time); setFromDate(d); setToDate(d) }, label = { Text("Сегодня") })
                        FilterChip(fromDate == fmt.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }.time), { val start = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }; setFromDate(fmt.format(start.time)); setToDate(fmt.format(today.time)) }, label = { Text("7 дней") })
                        FilterChip(fromDate == fmt.format(Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }.time), { val start = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }; setFromDate(fmt.format(start.time)); setToDate(fmt.format(today.time)) }, label = { Text("Месяц") })
                        TextButton(onClick = { setFromDate(""); setToDate(""); setTagSearch(""); setTypeFilter("Все"); setCategoryFilter("Все"); setFilter(null) }) { Text("Сбросить") }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Сначала новые", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(newest, setNewest)
                    }
                }
            }
        }

        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp),
            contentPadding = PaddingValues(bottom = 124.dp)
        ) {
            if (ordered.isEmpty()) {
                item {
                    val filteredOut = search.isNotBlank() || tagSearch.isNotBlank() || typeFilter != "Все" || categoryFilter != "Все" || filter != null || fromDate.isNotBlank() || toDate.isNotBlank()
                    PremiumEmptyState(
                        title = if (drilldownCaption != null) "Нет операций выборки" else if (filteredOut) "Ничего не найдено" else "Операций пока нет",
                        description = if (drilldownCaption != null) "Операции могли измениться или быть исключены дополнительным фильтром." else if (filteredOut) "Измените параметры фильтра или сбросьте их." else "Добавьте первую операцию — доход или расход.",
                        actionLabel = if (drilldownCaption != null) "Очистить выборку" else if (filteredOut) "Сбросить фильтры" else "Добавить операцию",
                        onAction = if (drilldownCaption != null) onClearDrilldown else if (filteredOut) ({
                            setSearch(""); setTagSearch(""); setTypeFilter("Все"); setCategoryFilter("Все"); setFilter(null); setFromDate(""); setToDate("")
                        }) else add,
                        iconVector = Icons.Rounded.ReceiptLong
                    )
                }
            }
            itemsIndexed(ordered, key = { _, item -> item.id }) { index, t ->
                val previousTimestamp = ordered.getOrNull(index - 1)?.timestamp
                val day = remember(t.timestamp, locale, zone) { SimpleDateFormat("dd MMMM yyyy", locale).apply { timeZone = zone }.format(Date(t.timestamp)) }
                val previousDay = remember(previousTimestamp, locale, zone) {
                    previousTimestamp?.let { SimpleDateFormat("dd MMMM yyyy", locale).apply { timeZone = zone }.format(Date(it)) }
                }
                val timeText = remember(t.timestamp, locale, zone) { SimpleDateFormat("HH:mm", locale).apply { timeZone = zone }.format(Date(t.timestamp)) }
                val transfer = t.operationType == "transfer"
                val amountColor = if (transfer) MaterialTheme.colorScheme.secondary else if (t.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                val amount = remember(t, c, auto, r, hideBalances, locale) {
                    historyAmount(conv(t.amount, t.currency, c, auto, r), c, if (t.reimbursementDebtId != null) "+ " else if (transfer) "⇄ " else if (t.income) "+ " else "− ", hideBalances)
                }
                var expandedCompact by remember(t.id, compact) { mutableStateOf(false) }
                val canRepeat = historyCanRepeat(t)

                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        when (value) {
                            SwipeToDismissBoxValue.EndToStart -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                remove(t)
                                true
                            }
                            SwipeToDismissBoxValue.StartToEnd -> {
                                if (canRepeat) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    repeat(t)
                                }
                                false
                            }
                            SwipeToDismissBoxValue.Settled -> false
                        }
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
                    if (index == 0 || day != previousDay) {
                        Text(
                            day.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = if (compact) 4.dp else 6.dp, start = 4.dp)
                        )
                    }

                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromStartToEnd = canRepeat,
                        backgroundContent = {
                            val dir = dismissState.dismissDirection
                            val bgColor = when (dir) {
                                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.error.copy(alpha = 0.25f)
                                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else -> Color.Transparent
                            }
                            val alignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(bgColor)
                                    .padding(horizontal = 20.dp),
                                contentAlignment = alignment
                            ) {
                                if (dir == SwipeToDismissBoxValue.EndToStart) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("Удалить", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    }
                                } else if (dir == SwipeToDismissBoxValue.StartToEnd) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.Replay, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("Повторить", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    ) {
                        if (compact && !expandedCompact) {
                            CompactOperationRow(
                                t = t,
                                timeText = timeText,
                                amount = amount,
                                amountColor = amountColor,
                                onExpand = { expandedCompact = true },
                                onEdit = { edit(t) },
                                onRepeat = { repeat(t) },
                                onRemove = { remove(t) },
                                onReceipt = { viewingReceiptPath = t.receiptUri }
                            )
                        } else VipCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(amountColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (transfer) Icons.Rounded.SwapHoriz else if (t.income) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                            contentDescription = null,
                                            tint = amountColor,
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(t.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            if (t.reimbursementDebtId != null) "Возврат долга • ${t.accountName}" else if (transfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (t.tags.isNotBlank()) Text("# ${t.tags}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(timeText + if (t.repeat != "Не повторять") " • ↻ ${t.repeat}" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        amount,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = amountColor,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                }
                                if (compact && expandedCompact) {
                                    TextButton(onClick = { expandedCompact = false }, modifier = Modifier.align(Alignment.End)) {
                                        Icon(Icons.Rounded.ExpandLess, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text("Свернуть")
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                                    if (t.receiptUri.isNotBlank()) {
                                        TextButton(onClick = { viewingReceiptPath = t.receiptUri }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) {
                                            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Чек", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (historyCanEdit(t)) TextButton(onClick = { edit(t) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Изменить", style = MaterialTheme.typography.labelMedium) }
                                    if (canRepeat) TextButton(onClick = { repeat(t) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Повторить", style = MaterialTheme.typography.labelMedium) }
                                    TextButton(onClick = { remove(t) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Удалить", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    viewingReceiptPath?.let { path ->
        VipReceiptImageViewerDialog(receiptPath = path, onDismiss = { viewingReceiptPath = null })
    }
}


// A direct goal contribution (zero roundup debit) is edited only through the
// linked goal/ledger flow; its delete action reverses the complete contribution.
private fun historyCanRepeat(t: Transaction): Boolean =
    t.splitTotal == null && t.reimbursementDebtId == null &&
        !(t.roundUpGoalId != null && t.roundUpDebit == 0.0)

private fun historyCanEdit(t: Transaction): Boolean = t.operationType != "transfer" && historyCanRepeat(t)

/** Mask before entering the text tree so accessibility cannot expose the numeric value. */
internal fun historyAmount(value: Double, currency: String, prefix: String, hidden: Boolean): String =
    if (hidden) "••••••" else prefix + money(value, currency)

@Composable
private fun CompactTotal(label: String, amount: String, tint: Color, modifier: Modifier) {
    Column(modifier.padding(horizontal = 4.dp, vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicText(
            amount, Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleMedium.copy(color = tint, fontWeight = FontWeight.Bold),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 17.sp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactOperationRow(
    t: Transaction,
    timeText: String,
    amount: String,
    amountColor: Color,
    onExpand: () -> Unit,
    onEdit: () -> Unit,
    onRepeat: () -> Unit,
    onRemove: () -> Unit,
    onReceipt: () -> Unit
) {
    val transfer = t.operationType == "transfer"
    val haptic = LocalHapticFeedback.current
    var actionsOpen by remember(t.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(13.dp)
    // Details stay one tap away; the compact list omits the per-row button bar.
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            Modifier.weight(1f).heightIn(min = 60.dp)
                .combinedClickable(
                    onClickLabel = "Подробнее",
                    onLongClickLabel = "Действия",
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); actionsOpen = true },
                    onClick = onExpand
                )
                .padding(start = 9.dp, top = 7.dp, bottom = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier.size(32.dp).clip(RoundedCornerShape(10.dp))
                    .background(amountColor.copy(alpha = .16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (transfer) Icons.Rounded.SwapHoriz else if (t.income) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                    contentDescription = null, tint = amountColor, modifier = Modifier.size(17.dp)
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(t.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (t.reimbursementDebtId != null) "Возврат долга • ${t.accountName}" else if (transfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
            Column(Modifier.weight(.85f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                BasicText(
                    amount, Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = amountColor, fontWeight = FontWeight.ExtraBold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    ),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 16.sp)
                )
                Text(timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Box {
            IconButton(onClick = { actionsOpen = true }) {
                Icon(Icons.Rounded.MoreVert, contentDescription = "Действия: ${t.title}")
            }
            DropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                DropdownMenuItem(text = { Text("Подробнее") }, onClick = { actionsOpen = false; onExpand() })
                if (historyCanEdit(t)) DropdownMenuItem(text = { Text("Изменить") }, onClick = { actionsOpen = false; onEdit() })
                if (t.receiptUri.isNotBlank()) DropdownMenuItem(text = { Text("Чек") }, onClick = { actionsOpen = false; onReceipt() })
                if (historyCanRepeat(t)) DropdownMenuItem(text = { Text("Повторить") }, onClick = { actionsOpen = false; onRepeat() })
                DropdownMenuItem(
                    text = { Text("Удалить", color = MaterialTheme.colorScheme.error) },
                    onClick = { actionsOpen = false; onRemove() }
                )
            }
        }
    }
}
