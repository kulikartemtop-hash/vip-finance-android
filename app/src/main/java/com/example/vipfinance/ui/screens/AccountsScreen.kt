package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.util.Locale

@Composable
internal fun Accounts(
    items: List<Account>,
    transactions: List<Transaction>,
    c: String,
    auto: Boolean,
    r: Map<String, Double>,
    add: () -> Unit,
    edit: (Account) -> Unit,
    remove: (Account) -> Unit,
    select: (String) -> Unit,
    toggle: (String) -> Unit,
    transfer: (Account) -> Unit,
    canRemove: (Account) -> Boolean = { account -> transactions.none { it.accountName == account.name || it.toAccountName == account.name } }
) {
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("Все") }
    var sortBy by remember { mutableStateOf("Название") }
    val visible = items.filter { !it.hidden }
    val total = visible.sumOf { conv(it.balance, it.currency, c, auto, r) }
    val accountCount = visible.count { it.type != "Карта" }
    val cardCount = visible.count { it.type == "Карта" }
    val shown = items.filter { account ->
        val matchesQuery = query.isBlank() || account.name.contains(query, true) || account.type.contains(query, true) || account.currency.contains(query, true)
        val matchesType = when (typeFilter) {
            "Счета" -> account.type == "Счёт" && !account.hidden
            "Карты" -> account.type == "Карта" && !account.hidden
            "Наличные" -> account.type == "Наличные" && !account.hidden
            "Скрытые" -> account.hidden
            else -> !account.hidden
        }
        matchesQuery && matchesType
    }.let { list ->
        when (sortBy) {
            "Баланс ↓" -> list.sortedByDescending { conv(it.balance, it.currency, c, auto, r) }
            "Баланс ↑" -> list.sortedBy { conv(it.balance, it.currency, c, auto, r) }
            else -> list.sortedBy { it.name.lowercase(Locale.getDefault()) }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 104.dp)
    ) {
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Портфель счетов",
                        title = "Счета и карты",
                        subtitle = "${visible.size} активных • ${items.count { it.hidden }} скрытых",
                        action = {
                            Button(onClick = add, shape = RoundedCornerShape(14.dp)) {
                                Text("+ Счёт", fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    Text(
                        money(total, c),
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Счета", accountCount.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Карты", cardCount.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                label = { Text("Поиск счёта или карты") },
                leadingIcon = { Text("⌕", color = MaterialTheme.colorScheme.primary) },
                trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Сброс") } }
            )
        }
        item {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Все", "Счета", "Карты", "Наличные", "Скрытые").forEach { type ->
                    FilterChip(selected = typeFilter == type, onClick = { typeFilter = type }, label = { Text(type) })
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Text("${shown.size} объектов", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Название", "Баланс ↓", "Баланс ↑").forEach { sort ->
                        FilterChip(
                            selected = sortBy == sort,
                            onClick = { sortBy = sort },
                            label = { Text(sort, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = if (items.isEmpty()) "Счетов пока нет" else "Ничего не найдено",
                    description = if (items.isEmpty()) "Добавьте счёт, карту или наличные для учёта капитала." else "Измените поисковый запрос или фильтр.",
                    actionLabel = if (items.isEmpty()) "Добавить счёт" else null,
                    onAction = if (items.isEmpty()) add else null,
                    symbol = "💳"
                )
            }
        }
        items(shown, key = { it.name }) { account ->
            val converted = conv(account.balance, account.currency, c, auto, r)
            val usedByTransactions = !canRemove(account)
            val accent = softLuxuryColor(account.iconColor)

            VipCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                borderColor = accent.copy(alpha = 0.35f)
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.15f))))
                    )
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            Modifier.fillMaxWidth().clickable { select(account.name) },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                if (account.type == "Карта" && account.icon == "credit_card") {
                                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp))
                                        .background(Brush.linearGradient(com.example.vipfinance.ui.theme.LocalVipFinish.current.cardStops)),
                                        contentAlignment = Alignment.Center) { CardChip() }
                                } else VipIconBadge(icon = account.icon, colorHex = account.iconColor, size = 48.dp, cornerRadius = 15.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(account.name, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        account.type + " • " + account.currency + if (account.hidden) " • Скрыт" else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    money(account.balance, account.currency),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (account.balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                                if (account.currency != c && auto) {
                                    Text("≈ " + money(converted, c), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { edit(account) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Изменить") }
                            TextButton(onClick = { transfer(account) }, enabled = items.count { it.name != account.name } > 0, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Перевод") }
                            TextButton(onClick = { toggle(account.name) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text(if (account.hidden) "Показать" else "Скрыть") }
                            TextButton(onClick = { remove(account) }, enabled = !usedByTransactions, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                Text("Удалить", color = if (!usedByTransactions) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                            }
                        }
                        if (usedByTransactions) {
                            Text("Есть связанные данные — счёт можно скрыть, но нельзя удалить.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
