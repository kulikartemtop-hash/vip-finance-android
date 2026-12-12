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
internal fun Categories(
    items: List<Category>,
    add: (String) -> Unit,
    edit: (Category) -> Unit,
    remove: (Category) -> Unit
) {
    var selectedKind by remember { mutableStateOf("expense") }
    var query by remember { mutableStateOf("") }
    val allKindItems = items.filter { it.kind == selectedKind }
    val visibleItems = allKindItems.filter { categoryMatchesQuery(it, query) }
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Категории", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Найдите нужную за пару секунд", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(onClick = { add(selectedKind) }) { Text("+ Добавить") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = selectedKind == "expense", onClick = { selectedKind = "expense"; query = "" }, label = { Text("Расходы (" + items.count { it.kind == "expense" } + ")") }, modifier = Modifier.weight(1f))
            FilterChip(selected = selectedKind == "income", onClick = { selectedKind = "income"; query = "" }, label = { Text("Доходы (" + items.count { it.kind == "income" } + ")") }, modifier = Modifier.weight(1f))
        }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            label = { Text("Поиск категории") },
            placeholder = { Text("Например: бензин, еда, зарплата…") },
            leadingIcon = { Text("⌕", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary) },
            trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Очистить") } }
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(if (query.isBlank()) "Все категории" else "Результаты поиска", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("${visibleItems.size} из ${allKindItems.size}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (visibleItems.isEmpty()) {
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (allKindItems.isEmpty()) "Категорий пока нет" else "Ничего не найдено", fontWeight = FontWeight.SemiBold)
                    Text(if (allKindItems.isEmpty()) "Добавьте первую категорию." else "Попробуйте другое слово или часть названия.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (allKindItems.isEmpty()) Button(onClick = { add(selectedKind) }) { Text("Добавить категорию") }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                itemsIndexed(visibleItems, key = { _, c0 -> "${c0.kind}:${c0.id}" }) { _, c0 ->
                    ElevatedCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(19.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(46.dp).clip(RoundedCornerShape(15.dp)).background(uiColor(c0.color)), contentAlignment = Alignment.Center) {
                                Text(iconText(c0.icon), color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(c0.name, fontWeight = FontWeight.SemiBold)
                                Text(if (c0.kind == "income") "Источник дохода" else "Статья расхода", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { edit(c0) }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Изменить") }
                            TextButton(onClick = { remove(c0) }, contentPadding = PaddingValues(horizontal = 6.dp)) { Text("Удалить") }
                        }
                    }
                }
            }
        }
    }
}
