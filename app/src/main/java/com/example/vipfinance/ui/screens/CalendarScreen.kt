package com.example.vipfinance.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.vipfinance.ui.theme.LocalVipFinish
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.core.*
import com.example.vipfinance.ui.components.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
internal fun SmartCalendar(
    tx: List<Transaction>,
    reminders: List<Reminder>,
    goals: List<Goal>,
    budgets: List<Budget>,
    debts: List<Debt>,
    accounts: List<Account>,
    subscriptions: List<Subscription>,
    c: String,
    auto: Boolean,
    rates: Map<String, Double>,
    addExpense: () -> Unit,
    addIncome: () -> Unit,
    addReminder: () -> Unit
) {
    var monthOffset by remember { mutableStateOf(0) }
    var selectedDay by remember { mutableStateOf<Int?>(null) }
    var mode by remember { mutableStateOf("Месяц") }
    val month = Calendar.getInstance().apply { add(Calendar.MONTH, monthOffset); set(Calendar.DAY_OF_MONTH, 1) }
    val year = month.get(Calendar.YEAR)
    val monthIndex = month.get(Calendar.MONTH)
    val monthName = SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(month.time).replaceFirstChar { it.uppercase() }
    val firstWeekDay = (month.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val daysInMonth = month.getActualMaximum(Calendar.DAY_OF_MONTH)
    val cells = ((firstWeekDay + daysInMonth + 6) / 7) * 7
    val start = startOfDay(month).timeInMillis
    val end = endOfDay(Calendar.getInstance().apply { set(Calendar.YEAR,year); set(Calendar.MONTH,monthIndex); set(Calendar.DAY_OF_MONTH,daysInMonth) }).timeInMillis
    val now = System.currentTimeMillis()
    val monthTx = tx.filter { it.operationType != "transfer" && it.timestamp in start..end }
    val actualMonthTx = monthTx.filter { it.balanceApplied && it.timestamp <= now }
    val income = actualMonthTx.filter { it.income }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
    val expense = actualMonthTx.filter { !it.income }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
    val net = income - expense
    // Planned subscription charges have their own dated rows and never change real balances.
    val todayStart = startOfDay(Calendar.getInstance()).timeInMillis
    val daySubscriptions = subscriptionPayments(subscriptions, tx, start, end, now)
        .groupBy { Calendar.getInstance().apply { timeInMillis = it.date }.get(Calendar.DAY_OF_MONTH) }
    val subscriptionForecastPayments = subscriptionPayments(subscriptions.filter { sub ->
        sub.accountName.isBlank() || accounts.any { !it.hidden && it.name == sub.accountName }
    }, tx, todayStart, end, now, coverPlanned = true)
    val subscriptionForecast = -subscriptionForecastPayments.sumOf { conv(it.subscription.amount, it.subscription.currency, c, auto, rates) }
    val dayTx = monthTx.groupBy { Calendar.getInstance().apply { timeInMillis=it.timestamp }.get(Calendar.DAY_OF_MONTH) }
    val goalDeadlines = goals.mapNotNull { g ->
        val date = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(g.deadline) }.getOrNull() ?: return@mapNotNull null
        val x = Calendar.getInstance().apply { time = date }
        if (x.get(Calendar.YEAR) == year && x.get(Calendar.MONTH) == monthIndex) x.get(Calendar.DAY_OF_MONTH) to g else null
    }.groupBy({ it.first }, { it.second })
    val dayRem = reminders.groupBy {
        runCatching {
            SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).parse(it.date)?.let { d ->
                Calendar.getInstance().apply { time=d }.let { x -> if(x.get(Calendar.YEAR)==year && x.get(Calendar.MONTH)==monthIndex) x.get(Calendar.DAY_OF_MONTH) else -1 }
            } ?: -1
        }.getOrDefault(-1)
    }
    fun parseCalendarDate(value: String): Calendar? = runCatching { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(value)?.let { parsed -> Calendar.getInstance().apply { time = parsed; set(Calendar.HOUR_OF_DAY,0); set(Calendar.MINUTE,0); set(Calendar.SECOND,0); set(Calendar.MILLISECOND,0) } } }.getOrNull()
    val debtDeadlines = debts.filter { it.dueDate.isNotBlank() && it.amount > it.paid }.mapNotNull { debt -> val date=parseCalendarDate(debt.dueDate) ?: return@mapNotNull null; if(date.get(Calendar.YEAR)==year && date.get(Calendar.MONTH)==monthIndex) date.get(Calendar.DAY_OF_MONTH) to debt else null }.groupBy({it.first},{it.second})
    val selected = selectedDay?.let { dayTx[it].orEmpty() }.orEmpty()
    val selectedReminders = selectedDay?.let { dayRem[it].orEmpty() }.orEmpty()
    val selectedGoals = selectedDay?.let { goalDeadlines[it].orEmpty() }.orEmpty()
    val selectedDebts = selectedDay?.let { debtDeadlines[it].orEmpty() }.orEmpty()
    val selectedSubscriptions = selectedDay?.let { daySubscriptions[it].orEmpty() }.orEmpty()
    val today = Calendar.getInstance()
    val elapsedDays = if(year==today.get(Calendar.YEAR)&&monthIndex==today.get(Calendar.MONTH)) today.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1) else if(start>now) 0 else daysInMonth
    val daysRemaining = if(elapsedDays==0) daysInMonth else (daysInMonth-elapsedDays).coerceAtLeast(0)
    val visibleActual = actualMonthTx.filter { t -> accounts.any { !it.hidden && it.name == t.accountName } }
    // Known recurring charges are projected separately, so do not project their past occurrences a second time.
    val variableExpense = visibleActual.filter { !it.income && it.recurringId == null && it.repeat == "Не повторять" && subscriptions.none { sub -> subscriptionMatchesTransaction(sub, it) } }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
    val variableIncome = visibleActual.filter { it.income && it.recurringId == null && it.repeat == "Не повторять" }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
    val avgDailyExpense = if(elapsedDays>0) variableExpense/elapsedDays.toDouble() else 0.0
    val avgDailyIncome = if(elapsedDays>0) variableIncome/elapsedDays.toDouble() else 0.0
    val forecast30 = (avgDailyIncome-avgDailyExpense)*30.0
    val forecastRemaining = (avgDailyIncome-avgDailyExpense)*daysRemaining
    val visibleBalance = accounts.filter{!it.hidden}.sumOf{conv(it.balance,it.currency,c,auto,rates)}
    val activeRecurring = activeRecurringSeeds(tx).filter { t -> accounts.any { !it.hidden && it.name == t.accountName } }
    val recurring = activeRecurring.sortedByDescending { it.timestamp }.take(12)
    val upcoming = reminders.filter { !it.done }.sortedBy { parseCalendarDate(it.date)?.timeInMillis ?: Long.MAX_VALUE }.take(12)
    val upcomingGoals = goals.filter { it.deadline.isNotBlank() && !((it.saved >= it.target) && it.target > 0) }.sortedBy { parseCalendarDate(it.deadline)?.timeInMillis ?: Long.MAX_VALUE }.take(12)
    val monthBudgetRows = budgets.filter { it.period == "Месяц" || it.period.isBlank() }.map { budget -> val spent=budgetTransactionsInRange(budget,actualMonthTx,start,end+1,now).sumOf{budgetCurrencyAmount(it.amount,it.currency,budget.currency,auto,rates)}; val limit=if(start<=now) budgetEffectiveLimit(budget,tx,auto,rates,minOf(now,end)) else budget.limit; Triple(budget.copy(limit=limit),spent,if(!spent.isFinite() || !limit.isFinite()) Double.NaN else if(limit>0)spent/limit else if(budget.limit>0 && limit.isFinite() && (budget.rolloverStartMonth>0 || budget.monthlyAllocationChanges.isNotBlank())) { if(limit<0 || spent>0) 2.0 else 1.0 } else 0.0) }
    val recurringForecast = activeRecurring.sumOf { t -> var next=nextRecurringTimestamp(t.timestamp,t.repeat); var sum=0.0; var guard=0; while(next!=Long.MAX_VALUE && next<=end && guard++<120){if(next>now)sum+=(if(t.income)1 else -1)*conv(t.amount,t.currency,c,auto,rates);val newer=nextRecurringTimestamp(next,t.repeat);if(newer<=next)break;next=newer};sum }
    val reminderForecast = upcoming.mapNotNull { r0 -> val date=parseCalendarDate(r0.date)?.timeInMillis ?: return@mapNotNull null; if(date>now&&date<=end&&r0.amount>0)-r0.amount else null }.sum()
    val debtForecast = debts.mapNotNull { debt -> val date=parseCalendarDate(debt.dueDate)?.timeInMillis ?: return@mapNotNull null; if(date>now&&date<=end&&debt.outstanding()>0){(if(debt.mine)-1 else 1)*conv(debt.outstanding(),debt.currency,c,auto,rates)}else null }.sum()
    val scheduledForecast = tx.filter { t -> !t.balanceApplied && t.timestamp <= end && t.operationType != "transfer" &&
        accounts.any { !it.hidden && it.name == t.accountName } }.sumOf { t -> (if(t.income) 1 else -1) * conv(t.amount,t.currency,c,auto,rates) }
    val projectedChange = forecastRemaining + recurringForecast + scheduledForecast + reminderForecast + debtForecast + subscriptionForecast
    val projectedEndBalance = visibleBalance + projectedChange
    fun dayLabel(day:Int):String = SimpleDateFormat("EEEE, d MMMM",Locale.getDefault()).format(Calendar.getInstance().apply{set(year,monthIndex,day)}.time).replaceFirstChar{it.uppercase()}
    LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp), contentPadding=PaddingValues(bottom=124.dp)) {
        item {
            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=LocalVipFinish.current.shellMid,contentColor=LocalVipFinish.current.text),border=BorderStroke(1.dp,LocalVipFinish.current.accent.copy(alpha=0.45f)),elevation=CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.fillMaxWidth().padding(horizontal=16.dp, vertical=14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text("ОТКРЫТЫЙ МЕСЯЦ",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.Bold,color=LocalVipFinish.current.text)
                            Text(monthName,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold,color=LocalVipFinish.current.text,maxLines=1)
                            Text("Проведите по календарю влево или вправо",style=MaterialTheme.typography.bodySmall,color=LocalVipFinish.current.text.copy(alpha=0.78f))
                        }
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)) {
                            FilledTonalIconButton(onClick={monthOffset--;selectedDay=null},modifier=Modifier.size(44.dp)){Icon(Icons.Rounded.ChevronLeft, contentDescription = "Предыдущий", tint = MaterialTheme.colorScheme.onSecondaryContainer)}
                            FilledTonalIconButton(onClick={monthOffset++;selectedDay=null},modifier=Modifier.size(44.dp)){Icon(Icons.Rounded.ChevronRight, contentDescription = "Следующий", tint = MaterialTheme.colorScheme.onSecondaryContainer)}
                        }
                    }
                    if(monthOffset!=0) {
                        OutlinedButton(onClick={monthOffset=0;selectedDay=Calendar.getInstance().get(Calendar.DAY_OF_MONTH)},modifier=Modifier.fillMaxWidth()) {
                            Text("Вернуться к текущему месяцу")
                        }
                    } else {
                        Text("Сейчас открыт текущий месяц",style=MaterialTheme.typography.labelMedium,fontWeight=FontWeight.SemiBold,color=LocalVipFinish.current.text)
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){ listOf("Месяц","События","Прогноз").forEach{x->FilterChip(mode==x,{mode=x},label={Text(x,fontWeight=FontWeight.SemiBold)})} }
        }
        if(mode=="Месяц"){
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){MetricCard("Доходы",money(income,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Расходы",money(expense,c),MaterialTheme.colorScheme.error,Modifier.weight(1f));MetricCard("Итог",money(net,c),if(net>=0)MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,Modifier.weight(1f))}}
            item{Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){listOf("Пн","Вт","Ср","Чт","Пт","Сб","Вс").forEach{Text(it,Modifier.weight(1f),textAlign=TextAlign.Center,style=MaterialTheme.typography.labelSmall)}}}
            item{
                Column(Modifier.fillMaxWidth().pointerInput(monthOffset){var dragTotal=0f;detectHorizontalDragGestures(onHorizontalDrag={_,amount->dragTotal+=amount},onDragEnd={if(dragTotal < -60f){monthOffset++;selectedDay=null}else if(dragTotal > 60f){monthOffset--;selectedDay=null};dragTotal=0f},onDragCancel={dragTotal=0f})},verticalArrangement=Arrangement.spacedBy(4.dp)){for(row in 0 until cells/7){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){for(col in 0 until 7){val index=row*7+col;val day=index-firstWeekDay+1;if(day in 1..daysInMonth){val items=dayTx[day].orEmpty();val di=items.filter{it.income}.sumOf{conv(it.amount,it.currency,c,auto,rates)};val de=items.filter{!it.income}.sumOf{conv(it.amount,it.currency,c,auto,rates)};val rc=dayRem[day]?.size?:0;val gc=goalDeadlines[day]?.size?:0;val dc=debtDeadlines[day]?.size?:0;val sc=daySubscriptions[day]?.size?:0;Card(onClick={selectedDay=day},modifier=Modifier.weight(1f).height(82.dp),shape=RoundedCornerShape(12.dp),colors=CardDefaults.cardColors(containerColor=animateColorAsState(if(selectedDay==day)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface, tween(180), label="calendarDay").value)){Column(Modifier.fillMaxSize().padding(4.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(1.dp)){Text(day.toString(),fontWeight=FontWeight.Bold);Row(horizontalArrangement=Arrangement.spacedBy(3.dp),verticalAlignment=Alignment.CenterVertically){if(di>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary));if(de>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error));if(rc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary));if(gc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF8E24AA)));if(dc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFB8C00)));if(sc>0)Box(Modifier.size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.error))};if(sc>0)Text("Подп. $sc",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error,maxLines=1);if(di>0)Text("+"+money(di,c),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary,maxLines=1);if(de>0)Text("-"+money(de,c),style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.error,maxLines=1)}}}else Spacer(Modifier.weight(1f).height(78.dp))}}}}
            }
            if(selectedDay!=null)item{
                val day = selectedDay!!
                val di = selected.filter { it.income }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
                val de = selected.filter { !it.income }.sumOf { conv(it.amount,it.currency,c,auto,rates) }
                val finish=LocalVipFinish.current
                val enter=remember { Animatable(1f) }
                LaunchedEffect(year,monthIndex,day) { enter.snapTo(0.82f); enter.animateTo(1f,tween(220)) }
                val positive=Color(0xFF76DCC0)
                val expenseTint=Color(0xFFFF9097)
                val shape=RoundedCornerShape(26.dp)
                Surface(
                    modifier=Modifier.fillMaxWidth().graphicsLayer { alpha=enter.value },
                    shape=shape,
                    color=finish.shellMid,
                    contentColor=finish.text,
                    border=BorderStroke(1.dp,finish.accent.copy(alpha=0.44f)),
                    tonalElevation=0.dp, shadowElevation=0.dp
                ) {
                    Column(
                        Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(finish.shellTop,finish.shellMid,finish.shellBottom))).padding(16.dp),
                        verticalArrangement=Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(finish.accent.copy(alpha=0.16f)),contentAlignment=Alignment.Center) {
                                Icon(Icons.Rounded.CalendarMonth,null,tint=finish.accent,modifier=Modifier.size(23.dp))
                            }
                            Column(Modifier.weight(1f)) {
                                Text("ВЫБРАННЫЙ ДЕНЬ",style=MaterialTheme.typography.labelSmall,color=finish.accent,fontWeight=FontWeight.Bold,letterSpacing=1.1.sp)
                                Text(dayLabel(day),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=finish.text)
                            }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            CalendarDayMetric("Доход",money(di,c),positive,Icons.Rounded.ArrowDownward,Modifier.weight(1f))
                            CalendarDayMetric("Расход",money(de,c),expenseTint,Icons.Rounded.ArrowUpward,Modifier.weight(1f))
                        }
                        Surface(shape=RoundedCornerShape(14.dp),color=finish.field,contentColor=finish.text,border=BorderStroke(1.dp,finish.accent.copy(alpha=.20f))) {
                            Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                                Text("Итог дня:",color=finish.muted,fontWeight=FontWeight.SemiBold)
                                Text(money(di-de,c),color=if(di-de>=0)positive else expenseTint,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleMedium)
                            }
                        }
                        if(selected.isNotEmpty()||selectedReminders.isNotEmpty()||selectedGoals.isNotEmpty()||selectedDebts.isNotEmpty()||selectedSubscriptions.isNotEmpty()) {
                            Text("СОБЫТИЯ ДНЯ",style=MaterialTheme.typography.labelSmall,color=finish.accent,fontWeight=FontWeight.Bold,letterSpacing=0.9.sp)
                            selected.forEach{t-> CalendarDayEvent(t.title,t.category,(if(t.income)"+" else "−")+money(conv(t.amount,t.currency,c,auto,rates),c),if(t.income) positive else expenseTint,if(t.income)Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward)}
                            selectedReminders.forEach{CalendarDayEvent(it.title,"Напоминание",null,finish.accent,Icons.Rounded.NotificationsActive)}
                            selectedGoals.forEach{CalendarDayEvent(it.name,"Цель • осталось",money((it.target-it.saved).coerceAtLeast(0.0),it.currency),finish.accent,Icons.Rounded.Flag)}
                            selectedDebts.forEach{d0->CalendarDayEvent(d0.person,if(d0.mine)"Вернуть долг" else "Ожидается возврат",money((d0.amount-d0.paid).coerceAtLeast(0.0),"RUB"),Color(0xFFFFC078),Icons.Rounded.CreditCard)}
                            selectedSubscriptions.forEach{payment-> val sub=payment.subscription
                                CalendarDayEvent(sub.name,"Подписка • запланировано","−"+money(conv(sub.amount,sub.currency,c,auto,rates),c),expenseTint,Icons.Rounded.Autorenew)
                            }
                        } else {
                            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                                Icon(Icons.Rounded.EventAvailable,null,tint=finish.muted,modifier=Modifier.size(19.dp))
                                Text("На этот день ничего не запланировано.",style=MaterialTheme.typography.bodySmall,color=finish.muted)
                            }
                        }
                        HorizontalDivider(color=finish.accent.copy(alpha=0.17f))
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            ObsidianGlassButton("Расход",Modifier.weight(1f).semantics { contentDescription="Добавить расход" },Icons.Rounded.Remove,expenseTint,onClick=addExpense)
                            ObsidianGlassButton("Доход",Modifier.weight(1f).semantics { contentDescription="Добавить доход" },Icons.Rounded.Add,positive,onClick=addIncome)
                        }
                        ObsidianGoldButton("Напоминание",Modifier.fillMaxWidth().semantics { contentDescription="Добавить напоминание" },Icons.Rounded.NotificationsActive,onClick=addReminder)
                    }
                }
            }
        }
        if(mode=="События"){
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){Text("Ближайшие события",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);if(upcoming.isEmpty())Text("Активных напоминаний нет.",style=MaterialTheme.typography.bodySmall);upcomingGoals.forEach{g0->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text("🎯 "+g0.name,fontWeight=FontWeight.SemiBold);Text("Цель • "+money((g0.target-g0.saved).coerceAtLeast(0.0),g0.currency),style=MaterialTheme.typography.labelSmall)};Text(g0.deadline,style=MaterialTheme.typography.bodySmall)}};upcoming.forEach{r0->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(r0.title,fontWeight=FontWeight.SemiBold);Text(r0.repeat,style=MaterialTheme.typography.labelSmall)};Text(r0.date,style=MaterialTheme.typography.bodySmall)}};FilledTonalButton(addReminder,Modifier.fillMaxWidth()){Text("+ Добавить напоминание")}}}}
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text("Регулярные операции",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);if(recurring.isEmpty())Text("Повторяющихся операций пока нет.",style=MaterialTheme.typography.bodySmall);recurring.forEach{t->Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween){Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.SemiBold);Text(t.repeat+" • "+t.category,style=MaterialTheme.typography.labelSmall)};Text((if(t.income)"+" else "-")+money(conv(t.amount,t.currency,c,auto,rates),c),fontWeight=FontWeight.Bold,color=if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)}}}}}
        }
        if(mode=="Прогноз"){
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Прогноз до конца месяца",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);Text("Расчёт учитывает текущий баланс, средний темп операций и запланированные регулярные события.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){MetricCard("Доход/день",money(avgDailyIncome,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Расход/день",money(avgDailyExpense,c),MaterialTheme.colorScheme.error,Modifier.weight(1f))};Text("Изменение до конца месяца: "+money(projectedChange,c),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold,color=if(projectedChange>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Text("Прогнозный остаток: "+money(projectedEndBalance,c),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold,color=if(projectedEndBalance>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Text("Текущий баланс: "+money(visibleBalance,c)+" • дней осталось: "+daysRemaining,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);if(recurring.isNotEmpty()){Text("Регулярные операции",fontWeight=FontWeight.SemiBold);recurring.take(6).forEach{Text("• "+it.title+" — "+it.repeat+" — "+money(conv(it.amount,it.currency,c,auto,rates),c),style=MaterialTheme.typography.bodySmall)}}}}}
            item {
                VipCard(Modifier.fillMaxWidth(), shape=RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Text("Предстоящие подписки", style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
                        Text("Учтено в прогнозе: "+money(-subscriptionForecast,c),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.error)
                        if (subscriptionForecastPayments.isEmpty()) Text("Нет запланированных списаний по подпискам.",style=MaterialTheme.typography.bodySmall)
                        subscriptionForecastPayments.forEach { payment ->
                            val sub = payment.subscription
                            Row(Modifier.fillMaxWidth(),Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(sub.name,fontWeight=FontWeight.SemiBold)
                                    Text(SimpleDateFormat("dd.MM.yyyy",Locale.getDefault()).format(payment.date)+" • "+sub.accountName.ifBlank { "Любой счёт" },style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("−"+money(conv(sub.amount,sub.currency,c,auto,rates),c),color=MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            item{Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){Text("Финансовые предупреждения",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold);Text(if(projectedEndBalance<0)"⚠️ Прогнозный остаток отрицательный: проверьте платежи и даты долгов." else "✓ По прогнозу баланс останется положительным.",color=if(projectedEndBalance<0)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,fontWeight=FontWeight.SemiBold);if(expense>income&&income>0)Text("Расходы уже превышают доходы за этот месяц.",color=MaterialTheme.colorScheme.error);if(upcoming.isNotEmpty())Text("Впереди "+upcoming.size+" активных напоминаний.",color=MaterialTheme.colorScheme.tertiary);if(debts.any{it.dueDate.isNotBlank()&&it.amount>it.paid})Text("Учтены долги с указанными датами возврата.",style=MaterialTheme.typography.bodySmall)}}}
        }
        if(monthBudgetRows.isNotEmpty()) item { Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),elevation=CardDefaults.cardElevation(2.dp)){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){Text("Связь с бюджетом",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold);monthBudgetRows.forEach{(budget,spent,ratio)->Column(verticalArrangement=Arrangement.spacedBy(5.dp)){Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(budget.name,Modifier.weight(1f),fontWeight=FontWeight.SemiBold);Text((if(spent.isFinite()) money(spent,budget.currency) else "—")+" / "+(if(budget.limit.isFinite()) money(budget.limit,budget.currency) else "—"),style=MaterialTheme.typography.labelMedium)};LinearProgressIndicator(progress={if(ratio.isFinite()) ratio.toFloat().coerceIn(0f,1f) else 0f},modifier=Modifier.fillMaxWidth().height(6.dp),color=if(ratio>=1)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary);Text(if(!ratio.isFinite())"Нет данных о курсе валют или лимите" else if(ratio>1)"Лимит превышен" else if(ratio>=1)"Лимит исчерпан" else if(ratio>=0.8)"Внимание: использовано "+(ratio*100).toInt()+"% бюджета" else "Использовано "+(ratio*100).toInt()+"% бюджета",style=MaterialTheme.typography.labelSmall,color=if(ratio>=0.8)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)}}}}}
    }
}


@Composable
private fun CalendarDayMetric(label:String, amount:String, tint:Color, icon:ImageVector, modifier:Modifier=Modifier) {
    val finish=LocalVipFinish.current
    Surface(modifier=modifier,shape=RoundedCornerShape(16.dp),color=finish.field,contentColor=finish.text,border=BorderStroke(1.dp,tint.copy(alpha=0.26f))) {
        Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
                Icon(icon,null,tint=tint,modifier=Modifier.size(16.dp))
                Text(label,style=MaterialTheme.typography.labelMedium,color=finish.muted)
            }
            Text(amount,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.ExtraBold,color=tint)
        }
    }
}

@Composable
private fun CalendarDayEvent(title:String,subtitle:String,amount:String?,tint:Color,icon:ImageVector) {
    val finish=LocalVipFinish.current
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha=0.13f)),contentAlignment=Alignment.Center){
            Icon(icon,null,tint=tint,modifier=Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title,color=finish.text,fontWeight=FontWeight.SemiBold)
            Text(subtitle,style=MaterialTheme.typography.labelSmall,color=finish.muted)
        }
        if(amount!=null)Text(amount,color=tint,fontWeight=FontWeight.Bold)
    }
}
