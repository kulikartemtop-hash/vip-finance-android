package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.util.Locale

@Composable
internal fun Accounts(
    items: List<Account>, transactions: List<Transaction>, c: String, auto: Boolean, r: Map<String, Double>,
    add: () -> Unit, edit: (Account) -> Unit, remove: (Account) -> Unit, select: (String) -> Unit,
    toggle: (String) -> Unit, transfer: (Account) -> Unit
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
    }.let { list -> when (sortBy) {
        "Баланс ↓" -> list.sortedByDescending { conv(it.balance, it.currency, c, auto, r) }
        "Баланс ↑" -> list.sortedBy { conv(it.balance, it.currency, c, auto, r) }
        else -> list.sortedBy { it.name.lowercase(Locale.getDefault()) }
    } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Счета и карты", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("${visible.size} активных • ${items.count { it.hidden }} скрытых", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FilledTonalButton(onClick = add) { Text("+ Добавить") }
            }
        }
        item {
            Card(shape = RoundedCornerShape(26.dp), elevation = CardDefaults.cardElevation(5.dp)) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Общий доступный баланс", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(total, c), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(11.dp)) { Text("Счета", style = MaterialTheme.typography.labelMedium); Text(accountCount.toString(), fontWeight = FontWeight.Bold) }
                        }
                        Surface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                            Column(Modifier.padding(11.dp)) { Text("Карты", style = MaterialTheme.typography.labelMedium); Text(cardCount.toString(), fontWeight = FontWeight.Bold) }
                        }
                    }
                    Text("Скрытые объекты не входят в общий баланс. Нажмите «Изменить», чтобы поправить баланс, валюту или оформление.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Поиск счёта или карты") }, leadingIcon = { Text("⌕") }, trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Очистить") } })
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
                Text("${shown.size} объектов", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("Название", "Баланс ↓", "Баланс ↑").forEach { sort ->
                        if (sortBy == sort) {
                            Text(sort, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(6.dp))
                        } else {
                            TextButton(onClick = { sortBy = sort }, contentPadding = PaddingValues(horizontal = 5.dp, vertical = 0.dp)) { Text(sort, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }
        if (shown.isEmpty()) item {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (items.isEmpty()) "Счетов пока нет" else "Ничего не найдено", fontWeight = FontWeight.SemiBold)
                    Text(if (items.isEmpty()) "Добавьте счёт, банковскую карту или наличные." else "Измените поиск или фильтр.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (items.isEmpty()) Button(onClick = add) { Text("Добавить первый счёт") }
                }
            }
        }
        items(shown, key = { it.name }) { account ->
            val converted = conv(account.balance, account.currency, c, auto, r)
            val usedByTransactions = transactions.any { it.accountName == account.name || it.toAccountName == account.name }
            ElevatedCard(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.elevatedCardElevation(3.dp), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().clickable { select(account.name) }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(50.dp).clip(RoundedCornerShape(16.dp)).background(uiColor(account.iconColor)), contentAlignment = Alignment.Center) {
                                Text(iconText(account.icon), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(account.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                Text(account.type + " • " + account.currency + if (account.hidden) " • Скрыт" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(money(account.balance, account.currency), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = if (account.balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                            if (account.currency != c && auto) Text("≈ " + money(converted, c), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { edit(account) }, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("Изменить") }
                        TextButton(onClick = { transfer(account) }, enabled = items.count { it.name != account.name } > 0, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("Перевод") }
                        TextButton(onClick = { toggle(account.name) }, contentPadding = PaddingValues(horizontal = 7.dp)) { Text(if (account.hidden) "Показать" else "Скрыть") }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { remove(account) }, enabled = !usedByTransactions, contentPadding = PaddingValues(horizontal = 7.dp)) { Text("Удалить") }
                    }
                    if (usedByTransactions) Text("Есть связанные операции — удалить нельзя, но можно скрыть.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            OutlinedButton(onClick = add, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Text("+ Создать ещё один счёт или карту")
            }
        }
    }
}
