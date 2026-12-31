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
    bankAlerts: List<BankAlert>,
    bankHistory: BankCheckHistory,
    bankAccess: BankAccess,
    bankChecking: Boolean,
    hideBalances: Boolean,
    onOpenSettings: () -> Unit,
    autoRules: List<AutoCategoryRule>,
    categories: List<Category>,
    onOpenBankReview: () -> Unit,
    onRefreshPushes: () -> Unit,
    onAddRule: (AutoCategoryRule) -> Unit,
    onDeleteRule: (AutoCategoryRule) -> Unit
) {
    val context = LocalContext.current
    var showAddRule by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 128.dp)
    ) {
        // Private, local center. Guest profile never sees owner queue/history.
        if (!guestMode) {
            item {
                BankCenterOverview(bankAccess, bankHistory, bankAlerts, BankReviewRepository.hours(context),
                    bankChecking, hideBalances, onRefreshPushes, onOpenBankReview, onOpenSettings,
                    onPushSettings = { BankNotificationListener.openSettings(context) })
            }
            item { BankCenterQueue(bankAlerts, hideBalances, onOpenBankReview) }
            item { BankCenterHistory(bankHistory, hideBalances) }
            item { BankCenterDecisions(bankHistory) }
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


