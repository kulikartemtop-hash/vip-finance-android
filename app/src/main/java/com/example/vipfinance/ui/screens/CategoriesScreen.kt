package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.util.Locale

private data class CategoryStatRow(
    val category: Category,
    val totalAmount: Double,
    val txCount: Int
)

@Composable
internal fun Categories(
    items: List<Category>,
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    add: (String) -> Unit,
    edit: (Category) -> Unit,
    remove: (Category) -> Unit,
    onQuickAdd: (Category) -> Unit
) {
    var selectedKind by remember { mutableStateOf("expense") }
    var query by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf("Сумма") }
    var pendingDelete by remember { mutableStateOf<Category?>(null) }

    val relevantTx = remember(transactions, selectedKind) {
        val isIncome = selectedKind == "income"
        transactions.filter { it.operationType != "transfer" && it.income == isIncome }
    }

    val allKindStats = remember(items, relevantTx, selectedKind, currency, auto, rates) {
        items.filter { it.kind == selectedKind }.map { cat ->
            val matched = relevantTx.filter { it.category.equals(cat.name, ignoreCase = true) }
            val sum = matched.sumOf { conv(it.amount, it.currency, currency, auto, rates) }
            CategoryStatRow(cat, sum, matched.size)
        }
    }

    val grandTotal = remember(allKindStats) { allKindStats.sumOf { it.totalAmount } }
    val maxCategorySum = remember(allKindStats) { (allKindStats.maxOfOrNull { it.totalAmount } ?: 1.0).coerceAtLeast(1.0) }

    val visibleItems = remember(allKindStats, query, sortBy) {
        allKindStats
            .filter { categoryMatchesQuery(it.category, query) }
            .let { list ->
                when (sortBy) {
                    "Сумма" -> list.sortedWith(compareByDescending<CategoryStatRow> { it.totalAmount }.thenBy { it.category.name.lowercase(Locale.getDefault()) })
                    "Частые" -> list.sortedWith(compareByDescending<CategoryStatRow> { it.txCount }.thenByDescending { it.totalAmount })
                    else -> list.sortedBy { it.category.name.lowercase(Locale.getDefault()) }
                }
            }
    }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Luxury Summary Header Card
        VipCard(
            modifier = Modifier.fillMaxWidth(),
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f),
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                VipSectionHeader(
                    eyebrow = "Каталог и статистика",
                    title = "Категории",
                    subtitle = "${allKindStats.size} в разделе • ${allKindStats.count { it.txCount > 0 }} с операциями",
                    action = {
                        Button(onClick = { add(selectedKind) }, shape = RoundedCornerShape(14.dp)) {
                            Text("+ Новая", fontWeight = FontWeight.Bold)
                        }
                    }
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard(
                        title = if (selectedKind == "income") "Всего доходов" else "Всего расходов",
                        value = money(grandTotal, currency),
                        accent = if (selectedKind == "income") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1.3f)
                    )
                    MetricCard(
                        title = "Операций",
                        value = relevantTx.size.toString(),
                        accent = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(0.7f)
                    )
                }
            }
        }

        // Animated Segmented Tab Switcher
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
        ) {
            Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                listOf("expense" to "↘ Расходы (${items.count { it.kind == "expense" }})", "income" to "↗ Доходы (${items.count { it.kind == "income" }})").forEach { (kind, label) ->
                    val active = selectedKind == kind
                    val bg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                        label = "catTabBg"
                    )
                    val fg by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "catTabFg"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(bg)
                            .clickable { selectedKind = kind; query = "" }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = fg, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Search + Sort
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            label = { Text("Умный поиск категории") },
            placeholder = { Text("Например: бензин, кофе, еда, зарплата…") },
            leadingIcon = { Text("⌕", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) },
            trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Сброс") } }
        )

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("${visibleItems.size} из ${allKindStats.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Сумма", "Частые", "А–Я").forEach { s ->
                    FilterChip(
                        selected = sortBy == s,
                        onClick = { sortBy = s },
                        label = { Text(s, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        if (visibleItems.isEmpty()) {
            PremiumEmptyState(
                title = if (allKindStats.isEmpty()) "Категорий пока нет" else "Ничего не найдено",
                description = if (allKindStats.isEmpty()) "Создайте первую категорию со своей иконкой и цветом." else "Попробуйте другое ключевое слово.",
                actionLabel = if (allKindStats.isEmpty()) "Создать категорию" else null,
                onAction = if (allKindStats.isEmpty()) ({ add(selectedKind) }) else null,
                symbol = "◈"
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(visibleItems, key = { "${it.category.kind}:${it.category.id}" }) { row ->
                    val c0 = row.category
                    val share = if (grandTotal > 0.0) (row.totalAmount / grandTotal * 100.0).toInt() else 0
                    val barRatio = if (row.totalAmount > 0.0) (row.totalAmount / maxCategorySum).toFloat() else 0f
                    val accent = uiColor(c0.color)

                    VipCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        borderColor = accent.copy(alpha = 0.25f)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                VipIconBadge(icon = c0.icon, colorHex = c0.color, size = 48.dp, cornerRadius = 15.dp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(c0.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                    Text(
                                        if (row.txCount > 0) "${row.txCount} оп. • $share% раздела"
                                        else if (c0.kind == "income") "Источник дохода • нет операций"
                                        else "Статья расхода • нет операций",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        money(row.totalAmount, currency),
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (row.totalAmount > 0) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Surface(
                                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onQuickAdd(c0) },
                                        shape = RoundedCornerShape(10.dp),
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            "+ Операция",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            color = accent,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            if (row.totalAmount > 0.0) {
                                VipAnimatedProgressBar(progress = barRatio, color = accent, height = 6.dp)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                TextButton(onClick = { edit(c0) }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
                                    Text("Изменить", style = MaterialTheme.typography.labelMedium)
                                }
                                TextButton(onClick = { pendingDelete = c0 }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
                                    Text("Удалить", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { cat ->
        VipModalDialog(
            title = "Удалить категорию?",
            subtitle = "«${cat.name}» будет удалена из списка категорий",
            symbol = "🗑",
            accentColor = MaterialTheme.colorScheme.error,
            onDismiss = { pendingDelete = null },
            footer = {
                TextButton(onClick = { pendingDelete = null }, modifier = Modifier.weight(1f)) { Text("Отмена") }
                Button(
                    onClick = { remove(cat); pendingDelete = null },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Удалить", fontWeight = FontWeight.Bold) }
            }
        ) {
            Text(
                "Существующие операции с этой категорией сохранятся в истории, но сама категория исчезнет из быстрого выбора.",
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
