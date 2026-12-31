package com.example.vipfinance

/** Stored independently from the visual theme using stable keys, not display labels. */
internal enum class HomeChartMode(val key: String, val label: String) {
    LINE("line", "Линия"),
    BARS("bars", "Полосы"),
    RING("ring", "Круг");

    companion object {
        fun fromKey(key: String?): HomeChartMode? = entries.firstOrNull { it.key == key }

        // Preserve existing dashboard appearance when first upgrading.
        // FinanceStore records this once, independently of subsequent theme changes.
        fun initialForStyle(style: String): HomeChartMode = when (VipStyles.normalize(style)) {
            VipStyles.SAPPHIRE -> BARS
            VipStyles.CARBON -> RING
            else -> LINE
        }
    }
}
