package com.example.vipfinance.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.graphics.vector.ImageVector

internal fun vipIconVector(key: String): ImageVector = when (key) {
    "account_balance" -> Icons.Rounded.AccountBalance
    "credit_card" -> Icons.Rounded.CreditCard
    "wallet" -> Icons.Rounded.AccountBalanceWallet
    "savings" -> Icons.Rounded.Savings
    "shopping_cart" -> Icons.Rounded.ShoppingCart
    "restaurant" -> Icons.Rounded.Restaurant
    "coffee" -> Icons.Rounded.LocalCafe
    "shopping_bag" -> Icons.Rounded.ShoppingBag
    "directions_car" -> Icons.Rounded.DirectionsCar
    "fuel" -> Icons.Rounded.LocalGasStation
    "home" -> Icons.Rounded.Home
    "repair" -> Icons.Rounded.Build
    "favorite" -> Icons.Rounded.Favorite
    "fitness" -> Icons.Rounded.FitnessCenter
    "pets" -> Icons.Rounded.Pets
    "clothes" -> Icons.Rounded.Checkroom
    "phone" -> Icons.Rounded.PhoneIphone
    "subscriptions" -> Icons.Rounded.Subscriptions
    "school" -> Icons.Rounded.School
    "flight" -> Icons.Rounded.Flight
    "movie" -> Icons.Rounded.Movie
    "payments" -> Icons.Rounded.Payments
    "gift" -> Icons.Rounded.CardGiftcard
    "taxes" -> Icons.Rounded.ReceiptLong
    "briefcase" -> Icons.Rounded.Work
    "trending_up" -> Icons.Rounded.TrendingUp
    "crypto" -> Icons.Rounded.Diamond
    else -> Icons.Rounded.Category
}

internal fun pageIconVector(page: String): ImageVector = when (page) {
    "Главная" -> Icons.Rounded.Dashboard
    "Операции" -> Icons.Rounded.ReceiptLong
    "Расходы" -> Icons.Rounded.ArrowDownward
    "Доходы" -> Icons.Rounded.ArrowUpward
    "Счета" -> Icons.Rounded.CreditCard
    "Категории" -> Icons.Rounded.Category
    "Бюджеты" -> Icons.Rounded.PieChart
    "Аналитика" -> Icons.Rounded.DonutLarge
    "Календарь" -> Icons.Rounded.CalendarMonth
    "Конвертер" -> Icons.Rounded.CurrencyExchange
    "Долги" -> Icons.Rounded.SwapHoriz
    "Цели" -> Icons.Rounded.Flag
    "Напоминания" -> Icons.Rounded.NotificationsActive
    "Чеки" -> Icons.Rounded.DocumentScanner
    "VIP Центр" -> Icons.Rounded.AutoAwesome
    "Кэшбэк" -> Icons.Rounded.Percent
    "Подписки" -> Icons.Rounded.Subscriptions
    "Автопилот" -> Icons.Rounded.AutoFixHigh
    "Конверты" -> Icons.Rounded.AccountBalanceWallet
    "Проекты" -> Icons.Rounded.FlightTakeoff
    "Покупки" -> Icons.Rounded.ShoppingCart
    "Симулятор" -> Icons.Rounded.ShowChart
    "Калькуляторы" -> Icons.Rounded.Calculate
    "Хаб" -> Icons.Rounded.GridView
    else -> Icons.Rounded.AutoAwesome
}
