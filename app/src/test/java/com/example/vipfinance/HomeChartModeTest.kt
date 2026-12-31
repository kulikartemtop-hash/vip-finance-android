package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class HomeChartModeTest {
    @Test fun stableKeysAreIndependentOfThemeKeys() {
        assertEquals(3, HomeChartMode.entries.size)
        assertEquals(listOf("line", "bars", "ring"), HomeChartMode.entries.map { it.key })
        HomeChartMode.entries.forEach { mode -> assertEquals(mode, HomeChartMode.fromKey(mode.key)) }
        VipStyles.all.forEach { style -> assertNull(HomeChartMode.fromKey(style)) }
        assertNull(HomeChartMode.fromKey(null))
        assertNull(HomeChartMode.fromKey("invalid"))
    }

    @Test fun upgradesPreserveExistingChartInitially() {
        assertEquals(HomeChartMode.LINE, HomeChartMode.initialForStyle(VipStyles.GOLD))
        assertEquals(HomeChartMode.BARS, HomeChartMode.initialForStyle(VipStyles.SAPPHIRE))
        assertEquals(HomeChartMode.RING, HomeChartMode.initialForStyle(VipStyles.CARBON))
        assertEquals(HomeChartMode.RING, HomeChartMode.initialForStyle("platinum"))
    }
}
