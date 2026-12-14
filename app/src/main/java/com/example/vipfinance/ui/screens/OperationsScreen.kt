package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.dp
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
    repeat: (Transaction) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var filtersOpen by remember { mutableStateOf(false) }
    var viewingReceiptPath by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        VipCard(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VipSectionHeader(
                    eyebrow = "История движения",
                    title = "Операции",
                    subtitle = "${ts.size} записей • свайп влево — удалить, вправо — повторить",
                    action = {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            FilterChip(filtersOpen, { filtersOpen = !filtersOpen }, label = { Text(if (filtersOpen) "Скрыть" else "Фильтры") })
                            Button(onClick = add, shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = "Добавить", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("Доходы", money(ts.filter { it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) }, c), MaterialTheme.colorScheme.tertiary, Modifier.weight(1f))
                    MetricCard("Расходы", money(ts.filter { !it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) }, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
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
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 124.dp)
        ) {
            val ordered = if (newest) ts.sortedByDescending { it.timestamp } else ts.sortedBy { it.timestamp }
            if (ordered.isEmpty()) {
                item {
                    val filteredOut = search.isNotBlank() || tagSearch.isNotBlank() || typeFilter != "Все" || categoryFilter != "Все" || filter != null || fromDate.isNotBlank() || toDate.isNotBlank()
                    PremiumEmptyState(
                        title = if (filteredOut) "Ничего не найдено" else "Операций пока нет",
                        description = if (filteredOut) "Измените параметры фильтра или сбросьте их." else "Добавьте первую операцию — доход или расход.",
                        actionLabel = if (filteredOut) "Сбросить фильтры" else "Добавить операцию",
                        onAction = if (filteredOut) ({
                            setSearch(""); setTagSearch(""); setTypeFilter("Все"); setCategoryFilter("Все"); setFilter(null); setFromDate(""); setToDate("")
                        }) else add,
                        iconVector = Icons.Rounded.ReceiptLong
                    )
                }
            }
            itemsIndexed(ordered, key = { _, item -> item.id }) { index, t ->
                val day = SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(t.timestamp))
                val previousDay = ordered.getOrNull(index - 1)?.let { SimpleDateFormat("dd MMMM yyyy", Locale.getDefault()).format(Date(it.timestamp)) }
                val transfer = t.operationType == "transfer"
                val amountColor = if (transfer) MaterialTheme.colorScheme.secondary else if (t.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error

                val dismissState = rememberSwipeToDismissBoxState(
                    confirmValueChange = { value ->
                        when (value) {
                            SwipeToDismissBoxValue.EndToStart -> {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                remove(t)
                                true
                            }
                            SwipeToDismissBoxValue.StartToEnd -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                repeat(t)
                                false
                            }
                            SwipeToDismissBoxValue.Settled -> false
                        }
                    }
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (index == 0 || day != previousDay) {
                        Text(
                            day.replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                        )
                    }

                    SwipeToDismissBox(
                        state = dismissState,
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
                        VipCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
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
                                            if (transfer) "${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (t.tags.isNotBlank()) Text("# ${t.tags}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(t.timestamp)) + if (t.repeat != "Не повторять") " • ↻ ${t.repeat}" else "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        (if (transfer) "⇄ " else if (t.income) "+ " else "− ") + money(conv(t.amount, t.currency, c, auto, r), c),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = amountColor,
                                        style = MaterialTheme.typography.titleMedium
                                    )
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
                                    if (!transfer) TextButton(onClick = { edit(t) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Изменить", style = MaterialTheme.typography.labelMedium) }
                                    TextButton(onClick = { repeat(t) }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text("Повторить", style = MaterialTheme.typography.labelMedium) }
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
