package com.example.vipfinance.ui.dialogs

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
internal fun AccountDialog(
    existing: Account? = null,
    close: () -> Unit,
    save: (Account) -> Unit
) {
    var n by remember(existing?.name) { mutableStateOf(existing?.name ?: "") }
    var b by remember(existing?.balance) { mutableStateOf(existing?.balance?.toString() ?: "") }
    var t by remember(existing?.type) { mutableStateOf(existing?.type ?: "Счёт") }
    var c by remember(existing?.currency) { mutableStateOf(existing?.currency ?: "RUB") }
    var icon by remember(existing?.icon) { mutableStateOf(existing?.icon ?: if (t == "Карта") "credit_card" else "account_balance") }
    var iconColor by remember(existing?.iconColor) { mutableStateOf(existing?.iconColor ?: colorChoices.first()) }
    val balance = b.replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (existing != null) "Настроить счёт" else if (t == "Карта") "Новая карта" else "Новый счёт") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(n, { n = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(b, { b = it }, label = { Text(if (existing == null) "Начальный баланс $c" else "Текущий баланс $c") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Тип", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(t == "Счёт", { t = "Счёт"; if (icon == "credit_card") icon = "account_balance" }, label = { Text("Счёт") })
                    FilterChip(t == "Карта", { t = "Карта"; if (icon == "account_balance") icon = "credit_card" }, label = { Text("Карта") })
                    FilterChip(t == "Наличные", { t = "Наличные"; if (icon == "account_balance") icon = "wallet" }, label = { Text("Наличные") })
                    FilterChip(t == "Накопления", { t = "Накопления"; icon = "savings" }, label = { Text("Накопления") })
                }
                Text("Валюта", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) { items(currencies) { x -> FilterChip(c == x, { c = x }, label = { Text(x) }) } }
                Text("Значок", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(iconChoices) { x -> FilterChip(icon == x, { icon = x }, label = { Text(iconText(x)) }) } }
                Text("Цвет значка", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(colorChoices) { x -> FilterChip(iconColor == x, { iconColor = x }, label = { Box(Modifier.size(18.dp).clip(RoundedCornerShape(6.dp)).background(uiColor(x))) }) } }
            }
        },
        confirmButton = {
            Button(onClick = { save(Account(n.trim(), balance ?: 0.0, existing?.hidden ?: false, t, c, icon, iconColor)) }, enabled = n.isNotBlank() && balance != null) { Text("Сохранить") }
        },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}

