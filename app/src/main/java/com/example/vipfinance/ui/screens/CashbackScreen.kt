package com.example.vipfinance.ui.screens

import com.example.vipfinance.ui.theme.LocalVipFinish
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.util.Calendar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
internal fun CashbackScreen(
    rules: List<CashbackRule>,
    accounts: List<Account>,
    categories: List<Category>,
    transactions: List<Transaction>,
    currency: String,
    auto: Boolean,
    rates: Map<String, Double>,
    onAddRule: (CashbackRule) -> Unit,
    onDeleteRule: (CashbackRule) -> Unit,
    privateMode: Boolean = false,
    onWidgetPreference: (String,Double,Boolean) -> Unit = { _,_,_ -> }
) {
    val haptic = LocalHapticFeedback.current
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedCheckCategory by remember { mutableStateOf("Продукты") }

    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var purchaseText by remember { mutableStateOf("2000") }
    var merchant by remember { mutableStateOf("") }
    var showImport by remember { mutableStateOf(false) }
    var ocrText by remember { mutableStateOf("") }
    var ocrBusy by remember { mutableStateOf(false) }
    var ocrError by remember { mutableStateOf("") }
    var importChoice by remember { mutableStateOf<CashbackImport?>(null) }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) {
            ocrBusy=true; ocrError=""; ocrText=""; showImport=true
            scope.launch {
                runCatching { recognizeRussianText(context,uri) }.onSuccess { ocrText=it }
                    .onFailure { ocrError="Не удалось распознать изображение. Введите текст вручную." }
                ocrBusy=false
            }
        }
    }
    val now=System.currentTimeMillis()
    val summary=cashbackSummary(rules,accounts,transactions,currency,auto,rates,now)
    val expenseCategories=categories.filter {it.kind=="expense"}.map {it.name}.distinct()
    val amount=purchaseText.replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite()&&it>0}?:0.0
    val bestRecommendations=cashbackQuotes(rules,accounts,selectedCheckCategory,amount,currency,summary.byRule,now,auto,rates).filter{it.amount>0}
    val merchantMatches=merchantCategories(merchant,transactions).filter{it in expenseCategories}
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 124.dp)
    ) {
        // Hero Summary Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = LocalVipFinish.current.shellMid, contentColor = LocalVipFinish.current.text),
                border = BorderStroke(1.2.dp, LocalVipFinish.current.accent.copy(alpha = 0.45f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(LocalVipFinish.current.heroStops))
                        .padding(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("КЭШБЭК ЗА ТЕКУЩИЙ МЕСЯЦ", style = MaterialTheme.typography.labelSmall, color = LocalVipFinish.current.accent, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text(if(privateMode) "••••" else money(summary.earned, currency), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold, color = LocalVipFinish.current.text)
                            }
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    importChoice=null; showAddDialog = true
                                },
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Правило", fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            if (rules.isEmpty()) "Добавьте повышенные категории ваших карт, чтобы видеть выгоду"
                            else "Оценка по зарегистрированным покупкам • правил: ${rules.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFB3ACA0)
                        )
                        Text(if(privateMode) "Прогноз и упущенная выгода скрыты" else "Прогноз: ${money(summary.forecast,currency)} • упущенная: ${money(summary.missed,currency)}")
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick={picker.launch("image/*")}) { Text("Скриншот банка") }
                            OutlinedButton(onClick={ocrText="";ocrError="";showImport=true}) { Text("Ввести текст") }
                        }
                    }
                }
            }
        }

        // Smart Recommender: "Чем платить?"
        item {
            VipCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    VipSectionHeader(
                        eyebrow = "Умный советник",
                        title = "Чем выгоднее платить?",
                        subtitle = "Оценка возврата с учётом остатка лимита каждого правила"
                    )
                    DialogField("Магазин", "Название магазина", merchant, { merchant=it })
                    if(merchant.isNotBlank()) Text(if(merchantMatches.isEmpty()) "Нет совпадений в ваших операциях. Выберите категорию вручную." else "Категории в вашей истории")
                    merchantMatches.forEach { cat -> TextButton(onClick={selectedCheckCategory=cat}) { Text(cat) } }
                    DialogField("Планируемая сумма ($currency)", "Сумма покупки", purchaseText, { purchaseText=it })
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(expenseCategories.ifEmpty { listOf("Продукты", "Транспорт", "Рестораны и кафе", "Топливо") }) { catName ->
                            FilterChip(
                                selected = selectedCheckCategory == catName,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedCheckCategory = catName
                                },
                                label = { Text(catName) }
                            )
                        }
                    }
                    if (bestRecommendations.isEmpty()) {
                        Text(
                            "Для категории «$selectedCheckCategory» пока нет правил кэшбэка.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        bestRecommendations.take(3).forEachIndexed { idx, quote ->
                            val rule=quote.rule
                            val isTop = idx == 0
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = if (isTop) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (isTop) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                            ) {
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    VipVectorBadge(
                                        imageVector = if (isTop) Icons.Rounded.WorkspacePremium else Icons.Rounded.CreditCard,
                                        tint = if (isTop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                                        size = 40.dp
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(rule.accountName, fontWeight = FontWeight.ExtraBold)
                                        Text(if (isTop) "Лучший выбор • ${rule.category}" else rule.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if(quote.remaining!=null && !privateMode) Text("Остаток лимита: "+money(quote.remaining,accounts.find{it.name==rule.accountName}?.currency?:currency),style=MaterialTheme.typography.labelSmall)
                                    }
                                    Text(
                                        if(privateMode) "••••" else money(quote.amount,currency),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (isTop) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                    if(!privateMode && amount>0) {
                        Button(onClick={onWidgetPreference(selectedCheckCategory,amount,true)}){Text("Показывать лучшие карты в виджете")}
                        TextButton(onClick={onWidgetPreference("",0.0,false)}){Text("Скрыть данные виджета")}
                        Text("На рабочем столе будет видно название карты и расчёт возврата, но не баланс.",style=MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Active Rules List
        item {
            VipSectionHeader(
                eyebrow = "Мои карты",
                title = "Категории кэшбэка",
                subtitle = if (rules.isEmpty()) "Пока пусто" else "Нажмите на корзину, чтобы удалить правило"
            )
        }

        if (rules.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Правил кэшбэка пока нет",
                    description = "Добавьте, например: Тинькофф → Продукты 5%, АЗС 3% — и приложение само посчитает вашу выгоду.",
                    actionLabel = "Добавить правило",
                    onAction = { importChoice=null; showAddDialog = true },
                    iconVector = Icons.Rounded.Percent
                )
            }
        } else {
            items(rules, key = { it.id }) { rule ->
                val earnedOnCard = summary.byRule[rule.id] ?: 0.0
                VipCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.Percent, MaterialTheme.colorScheme.primary, size = 44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(rule.accountName, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall)
                            Text(rule.category, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("Лимит: "+(rule.monthlyCap?.toString()?:"не указан")+" • До: "+(if(rule.validUntil==Long.MAX_VALUE) "без срока" else SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).format(java.util.Date(rule.validUntil))),style=MaterialTheme.typography.labelSmall)
                            if (earnedOnCard > 0.0 && !privateMode) {
                                Text("Накоплено по карте: ${money(earnedOnCard, accounts.find{it.name==rule.accountName}?.currency?:currency)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "${"%.1f".format(rule.percent).removeSuffix(".0")}%",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onDeleteRule(rule)
                        }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var acc by remember { mutableStateOf(if(importChoice!=null) "" else accounts.firstOrNull { !it.hidden }?.name ?: accounts.firstOrNull()?.name.orEmpty()) }
        var cat by remember { mutableStateOf(importChoice?.category ?: expenseCategories.firstOrNull() ?: "Продукты") }
        var pctText by remember { mutableStateOf(importChoice?.percent?.toString() ?: "5") }
        var capText by remember {mutableStateOf(importChoice?.cap?.toString().orEmpty())}
        val dateFmt=SimpleDateFormat("dd.MM.yyyy",Locale.ROOT)
        var fromText by remember {mutableStateOf(importChoice?.from?.let{dateFmt.format(java.util.Date(it))}.orEmpty())}
        var untilText by remember {mutableStateOf(importChoice?.until?.let{dateFmt.format(java.util.Date(it))}.orEmpty())}
        val cap=capText.replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0}
        val from=cashbackDate(fromText)
        val until=cashbackDate(untilText,true)
        val valid=(capText.isBlank()||cap!=null)&&(fromText.isBlank()||from!=null)&&(untilText.isBlank()||until!=null)&&(from?:0L)<=(until?:Long.MAX_VALUE)
        val overlaps = rules.any { it.accountName==acc && it.category.equals(cat,true) && it.validFrom <= (until?:Long.MAX_VALUE) && it.validUntil >= (from?:0L) }
        val pctVal = pctText.replace(',', '.').toDoubleOrNull() ?: 0.0

        VipModalDialog(
            title = "Новое правило кэшбэка",
            subtitle = "Укажите карту, категорию и процент возврата",
            iconVector = Icons.Rounded.Percent,
            onDismiss = { showAddDialog = false; importChoice=null },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showAddDialog = false }
                ObsidianGoldButton(
                    text = "Сохранить",
                    icon = Icons.Rounded.Check,
                    enabled = acc.isNotBlank() && cat.isNotBlank() && pctVal > 0.0 && pctVal <= 100.0 && valid && !overlaps,
                    modifier = Modifier.weight(1.4f)
                ) {
                    onAddRule(CashbackRule(accountName = acc, category = cat, percent = pctVal, monthlyCap=cap, validFrom=from?:0L, validUntil=until?:Long.MAX_VALUE))
                    importChoice=null
                    showAddDialog = false
                }
            }
        ) {
            DialogGroup("Карта / счёт") {
                if (accounts.isEmpty()) {
                    Text("Сначала создайте счёт или карту.", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(accounts) { a ->
                            ObsidianChip(a.name+" • "+a.currency, selected = acc == a.name, icon = vipIconVector(a.icon), onClick = { if(importChoice?.cap!=null && a.currency!="RUB" && acc!=a.name) capText=""; acc = a.name })
                        }
                    }
                }
            }
            DialogGroup("Категория") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item { ObsidianChip("Все покупки", selected = cat == "Все покупки", onClick = { cat = "Все покупки" }) }
                    items(expenseCategories) { name ->
                        ObsidianChip(name, selected = cat == name, onClick = { cat = name })
                    }
                }
            }
            DialogGroup("Процент кэшбэка") {
                DialogField("Процент (%)", "Например: 1, 3, 5, 10", pctText, { pctText = it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1", "3", "5", "10", "15").forEach { preset ->
                        ObsidianChip("$preset%", selected = pctText == preset, modifier = Modifier.weight(1f), onClick = { pctText = preset })
                    }
                }
            }
            if(overlaps) Text("Для карты и категории уже есть правило на этот период. Удалите прежнее или выберите другой срок.",color=MaterialTheme.colorScheme.error)
            DialogGroup("Месячный лимит данного правила (валюта карты)") {
                DialogField("Лимит", "Если не указан — оценка без ограничения", capText, {capText=it})
                Text("Общий лимит банка по нескольким категориям нужно учитывать отдельно; здесь лимит относится только к правилу.",style=MaterialTheme.typography.labelSmall)
            }
            DialogGroup("Период действия (дд.мм.гггг)") {
                DialogField("С", "Необязательно", fromText, {fromText=it})
                DialogField("До", "Необязательно", untilText, {untilText=it})
            }
        }
    }

    if(showImport && !showAddDialog) {
        VipModalDialog(title="Предпросмотр кэшбэка",subtitle="Распознавание выполняется на телефоне. Проверьте текст и карту; ничего не сохраняется автоматически.",iconVector=Icons.Rounded.Percent,onDismiss={showImport=false},footer={
            ObsidianGlassButton("Закрыть", modifier=Modifier.weight(1f)){showImport=false}
        }) {
            if(ocrBusy) CircularProgressIndicator()
            if(ocrError.isNotBlank()) Text(ocrError,color=MaterialTheme.colorScheme.error)
            OutlinedTextField(value=ocrText,onValueChange={ocrText=it},label={Text("Распознанный текст")},modifier=Modifier.fillMaxWidth(),minLines=3,maxLines=6)
            val parsed=parseCashbackText(ocrText,expenseCategories)
            if(parsed.isEmpty()) Text("Укажите в одной строке категорию и процент (например: Продукты 5%). Лимит и срок необязательны.")
            parsed.forEach { item ->
                TextButton(onClick={importChoice=item;showAddDialog=true;showImport=false}) {Text("${item.category} • ${item.percent}% — проверить")}
            }
        }
    }
}
