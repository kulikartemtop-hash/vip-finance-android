package com.example.vipfinance.ui.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import java.io.File
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.unit.dp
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
    rates: Map<String, Double>,
    defaultIncome: Boolean,
    source: Transaction?,
    close: () -> Unit,
    rememberedExpenseAccount: String? = null,
    rememberedIncomeAccount: String? = null,
    history: List<Transaction> = emptyList(),
    previewExpense: ((Transaction) -> DailyExpensePreview)? = null,
    previewRevision: Any? = null,
    hideBalances: Boolean = false,
    autoCategoryRules: List<AutoCategoryRule> = emptyList(),
    saveWithRule: ((Transaction, Boolean) -> Unit)? = null,
    save: (Transaction) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val simple = source == null
    val expenseFrequent = remember(categories, history) { frequentQuickCategories(categories, history, "expense") }
    val incomeFrequent = remember(categories, history) { frequentQuickCategories(categories, history, "income") }
    fun defaultCategory(kind: String): String =
        (if (kind == "income") incomeFrequent else expenseFrequent).firstOrNull()?.name
            ?: categories.firstOrNull { it.kind == kind }?.name.orEmpty()
    fun defaultAccount(kind: String): String = preferredQuickAccount(accounts,
        if (kind == "income") rememberedIncomeAccount else rememberedExpenseAccount)
    var expenseAccount by remember { mutableStateOf(defaultAccount("expense")) }
    var incomeAccount by remember { mutableStateOf(defaultAccount("income")) }
    var expenseCategory by remember { mutableStateOf(defaultCategory("expense")) }
    var incomeCategory by remember { mutableStateOf(defaultCategory("income")) }
    var n by remember { mutableStateOf(source?.title ?: "") }
    var a by remember { mutableStateOf(source?.amount?.takeIf { it > 0.0 }?.toString() ?: "") }
    var type by remember { mutableStateOf(source?.operationType ?: if (defaultIncome) "income" else "expense") }
    var cat by remember { mutableStateOf(source?.category?.takeIf { it.isNotBlank() } ?: defaultCategory(if (defaultIncome) "income" else "expense")) }
    var acc by remember { mutableStateOf(source?.accountName?.takeIf { it.isNotBlank() } ?: defaultAccount(if (defaultIncome) "income" else "expense")) }
    var toAcc by remember { mutableStateOf(source?.toAccountName?.takeIf { it.isNotBlank() } ?: accounts.firstOrNull { it.name != acc }?.name.orEmpty()) }
    var note by remember { mutableStateOf(source?.note ?: "") }
    var rep by remember { mutableStateOf(source?.repeat ?: "Не повторять") }
    var tags by remember { mutableStateOf(source?.tags ?: "") }
    var advanced by remember { mutableStateOf(!simple) }
    var categoryPickerOpen by remember { mutableStateOf(false) }
    var receiptPath by remember { mutableStateOf(source?.receiptUri ?: "") }
    var showReceiptPreview by remember { mutableStateOf(false) }
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                val dir = File(context.filesDir, "receipts").apply { if (!exists()) mkdirs() }
                val dest = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                receiptPath = dest.absolutePath
            }
        }
    }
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
    val sourceAccount = accounts.singleOrNull { it.name == acc }
    val destination = other.singleOrNull { it.name == toAcc }
    val transferValid = sourceAccount != null && destination != null &&
        rateFactor(sourceAccount.currency, destination.currency, rates) != null
    LaunchedEffect(acc, type, accounts) {
        if (type == "transfer" && (toAcc == acc || other.none { it.name == toAcc })) toAcc = ""
    }
    val availableCategories = categories.filter { it.kind == if (type == "income") "income" else "expense" }
    val frequent = if (type == "income") incomeFrequent else expenseFrequent
    val accountOrder = remember(accounts, type, rememberedExpenseAccount, rememberedIncomeAccount, simple) {
        if (!simple || type == "transfer") accounts else accounts.sortedWith(
            compareBy<Account> { it.hidden }.thenByDescending { it.name == defaultAccount(type) })
    }
    fun selectCategory(name: String) {
        cat = name
        if (type == "income") incomeCategory = name else if (type == "expense") expenseCategory = name
    }
    fun selectAccount(name: String) {
        acc = name
        if (type == "income") incomeAccount = name else if (type == "expense") expenseAccount = name
    }
    val draftTitle = if (simple && type != "transfer") quickEntryTitle(n, cat, type) else n.trim()
    var allowRule by remember(draftTitle, cat, type) { mutableStateOf(true) }
    val suggestedRule = if (saveWithRule != null && type != "transfer") autoCategorySuggestion(
        Transaction(title = draftTitle, amount = 0.0, income = type == "income", category = cat, operationType = type), autoCategoryRules, categories) else null
    val previewCat = if (allowRule) suggestedRule?.category ?: cat else cat
    // Preview only a new expense, never changes an existing ledger row or a hidden balance.
    val draft = remember(type, hideBalances, parsedDate, v, sourceAccount, draftTitle, acc, previewCat, cc, note, rep, tags, previewExpense) {
        if (type == "expense" && previewExpense != null && !hideBalances &&
            parsedDate != null && v != null && v.isFinite() && v > 0.0 && sourceAccount != null) {
            Transaction(
                title = draftTitle, amount = v, income = false, accountName = acc,
                category = previewCat.ifBlank { "Без категории" }, timestamp = parsed, currency = cc,
                note = note.trim(), repeat = rep, tags = tags
            )
        } else null
    }
    val dailyPreview = remember(draft, previewExpense, previewRevision) { draft?.let { previewExpense?.invoke(it) } }

    val badge = when (type) {
        "income" -> "VIP INCOME"
        "transfer" -> "VIP TRANSFER"
        else -> "VIP EXPENSE"
    }
    val title = when (type) {
        "income" -> "Новый доход"
        "transfer" -> "Новый перевод"
        else -> "Новый расход"
    }
    val subtitle = when (type) {
        "income" -> "Поступление сразу обновит баланс счёта"
        "transfer" -> "Мгновенное перемещение между счетами"
        else -> "Расход с учётом категории и лимита"
    }
    val headerIcon = when (type) {
        "income" -> Icons.Rounded.ArrowUpward
        "transfer" -> Icons.Rounded.SwapHoriz
        else -> Icons.Rounded.ArrowDownward
    }
    val typeAccent by animateColorAsState(
        targetValue = when (type) {
            "income" -> ObsidianTokens.Mint
            "transfer" -> ObsidianTokens.Sapphire
            else -> ObsidianTokens.Coral
        },
        label = "txAccent"
    )
    val amountPreview = money(v ?: 0.0, cc)

    Dialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ObsidianDialogSurface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 810.dp),
            accentGlow = typeAccent
        ) {
            Column(Modifier.fillMaxWidth()) {
                ObsidianDialogHeader(
                    badge = badge,
                    title = title,
                    subtitle = if (simple && type != "transfer") null else subtitle,
                    icon = headerIcon,
                    accent = typeAccent,
                    onClose = close
                ) {
                    if (!simple || type == "transfer") {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = ObsidianTokens.FieldBg,
                        border = BorderStroke(1.dp, typeAccent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                (if (type == "income") "+ " else if (type == "transfer") "⇄ " else "− ") + amountPreview,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = ObsidianTokens.WarmWhite
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = typeAccent.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    cc,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = typeAccent
                                )
                            }
                        }
                    }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = if (simple) 8.dp else 14.dp),
                    verticalArrangement = Arrangement.spacedBy(if (simple) 8.dp else 12.dp)
                ) {
                    // Segmented Type Switcher
                    item {
                        DialogGroup("Тип операции") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(15.dp),
                                color = ObsidianTokens.FieldBg,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f))
                            ) {
                                Row(Modifier.fillMaxWidth().padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(
                                        Triple("expense", "Расход", ObsidianTokens.Coral),
                                        Triple("income", "Доход", ObsidianTokens.Mint),
                                        Triple("transfer", "Перевод", ObsidianTokens.Sapphire)
                                    ).forEach { (vType, label, col) ->
                                        val active = type == vType
                                        val segBg by animateColorAsState(if (active) col.copy(alpha = 0.22f) else Color.Transparent, label = "segBg")
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(segBg)
                                                .border(1.dp, if (active) col.copy(alpha = 0.65f) else Color.Transparent, RoundedCornerShape(12.dp))
                                                .clickable {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    if (simple && vType != type && vType != "transfer") {
                                                        acc = if (vType == "income") incomeAccount else expenseAccount
                                                        cat = if (vType == "income") incomeCategory else expenseCategory
                                                    } else if (vType != "transfer" && categories.none { it.name == cat && it.kind == vType }) {
                                                        cat = defaultCategory(vType)
                                                    }
                                                    type = vType
                                                }
                                                .padding(vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                label,
                                                color = if (active) ObsidianTokens.WarmWhite else ObsidianTokens.MutedBeige,
                                                fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Amount & Description
                    item {
                        DialogGroup("Сумма и описание") {
                            EntryAmountField(value = a, onValueChange = { a = it }, currency = cc)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(100, 500, 1000, 5000).forEach { delta ->
                                    ObsidianChip(
                                        label = "+$delta",
                                        selected = false,
                                        accent = ObsidianTokens.Gold,
                                        modifier = Modifier.weight(1f),
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            val cur = a.replace(',', '.').toDoubleOrNull() ?: 0.0
                                            val next = cur + delta
                                            a = if (next % 1.0 == 0.0) next.toLong().toString() else "%.2f".format(Locale.US, next)
                                        }
                                    )
                                }
                            }
                            ObsidianTextField(
                                value = n,
                                onValueChange = { n = it },
                                label = "Описание",
                                placeholder = if (simple && type != "transfer") "Необязательно, можно оставить категорию" else "Кофе, Бензин, Зарплата"
                            )
                        }
                    }

                    // Account Selector (Vector Icons, ZERO Emojis!)
                    item {
                        DialogGroup("Счёт / карта") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(accountOrder) { x ->
                                    ObsidianChip(
                                        label = x.name,
                                        selected = acc == x.name,
                                        modifier = Modifier.semantics { selected = acc == x.name },
                                        icon = vipIconVector(x.icon),
                                        accent = ObsidianTokens.Gold,
                                        onClick = {
                                            if (acc != x.name) {
                                                selectAccount(x.name)
                                                if (type == "transfer") toAcc = ""
                                            }
                                        }
                                    )
                                }
                            }
                            if (sourceAccount?.hidden == true) {
                                Text("Скрытый счёт (не входит в общий прогноз)",
                                    color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
                            } else if (sourceAccount == null) {
                                Text("Выберите счёт", color = ObsidianTokens.Coral, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (type == "transfer") {
                        item {
                            DialogGroup("Куда перевести") {
                                if (destination == null) {
                                    Text("Выберите другой счёт для перевода", color = ObsidianTokens.Coral, style = MaterialTheme.typography.labelSmall)
                                } else if (!transferValid) {
                                    Text("Нет актуального курса для перевода между валютами", color = ObsidianTokens.Coral, style = MaterialTheme.typography.labelSmall)
                                }
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(other) { x ->
                                        ObsidianChip(
                                            label = x.name,
                                            selected = toAcc == x.name,
                                            icon = vipIconVector(x.icon),
                                            accent = ObsidianTokens.Sapphire,
                                            onClick = { toAcc = x.name }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        item {
                            DialogGroup("Категория") {
                                val selectedCategory = availableCategories.firstOrNull { it.name == cat }
                                if (simple && frequent.isNotEmpty()) {
                                    Text("Частые категории", color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(frequent) { item ->
                                            ObsidianChip(label = item.name, selected = cat == item.name,
                                                modifier = Modifier.semantics { selected = cat == item.name },
                                                icon = vipIconVector(item.icon), accent = ObsidianTokens.Gold,
                                                onClick = { selectCategory(item.name) })
                                        }
                                    }
                                }
                                if (selectedCategory != null) {
                                    val softCol = softLuxuryColor(selectedCategory.color)
                                    Surface(
                                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { categoryPickerOpen = true },
                                        shape = RoundedCornerShape(16.dp),
                                        color = ObsidianTokens.FieldBg,
                                        border = BorderStroke(1.dp, softCol.copy(alpha = 0.50f))
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                            VipIconBadge(selectedCategory.icon, selectedCategory.color, size = 42.dp, cornerRadius = 13.dp)
                                            Spacer(Modifier.width(12.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text("Выбрана категория", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                                                Text(selectedCategory.name, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                                            }
                                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = ObsidianTokens.Gold)
                                        }
                                    }
                                } else {
                                    if (cat.isNotBlank()) {
                                        Text("Своя категория: $cat", color = ObsidianTokens.WarmWhite, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    ObsidianGlassButton(
                                        text = "Выбрать категорию (${availableCategories.size})",
                                        icon = Icons.Rounded.Category,
                                        accent = ObsidianTokens.Gold,
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { categoryPickerOpen = true }
                                    )
                                }
                                if (advanced || !simple) {
                                    ObsidianTextField(value = cat, onValueChange = ::selectCategory, label = "Или введите свою категорию")
                                }
                            }
                        }
                    }

                    if (simple) {
                        item {
                            ObsidianGlassButton(
                                text = if (advanced) "Скрыть дополнительные поля" else "Дополнительно",
                                icon = if (advanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                accent = ObsidianTokens.Gold,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                onClick = { advanced = !advanced }
                            )
                        }
                    }
                    if (advanced) item {
                        DialogGroup(if (simple) "Детали операции" else "Дополнительно") {
                            ObsidianTextField(value = note, onValueChange = { note = it }, label = "Комментарий", placeholder = "Необязательно", minLines = 2)
                            ObsidianTextField(value = tags, onValueChange = { tags = it }, label = "Теги", placeholder = "Авто, Дом, Работа")
                            ObsidianTextField(value = dateText, onValueChange = { dateText = it }, label = "Дата и время", supporting = "Формат: дд.мм.гггг чч:мм")
                            if (parsedDate == null) {
                                Text("Укажите дату в формате дд.мм.гггг чч:мм", color = ObsidianTokens.Coral, style = MaterialTheme.typography.bodySmall)
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(listOf("Не повторять", "Ежедневно", "Еженедельно", "Ежемесячно", "Ежегодно")) { x ->
                                    ObsidianChip(label = x, selected = rep == x, onClick = { rep = x })
                                }
                            }
                            HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ObsidianGlassButton(
                                    text = if (receiptPath.isBlank()) "Прикрепить фото чека" else "Чек прикреплён ✓",
                                    icon = Icons.Rounded.PhotoCamera,
                                    accent = if (receiptPath.isBlank()) ObsidianTokens.WarmWhite else ObsidianTokens.Mint,
                                    modifier = Modifier.weight(1f),
                                    onClick = { receiptPicker.launch("image/*") }
                                )
                                if (receiptPath.isNotBlank()) {
                                    ObsidianGlassButton("Фото", icon = Icons.Rounded.Visibility, accent = ObsidianTokens.Gold, onClick = { showReceiptPreview = true })
                                    ObsidianGlassButton("✕", accent = ObsidianTokens.Coral, onClick = { receiptPath = "" })
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                suggestedRule?.let { rule ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = allowRule, onCheckedChange = { allowRule = it })
                        Column(Modifier.weight(1f)) {
                            Text("Автокатегория: ${rule.category}", fontWeight = FontWeight.Bold)
                            Text("Правило «${rule.keyword}» • можно оставить ${cat}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                if (type == "expense" && previewExpense != null && v != null && v.isFinite() && v > 0.0) {
                    if (hideBalances) {
                        Text("Дневной остаток • суммы скрыты", color = ObsidianTokens.MutedBeige,
                            style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp))
                    } else if (dailyPreview != null) {
                        EntryBudgetPreview(dailyPreview)
                    }
                }
                if (!advanced && parsedDate == null) {
                    Text("Исправьте дату в дополнительных полях", color = ObsidianTokens.Coral,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
                }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f), onClick = close)
                    ObsidianGoldButton(
                        text = "Сохранить",
                        icon = Icons.Rounded.Check,
                        enabled = draftTitle.isNotBlank() && v != null && v.isFinite() && v > 0 && sourceAccount != null && parsedDate != null && (type != "transfer" || transferValid),
                        modifier = Modifier.weight(1.4f),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val value = Transaction(
                                    id = source?.id ?: System.currentTimeMillis(),
                                    title = draftTitle,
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
                                    transferTargetAmount = if (source?.operationType == "transfer" && type == "transfer" && source.amount == (v ?: 0.0) && source.accountName == acc && source.toAccountName == toAcc) source.transferTargetAmount else null,
                                    receiptUri = receiptPath
                                )
                            if (saveWithRule != null) saveWithRule(value, allowRule && suggestedRule != null) else save(value)
                        }
                    )
                }
            }
        }
    }

    if (showReceiptPreview && receiptPath.isNotBlank()) {
        VipReceiptImageViewerDialog(receiptPath = receiptPath, onDismiss = { showReceiptPreview = false })
    }

    if (categoryPickerOpen && type != "transfer") {
        CategoryPickerDialog(
            categories = availableCategories,
            selectedName = cat,
            onClose = { categoryPickerOpen = false },
            onSelect = { selected -> selectCategory(selected.name); categoryPickerOpen = false }
        )
    }
}

@Composable
private fun EntryAmountField(value: String, onValueChange: (String) -> Unit, currency: String) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text("Сумма ($currency)") },
        placeholder = { Text("0,00") }, modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = ObsidianTokens.FieldBg,
            unfocusedContainerColor = ObsidianTokens.FieldBg,
            focusedBorderColor = ObsidianTokens.Gold,
            focusedLabelColor = ObsidianTokens.Gold,
            unfocusedLabelColor = ObsidianTokens.MutedBeige,
            focusedTextColor = ObsidianTokens.WarmWhite,
            unfocusedTextColor = ObsidianTokens.WarmWhite,
            cursorColor = ObsidianTokens.Gold
        )
    )
}

@Composable
private fun EntryBudgetPreview(preview: DailyExpensePreview) {
    if (preview.status != ExpensePreviewStatus.READY) {
        val message = when (preview.status) {
            ExpensePreviewStatus.HIDDEN_ACCOUNT -> "Скрытый счёт не входит в дневной прогноз"
            ExpensePreviewStatus.OTHER_DATE -> "Дневной остаток показан только для списания сегодня"
            else -> "Дневной остаток недоступен. Проверьте счета или курсы валют."
        }
        Text(message, modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp),
            color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelMedium)
        return
    }
    val after = preview.after ?: return
    val before = preview.before ?: return
    val accent = if (after > 0.0) ObsidianTokens.Mint else ObsidianTokens.Coral
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp), color = accent.copy(alpha = 0.09f)
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 7.dp)) {
            Text("Доступно сегодня после расхода", color = ObsidianTokens.MutedBeige,
                style = MaterialTheme.typography.labelSmall)
            Text(money(after, preview.currency), color = accent, fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium)
            Text("До: " + money(before, preview.currency) + if (after == 0.0 && after < before) " • Лимит исчерпан" else "",
                color = ObsidianTokens.MutedBeige, style = MaterialTheme.typography.labelSmall)
        }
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
        ObsidianDialogSurface(
            modifier = Modifier.fillMaxWidth(0.92f).heightIn(max = 700.dp),
            accentGlow = ObsidianTokens.Gold
        ) {
            Column(Modifier.fillMaxWidth()) {
                ObsidianDialogHeader(
                    badge = "КАТАЛОГ",
                    title = "Выбрать категорию",
                    subtitle = "Поиск понимает синонимы: «бензин», «кофе», «еда»",
                    icon = Icons.Rounded.Category,
                    onClose = onClose
                )
                HorizontalDivider(color = Color.White.copy(alpha = 0.08f))
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ObsidianTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = "Поиск категории",
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ObsidianTokens.Gold) },
                        trailingIcon = {
                            if (query.isNotBlank()) {
                                IconButton(onClick = { query = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Очистить", tint = ObsidianTokens.MutedBeige)
                                }
                            }
                        }
                    )
                    if (filtered.isEmpty()) {
                        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                            Text("Ничего не найдено", color = ObsidianTokens.MutedBeige)
                        }
                    } else {
                        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered, key = { "${it.kind}:${it.id}" }) { item ->
                                val isSelected = item.name == selectedName
                                val accent = softLuxuryColor(item.color)
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).clickable { onSelect(item) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) accent.copy(alpha = 0.20f) else ObsidianTokens.SurfaceInner,
                                    border = BorderStroke(1.dp, if (isSelected) ObsidianTokens.Gold else Color.White.copy(alpha = 0.10f))
                                ) {
                                    Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                                        VipIconBadge(item.icon, item.color, size = 42.dp, cornerRadius = 13.dp)
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(item.name, fontWeight = FontWeight.Bold, color = ObsidianTokens.WarmWhite)
                                            Text(if (isSelected) "Выбрана" else "Нажмите для выбора", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                                        }
                                        if (isSelected) {
                                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ObsidianTokens.Gold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
                    ObsidianGlassButton("Закрыть", modifier = Modifier.fillMaxWidth(), onClick = onClose)
                }
            }
        }
    }
}