@Composable
internal fun CategoryDialog(existing: Category?, initialKind: String, close: () -> Unit, save: (Category) -> Unit) {
    var name by remember(existing?.id) { mutableStateOf(existing?.name ?: "") }
    var kind by remember(existing?.id) { mutableStateOf(existing?.kind ?: initialKind) }
    var icon by remember(existing?.id) { mutableStateOf(existing?.icon ?: "category") }
    var color by remember(existing?.id) { mutableStateOf(existing?.color ?: colorChoices.first()) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (existing == null) "Новая категория" else "Изменить категорию") },
        text = {
            Column(
                Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(name, { name = it }, label = { Text("Название категории") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Тип категории", fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = kind == "expense", onClick = { kind = "expense" }, label = { Text("Расход") }, modifier = Modifier.weight(1f))
                    FilterChip(selected = kind == "income", onClick = { kind = "income" }, label = { Text("Доход") }, modifier = Modifier.weight(1f))
                }
                Text("Значок", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(iconChoices) { x -> FilterChip(icon == x, { icon = x }, label = { Text(iconText(x)) }) }
                }
                Text("Цвет", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(colorChoices) { x ->
                        FilterChip(color == x, { color = x }, label = {
                            Box(Modifier.size(20.dp).clip(RoundedCornerShape(7.dp)).background(uiColor(x)))
                        })
                    }
                }
                Card(colors = CardDefaults.cardColors(containerColor = uiColor(color).copy(alpha = 0.16f))) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(uiColor(color)), contentAlignment = Alignment.Center) {
                            Text(iconText(icon), color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(if (name.isBlank()) "Предпросмотр" else name, fontWeight = FontWeight.SemiBold)
                            Text(if (kind == "income") "Категория дохода" else "Категория расхода", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { save(Category(id = existing?.id ?: System.currentTimeMillis(), name = name.trim(), kind = kind, icon = icon, color = color)) }, enabled = name.isNotBlank()) { Text("Сохранить") }
        },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}

@Composable
internal fun BudgetDialog(accounts: List<Account>, categories: List<Category>, c: String, editing: Budget?, close: () -> Unit, save: (Budget) -> Unit) {
    var n by remember(editing?.id) { mutableStateOf(editing?.name ?: "") }
    var lim by remember(editing?.id) { mutableStateOf(editing?.limit?.toString() ?: "") }
    val expenseCategories = categories.filter { it.kind == "expense" }
    var cat by remember(editing?.id, expenseCategories) {
        mutableStateOf(
            editing?.category?.takeIf { saved -> expenseCategories.any { it.name == saved } }
                ?: if (editing == null) expenseCategories.firstOrNull()?.name.orEmpty() else ""
        )
    }
    var acc by remember(editing?.id) { mutableStateOf(editing?.accountName ?: "") }
    var per by remember(editing?.id) { mutableStateOf(editing?.period ?: "Месяц") }
    var budgetCurrency by remember(editing?.id) { mutableStateOf(editing?.currency ?: c) }
    val parsedLimit = lim.replace(" ", "").replace(",", ".").toDoubleOrNull() ?: 0.0
    val title = if (editing == null) "Новый бюджет" else "Редактирование бюджета"
    AlertDialog(
        onDismissRequest = close,
        title = { Column(verticalArrangement = Arrangement.spacedBy(3.dp)) { Text(title); if (editing != null) Text("Изменения сохраняются в существующий бюджет.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        text = {
            Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(n, { n = it }, label = { Text("Название") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(lim, { lim = it }, label = { Text("Лимит " + budgetCurrency) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Text("Валюта бюджета", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(currencies) { code -> FilterChip(budgetCurrency == code, { budgetCurrency = code }, label = { Text(code) }) } }
                Text("Период", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { items(listOf("Неделя", "Месяц", "3 месяца", "6 месяцев", "Год")) { value -> FilterChip(per == value, { per = value }, label = { Text(value) }) } }
                Text("Категория расхода", fontWeight = FontWeight.Bold)
                Text(
                    "Бюджет создаётся для одной из существующих категорий расходов. Категория «Все» не используется.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (expenseCategories.isEmpty()) {
                    Text(
                        "Пока нет категорий расходов. Сначала добавьте категорию в меню «Категории».",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(expenseCategories) { z ->
                            FilterChip(cat == z.name, { cat = z.name }, label = { Text(iconText(z.icon) + " " + z.name) })
                        }
                    }
                }
                if (editing != null && cat.isBlank()) {
                    Text(
                        "У этого бюджета нет действующей категории. Выберите существующую категорию, чтобы сохранить изменения.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("Счёт / карта", fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    item { FilterChip(acc.isBlank(), { acc = "" }, label = { Text("Все") }) }
                    items(accounts) { z -> FilterChip(acc == z.name, { acc = z.name }, label = { Text(iconText(z.icon) + " " + z.name) }) }
                }
                if (parsedLimit > 0 && n.isNotBlank()) {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Предпросмотр", fontWeight = FontWeight.Bold)
                            Text(n + " • " + per + " • " + cat.ifBlank { "категория не выбрана" } + " • " + acc.ifBlank { "все счета" })
                            Text("Лимит: " + money(parsedLimit, budgetCurrency))
                        }
                    }
                }
            }
        },
        confirmButton = { Button(onClick = { save(Budget(id = editing?.id ?: System.currentTimeMillis(), name = n.trim(), category = cat, accountName = acc, limit = parsedLimit, currency = budgetCurrency, period = per)) }, enabled = n.isNotBlank() && parsedLimit > 0 && expenseCategories.any { it.name == cat }) { Text(if (editing == null) "Создать" else "Сохранить изменения") } },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}

@Composable
internal fun DebtDialog(close: () -> Unit, save: (Debt) -> Unit) {
    var p by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var mine by remember { mutableStateOf(false) }
    var interest by remember { mutableStateOf(false) }
    var rate by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.replace(',', '.').toDoubleOrNull()
    val rateValue = rate.replace(',', '.').toDoubleOrNull() ?: 0.0
    AlertDialog(
        onDismissRequest = close,
        title = { Text("Новый долг") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(p, { p = it }, label = { Text("Человек") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amountText, { amountText = it }, label = { Text("Сумма RUB") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { FilterChip(mine, { mine = true }, label = { Text("Я должен") }); FilterChip(!mine, { mine = false }, label = { Text("Мне должны") }) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text("Начислять проценты", Modifier.weight(1f)); Switch(interest, { interest = it }) }
                if (interest) OutlinedTextField(rate, { rate = it }, label = { Text("Разовая надбавка, % от суммы") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(due, { due = it }, label = { Text("Срок погашения") }, placeholder = { Text("дд.мм.гггг") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(note, { note = it }, label = { Text("Заметка") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { Button(onClick = { save(Debt(person = p, amount = amount ?: 0.0, mine = mine, interest = interest, interestRate = rateValue, dueDate = due.trim(), note = note.trim())) }, enabled = p.isNotBlank() && amount != null && amount > 0 && (!interest || rateValue >= 0)) { Text("Сохранить") } },
        dismissButton = { TextButton(close) { Text("Отмена") } }
    )
}

@Composable
internal fun DebtProgressDialog(debt: Debt?, close: () -> Unit, save: (Debt) -> Unit) {
    if (debt == null) { close(); return }
    var amount by remember { mutableStateOf("") }
    val value = amount.replace(',','.').toDoubleOrNull() ?: 0.0
    val total = debt.totalDue()
    val newPaid = (debt.paid + value).coerceAtMost(total)
    AlertDialog(onDismissRequest = close, title = { Text("Погашение долга") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(debt.person, fontWeight = FontWeight.Bold)
            Text("Осталось: " + money((total - debt.paid).coerceAtLeast(0.0), "RUB"))
            OutlinedTextField(amount, { amount = it }, label = { Text("Сумма погашения") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            if (value > 0) Text("После операции: " + money((total - newPaid).coerceAtLeast(0.0), "RUB"), color = MaterialTheme.colorScheme.primary)
        }
    }, confirmButton = { Button(onClick = { save(debt.copy(paid = newPaid)) }, enabled = value > 0) { Text("Погасить") } }, dismissButton = { TextButton(close) { Text("Отмена") } })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GoalDialog(c:String, initial:Goal?, close:()->Unit, save:(Goal)->Unit){
    var n by remember(initial?.id){mutableStateOf(initial?.name ?: "")}
    var t by remember(initial?.id){mutableStateOf(initial?.target?.toString() ?: "")}
    var d by remember(initial?.id){mutableStateOf(normalizeGoalDeadline(initial?.deadline ?: ""))}
    var showPicker by remember { mutableStateOf(false) }
    val value=t.replace(',','.').toDoubleOrNull()?:0.0
    val parsedDate=runCatching{SimpleDateFormat("dd.MM.yyyy",Locale.getDefault()).parse(d)?.time}.getOrNull()
    AlertDialog(onDismissRequest=close,title={Text(if(initial==null) "Новая цель" else "Изменить цель")},text={Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        OutlinedTextField(n,{n=it},label={Text("Название")},modifier=Modifier.fillMaxWidth(),singleLine=true)
        OutlinedTextField(t,{t=it},label={Text("Целевая сумма "+c)},modifier=Modifier.fillMaxWidth(),singleLine=true)
        Text("Срок цели",fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){items(listOf("Без срока" to "", "1 неделя" to "+7", "1 месяц" to "+1m", "3 месяца" to "+3m", "6 месяцев" to "+6m", "1 год" to "+1y")){(label,key)->FilterChip(d==goalDeadlineFromPreset(key),{d=goalDeadlineFromPreset(key)},label={Text(label)})}}
        OutlinedButton(onClick={showPicker=true},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(16.dp)){Text(if(d.isBlank()) "Выбрать конкретную дату" else "Дата: $d")}
        if(d.isNotBlank())TextButton(onClick={d=""}){Text("Сбросить срок")}
        if(initial!=null) Text("Уже накоплено: "+money(initial.saved,initial.currency),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }},confirmButton={Button(onClick={save((initial ?: Goal(name=n,target=0.0,currency=c)).copy(name=n.trim(),target=value,deadline=d.trim()))},enabled=n.isNotBlank()&&value>0){Text(if(initial==null) "Создать" else "Сохранить")}},dismissButton={TextButton(onClick=close){Text("Отмена")}})
    if(showPicker){
        val state=rememberDatePickerState(initialSelectedDateMillis=parsedDate)
        DatePickerDialog(onDismissRequest={showPicker=false},confirmButton={TextButton(onClick={state.selectedDateMillis?.let{d=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault()).format(Date(it));showPicker=false}}){Text("Выбрать")}},dismissButton={TextButton(onClick={showPicker=false}){Text("Отмена")}}){DatePicker(state=state)}
    }
}

@Composable
internal fun GoalProgressDialog(goal:Goal?,accounts:List<Account>,rates:Map<String,Double>,close:()->Unit,save:(Goal,Account,Double)->Unit){
    if(goal==null){close();return}
    var amount by remember{mutableStateOf("")}
    var accountName by remember{mutableStateOf(accounts.firstOrNull{!it.hidden}?.name.orEmpty())}
    val source=accounts.firstOrNull{it.name==accountName && !it.hidden}
    val value=amount.replace(',','.').toDoubleOrNull()?:0.0
    val remaining=(goal.target-goal.saved).coerceAtLeast(0.0)
    val debit=source?.let{ExchangeRates.convert(value,goal.currency,it.currency,rates)}?:Double.POSITIVE_INFINITY
    val enough=source!=null&&debit<=source.balance+0.000001
    val newSaved=goal.saved+value
    AlertDialog(onDismissRequest=close,title={Text("Пополнить цель")},text={Column(Modifier.heightIn(max=560.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Text(goal.name,fontWeight=FontWeight.Bold)
        Text("Сейчас: "+money(goal.saved,goal.currency))
        Text("Осталось: "+money(remaining,goal.currency),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        Text("Списать со счёта",fontWeight=FontWeight.Bold)
        LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){items(accounts.filter{!it.hidden}){a->FilterChip(accountName==a.name,{accountName=a.name},label={Text(iconText(a.icon)+" "+a.name)})}}
        source?.let{Text("Доступно: "+money(it.balance,it.currency),style=MaterialTheme.typography.bodySmall)}
        OutlinedTextField(amount,{amount=it},label={Text("Сколько добавить, "+goal.currency)},modifier=Modifier.fillMaxWidth(),singleLine=true)
        if(value>0)Text("После пополнения: "+money(newSaved,goal.currency)+" • списание: "+money(debit,source?.currency?:goal.currency),color=if(enough&&value<=remaining)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        if(value>remaining&&value>0)Text("Сумма больше остатка цели.",color=MaterialTheme.colorScheme.error)
        if(!enough&&value>0)Text("На выбранном счёте недостаточно средств.",color=MaterialTheme.colorScheme.error)
    }},confirmButton={Button(onClick={source?.let{save(goal.copy(saved=newSaved),it,debit)}},enabled=source!=null&&value>0&&value<=remaining&&enough){Text("Пополнить")}},dismissButton={TextButton(onClick=close){Text("Отмена")}})
}

@Composable internal fun ReminderDialog(close:()->Unit,save:(Reminder)->Unit){
 var n by remember{mutableStateOf("")};var d by remember{mutableStateOf("")};var rep by remember{mutableStateOf("Один раз")}
 AlertDialog(onDismissRequest=close,title={Text("Напоминание")},text={
  Column(Modifier.heightIn(max=520.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
   OutlinedTextField(n,{n=it},label={Text("Что напомнить")},modifier=Modifier.fillMaxWidth())
   OutlinedTextField(d,{d=it},label={Text("Дата")},modifier=Modifier.fillMaxWidth())
   Text("Повтор",fontWeight=FontWeight.Bold)
   LazyRow(horizontalArrangement=Arrangement.spacedBy(6.dp)){items(listOf("Один раз","Еженедельно","Ежемесячно")){x->FilterChip(rep==x,{rep=x},label={Text(x)})}}
  }
 },confirmButton={Button({save(Reminder(title=n,date=d,repeat=rep))},enabled=n.isNotBlank()&&d.isNotBlank()){Text("Сохранить")}},dismissButton={TextButton(close){Text("Отмена")}})
}
