package com.example.vipfinance.core

import androidx.compose.ui.graphics.Color
import com.example.vipfinance.Category
import java.util.Locale

internal val currencies = listOf("RUB", "GBP", "EUR", "USD", "CNY", "JPY", "CHF", "CAD", "AUD", "PLN", "BYN")
internal val currencyCountries = mapOf(
    "RUB" to "Россия", "GBP" to "Великобритания", "EUR" to "Еврозона", "USD" to "США",
    "CNY" to "Китай", "JPY" to "Япония", "CHF" to "Швейцария", "CAD" to "Канада",
    "AUD" to "Австралия", "PLN" to "Польша", "BYN" to "Беларусь"
)
internal fun currencyLabel(code: String) = code + " (" + (currencyCountries[code] ?: "—") + ")"

internal val pages = listOf(
    "Главная", "Операции", "Расходы", "Доходы", "Счета", "Категории",
    "Бюджеты", "Аналитика", "Календарь", "Конвертер", "Долги", "Цели",
    "Напоминания", "Чеки", "VIP Центр"
)

internal val backgroundStyles = listOf(
    "aurora" to "Северное сияние",
    "gold_glow" to "Золотое свечение",
    "mesh" to "Геометрия люкс",
    "minimal" to "Чистый минимал"
)

internal val incomeCategoryNames = setOf(
    "Зарплата", "Премия", "Подработка", "Бизнес", "Инвестиции",
    "Проценты по вкладам", "Кэшбэк", "Подарки", "Пенсия и пособия",
    "Возврат средств", "Продажа вещей", "Прочие доходы"
)

internal val defaultCategories = listOf(
    Category(name = "Продукты", kind = "expense", icon = "shopping_cart", color = "#2E9E5B"),
    Category(name = "Транспорт", kind = "expense", icon = "directions_car", color = "#2979FF"),
    Category(name = "Жильё", kind = "expense", icon = "home", color = "#8E44AD"),
    Category(name = "Развлечения", kind = "expense", icon = "movie", color = "#F39C12"),
    Category(name = "Здоровье", kind = "expense", icon = "favorite", color = "#E53935"),
    Category(name = "Покупки", kind = "expense", icon = "shopping_bag", color = "#A67C52"),
    Category(name = "Связь", kind = "expense", icon = "phone", color = "#3F51B5"),
    Category(name = "Подписки", kind = "expense", icon = "subscriptions", color = "#6C47FF"),
    Category(name = "Образование", kind = "expense", icon = "school", color = "#0097A7"),
    Category(name = "Путешествия", kind = "expense", icon = "flight", color = "#00ACC1"),
    Category(name = "Автомобиль", kind = "expense", icon = "directions_car", color = "#1E88E5"),
    Category(name = "Топливо", kind = "expense", icon = "fuel", color = "#FB8C00"),
    Category(name = "Ремонт", kind = "expense", icon = "repair", color = "#7E57C2"),
    Category(name = "Одежда и обувь", kind = "expense", icon = "clothes", color = "#8D6E63"),
    Category(name = "Рестораны и кафе", kind = "expense", icon = "restaurant", color = "#D4AF37"),
    Category(name = "Спорт", kind = "expense", icon = "fitness", color = "#00BFA5"),
    Category(name = "Домашние животные", kind = "expense", icon = "pets", color = "#AB47BC"),
    Category(name = "Налоги и комиссии", kind = "expense", icon = "taxes", color = "#607D8B"),
    Category(name = "Кредиты", kind = "expense", icon = "account_balance", color = "#3949AB"),
    Category(name = "Другое", kind = "expense", icon = "category", color = "#757575"),
    Category(name = "Зарплата", kind = "income", icon = "payments", color = "#00A878"),
    Category(name = "Премия", kind = "income", icon = "gift", color = "#D4AF37"),
    Category(name = "Подработка", kind = "income", icon = "briefcase", color = "#00897B"),
    Category(name = "Бизнес", kind = "income", icon = "account_balance", color = "#5B35F5"),
    Category(name = "Инвестиции", kind = "income", icon = "trending_up", color = "#00ACC1"),
    Category(name = "Проценты по вкладам", kind = "income", icon = "savings", color = "#2E9E5B"),
    Category(name = "Кэшбэк", kind = "income", icon = "credit_card", color = "#FB8C00"),
    Category(name = "Подарки", kind = "income", icon = "gift", color = "#D81B60"),
    Category(name = "Пенсия и пособия", kind = "income", icon = "payments", color = "#1E88E5"),
    Category(name = "Возврат средств", kind = "income", icon = "credit_card", color = "#039BE5"),
    Category(name = "Продажа вещей", kind = "income", icon = "shopping_bag", color = "#A67C52"),
    Category(name = "Прочие доходы", kind = "income", icon = "category", color = "#757575")
)

