package com.example.vipfinance

import androidx.compose.ui.graphics.luminance
import com.example.vipfinance.ui.components.*
import com.example.vipfinance.ui.theme.vipFinishFor
import org.junit.Assert.*
import org.junit.Test

class PremiumDesignTest {
    @Test fun everyBalanceLandsOnExactAmount() {
        val target = 1234567890.07
        assertEquals(-10.0, balanceFrame(-10.0, target, 0f), 0.0)
        assertEquals(target, balanceFrame(-10.0, target, 1f), 0.0)
        assertEquals(0.0, balanceFrame(-19.0, 19.0, .5f), 0.0)
        assertEquals(target, balanceFrame(1.0, target, 1.1f), 0.0)
    }

    @Test fun perspectiveAndReflectionsStayBounded() {
        assertEquals(0f, cardPosition(5f, 10f), 0f)
        assertEquals(0f, cardPosition(5f, 0f), 0f)
        assertEquals(-1f, cardPosition(-100f, 10f), 0f)
        assertEquals(1f, cardPosition(100f, 10f), 0f)
        assertEquals(.3f, filteredTilt(.3f, Float.NaN), 0f)
        assertEquals(0f, filteredTilt(0f, .01f), 0f)
        assertEquals(.2f, filteredTilt(0f, 100f), .001f)
        assertEquals(-2f, tiltAxis(1f, 2f, 1), 0f)
        assertEquals(-1f, tiltAxis(1f, 2f, 2), 0f)
        assertEquals(2f, tiltAxis(1f, 2f, 3), 0f)
    }

    @Test fun legibleTextAtEveryGradientStop() {
        val finishes = listOf(VipStyles.GOLD, VipStyles.SAPPHIRE, VipStyles.CARBON).map { vipFinishFor(it) }
        assertEquals(3, finishes.map { it.accent }.distinct().size)
        for (f in finishes) {
            for (bg in f.cardStops + f.heroStops + listOf(f.shellTop,f.shellMid,f.shellBottom)) {
                assertTrue((f.muted.luminance() + .05f) / (bg.luminance() + .05f) >= 4.5f)
            }
            for (bg in f.buttonStops) {
                assertTrue((bg.luminance() + .05f) / (f.buttonText.luminance() + .05f) >= 4.5f)
            }
        }
    }
}
