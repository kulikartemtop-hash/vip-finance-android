package com.example.vipfinance.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.vipfinance.ui.theme.LocalVipFinish
import com.example.vipfinance.BuildConfig
import com.example.vipfinance.ui.components.*

private data class HubItem(
    val page: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
internal fun HubScreen(
    accountsCount: Int,
    categoriesCount: Int,
    budgetsCount: Int,
    goalsCount: Int,
    debtsCount: Int,
    remindersCount: Int,
    cashbackRulesCount: Int,
    subscriptionsCount: Int,
    pendingPushesCount: Int,
    shoppingCount: Int,
    projectsCount: Int,
    onSplitBill: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCheckUpdate: () -> Unit,
    onReplaySplash: () -> Unit
) {
    val finish = LocalVipFinish.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val error = MaterialTheme.colorScheme.error

    val financeItems = listOf(
        HubItem("Счета", "Счета и карты", "$accountsCount активных", Icons.Rounded.CreditCard, primary),
        HubItem("Категории", "Категории", "$categoriesCount в каталоге", Icons.Rounded.Category, primary),
        HubItem("Бюджеты", "Бюджеты", "$budgetsCount лимитов", Icons.Rounded.PieChart, primary),
        HubItem("Аналитика", "Аналитика", "Графики и отчёты", Icons.Rounded.DonutLarge, primary),
        HubItem("Итоги месяца", "Итоги месяца", "Сравнение и советы", Icons.Rounded.Assessment, primary),
        HubItem("Расходы", "Центр расходов", "Анализ трат", Icons.Rounded.ArrowDownward, error),
        HubItem("Доходы", "Центр доходов", "Источники", Icons.Rounded.ArrowUpward, tertiary),
        HubItem("Подписки", "Радар подписок", "$subscriptionsCount активных", Icons.Rounded.Subscriptions, primary),
        HubItem("Автопилот", "Центр банковской сверки", if (pendingPushesCount > 0) "$pendingPushesCount ожидают решения" else "История проверок и правила", Icons.Rounded.AutoFixHigh, if (pendingPushesCount > 0) tertiary else primary),
        HubItem("Кэшбэк", "Кэшбэк-помощник", "$cashbackRulesCount правил карт", Icons.Rounded.Percent, primary),
        HubItem("Календарь", "Календарь", "Прогноз и даты", Icons.Rounded.CalendarMonth, primary)
    )

    val planningItems = listOf(
        HubItem("Конверты", "Конверты 50/30/20", "Распределение дохода", Icons.Rounded.AccountBalanceWallet, primary),
        HubItem("Проекты", "Проекты и поездки", "$projectsCount активных", Icons.Rounded.FlightTakeoff, primary),
        HubItem("Покупки", "Список покупок", "$shoppingCount позиций", Icons.Rounded.ShoppingCart, primary),
        HubItem("Симулятор", "What-If симулятор", "Прогноз на 12 мес.", Icons.Rounded.ShowChart, primary),
        HubItem("Калькуляторы", "Калькуляторы", "Вклады и кредиты", Icons.Rounded.Calculate, primary),
        HubItem("SPLIT_BILL", "Разделить чек", "С друзьями", Icons.Rounded.Groups, primary),
        HubItem("Цели", "Цели", "$goalsCount накоплений", Icons.Rounded.Flag, primary),
        HubItem("Долги", "Долги", "$debtsCount записей", Icons.Rounded.SwapHoriz, error),
        HubItem("Напоминания", "Напоминания", "$remindersCount активных", Icons.Rounded.NotificationsActive, primary),
        HubItem("Конвертер", "Конвертер", "Курсы валют", Icons.Rounded.CurrencyExchange, primary),
        HubItem("Чеки", "Чеки и выписки", "OCR + импорт", Icons.Rounded.DocumentScanner, primary),
        HubItem("VIP Центр", "VIP Центр", "Умные функции", Icons.Rounded.AutoAwesome, primary)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 124.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = finish.shellMid, contentColor = finish.text),
                border = BorderStroke(1.dp, primary.copy(alpha = 0.35f))
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(finish.heroStops))
                        .padding(20.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("PRIVATE WEALTH  •  ATELIER", style = MaterialTheme.typography.labelSmall, color = finish.accent, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                            Text("VIP Finance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = finish.text)
                            Text("Все инструменты управления капиталом", style = MaterialTheme.typography.bodySmall, color = finish.muted)
                        }
                        Icon(Icons.Rounded.Diamond, contentDescription = null, tint = finish.accent, modifier = Modifier.size(34.dp))
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ФИНАНСЫ", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 4.dp))
                financeItems.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item -> HubTileCard(item, Modifier.weight(1f)) { if (item.page == "SPLIT_BILL") onSplitBill() else onNavigate(item.page) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ПЛАНИРОВАНИЕ И СЕРВИСЫ", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 4.dp))
                planningItems.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item -> HubTileCard(item, Modifier.weight(1f)) { if (item.page == "SPLIT_BILL") onSplitBill() else onNavigate(item.page) } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("СИСТЕМА", style = MaterialTheme.typography.labelSmall, color = primary, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.2.sp, modifier = Modifier.padding(start = 4.dp))
                VipCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenSettings) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.Tune, primary, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Настройки и темы", fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium)
                            Text("7 люксовых тем, фоны, валюта, PIN и бэкап", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                VipCard(modifier = Modifier.fillMaxWidth(), onClick = onReplaySplash) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.PlayCircle, primary, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Повторить анимацию запуска", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Посмотреть фирменную заставку VIP Finance", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                VipCard(modifier = Modifier.fillMaxWidth(), onClick = onCheckUpdate) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        VipVectorBadge(Icons.Rounded.SystemUpdate, primary, size = 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Обновление приложения", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Установлена версия ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTileCard(item: HubItem, modifier: Modifier = Modifier, onClick: () -> Unit) {
    VipCard(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        borderColor = item.accent.copy(alpha = 0.25f),
        onClick = onClick
    ) {
        Column(
            Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VipVectorBadge(item.icon, item.accent, size = 42.dp, cornerRadius = 13.dp)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}
