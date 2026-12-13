package com.example.vipfinance

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow

private fun smartBudgetPeriodBounds(period:String, now:Long=System.currentTimeMillis()):Pair<Long,Long>{
    val start=Calendar.getInstance().apply{timeInMillis=now;set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}
    when(period){ "Неделя"->start.add(Calendar.DAY_OF_MONTH,-6); "3 месяца"->{start.set(Calendar.DAY_OF_MONTH,1);start.add(Calendar.MONTH,-2)}; "6 месяцев"->{start.set(Calendar.DAY_OF_MONTH,1);start.add(Calendar.MONTH,-5)}; "Год"->start.set(Calendar.DAY_OF_YEAR,1); else->start.set(Calendar.DAY_OF_MONTH,1) }
    val end=Calendar.getInstance().apply{timeInMillis=start.timeInMillis}
    when(period){ "Неделя"->end.add(Calendar.DAY_OF_MONTH,7); "3 месяца"->end.add(Calendar.MONTH,3); "6 месяцев"->end.add(Calendar.MONTH,6); "Год"->end.add(Calendar.YEAR,1); else->end.add(Calendar.MONTH,1) }
    return start.timeInMillis to end.timeInMillis
}

@Composable
fun SmartCenter(
    accounts: List<Account>, tx: List<Transaction>, debts: List<Debt>, goals: List<Goal>,
    budgets: List<Budget>, categories: List<Category>, currency: String, auto: Boolean, rates: Map<String,Double>,
    onVoiceTransaction: (Transaction) -> Unit,
    onImportTransactions: (List<Transaction>) -> Unit,
    backupJson: () -> String
) {
    val visible=accounts.filter{!it.hidden}
    val balance=visible.sumOf{conv(it.balance,it.currency,currency,auto,rates)}
    val expenses=tx.filter{!it.income&&it.operationType!="transfer"}
    val incomes=tx.filter{it.income&&it.operationType!="transfer"}
    val now=System.currentTimeMillis()
    val month=Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1);set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
    val monthExpenses=expenses.filter{it.timestamp in month..now}.sumOf{conv(it.amount,it.currency,currency,auto,rates)}
    val monthIncome=incomes.filter{it.timestamp in month..now}.sumOf{conv(it.amount,it.currency,currency,auto,rates)}
    val net=monthIncome-monthExpenses
    val recentMonths=(0..2).map{offset->
        val c=Calendar.getInstance().apply{add(Calendar.MONTH,-offset)}
        val start=(c.clone() as Calendar).apply{set(Calendar.DAY_OF_MONTH,1);set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
        val end=(c.clone() as Calendar).apply{add(Calendar.MONTH,1);set(Calendar.DAY_OF_MONTH,1);set(Calendar.HOUR_OF_DAY,0);set(Calendar.MINUTE,0);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis
        val i=incomes.filter{it.timestamp>=start&&it.timestamp<end&&it.timestamp<=now}.sumOf{conv(it.amount,it.currency,currency,auto,rates)}
        val e=expenses.filter{it.timestamp>=start&&it.timestamp<end&&it.timestamp<=now}.sumOf{conv(it.amount,it.currency,currency,auto,rates)}
        i-e
    }
    val avgNet=recentMonths.average()
    val recurring=expenses.filter{it.timestamp<=now}.groupBy{it.title.ifBlank{it.category}.trim().lowercase(Locale.getDefault())}.mapNotNull{(name,list)->
        if(list.size<2)null else {
            val sorted=list.sortedBy{it.timestamp}
            val gaps=sorted.zipWithNext().map{(a,b)->(b.timestamp-a.timestamp)/86400000.0}
            val gap=gaps.average()
            if(gap in 20.0..100.0) name to list.sumOf{conv(it.amount,it.currency,currency,auto,rates)}/list.size else null
        }
    }.sortedByDescending{it.second}
    val overspend=expenses.filter{it.timestamp in month..now}.groupBy{it.category}.mapValues{(_,v)->v.sumOf{conv(it.amount,it.currency,currency,auto,rates)}}.maxByOrNull{it.value}
    val debtOutstandingRub=debts.filter{it.mine}.sumOf{it.outstanding()}
    val debtReceivableRub=debts.filter{!it.mine}.sumOf{it.outstanding()}
    val debtOutstanding=conv(debtOutstandingRub,"RUB",currency,auto,rates)
    val debtReceivable=conv(debtReceivableRub,"RUB",currency,auto,rates)
    val warnings=budgets.mapNotNull{b->
        val bounds=smartBudgetPeriodBounds(b.period)
        val spent=expenses.asSequence().filter{it.timestamp>=bounds.first&&it.timestamp<bounds.second&&it.timestamp<=now}
            .filter{b.category.isBlank()||it.category==b.category}
            .filter{b.accountName.isBlank()||it.accountName==b.accountName}
            .sumOf{conv(it.amount,it.currency,b.currency,auto,rates)}
        if(b.limit>0&&spent/b.limit>=.8)b.name to spent/b.limit*100 else null
    }
    val context=androidx.compose.ui.platform.LocalContext.current
    val exportLauncher=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        if(uri!=null) runCatching{context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use{it.write(backupJson())}}
    }
    LazyColumn(verticalArrangement=Arrangement.spacedBy(12.dp),contentPadding=PaddingValues(bottom=24.dp)){
        item { PremiumSuite(context, accounts, tx, debts, goals, budgets, currency, auto, rates) }
        item{SmartCard("🤖 Финансовый помощник","Локальный анализ без отправки финансовых данных"){
            Text(when{
                monthIncome<=0&&monthExpenses>0->"В этом месяце есть расходы без зафиксированного дохода."
                net<0->"Расходы превышают доходы на ${money(abs(net),currency)}."
                warnings.isNotEmpty()->"Бюджеты близки к лимиту: ${warnings.joinToString(", "){it.first}}."
                recurring.isNotEmpty()->"Найдено ${recurring.size} вероятных регулярных платежа."
                else->"Финансовый темп выглядит устойчиво."
            })
        }}
        item{SmartCard("📈 Прогноз баланса","На основе среднего результата последних трёх месяцев"){
            Text("Через 3 месяца: ${money(balance+avgNet*3,currency)}")
            Text("Через 6 месяцев: ${money(balance+avgNet*6,currency)}")
            Text("Через 12 месяцев: ${money(balance+avgNet*12,currency)}",fontWeight=FontWeight.Bold)
            Text(if(avgNet>=0)"Тренд: +${money(avgNet,currency)} в месяц" else "Тренд: ${money(avgNet,currency)} в месяц")
        }}
        item{SmartCard("🔁 Подписки и регулярные платежи","Автоматический поиск повторяющихся расходов"){
            if(recurring.isEmpty())Text("Пока не найдено достаточно повторений.")
            recurring.take(8).forEach{(name,amount)->Text("${name.replaceFirstChar{it.uppercase()}} • ${money(amount,currency)} в среднем")}
            if(recurring.isNotEmpty())Text("Примерная сумма: ${money(recurring.sumOf{it.second},currency)}",fontWeight=FontWeight.Bold)
        }}
        item{SmartCard("🚨 Умные предупреждения","Проверка перерасхода и денежного дефицита"){
            if(net<0)Text("⚠️ Текущий месяц уходит в минус.")
            if(overspend!=null)Text("Крупнейшая категория: ${overspend.key} — ${money(overspend.value,currency)}")
            warnings.forEach{Text("Бюджет «${it.first}» использован на ${"%.0f".format(it.second)}%")}
            if(net>=0&&warnings.isEmpty())Text("Критических предупреждений нет.")
        }}
        item{SmartCard("🎯 Цели","Автоматическая оценка достижения целей"){
            goals.filter{it.saved<it.target}.take(8).forEach{g->
                val monthly=conv(avgNet,currency,g.currency,auto,rates).coerceAtLeast(0.0)
                val left=(g.target-g.saved).coerceAtLeast(0.0)
                val months=if(monthly>0)max(1.0,left/monthly)else Double.POSITIVE_INFINITY
                Text("${g.name}: осталось ${money(left,g.currency)} • "+if(months.isFinite())"≈ ${"%.1f".format(months)} мес." else "нужны дополнительные накопления")
            }
            if(goals.none{it.saved<it.target})Text("Все текущие цели выполнены или отсутствуют.")
        }}
        item{SmartCard("💳 Долги","Контроль долговой нагрузки"){
            Text("Осталось по долгам: ${money(debtOutstanding,currency)}",fontWeight=FontWeight.Bold)
            Text(if(debtOutstanding>balance)"⚠️ Долговая нагрузка выше доступного баланса." else "Нагрузка по долгам в пределах текущего баланса.")
        }}
        item{SmartCard("🧠 Финансовое здоровье","Оценка по текущему поведению"){
            val score=(100-(if(net<0)30 else 0)-(if(monthIncome>0&&monthExpenses/monthIncome>.8)20 else 0)-(if(warnings.isNotEmpty())15 else 0)-(if(debtOutstanding>balance&&balance>0)15 else 0)).coerceIn(0,100)
            Text("$score / 100",style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.ExtraBold)
            Text(when{score>=80->"Отличное состояние";score>=60->"Нормальное состояние";else->"Есть зоны для улучшения"})
        }}
        item{SmartCard("📉 Оптимизатор долгов","Сравнение ускоренного погашения"){
            val open=debts.filter{it.mine}.map{d->d to d.outstanding()}.filter{it.second>0}
            if(open.isEmpty()) Text("Активных долгов нет.")
            else {
                val avalanche=open.sortedByDescending{it.first.interestRate}
                Text("Сначала выгоднее гасить: ${avalanche.first().first.person}",fontWeight=FontWeight.Bold)
                Text("Причина: ставка ${"%.1f".format(avalanche.first().first.interestRate)}%")
                Text("Стратегия: направляйте минимум на остальные долги, а свободные деньги — на самый дорогой по ставке.")
            }
        }}
        item{SmartCard("📈 Инвестиции","Учет инвестиционных счетов внутри общей картины"){
            val investments=accounts.filter{it.type.contains("инвест",true)||it.type.contains("брок",true)}
            Text("Инвестиционных счетов: ${investments.size}")
            investments.forEach{a->Text("${a.name}: ${money(a.balance,a.currency)}")}
            if(investments.isEmpty())Text("Создайте счёт с типом «Инвестиции» или «Брокер», чтобы он появился здесь.")
        }}
        item{SmartCard("👨‍👩‍👧 Семейный режим","Локальный безопасный обзор без облачной передачи"){
            var family by remember{mutableStateOf(false)}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Text(if(family)"Семейный обзор включён" else "Личный режим")
                Switch(family,{family=it})
            }
            Text(if(family)"Показываем только общие финансовые показатели, без списка операций." else "Включите режим для совместного просмотра основных итогов на одном устройстве.")
            if(family)Text("Баланс семьи: ${money(balance,currency)}",fontWeight=FontWeight.Bold)
        }}
        item{SmartCard("💎 Чистый капитал","Активы минус обязательства"){
            val netWorth=balance-debtOutstanding+debtReceivable
            Text("Активы: ${money(balance,currency)}")
            Text("Я должен: ${money(debtOutstanding,currency)}")
            Text("Мне должны: ${money(debtReceivable,currency)}")
            Text("Чистый капитал: ${money(netWorth,currency)}",fontWeight=FontWeight.ExtraBold)
        }}
        item{SmartCard("📊 История капитала","Оценка динамики по денежному потоку"){
            Text("Изменение за месяц: ${money(avgNet,currency)}")
            Text(if(avgNet>=0)"Капитал растёт по текущему тренду." else "Капитал снижается — стоит пересмотреть расходы.")
        }}
        item{SmartCard("🧪 Сценарии «Что если?»","Влияние сокращения расходов"){
            val save10=monthExpenses*.10
            val save20=monthExpenses*.20
            Text("−10% расходов: +${money(save10,currency)} в месяц")
            Text("−20% расходов: +${money(save20,currency)} в месяц")
            Text("За год при −20%: +${money(save20*12,currency)}")
        }}
        item{SmartCard("🛟 Финансовая подушка","Покрытие текущих расходов"){
            val runway=if(monthExpenses>0)balance/monthExpenses else Double.POSITIVE_INFINITY
            Text(if(runway.isFinite())"Запас: ${"%.1f".format(runway)} месяца" else "Расходы пока не определены")
            Text(if(runway>=6)"Подушка сильная." else if(runway>=3)"Подушка приемлемая." else "Запас небольшой — резерв стоит увеличить.")
        }}
        item{VoiceInputCard(accounts,categories,onVoiceTransaction)}
        item{SmartCard("💾 Экспорт и резервная копия","Полная локальная копия данных"){
            Button(onClick={exportLauncher.launch("VIP-Finance-backup.json")}){Text("Сохранить резервную копию")}
            Text("Файл можно хранить отдельно и восстановить через настройки.")
        }}
    }
}
@Composable
fun VoiceInputCard(accounts: List<Account>, categories: List<Category>, onVoiceTransaction: (Transaction) -> Unit) {
    var voiceText by remember { mutableStateOf("") }
    var voiceMessage by remember { mutableStateOf("") }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val candidates = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
        val text = candidates.maxByOrNull { voiceCandidateScore(it) }.orEmpty().trim()
        voiceText = text
        val parsed = parseVoiceTransaction(text, accounts, categories, System.currentTimeMillis())
        if (parsed != null) {
            onVoiceTransaction(parsed)
            voiceMessage = if (parsed.income) {
                "Добавлен доход: " + money(parsed.amount, parsed.currency) + " • " + parsed.category + " • " + parsed.accountName
            } else {
                "Добавлен расход: " + money(parsed.amount, parsed.currency) + " • " + parsed.category + " • " + parsed.accountName
            }
        } else {
            voiceMessage = "Не смог определить операцию. Пример: «потратил 2800 на бензин с карты Тинькофф» или «получил зарплату 50000 на счёт Сбер»."
        }
    }
    SmartCard(
        "🎙️ Голосовой ввод",
        "Расход или доход • счёт/карта • категория: «потратил 2800 на бензин с карты Тинькофф»"
    ) {
        Button(onClick = {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ru-RU")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 8)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Скажите: потратил 2800 на бензин с карты Тинькофф")
            }
            runCatching { voiceLauncher.launch(intent) }
                .onFailure { voiceMessage = "Голосовой ввод недоступен на устройстве." }
        }) { Text("🎤 Говорить") }
        if (voiceText.isNotBlank()) Text("Распознано: " + voiceText)
        if (voiceMessage.isNotBlank()) Text(voiceMessage, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SmartCard(title:String,subtitle:String,content:@Composable ColumnScope.()->Unit){
    Card(shape=MaterialTheme.shapes.large){
        Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text(title,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold)
            Text(subtitle,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
            Column(verticalArrangement=Arrangement.spacedBy(5.dp),content=content)
        }
    }
}

private fun voiceCandidateScore(text:String):Int{
    val t=text.lowercase(Locale.getDefault())
    var score=0
    if(Regex("""\d""").containsMatchIn(t)) score+=5
    if(listOf("тысяч","руб","рублей","потрат","купил","оплат","расход","заработ","получил","получила","зарплат","доход","поступил","поступление","начисли","карта","счет","счёт").any{t.contains(it)}) score+=4
    if(listOf("на ","за ","в ","от ","с ","со ").any{t.contains(it)}) score+=1
    if(t.length>4) score+=1
    return score
}

fun parseVoiceTransaction(text:String, accounts:List<Account>, categories:List<Category>, timestamp:Long):Transaction?{
    if(text.isBlank()) return null
    val normalized=text.lowercase(Locale.getDefault()).replace('ё','е').replace(Regex("""\s+""")," ").trim()
    val amount=extractVoiceAmount(normalized) ?: return null
    val incomeWords=listOf("получил","получила","получено","заработал","заработала","зарплата","зарплату","доход","поступил","поступила","поступление","начисли","начислили","аванс","премия","кэшбэк","кешбек","вернули","возврат","продал","продала","фриланс")
    val expenseWords=listOf("потратил","потратила","потратить","потрачено","купил","купила","оплатил","оплатила","заплатил","заплатила","расход","покупка")
    val isIncome=incomeWords.any{normalized.contains(it)} && !expenseWords.any{normalized.contains(it)}
    val account=resolveVoiceAccount(normalized,accounts) ?: return null
    val category=resolveVoiceCategory(normalized,categories,isIncome)
    val titleWords=normalized
        .replace(Regex("""\b(я|сегодня|вчера|мне)\b""")," ")
        .replace(Regex("""\b(получил|получила|получено|заработал|заработала|получить|заработать|поступил|поступила|поступление|начисли|начислили|получение|доход|зарплата|зарплату|аванс|премия|кэшбэк|кешбек|вернули|возврат|продал|продала|фриланс|потратил|потратила|потратить|потрачено|купил|купила|оплатил|оплатила|заплатил|заплатила|расход|покупка)\b""")," ")
        .replace(Regex("""\d[\d\s.,]*""")," ")
        .replace(Regex("""\b(на|за|в|от|с|со)\b""")," ")
        .replace(Regex("""\s+""")," ").trim()
    val title=titleWords.ifBlank{category ?: if(isIncome)"Доход" else "Расход"}
    return Transaction(
        id=timestamp,
        title=title.replaceFirstChar{it.uppercase()},
        amount=amount,
        income=isIncome,
        accountName=account.name,
        category=category ?: if(isIncome)"Доход" else "Другое",
        timestamp=timestamp,
        currency=account.currency,
        operationType=if(isIncome)"income" else "expense"
    )
}

private fun resolveVoiceAccount(text:String, accounts:List<Account>):Account?{
    val visible=accounts.filter{!it.hidden}
    if(visible.isEmpty()) return null
    val normalized=text.replace('ё','е')
    val direct=visible.sortedByDescending{it.name.length}.firstOrNull{a->normalized.contains(a.name.lowercase(Locale.getDefault()).replace('ё','е'))}
    if(direct!=null)return direct
    val requestedCard=listOf("карта","с карты","на карту","карту").any{text.contains(it)}
    val requestedAccount=listOf("счет","счёт","со счета","со счёта","с счета","на счет","на счёт").any{text.contains(it)}
    return when{
        requestedCard -> visible.firstOrNull{it.type.contains("карт",true)}
        requestedAccount -> visible.firstOrNull{it.type.contains("сч",true)}
        else -> visible.firstOrNull()
    }
}

private fun resolveVoiceCategory(text:String,categories:List<Category>,income:Boolean):String?{
    val normalized=text.replace('ё','е')
    val aliases=linkedMapOf(
        "бензин" to "транспорт","топливо" to "транспорт","заправ" to "транспорт","масло" to "транспорт","шиномонтаж" to "транспорт","ремонт машины" to "транспорт","ремонт авто" to "транспорт",
        "продукт" to "продукты","супермаркет" to "продукты","еда" to "продукты","молоко" to "продукты","хлеб" to "продукты",
        "одежд" to "покупки","обув" to "покупки","куртк" to "покупки",
        "такси" to "транспорт","метро" to "транспорт","автобус" to "транспорт","билет" to "транспорт",
        "квартплат" to "жилье","квартир" to "жилье","аренд" to "жилье",
        "кино" to "развлечения","игр" to "развлечения","театр" to "развлечения",
        "аптек" to "здоровье","лекар" to "здоровье","врач" to "здоровье",
        "интернет" to "связь","телефон" to "связь","мобильн" to "связь",
        "подписк" to "подписки","зарплат" to "зарплата","аванс" to "зарплата","преми" to "зарплата"
    )
    val hit=aliases.entries.firstOrNull{normalized.contains(it.key)}?.value
    if(hit!=null){
        categories.firstOrNull{it.name.replace('ё','е').equals(hit,true)}?.let{return it.name}
        categories.firstOrNull{it.name.replace('ё','е').contains(hit,true)||hit.contains(it.name.replace('ё','е'),true)}?.let{return it.name}
    }
    categories.sortedByDescending{it.name.length}.firstOrNull{normalized.contains(it.name.lowercase(Locale.getDefault()).replace('ё','е'))}?.let{return it.name}
    return if(income) categories.firstOrNull{it.name.equals("Зарплата",true)}?.name else categories.firstOrNull{it.name.equals("Другое",true)}?.name
}

private fun extractVoiceAmount(text:String):Double?{
    val numeric=Regex("""(?<!\d)\d{1,3}(?:[ .]\d{3})+(?:[.,]\d{1,2})?(?!\d)|(?<!\d)\d+(?:[.,]\d+)?(?!\d)""").findAll(text).map{it.value}.toList()
    numeric.firstOrNull{token->
        val compact=token.replace(" ","")
        val separator=compact.lastIndexOfAny(charArrayOf('.',','))
        val fraction=if(separator>=0) compact.length-separator-1 else 0
        fraction==3 && separator>=0
    }?.let{token->token.replace(" ","").replace(".","").replace(",","").toDoubleOrNull()?.let{v->if(v>=1.0)return v}}
    numeric.firstOrNull()?.let{token->
        val compact=token.replace(" ","")
        val comma=compact.lastIndexOf(',')
        val dot=compact.lastIndexOf('.')
        return when{
            comma>=0&&dot>=0->{val last=maxOf(comma,dot);val frac=compact.length-last-1;if(frac==3)compact.replace(",","").replace(".","").toDoubleOrNull() else compact.substring(0,last).replace(",","").replace(".","").toDoubleOrNull()?.let{whole->compact.substring(last+1).toDoubleOrNull()?.let{part->whole+part/10.0.pow(frac.toDouble())}}}
            comma>=0->{val frac=compact.length-comma-1;if(frac==3)compact.replace(",","").toDoubleOrNull() else compact.replace(',','.').toDoubleOrNull()}
            dot>=0->{val frac=compact.length-dot-1;if(frac==3)compact.replace(".","").toDoubleOrNull() else compact.toDoubleOrNull()}
            else->compact.toDoubleOrNull()
        }
    }
    return parseRussianNumber(text)
}

private fun parseRussianNumber(text:String):Double?{
    val ones=mapOf("ноль" to 0,"один" to 1,"одна" to 1,"два" to 2,"две" to 2,"три" to 3,"четыре" to 4,"пять" to 5,"шесть" to 6,"семь" to 7,"восемь" to 8,"девять" to 9)
    val teens=mapOf("десять" to 10,"одиннадцать" to 11,"двенадцать" to 12,"тринадцать" to 13,"четырнадцать" to 14,"пятнадцать" to 15,"шестнадцать" to 16,"семнадцать" to 17,"восемнадцать" to 18,"девятнадцать" to 19)
    val tens=mapOf("двадцать" to 20,"тридцать" to 30,"сорок" to 40,"пятьдесят" to 50,"шестьдесят" to 60,"семьдесят" to 70,"восемьдесят" to 80,"девяносто" to 90)
    val hundreds=mapOf("сто" to 100,"двести" to 200,"триста" to 300,"четыреста" to 400,"пятьсот" to 500,"шестьсот" to 600,"семьсот" to 700,"восемьсот" to 800,"девятьсот" to 900)
    val words=text.split(Regex("""[^а-я0-9]+""")).filter{it.isNotBlank()}
    var total=0;var current=0;var found=false
    for(w in words) when{
        ones[w]!=null->{current+=ones[w]!!;found=true}
        teens[w]!=null->{current+=teens[w]!!;found=true}
        tens[w]!=null->{current+=tens[w]!!;found=true}
        hundreds[w]!=null->{current+=hundreds[w]!!;found=true}
        w=="тысяча"||w=="тысячи"||w=="тысяч"->{total+=if(current==0)1000 else current*1000;current=0;found=true}
        w=="миллион"||w=="миллиона"||w=="миллионов"->{total+=if(current==0)1000000 else current*1000000;current=0;found=true}
    }
    val result=total+current
    return if(found&&result>0)result.toDouble() else null
}
