package com.example.vipfinance.ui.screens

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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.*
import com.example.vipfinance.ui.components.*

@Composable
internal fun AutomationScreen(
    guestMode: Boolean = false,
    pendingPushes: List<PendingPushTx>,
    autoRules: List<AutoCategoryRule>,
    categories: List<Category>,
    pushAutoAdd: Boolean,
    onTogglePushAutoAdd: (Boolean) -> Unit,
    onConfirmPush: (PendingPushTx) -> Unit,
    onDismissPush: (PendingPushTx) -> Unit,
    onRefreshPushes: () -> Unit,
    onAddRule: (AutoCategoryRule) -> Unit,
    onDeleteRule: (AutoCategoryRule) -> Unit
) {
    val context = LocalContext.current
    var listenerActive by remember { mutableStateOf(!guestMode && BankNotificationListener.isEnabled(context)) }
    var showAddRule by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        listenerActive = !guestMode && BankNotificationListener.isEnabled(context)
        onRefreshPushes()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        // 1. Bank Push Interceptor Card (not available in a disposable guest session).
        if (!guestMode) item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = ObsidianTokens.ShellMid, contentColor = ObsidianTokens.WarmWhite),
                border = BorderStroke(1.2.dp, (if (listenerActive) ObsidianTokens.Mint else ObsidianTokens.Gold).copy(alpha = 0.45f))
            ) {
                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(ObsidianTokens.ShellTop, ObsidianTokens.ShellMid, ObsidianTokens.ShellBottom))).padding(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("БАНКОВСКИЙ АВТОПИЛОТ", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Gold, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp)
                                Text("Перехват Push-уведомлений", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = ObsidianTokens.WarmWhite)
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = (if (listenerActive) ObsidianTokens.Mint else ObsidianTokens.Coral).copy(alpha = 0.16f)
                            ) {
                                Text(
                                    if (listenerActive) "Активен" else "Выключен",
                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (listenerActive) ObsidianTokens.Mint else ObsidianTokens.Coral
                                )
                            }
                        }
                        Text("Т-Банк, Сбер, Альфа, ВТБ, Озон, Райффайзен, Яндекс Пэй, Газпромбанк, Revolut", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.MutedBeige)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ObsidianGoldButton(
                                text = if (listenerActive) "Настройки доступа" else "Включить доступ",
                                icon = Icons.Rounded.NotificationsActive,
                                modifier = Modifier.weight(1.3f)
                            ) {
                                BankNotificationListener.openSettings(context)
                            }
                            ObsidianGlassButton(
                                text = "Тест пуш",
                                icon = Icons.Rounded.PlayArrow,
                                accent = ObsidianTokens.Gold,
                                modifier = Modifier.weight(0.9f)
                            ) {
                                BankNotificationListener.processBankText(
                                    context,
                                    "Т-Банк",
                                    "Покупка 350 ₽ в Кофе с аппарата. Доступно 12 400 ₽"
                                )
                                listenerActive = BankNotificationListener.isEnabled(context)
                                onRefreshPushes()
                            }
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Записывать автоматически", fontWeight = FontWeight.Bold, color = ObsidianTokens.WarmWhite)
                                Text("Иначе пуши попадают в очередь подтверждения", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.MutedBeige)
                            }
                            Switch(checked = pushAutoAdd, onCheckedChange = onTogglePushAutoAdd)
                        }
                    }
                }
            }
        }

        // 2. Pending Push Queue
        if (pendingPushes.isNotEmpty()) {
            item {
                VipSectionHeader(
                    eyebrow = "Очередь подтверждения",
                    title = "Входящие пуши (${pendingPushes.size})",
                    subtitle = "Подтвердите операцию в одно касание"
                )
            }
            items(pendingPushes, key = { it.id }) { p ->
                val accent = if (p.income) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                VipCard(modifier = Modifier.fillMaxWidth(), borderColor = accent.copy(alpha = 0.35f)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${p.bankName} • ${p.category}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                Text(p.title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                                if (p.accountName.isNotBlank()) Text("Счёт: ${p.accountName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                (if (p.income) "+" else "−") + money(p.amount, p.currency),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accent
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { onConfirmPush(p) }, modifier = Modifier.weight(1.3f), shape = RoundedCornerShape(12.dp)) {
                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Подтвердить", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { onDismissPush(p) }, modifier = Modifier.weight(0.8f), shape = RoundedCornerShape(12.dp)) {
                                Text("Скрыть")
                            }
                        }
                    }
                }
            }
        }

        // 3. Auto-Categorization Rules
        item {
            VipSectionHeader(
                eyebrow = "Умная сортировка",
                title = "Правила автокатегорий",
                subtitle = "Работают для голоса, пушей, SMS и быстрого ввода",
                action = {
                    Button(onClick = { showAddRule = true }, shape = RoundedCornerShape(14.dp)) {
                        Text("+ Правило", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }

        if (autoRules.isEmpty()) {
            item {
                PremiumEmptyState(
                    title = "Правил пока нет",
                    description = "Добавьте правило: например «Кофе с аппарата» → «Рестораны и кафе», и приложение всегда будет распознавать его точно.",
                    actionLabel = "Добавить правило",
                    onAction = { showAddRule = true },
                    iconVector = Icons.Rounded.AutoFixHigh
                )
            }
        } else {
            items(autoRules, key = { it.id }) { rule ->
                VipCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.AutoFixHigh, MaterialTheme.colorScheme.primary, size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("«${rule.keyword}»", fontWeight = FontWeight.ExtraBold)
                            Text("→ ${rule.category} (${if (rule.income) "Доход" else "Расход"})", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDeleteRule(rule) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Удалить", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    if (showAddRule) {
        var keyword by remember { mutableStateOf("") }
        var isIncome by remember { mutableStateOf(false) }
        val pool = categories.filter { it.kind == if (isIncome) "income" else "expense" }
        var cat by remember(isIncome) { mutableStateOf(pool.firstOrNull()?.name ?: "Рестораны и кафе") }

        VipModalDialog(
            title = "Правило автокатегории",
            subtitle = "Если в названии есть слово — ставим нужную категорию",
            badge = "AUTO RULE",
            iconVector = Icons.Rounded.AutoFixHigh,
            onDismiss = { showAddRule = false },
            footer = {
                ObsidianGlassButton("Отмена", modifier = Modifier.weight(1f)) { showAddRule = false }
                ObsidianGoldButton(
                    text = "Сохранить",
                    icon = Icons.Rounded.Check,
                    enabled = keyword.isNotBlank() && cat.isNotBlank(),
                    modifier = Modifier.weight(1.4f)
                ) {
                    onAddRule(AutoCategoryRule(keyword = keyword.trim(), category = cat, income = isIncome))
                    showAddRule = false
                }
            }
        ) {
            DialogGroup("Ключевое слово или магазин") {
                DialogField("Если в тексте есть", "Например: Кофе с аппарата, Пятёрочка, Мойка", keyword, { keyword = it })
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ObsidianChip("Расход", selected = !isIncome, accent = ObsidianTokens.Coral, modifier = Modifier.weight(1f), onClick = { isIncome = false })
                    ObsidianChip("Доход", selected = isIncome, accent = ObsidianTokens.Mint, modifier = Modifier.weight(1f), onClick = { isIncome = true })
                }
            }
            DialogGroup("Назначить категорию") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(pool) { c0 -> ObsidianChip(c0.name, selected = cat == c0.name, icon = vipIconVector(c0.icon), onClick = { cat = c0.name }) }
                }
            }
        }
    }
}

