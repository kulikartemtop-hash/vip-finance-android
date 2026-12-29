package com.example.vipfinance
import org.junit.Assert.*
import org.junit.Test
class VipStylesTest {
    @Test fun onlyThreeCanonicalThemes() {
        assertEquals(3, VipStyles.all.distinct().size)
        VipStyles.all.forEach { assertEquals(it,VipStyles.normalize(it)) }
    }
    @Test fun legacyStylesHaveSafeDestinations() {
        assertEquals(VipStyles.SAPPHIRE,VipStyles.normalize("sapphire"))
        assertEquals(VipStyles.CARBON,VipStyles.normalize("platinum"))
        assertEquals(VipStyles.CARBON,VipStyles.normalize("graphite"))
        listOf("obsidian","classic","ocean","emerald","royal","rose","midnight","unknown","").forEach {
            assertEquals(VipStyles.GOLD,VipStyles.normalize(it))
        }
    }
}