package com.example.vipfinance.ui.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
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
    var a by remember { mutableStateOf(source?.amount?.takeIf { it > 0.0 }?.toString() ?: "") }
    var type by remember { mutableStateOf(source?.operationType ?: if (defaultIncome) "income" else "expense") }
    var cat by remember { mutableStateOf(source?.category?.takeIf { it.isNotBlank() } ?: categories.firstOrNull { it.kind == if (defaultIncome) "income" else "expense" }?.name.orEmpty()) }
    var acc by remember { mutableStateOf(source?.accountName?.takeIf { it.isNotBlank() } ?: accounts.firstOrNull()?.name.orEmpty()) }
    var toAcc by remember { mutableStateOf(source?.toAccountName?.takeIf { it.isNotBlank() } ?: accounts.firstOrNull { it.name != acc }?.name.orEmpty()) }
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

    val headerAccent by animateColorAsState(
        targetValue = when (type) {
            "income" -> Color(0xFF00897B)
            "transfer" -> Color(0xFF2979FF)
            else -> Color(0xFFC62828)
        },
        label = "txHeaderColor"
    )

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 800.dp),
            shape = RoundedCornerShape(30.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
        ) {
            Column(Modifier.fillMaxWidth()) {
                // Animated Hero Header
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF131722), Color(0xFF1C2131), headerAccent.copy(alpha = 0.55f))),
                            RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                        )
                        .padding(horizontal = 22.dp, vertical = 18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Surface(
                                modifier = Modifier.size(32.dp).clip(CircleShape).clickable(onClick = close),
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text("✕", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                        Text(
                            when (type) {
                                "income" -> "Поступление сразу обновит баланс счёта"
                                "transfer" -> "Мгновенный перевод между счетами"
                                else -> "Расход с учётом категории и бюджета"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.82f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(amountPreview, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        DialogGroup("Тип операции") {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("expense" to "↘ Расход", "income" to "↗ Доход", "transfer" to "⇄ Перевод").forEach { (vType, label) ->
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
                        DialogGroup("Сумма и описание") {
                            DialogField("Сумма ($cc)", "", a, { a = it })
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf(100, 500, 1000, 5000)) { delta ->
                                    AssistChip(
                                        onClick = {
                                            val cur = a.replace(',', '.').toDoubleOrNull() ?: 0.0
                                            val next = cur + delta
                                            a = if (next % 1.0 == 0.0) next.toLong().toString() else "%.2f".format(Locale.US, next)
                                        },
                                        label = { Text("+$delta", fontWeight = FontWeight.Bold) }
                                    )
                                }
                            }
                            DialogField("Описание", "Например: Кофе, Бензин, Зарплата", n, { n = it })
                        }
                    }

                    item {
                        DialogGroup("Счёт / карта") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(accounts) { x ->
                                    FilterChip(selected = acc == x.name, onClick = { acc = x.name }, label = { Text("${iconText(x.icon)} ${x.name}") })
                                }
                            }
                        }
                    }

                    if (type == "transfer") {
                        item {
                            DialogGroup("Куда перевести") {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(other) { x ->
                                        FilterChip(selected = toAcc == x.name, onClick = { toAcc = x.name }, label = { Text("${iconText(x.icon)} ${x.name}") })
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
                                        modifier = Modifier.fillMaxWidth().clickable { categoryPickerOpen = true },
                                        shape = RoundedCornerShape(16.dp),
                                        color = softLuxuryColor(selectedCategory.color).copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, softLuxuryColor(selectedCategory.color).copy(alpha = 0.45f))
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            VipIconBadge(selectedCategory.icon, selectedCategory.color, size = 42.dp, cornerRadius = 13.dp)
                                            Spacer(Modifier.width(10.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("Выбрана категория", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                Text(selectedCategory.name, fontWeight = FontWeight.Bold)
                                            }
                                            Text("Изменить ›", style = MaterialTheme.typography.labelMedium, color = softLuxuryColor(selectedCategory.color), fontWeight = FontWeight.Bold)
                                        }
                                    }
                                } else {
                                    Button(onClick = { categoryPickerOpen = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                                        Text("⌕ Выбрать категорию (${availableCategories.size})")
                                    }
                                }
                                DialogField("Или введите свою", "", cat, { cat = it })
                            }
                        }
                    }

                    item {
                        DialogGroup("Дополнительно") {
                            DialogField("Комментарий", "Необязательно", note, { note = it }, minLines = 2)
                            DialogField("Теги", "Через запятую: Авто, Дом, Работа", tags, { tags = it })
                            DialogField("Дата и время", "Формат: дд.мм.гггг чч:мм", dateText, { dateText = it })
                            if (parsedDate == null) Text("Укажите дату в формате дд.мм.гггг чч:мм", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("Не повторять", "Ежедневно", "Еженедельно", "Ежемесячно", "Ежегодно")) { x ->
                                    FilterChip(selected = rep == x, onClick = { rep = x }, label = { Text(x) })
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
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
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Сохранить", fontWeight = FontWeight.Bold) }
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
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 14.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Выбрать категорию", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                Text("Поиск понимает синонимы: «бензин» → «Топливо», «кофе» → «Рестораны и кафе».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text("Поиск категории") },
                    leadingIcon = { Text("⌕", style = MaterialTheme.typography.headlineSmall) },
                    trailingIcon = { if (query.isNotBlank()) TextButton(onClick = { query = "" }) { Text("Сброс") } }
                )
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("Ничего не найдено.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        items(filtered, key = { "${it.kind}:${it.id}" }) { item ->
                            val isSelected = item.name == selectedName
                            Surface(
                                modifier = Modifier.fillMaxWidth().clickable { onSelect(item) },
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) softLuxuryColor(item.color).copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, if (isSelected) softLuxuryColor(item.color) else MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
                            ) {
                                Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VipIconBadge(item.icon, item.color, size = 42.dp, cornerRadius = 13.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(item.name, fontWeight = FontWeight.Bold)
                                        Text(if (isSelected) "Выбрана" else "Нажмите для выбора", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (isSelected) Text("✓", color = softLuxuryColor(item.color), fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) { Text("Закрыть", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
