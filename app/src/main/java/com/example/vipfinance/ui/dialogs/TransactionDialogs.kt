package com.example.vipfinance.ui.dialogs

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun TransactionDialog(
    accounts: List<Account>,
    categories: List<Category>,
    defaultIncome: Boolean,
    source: Transaction?,
    close: () -> Unit,
    save: (Transaction) -> Unit
) {
    var n by remember { mutableStateOf(source?.title ?: "") }
    var a by remember { mutableStateOf(source?.amount?.toString() ?: "") }
    var type by remember { mutableStateOf(source?.operationType ?: if (defaultIncome) "income" else "expense") }
    var cat by remember { mutableStateOf(source?.category ?: categories.firstOrNull { it.kind == if (defaultIncome) "income" else "expense" }?.name.orEmpty()) }
    var acc by remember { mutableStateOf(source?.accountName ?: accounts.firstOrNull()?.name.orEmpty()) }
    var toAcc by remember { mutableStateOf(source?.toAccountName ?: accounts.firstOrNull { it.name != acc }?.name.orEmpty()) }
    var note by remember { mutableStateOf(source?.note ?: "") }
    var rep by remember { mutableStateOf(source?.repeat ?: "Не повторять") }
    var tags by remember { mutableStateOf(source?.tags ?: "") }
    var categoryPickerOpen by remember { mutableStateOf(false) }
    var dateText by remember {
        mutableStateOf(
            source?.timestamp?.let { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date(it)) }
                ?: SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())
        )
    }
    val cc = accounts.firstOrNull { it.name == acc }?.currency ?: "RUB"
    val v = a.replace(',', '.').toDoubleOrNull()
    val parsedDate = runCatching { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).apply { isLenient = false }.parse(dateText)?.time }.getOrNull()
    val parsed = parsedDate ?: System.currentTimeMillis()
    val other = accounts.filter { it.name != acc }
    val availableCategories = categories.filter { it.kind == if (type == "income") "income" else "expense" }
    val title = if (type == "transfer") "Новый перевод" else if (type == "income") "Новый доход" else "Новый расход"
    val amountPreview = v?.let { money(it, cc) } ?: "0,00 $cc"

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 790.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 14.dp
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(13.dp)
            ) {
                item {
                    Box(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        if (type == "income") Color(0xFF00897B) else if (type == "transfer") MaterialTheme.colorScheme.primary else Color(0xFF8E24AA),
                                        MaterialTheme.colorScheme.primary
                                    )
                                ),
                                RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                            )
                            .padding(horizontal = 22.dp, vertical = 20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text(
                                if (type == "income") "Добавьте поступление и оно сразу попадёт в баланс"
                                else if (type == "transfer") "Перемещение средств между счетами"
                                else "Зафиксируйте расход и сохраните его в истории",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                            )
                            Spacer(Modifier.height(5.dp))
                            Text(
                                amountPreview,
                                style = MaterialTheme.typography.displaySmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
                item {
                    DialogField(
                        label = "Описание",
                        supporting = "Например: продукты, бензин, зарплата",
                        value = n,
                        onValueChange = { n = it }
                    )
                }
                item {
                    DialogField(
                        label = "Сумма $cc",
                        supporting = "Введите сумму операции",
                        value = a,
                        onValueChange = { a = it }
                    )
                }
                item {
                    DialogGroup("Тип операции") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("expense" to "Расход", "income" to "Доход", "transfer" to "Перевод").forEach { (vType, label) ->
                                FilterChip(
                                    selected = type == vType,
                                    onClick = {
                                        type = vType
                                        if (vType != "transfer" && categories.none { it.name == cat && it.kind == vType }) {
                                            cat = categories.firstOrNull { it.kind == vType }?.name.orEmpty()
                                        }
                                    },
                                    label = { Text(label, fontWeight = FontWeight.SemiBold) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
                item {
                    DialogGroup("Счёт / карта") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                            items(accounts) { x ->
                                FilterChip(
                                    selected = acc == x.name,
                                    onClick = { acc = x.name },
                                    label = { Text(iconText(x.icon) + "  " + x.name) }
                                )
                            }
                        }
                    }
                }
                if (type == "transfer") {
                    item {
                        DialogGroup("Куда перевести") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                                items(other) { x ->
                                    FilterChip(
                                        selected = toAcc == x.name,
                                        onClick = { toAcc = x.name },
                                        label = { Text(iconText(x.icon) + "  " + x.name) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        DialogGroup("Категория") {
                            val selectedCategory = availableCategories.firstOrNull { it.name == cat }
                            if (selectedCategory != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = uiColor(selectedCategory.color).copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, uiColor(selectedCategory.color).copy(alpha = 0.45f))
                                ) {
                                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(uiColor(selectedCategory.color)), contentAlignment = Alignment.Center) {
                                            Text(iconText(selectedCategory.icon), color = Color.White, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text("Выбрано", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            Text(selectedCategory.name, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                Text("Своя категория: $cat", style = MaterialTheme.typography.bodyMedium)
                            }
                            Button(onClick = { categoryPickerOpen = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("⌕  Найти категорию из списка (${availableCategories.size})")
                            }
                            DialogField(
                                label = "Название категории",
                                supporting = "Можно также ввести своё название",
                                value = cat,
                                onValueChange = { cat = it }
                            )
                        }
                    }
                }
                item {
                    DialogGroup("Дополнительно") {
                        DialogField(
                            label = "Комментарий / заметка",
                            supporting = "Необязательно",
                            value = note,
                            onValueChange = { note = it },
                            minLines = 2
                        )
                        DialogField(
                            label = "Теги",
                            supporting = "Через запятую: Авто, Дом, Работа",
                            value = tags,
                            onValueChange = { tags = it }
                        )
                        DialogField(
                            label = "Дата и время",
                            supporting = "Формат: дд.мм.гггг чч:мм",
                            value = dateText,
                            onValueChange = { dateText = it }
                        )
                        if (parsedDate == null) Text("Введите дату и время в формате дд.мм.гггг чч:мм.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                item {
                    DialogGroup("Повтор операции") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
                            items(listOf("Не повторять", "Ежедневно", "Еженедельно", "Ежемесячно", "Ежегодно")) { x ->
                                FilterChip(selected = rep == x, onClick = { rep = x }, label = { Text(x) })
                            }
                        }
                    }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = close, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                            Text("Отмена", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                save(
                                    Transaction(
                                        id = source?.id ?: System.currentTimeMillis(),
                                        title = n.trim(),
                                        amount = v ?: 0.0,
                                        income = type == "income",
                                        accountName = acc,
                                        category = if (type == "transfer") "Перевод" else cat.ifBlank { "Без категории" },
                                        timestamp = parsed,
                                        currency = cc,
                                        operationType = type,
                                        toAccountName = if (type == "transfer") toAcc else "",
                                        note = note.trim(),
                                        repeat = rep,
                                        tags = tags.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(", "),
                                        transferTargetAmount = if (source?.operationType == "transfer" && type == "transfer" && source.amount == (v ?: 0.0) && source.accountName == acc && source.toAccountName == toAcc) source.transferTargetAmount else null
                                    )
                                )
                            },
                            enabled = n.isNotBlank() && v != null && v > 0 && acc.isNotBlank() && parsedDate != null && (type != "transfer" || toAcc.isNotBlank()),
                            modifier = Modifier.weight(1.35f),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        }
    }
    if (categoryPickerOpen && type != "transfer") {
        CategoryPickerDialog(
            categories = availableCategories,
            selectedName = cat,
            onClose = { categoryPickerOpen = false },
            onSelect = { selected -> cat = selected.name; categoryPickerOpen = false }
        )
    }
}

@Composable
internal fun CategoryPickerDialog(
    categories: List<Category>,
    selectedName: String,
    onClose: () -> Unit,
    onSelect: (Category) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = categories.filter { categoryMatchesQuery(it, query) }
        .sortedBy { it.name.lowercase(Locale.getDefault()) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 680.dp),
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 12.dp
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Выбрать категорию", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Поиск работает по названию и знакомым словам: например, «бензин» найдёт «Топливо».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Поиск категории") },
                    placeholder = { Text("Еда, бензин, машина, зарплата…") },
                    leadingIcon = { Text("⌕", style = MaterialTheme.typography.headlineSmall) },
                    trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Очистить") } }
                )
                Text("${filtered.size} категорий", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Ничего не найдено. Попробуйте другое слово.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { "${it.kind}:${it.id}" }) { item ->
                            val isSelected = item.name == selectedName
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSelect(item) },
                                shape = RoundedCornerShape(15.dp),
                                color = if (isSelected) uiColor(item.color).copy(alpha = 0.15f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = if (isSelected) BorderStroke(1.dp, uiColor(item.color)) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                            ) {
                                Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(uiColor(item.color)), contentAlignment = Alignment.Center) {
                                        Text(iconText(item.icon), color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, fontWeight = FontWeight.SemiBold)
                                        Text(if (isSelected) "Выбрана" else "Нажмите, чтобы выбрать", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSelected) Text("✓", color = uiColor(item.color), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Закрыть") }
            }
        }
    }
}
