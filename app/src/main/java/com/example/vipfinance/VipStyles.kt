package com.example.vipfinance

/** Stable keys shared by prefs, backup import, and the theme gallery. */
internal object VipStyles {
    const val GOLD = "graphite_gold"
    const val SAPPHIRE = "royal_sapphire"
    const val CARBON = "titanium_carbon"
    val all = listOf(GOLD, SAPPHIRE, CARBON)

    fun normalize(key: String): String = when (key) {
        SAPPHIRE, "sapphire" -> SAPPHIRE
        CARBON, "platinum", "graphite" -> CARBON
        else -> GOLD
    }
}
