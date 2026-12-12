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
import java.util.Date
import java.util.Locale

@Composable
internal fun Home(
    total: Double, c: String, accounts: List<Account>, auto: Boolean, r: Map<String,Double>,
    selected: String?, income: Double, expense: Double, goals: List<Goal>, debts: List<Debt>, reminders: List<Reminder>, categories: List<Category>,
    budgets: List<Budget>, transactions: List<Transaction>,
    onVoiceTransaction: (Transaction) -> Unit, onOpenBudgets: () -> Unit, onAddAccount: () -> Unit, onNavigate: (String) -> Unit, pick: (String?) -> Unit
) {
    val visible = accounts.filter { !it.hidden }
    val selectedBalance = selected?.let { n -> visible.firstOrNull { it.name == n }?.let { conv(it.balance,it.currency,c,auto,r) } } ?: total
    val net = income - expense
    val spendRate = if (income > 0) (expense / income).coerceIn(0.0,1.0) else 0.0
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val flowColor = MaterialTheme.colorScheme.primary
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Card(modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(28.dp),elevation=CardDefaults.cardElevation(10.dp),colors=CardDefaults.cardColors(containerColor=Color.Transparent)) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary,MaterialTheme.colorScheme.tertiary,MaterialTheme.colorScheme.secondary))).padding(22.dp)) {
                    Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                            Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(.92f)))
                            Text("VIP FINANCE  •  ОБЗОР", color=Color.White.copy(.82f), style=MaterialTheme.typography.labelSmall, fontWeight=FontWeight.Bold, letterSpacing=1.2.sp)
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                Text(if(selected==null)"ОБЩИЙ БАЛАНС" else "БАЛАНС • ${selected.uppercase(Locale.getDefault())}",color=Color.White.copy(.78f),style=MaterialTheme.typography.labelLarge, letterSpacing=0.6.sp)
                                Text(money(selectedBalance,c),color=Color.White,style=MaterialTheme.typography.headlineLarge,fontWeight=FontWeight.ExtraBold, maxLines=1)
                            }
                            Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(Color.White.copy(.16f)).border(1.dp, Color.White.copy(.22f), RoundedCornerShape(18.dp)),contentAlignment=Alignment.Center){Text(sym(c),color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleLarge)}
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            Surface(shape=RoundedCornerShape(16.dp),color=Color.White.copy(.13f),modifier=Modifier.weight(1f)){Column(Modifier.padding(horizontal=10.dp, vertical=12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){Text("↑ ДОХОДЫ",color=Color.White.copy(.74f),style=MaterialTheme.typography.labelSmall, maxLines=1);Text(money(income,c),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=1)}}
                            Surface(shape=RoundedCornerShape(16.dp),color=Color.White.copy(.13f),modifier=Modifier.weight(1f)){Column(Modifier.padding(horizontal=10.dp, vertical=12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){Text("↓ РАСХОДЫ",color=Color.White.copy(.74f),style=MaterialTheme.typography.labelSmall, maxLines=1);Text(money(expense,c),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=1)}}
                            Surface(shape=RoundedCornerShape(16.dp),color=Color.White.copy(.13f),modifier=Modifier.weight(1f)){Column(Modifier.padding(horizontal=10.dp, vertical=12.dp), verticalArrangement=Arrangement.spacedBy(4.dp)){Text("↗ ОСТАТОК",color=Color.White.copy(.74f),style=MaterialTheme.typography.labelSmall, maxLines=1);Text(money(net,c),color=Color.White,fontWeight=FontWeight.Bold,style=MaterialTheme.typography.bodyMedium,maxLines=1)}}
                        }
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                elevation = CardDefaults.cardElevation(3.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("Быстрый доступ", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(
                                SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(Date()).replaceFirstChar { it.uppercase(Locale.getDefault()) } + " • всё важное рядом",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                            Text("✦", modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Операции") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("↔", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Операции", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("История и поиск", color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Аналитика") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.58f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("◔", color = MaterialTheme.colorScheme.onSecondaryContainer, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Аналитика", color = MaterialTheme.colorScheme.onSecondaryContainer, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Структура денег", color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Бюджеты") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("▥", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Бюджеты", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Лимиты и остатки", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        Card(
                            modifier = Modifier.weight(1f).clickable { onNavigate("Цели") },
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)),
                            elevation = CardDefaults.cardElevation(0.dp)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text("◎", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("Цели", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text("Прогресс накоплений", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    val expenseRate = if (income > 0) expense / income * 100.0 else 0.0
                    val status = when {
                        income <= 0.0 && expense > 0.0 -> "Расходы выше доступного дохода"
                        expenseRate <= 60.0 -> "Финансовый темп выглядит комфортно"
                        expenseRate <= 85.0 -> "Расходы стоит держать под контролем"
                        else -> "Высокая нагрузка расходов"
                    }
                    Text("Умная сводка", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(status, color = if (expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricCard("Расходы", "%.0f%%".format(expenseRate), if (expenseRate <= 60.0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, Modifier.weight(1f))
                        MetricCard("Целей", goals.count { it.saved < it.target }.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        MetricCard("Долгов", debts.count { it.paid < it.amount }.toString(), MaterialTheme.colorScheme.secondary, Modifier.weight(1f))
                    }
                    val next = reminders.filter { !it.done }.sortedBy { it.date }.firstOrNull()
                    if (next != null) Text("Ближайшее: " + next.title + " • " + next.date, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Card(shape=RoundedCornerShape(24.dp),elevation=CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        Column { Text("Финансовый поток",fontWeight=FontWeight.Bold,style=MaterialTheme.typography.titleMedium);Text("Доходы → расходы → остаток",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant) }
                        Text(money(net,c),fontWeight=FontWeight.Bold,color=if(net>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
                    }
                    Canvas(modifier=Modifier.fillMaxWidth().height(12.dp)) {
                        val w=size.width
                        drawRoundRect(color=trackColor,cornerRadius=androidx.compose.ui.geometry.CornerRadius(20f),size=androidx.compose.ui.geometry.Size(w,size.height))
                        if(income>0) drawRoundRect(color=flowColor,cornerRadius=androidx.compose.ui.geometry.CornerRadius(20f),size=androidx.compose.ui.geometry.Size(w*spendRate.toFloat(),size.height))
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Расходовано ${(spendRate*100).toInt()}%",style=MaterialTheme.typography.labelSmall);Text("Осталось ${((1-spendRate)*100).toInt()}%",style=MaterialTheme.typography.labelSmall,color=MaterialTheme.colorScheme.primary)}
                }
            }
        }
        item {
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
                    Column {
                        Text("Счета",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                        Text("${visible.size} активных счетов",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(onClick=onAddAccount,shape=RoundedCornerShape(14.dp)) {
                        Text("+ Добавить счёт",fontWeight=FontWeight.Bold)
                    }
                }
                LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)){item{FilterChip(selected==null,{pick(null)},label={Text("Все счета")})};items(visible){a->FilterChip(selected==a.name,{pick(a.name)},label={Text(a.name)})}}
            }
        }
        item {
            LazyRow(horizontalArrangement=Arrangement.spacedBy(12.dp)){
                items(visible){a->
                    Card(modifier=Modifier.width(210.dp),shape=RoundedCornerShape(22.dp),elevation=CardDefaults.cardElevation(6.dp),colors=CardDefaults.cardColors(containerColor=uiColor(a.iconColor).copy(alpha=.92f))){
                        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(40.dp).clip(RoundedCornerShape(13.dp)).background(Color.White.copy(.16f)),contentAlignment=Alignment.Center){Text(iconText(a.icon),color=Color.White,fontWeight=FontWeight.Bold)};Text(a.currency,color=Color.White.copy(.78f),style=MaterialTheme.typography.labelSmall)}
                            Text(a.name,color=Color.White.copy(.82f),style=MaterialTheme.typography.bodySmall)
                            Text(money(conv(a.balance,a.currency,c,auto,r),c),color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleLarge)
                            Text(a.type,color=Color.White.copy(.68f),style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                item {
                    Card(
                        modifier=Modifier.width(210.dp).height(156.dp).clickable(onClick=onAddAccount),
                        shape=RoundedCornerShape(22.dp),
                        border=BorderStroke(1.dp,MaterialTheme.colorScheme.primary.copy(alpha=.45f)),
                        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.primaryContainer.copy(alpha=.45f))
                    ) {
                        Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),contentAlignment=Alignment.Center) {
                                Text("+",color=MaterialTheme.colorScheme.onPrimary,style=MaterialTheme.typography.headlineMedium,fontWeight=FontWeight.Bold)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text("Добавить счёт",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.onSurface)
                            Text("Новый счёт или карта",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), elevation = CardDefaults.cardElevation(4.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Бюджеты", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text(if (budgets.isEmpty()) "Контроль расходов" else "${budgets.size} активных лимитов", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        TextButton(onClick = onOpenBudgets) { Text("Все бюджеты") }
                    }
                    if (budgets.isEmpty()) {
                        Text("Пока нет бюджетов. Создайте лимит во вкладке «Бюджеты», и здесь появятся потраченная сумма и остаток.", style = MaterialTheme.typography.bodyMedium)
                        OutlinedButton(onClick = onOpenBudgets, modifier = Modifier.fillMaxWidth()) { Text("Создать бюджет") }
                    } else {
                        budgets.take(3).forEach { budget ->
                            val spent = budgetSpent(budget, transactions, auto, r)
                            val spentInDisplayCurrency = conv(spent, budget.currency, c, auto, r)
                            val remaining = budget.limit - spent
                            val ratio = if (budget.limit > 0.0) (spent / budget.limit).coerceAtLeast(0.0) else 0.0
                            val statusColor = when {
                                ratio >= 1.0 -> MaterialTheme.colorScheme.error
                                ratio >= 0.8 -> MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(budget.name, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text("${(ratio * 100).toInt()}%", color = statusColor, style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(progress = { ratio.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(7.dp), color = statusColor)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Потрачено ${money(spentInDisplayCurrency, c)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(if (remaining >= 0.0) "Остаток ${money(conv(remaining, budget.currency, c, auto, r), c)}" else "Превышение ${money(conv(-remaining, budget.currency, c, auto, r), c)}", style = MaterialTheme.typography.bodySmall, color = if (remaining < 0.0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        if (budgets.size > 3) Text("И ещё ${budgets.size - 3}…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item { VoiceInputCard(accounts, categories, onVoiceTransaction) }
        item { Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){MetricCard("Доступно",money(selectedBalance,c),MaterialTheme.colorScheme.primary,Modifier.weight(1f));MetricCard("Чистый поток",money(net,c),if(net>=0)MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,Modifier.weight(1f))} }
    }
}
