package com.example.vipfinance.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.vipfinance.*
import com.example.vipfinance.ui.theme.LocalVipFinish
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PriceHistoryPanel(receipts: List<PriceObservation>, hideBalances: Boolean) {
    val finish = LocalVipFinish.current
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<PriceKey?>(null) }
    var limit by remember { mutableIntStateOf(20) }
    var historyLimit by remember { mutableIntStateOf(15) }
    val history = remember(receipts) { itemPriceHistory(receipts) }
    val filtered = remember(query, history) { history.filter { priceTextKey(it.displayName).contains(priceTextKey(query)) } }
    val item = filtered.firstOrNull { it.key == selected }
    val fmt = remember { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()) }
    fun date(t: Long) = fmt.format(Date(t))
    fun price(value: Double, key: PriceKey) = if (hideBalances) "••••" else "${money(value, key.currency)}/${key.unit}"
    fun pct(value: Double) = if (hideBalances) "••••" else String.format(Locale.getDefault(), "%+.1f%%", value)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = finish.shellMid, contentColor = finish.text),
        border = BorderStroke(1.dp, finish.accent.copy(alpha = .35f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("История цен товаров", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = finish.accent)
            Text("Фактические цены по сохранённым позициям чеков", style = MaterialTheme.typography.bodyMedium)
            if (history.isEmpty()) Text("Добавьте чеки с названием магазина, товарами и количеством. Неизвестные единицы и валюты не сравниваются.")
            else Text("Товаров и единиц сравнения: ${history.size}")
            if (history.isNotEmpty()) {
                OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (expanded) "Свернуть историю цен" else "Открыть историю цен")
                }
                if (expanded) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it; selected = null; limit = 20 },
                        label = { Text("Поиск товара") }, singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                    if (filtered.isEmpty()) Text("Товары не найдены")
                    filtered.take(limit).forEach { h ->
                        OutlinedButton(
                            onClick = { selected = h.key; historyLimit = 15 },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${h.displayName} · ${h.key.unit} · ${h.key.currency}")
                        }
                    }
                    if (filtered.size > limit) TextButton(onClick = { limit += 20 }) { Text("Ещё товары") }
                    if (item != null) {
                        HorizontalDivider(color = finish.accent.copy(alpha = .25f))
                        Text(item.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Сравнение: за 1 ${item.key.unit} · ${item.key.currency}")
                        Text("Последние цены по магазинам", fontWeight = FontWeight.SemiBold)
                        (if (hideBalances) item.stores.sortedBy { it.latest.merchant } else item.stores).forEach { store ->
                            val current = store.latest
                            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${current.merchant} · ${date(current.timestamp)}", fontWeight = FontWeight.Medium)
                                Text(price(current.price, item.key), color = finish.accent)
                                store.previous?.let { prev ->
                                    Text("Изменение с ${date(prev.timestamp)}: ${store.changePercent?.let { pct(it) } ?: "Недоступно"}")
                                } ?: Text("Нет предыдущей цены в этом магазине")
                            }
                        }
                        val cheaper = item.cheapest
                        if (!hideBalances && item.stores.size > 1 && cheaper != null) {
                            Text("Ниже всего в последних чеках: ${cheaper.latest.merchant}", fontWeight = FontWeight.SemiBold)
                            item.observedDifference?.let {
                                Text("Разница с самой высокой сохранённой ценой: ${price(it, item.key)}")
                            }
                            Text("Сравниваются только последние сохранённые цены, не текущие предложения магазинов.", style = MaterialTheme.typography.bodySmall)
                        }
                        Text("История наблюдений", fontWeight = FontWeight.SemiBold)
                        item.evidence.take(historyLimit).forEach { e ->
                            Text("${date(e.timestamp)} · ${e.merchant} · ${price(e.price, item.key)}")
                        }
                        if (item.evidence.size > historyLimit) TextButton(onClick = { historyLimit += 15 }) { Text("Ещё наблюдения") }
                        Text("Изменение цены товара не является общей инфляцией. Акции, объём упаковки и даты покупок могут отличаться.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
