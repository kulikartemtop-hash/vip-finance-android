package com.example.vipfinance

/** One persisted order for the actual hub tiles and the legacy Settings choices. The fixed bottom nav is independent. */
internal val defaultHubTiles = listOf(
    "Счета", "Категории", "Бюджеты", "Аналитика", "Итоги месяца", "Расходы", "Доходы",
    "Подписки", "Автопилот", "Кэшбэк", "Календарь", "Конверты", "Проекты", "Покупки",
    "Симулятор", "Калькуляторы", "Разделить чек", "Цели", "Долги", "Напоминания",
    "Конвертер", "Чеки", "VIP Центр", "Общие финансы"
)
internal val defaultMenuOrder = listOf("Главная","Операции") + defaultHubTiles
private val legacyMenuIds = setOf(
    "Главная", "Операции", "Расходы", "Доходы", "Счета", "Категории", "Бюджеты", "Аналитика",
    "Итоги месяца", "Календарь", "Конвертер", "Долги", "Цели", "Напоминания", "Чеки", "VIP Центр"
)
internal fun cleanMenuOrder(order: List<String>): List<String> = order.filter { it in defaultMenuOrder }.distinct()

/** Retain explicitly saved legacy visibility and relative order, insert tools that were never editable before. */
internal fun migrateLegacyMenu(saved: List<String>?): List<String> {
    if (saved == null) return defaultMenuOrder
    val current = cleanMenuOrder(saved).toMutableList()
    defaultMenuOrder.filter { it !in legacyMenuIds && it !in current }.forEach { item ->
        val prior = defaultMenuOrder.takeWhile { it != item }.lastOrNull { it in current }
        val next = defaultMenuOrder.dropWhile { it != item }.drop(1).firstOrNull { it in current }
        val index = if (prior != null) current.indexOf(prior) + 1 else if (next != null) current.indexOf(next) else current.size
        current.add(index,item)
    }
    return current
}

internal fun reorderMenuTile(order: List<String>, source: String, target: String): List<String> {
    val result = cleanMenuOrder(order).toMutableList()
    val from = result.indexOf(source)
    val to = result.indexOf(target)
    if (source !in defaultHubTiles || target !in defaultHubTiles || from < 0 || to < 0 || from == to) return result
    result.removeAt(from)
    result.add(to.coerceAtMost(result.size),source)
    return result
}

internal fun hideMenuTile(order: List<String>, tile: String): List<String> =
    if (tile in defaultHubTiles) cleanMenuOrder(order).filterNot { it == tile } else cleanMenuOrder(order)

internal fun restoreMenuTile(order: List<String>, tile: String): List<String> =
    cleanMenuOrder(order + if(tile in defaultHubTiles) listOf(tile) else emptyList())
