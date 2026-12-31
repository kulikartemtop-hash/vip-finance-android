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
    "Бюджеты", "Аналитика", "Итоги месяца", "Календарь", "Конвертер", "Долги", "Цели",
    "Напоминания", "Чеки", "VIP Центр"
)

internal val backgroundStyles = listOf(
    "gold_glow" to "Золотое свечение",
    "aurora" to "Северное сияние",
    "mesh" to "Геометрия люкс",
    "minimal" to "Чистый минимал"
)

internal val incomeCategoryNames = setOf(
    "Зарплата", "Премия", "Подработка", "Бизнес", "Инвестиции",
    "Проценты по вкладам", "Кэшбэк", "Подарки", "Пенсия и пособия",
    "Возврат средств", "Продажа вещей", "Прочие доходы"
)

// Muted, refined private-banking palette (calm, never acid/neon)
internal val defaultCategories = listOf(
    Category(name = "Продукты", kind = "expense", icon = "shopping_cart", color = "#4A9E7D"),
    Category(name = "Транспорт", kind = "expense", icon = "directions_car", color = "#5482B8"),
    Category(name = "Жильё", kind = "expense", icon = "home", color = "#856BB0"),
    Category(name = "Развлечения", kind = "expense", icon = "movie", color = "#C48A47"),
    Category(name = "Здоровье", kind = "expense", icon = "favorite", color = "#B85C68"),
    Category(name = "Покупки", kind = "expense", icon = "shopping_bag", color = "#967B62"),
    Category(name = "Связь", kind = "expense", icon = "phone", color = "#5B6FA8"),
    Category(name = "Подписки", kind = "expense", icon = "subscriptions", color = "#7A68B8"),
    Category(name = "Образование", kind = "expense", icon = "school", color = "#4B8F9E"),
    Category(name = "Путешествия", kind = "expense", icon = "flight", color = "#4A96A8"),
    Category(name = "Автомобиль", kind = "expense", icon = "directions_car", color = "#5379A8"),
    Category(name = "Топливо", kind = "expense", icon = "fuel", color = "#B88446"),
    Category(name = "Ремонт", kind = "expense", icon = "repair", color = "#7D6B9E"),
    Category(name = "Одежда и обувь", kind = "expense", icon = "clothes", color = "#8F7463"),
    Category(name = "Рестораны и кафе", kind = "expense", icon = "restaurant", color = "#C5A34E"),
    Category(name = "Спорт", kind = "expense", icon = "fitness", color = "#459688"),
    Category(name = "Домашние животные", kind = "expense", icon = "pets", color = "#9A6B9E"),
    Category(name = "Налоги и комиссии", kind = "expense", icon = "taxes", color = "#6C7D8C"),
    Category(name = "Кредиты", kind = "expense", icon = "account_balance", color = "#5E6B9C"),
    Category(name = "Другое", kind = "expense", icon = "category", color = "#747E8A"),
    Category(name = "Зарплата", kind = "income", icon = "payments", color = "#429E7A"),
    Category(name = "Премия", kind = "income", icon = "gift", color = "#C8A84E"),
    Category(name = "Подработка", kind = "income", icon = "briefcase", color = "#488E7B"),
    Category(name = "Бизнес", kind = "income", icon = "account_balance", color = "#6D62B8"),
    Category(name = "Инвестиции", kind = "income", icon = "trending_up", color = "#4A94A8"),
    Category(name = "Проценты по вкладам", kind = "income", icon = "savings", color = "#4D9976"),
    Category(name = "Кэшбэк", kind = "income", icon = "credit_card", color = "#C48A47"),
    Category(name = "Подарки", kind = "income", icon = "gift", color = "#B05D7E"),
    Category(name = "Пенсия и пособия", kind = "income", icon = "payments", color = "#5482B8"),
    Category(name = "Возврат средств", kind = "income", icon = "credit_card", color = "#4B8EA8"),
    Category(name = "Продажа вещей", kind = "income", icon = "shopping_bag", color = "#967B62"),
    Category(name = "Прочие доходы", kind = "income", icon = "category", color = "#747E8A")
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

// Refined luxury muted swatch palette
internal val colorChoices = listOf(
    "#C8A84E", "#4A9E7D", "#5482B8", "#7A68B8",
    "#B85C68", "#C48A47", "#4A96A8", "#B05D7E",
    "#856BB0", "#5B6FA8", "#967B62", "#459688",
    "#6C7D8C", "#4A5568"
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
}.getOrDefault(Color(0xFFC8A84E))

// Softens any legacy neon hex color saved in user SharedPreferences into a refined luxury tone
internal fun softLuxuryColor(hex: String): Color {
    val raw = uiColor(hex)
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
            (raw.red * 255).toInt(),
            (raw.green * 255).toInt(),
            (raw.blue * 255).toInt()
        ),
        hsv
    )
    hsv[1] = hsv[1].coerceAtMost(0.54f)
    hsv[2] = hsv[2].coerceIn(0.48f, 0.78f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}
