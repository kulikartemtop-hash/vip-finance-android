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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
internal fun Operations(
    ts: List<Transaction>, accounts: List<Account>, filter: String?, setFilter: (String?) -> Unit,
    add: () -> Unit, remove: (Transaction) -> Unit, edit: (Transaction) -> Unit, c: String, auto: Boolean, r: Map<String, Double>,
    search: String, setSearch: (String) -> Unit, tagSearch: String, setTagSearch: (String) -> Unit,
    newest: Boolean, setNewest: (Boolean) -> Unit, typeFilter: String, setTypeFilter: (String) -> Unit,
    categoryFilter: String, setCategoryFilter: (String) -> Unit, fromDate: String, setFromDate: (String) -> Unit,
    toDate: String, setToDate: (String) -> Unit, categories: List<String>, repeat: (Transaction) -> Unit
) {
    var filtersOpen by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(2.dp), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricCard("Доходы", money(ts.filter { it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) }, c), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                MetricCard("Расходы", money(ts.filter { !it.income && it.operationType != "transfer" }.sumOf { conv(it.amount, it.currency, c, auto, r) }, c), MaterialTheme.colorScheme.error, Modifier.weight(1f))
                MetricCard("Операций", ts.size.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
            elevation = CardDefaults.cardElevation(1.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("VIP FINANCE  •  ACTIVITY", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.0.sp)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Операции", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("${ts.size} операций в выборке", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(filtersOpen, { filtersOpen = !filtersOpen }, label = { Text(if (filtersOpen) "Скрыть" else "Фильтры") })
                        FilledTonalButton(onClick = add, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)) { Text("+ Добавить") }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            listOf("Все", "Доход", "Расход", "Перевод").forEach { kind ->
                FilterChip(
                    selected = typeFilter == kind,
                    onClick = { setTypeFilter(kind) },
                    label = { Text(kind) }
                )
            }
        }
        if (filtersOpen) {
            Card(Modifier.fillMaxWidth(), shape=RoundedCornerShape(20.dp), elevation=CardDefaults.cardElevation(2.dp)) {
                Column(
                    Modifier.fillMaxWidth().padding(12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement=Arrangement.spacedBy(8.dp)
                ) {
        OutlinedTextField(search,setSearch,label={Text("Поиск операций")},singleLine=true,modifier=Modifier.fillMaxWidth())
        OutlinedTextField(tagSearch,setTagSearch,label={Text("Поиск по тегу")},placeholder={Text("например: Авто")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Text("Счёт",fontWeight=FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(filter==null,{setFilter(null)},label={Text("Все")});accounts.forEach{a->FilterChip(filter==a.name,{setFilter(a.name)},label={Text(a.name)})}}
        Text("Категория",fontWeight=FontWeight.SemiBold)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){FilterChip(categoryFilter=="Все",{setCategoryFilter("Все")},label={Text("Все")});categories.distinct().forEach{v->FilterChip(categoryFilter==v,{setCategoryFilter(v)},label={Text(v)})}}
        Text("Период",fontWeight=FontWeight.SemiBold)
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){OutlinedTextField(fromDate,setFromDate,label={Text("С даты")},placeholder={Text("дд.мм.гггг")},modifier=Modifier.weight(1f),singleLine=true);OutlinedTextField(toDate,setToDate,label={Text("По дату")},placeholder={Text("дд.мм.гггг")},modifier=Modifier.weight(1f),singleLine=true)}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(5.dp)){
            val today=Calendar.getInstance()
            val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.getDefault())
            FilterChip(fromDate==fmt.format(today.time)&&toDate==fmt.format(today.time),{val d=fmt.format(today.time);setFromDate(d);setToDate(d)},label={Text("Сегодня")})
            FilterChip(fromDate==fmt.format(Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-6)}.time),{val start=Calendar.getInstance().apply{add(Calendar.DAY_OF_YEAR,-6)};setFromDate(fmt.format(start.time));setToDate(fmt.format(today.time))},label={Text("7 дней")})
            FilterChip(fromDate==fmt.format(Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1)}.time),{val start=Calendar.getInstance().apply{set(Calendar.DAY_OF_MONTH,1)};setFromDate(fmt.format(start.time));setToDate(fmt.format(today.time))},label={Text("Месяц")})
            TextButton(onClick={setFromDate("");setToDate("");setTagSearch("");setTypeFilter("Все");setCategoryFilter("Все");setFilter(null)}){Text("Сбросить")}}
        Row(verticalAlignment=Alignment.CenterVertically){Text("Сначала новые",Modifier.weight(1f));Switch(newest,setNewest)}
                }
            }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Последние операции", style=MaterialTheme.typography.titleMedium, fontWeight=FontWeight.Bold)
            Text(if (newest) "Новые сверху" else "Старые сверху", style=MaterialTheme.typography.labelSmall, color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            verticalArrangement=Arrangement.spacedBy(8.dp),
            contentPadding=PaddingValues(bottom=8.dp)
        ){
            val ordered=if(newest)ts.sortedByDescending{it.timestamp}else ts.sortedBy{it.timestamp}
            if (ordered.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                                Text(
                                    if (ts.isEmpty() && (search.isNotBlank() || tagSearch.isNotBlank() || typeFilter != "Все" || categoryFilter != "Все" || filter != null || fromDate.isNotBlank() || toDate.isNotBlank())) "⌕" else "↔",
                                    modifier = Modifier.padding(14.dp),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            val filteredOut = search.isNotBlank() || tagSearch.isNotBlank() || typeFilter != "Все" || categoryFilter != "Все" || filter != null || fromDate.isNotBlank() || toDate.isNotBlank()
                            Text(if (filteredOut) "Ничего не найдено" else "Операций пока нет", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                if (filteredOut) "Измените фильтры или сбросьте их, чтобы увидеть операции." else "Добавьте первую операцию — доход или расход.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (filteredOut) {
                                OutlinedButton(onClick = {
                                    setSearch("")
                                    setTagSearch("")
                                    setTypeFilter("Все")
                                    setCategoryFilter("Все")
                                    setFilter(null)
                                    setFromDate("")
                                    setToDate("")
                                }) { Text("Сбросить фильтры") }
                            } else {
                                Button(onClick = add) { Text("+ Добавить расход") }
                            }
                        }
                    }
                }
            }
            itemsIndexed(ordered){index,t->
                val day=SimpleDateFormat("dd MMMM yyyy",Locale.getDefault()).format(Date(t.timestamp))
                val previousDay=ordered.getOrNull(index-1)?.let{SimpleDateFormat("dd MMMM yyyy",Locale.getDefault()).format(Date(it.timestamp))}
                Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
                    if(index==0||day!=previousDay) Text(day.replaceFirstChar{it.uppercase()},style=MaterialTheme.typography.titleSmall,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.primary,modifier=Modifier.padding(top=4.dp))
                val transfer=t.operationType=="transfer"
                Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=if(transfer)MaterialTheme.colorScheme.secondaryContainer.copy(.45f)else if(t.income)MaterialTheme.colorScheme.primaryContainer.copy(.42f)else MaterialTheme.colorScheme.surface)){
                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(if(transfer)MaterialTheme.colorScheme.secondaryContainer else if(t.income)MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer),contentAlignment=Alignment.Center){Text(if(transfer)"⇄"else if(t.income)"↗"else"↘",color=if(transfer)MaterialTheme.colorScheme.secondary else if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)}
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)){Text(t.title,fontWeight=FontWeight.SemiBold);Text(if(transfer)"${t.accountName} → ${t.toAccountName}" else "${t.category} • ${t.accountName}",style=MaterialTheme.typography.bodySmall);if(t.tags.isNotBlank())Text("🏷 ${t.tags}",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary);if(t.note.isNotBlank())Text(t.note,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);Text(SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.getDefault()).format(Date(t.timestamp)),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant);if(t.repeat!="Не повторять")Text("↻ ${t.repeat}",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.primary)}
                        Column(horizontalAlignment=Alignment.End){Text((if(transfer)"⇄"else if(t.income)"+"else"−")+" "+money(conv(t.amount,t.currency,c,auto,r),c),fontWeight=FontWeight.Bold,color=if(transfer)MaterialTheme.colorScheme.secondary else if(t.income)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error);Row{
                            if(!transfer) TextButton(onClick={edit(t)}){Text("Изменить")}
                            TextButton(onClick={repeat(t)}){Text("Повторить")}
                            TextButton(onClick={remove(t)}){Text("Удалить")}
                        }}
                    }
                }
            }
        }
    }
    }
}
