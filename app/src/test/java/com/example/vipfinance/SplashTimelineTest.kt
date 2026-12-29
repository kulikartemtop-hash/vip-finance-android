package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class SplashTimelineTest {
    @Test fun exactFifteenSeconds() {
        assertEquals(15_000L, SPLASH_DURATION_MS)
        assertEquals(0f, splashProgress(0L), 0f)
        assertEquals(.5f, splashProgress(7_500_000_000L), .000001f)
        assertTrue(splashProgress(14_999_000_000L) < 1f)
        assertTrue(splashProgress(14_999_999_999L) < 1f)
        assertEquals(1f, splashProgress(15_000_000_000L), 0f)
        assertEquals(1f, splashProgress(30_000_000_000L), 0f)
    }

    @Test fun timeNotFrameCountDeterminesCompletion() {
        for (hz in listOf(10, 30, 60, 90, 120, 144)) {
            var frame = 0L
            var elapsed = 0L
            while (splashProgress(elapsed) < 1f) {
                frame++
                elapsed = frame * 1_000_000_000L / hz
            }
            assertTrue("Finished early at $hz Hz", elapsed >= 15_000_000_000L)
            assertTrue("Exceeded one frame at $hz Hz", elapsed < 15_000_000_000L + 1_000_000_000L / hz + 1L)
        }
    }

    @Test fun noNegativeProgressIfClockDoesNotAdvance() {
        assertEquals(0f, splashProgress(-10_000L), 0f)
    }
}
