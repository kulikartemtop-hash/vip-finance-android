package com.example.vipfinance

import android.content.Context
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class HomeChartPersistenceTest {
    @Test fun initialModeAndSubsequentSelectionsSurviveThemeSwitchAndReload() {
        val c = RuntimeEnvironment.getApplication()
        val store = FinanceStore(c)
        store.resetAllData()
        val prefs = c.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)
        prefs.edit().putBoolean("v12_unified_gold_migrated", true).commit()
        store.saveStyle(VipStyles.CARBON)
        assertEquals(HomeChartMode.RING, store.loadHomeChartMode())
        store.saveStyle(VipStyles.GOLD)
        assertEquals(HomeChartMode.RING, FinanceStore(c).loadHomeChartMode())
        HomeChartMode.entries.forEach { mode ->
            store.saveHomeChartMode(mode)
            VipStyles.all.forEach { style ->
                store.saveStyle(style)
                assertEquals(mode, FinanceStore(c).loadHomeChartMode())
            }
        }
        store.saveHomeChartMode(HomeChartMode.BARS)
        val backup = store.exportBackupJson()
        assertEquals("bars", JSONObject(backup).getJSONObject("settings").getString("homeChartMode"))
        store.saveHomeChartMode(HomeChartMode.LINE)
        assertTrue(store.importBackupJson(backup))
        assertEquals(HomeChartMode.BARS, FinanceStore(c).loadHomeChartMode())
        store.resetAllData()
    }
}