internal val categorySearchAliases = mapOf(
    "Продукты" to listOf("еда", "магазин", "супермаркет", "питание", "покупка еды"),
    "Транспорт" to listOf("проезд", "такси", "автобус", "метро", "общественный транспорт"),
    "Жильё" to listOf("аренда", "коммунальные", "квартира", "дом", "жкх"),
    "Здоровье" to listOf("врач", "аптека", "лекарства", "медицина", "больница"),
    "Покупки" to listOf("товары", "магазин", "заказы", "маркетплейс"),
    "Связь" to listOf("телефон", "интернет", "мобильная связь", "сим карта"),
    "Путешествия" to listOf("отпуск", "отель", "билеты", "поездка"),
    "Автомобиль" to listOf("авто", "машина", "автомобиль", "мойка", "страховка"),
    "Топливо" to listOf("бензин", "заправка", "дизель", "газ", "азс"),
    "Ремонт" to listOf("автосервис", "сто", "мастер", "починка", "запчасти"),
    "Одежда и обувь" to listOf("одежда", "обувь", "куртка", "кроссовки"),
    "Рестораны и кафе" to listOf("кафе", "ресторан", "доставка еды", "фастфуд", "обед", "кофе"),
    "Домашние животные" to listOf("питомец", "кошка", "собака", "корм", "ветеринар"),
    "Налоги и комиссии" to listOf("налог", "комиссия", "штраф", "госпошлина"),
    "Кредиты" to listOf("кредит", "заём", "заем", "ипотека", "платёж по кредиту"),
    "Зарплата" to listOf("оклад", "работа", "аванс", "зарплатный перевод"),
    "Премия" to listOf("бонус", "премиальные"),
    "Подработка" to listOf("фриланс", "дополнительная работа", "халтура"),
    "Бизнес" to listOf("предпринимательство", "выручка", "прибыль"),
    "Инвестиции" to listOf("акции", "дивиденды", "инвестиционный доход", "крипта"),
    "Проценты по вкладам" to listOf("вклад", "депозит", "проценты"),
    "Кэшбэк" to listOf("кешбек", "возврат банка", "cashback"),
    "Подарки" to listOf("подарок", "дарение"),
    "Пенсия и пособия" to listOf("пенсия", "пособие", "социальные выплаты"),
    "Возврат средств" to listOf("возврат", "вернули деньги", "рефанд"),
    "Продажа вещей" to listOf("продажа", "авито", "продал", "объявление"),
    "Прочие доходы" to listOf("другой доход", "прочее поступление")
)

internal fun categoryMatchesQuery(category: Category, query: String): Boolean {
    val q = query.trim().lowercase(Locale.getDefault())
    if (q.isBlank()) return true
    return category.name.lowercase(Locale.getDefault()).contains(q) ||
        categorySearchAliases[category.name].orEmpty().any {
            it.lowercase(Locale.getDefault()).contains(q) || q.contains(it.lowercase(Locale.getDefault()))
        }
}

internal val iconChoices = listOf(
    "account_balance", "credit_card", "wallet", "savings",
    "shopping_cart", "restaurant", "coffee", "shopping_bag",
    "directions_car", "fuel", "home", "repair",
    "favorite", "fitness", "pets", "clothes",
    "phone", "subscriptions", "school", "flight",
    "movie", "payments", "gift", "taxes",
    "briefcase", "trending_up", "crypto", "category"
)

internal val colorChoices = listOf(
    "#D4AF37", "#6B4EFF", "#00A878", "#2979FF",
    "#E53935", "#FB8C00", "#00ACC1", "#D81B60",
    "#8E44AD", "#3F51B5", "#A67C52", "#00BFA5",
    "#546E7A", "#263238"
)

internal fun iconText(icon: String): String = when (icon) {
    "account_balance" -> "🏦"
    "credit_card" -> "💳"
    "wallet" -> "👛"
    "savings" -> "🪙"
    "shopping_cart" -> "🛒"
    "restaurant" -> "🍽"
    "coffee" -> "☕"
    "shopping_bag" -> "🛍"
    "directions_car" -> "🚗"
    "fuel" -> "⛽"
    "home" -> "🏠"
    "repair" -> "🔧"
    "favorite" -> "❤"
    "fitness" -> "🏋"
    "pets" -> "🐾"
    "clothes" -> "👕"
    "phone" -> "📱"
    "subscriptions" -> "⚡"
    "school" -> "🎓"
    "flight" -> "✈"
    "movie" -> "🎬"
    "payments" -> "💰"
    "gift" -> "🎁"
    "taxes" -> "🧾"
    "briefcase" -> "💼"
    "trending_up" -> "📈"
    "crypto" -> "💎"
    else -> "✦"
}

internal fun pageIcon(item: String): String = when (item) {
    "Главная" -> "⌂"
    "Операции" -> "↔"
    "Расходы" -> "↘"
    "Доходы" -> "↗"
    "Счета" -> "💳"
    "Категории" -> "◈"
    "Бюджеты" -> "◔"
    "Аналитика" -> "📈"
    "Календарь" -> "📅"
    "Конвертер" -> "⇄"
    "Долги" -> "↻"
    "Цели" -> "🎯"
    "Напоминания" -> "⏰"
    "Чеки" -> "🧾"
    else -> "✦"
}

internal fun uiColor(hex: String) = runCatching {
    Color(android.graphics.Color.parseColor(hex))
}.getOrDefault(Color(0xFFD4AF37))
