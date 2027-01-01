package com.example.vipfinance

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class QuickEntryPersistenceTest {
    @Test fun perKindPreferencesSurviveReopenBackupAndIsolateGuest() {
        val c = RuntimeEnvironment.getApplication()
        val store = FinanceStore(c)
        store.resetAllData()
        assertNull(store.loadQuickEntryAccount("expense"))
        store.saveQuickEntryAccount("expense","A")
        store.saveQuickEntryAccount("income","B")
        store.saveQuickEntryAccount("transfer","C")
        assertNull(store.loadQuickEntryAccount("transfer"))
        assertEquals("A",FinanceStore(c).loadQuickEntryAccount("expense"))
        assertEquals("B",FinanceStore(c).loadQuickEntryAccount("income"))
        val json = store.exportBackupJson()
        val settings = JSONObject(json).getJSONObject("settings")
        assertEquals("A",settings.getString("quickEntryExpenseAccount"))
        assertEquals("B",settings.getString("quickEntryIncomeAccount"))
        val guest = FinanceStore(c,guestSession=true)
        assertNull(guest.loadQuickEntryAccount("expense"))
        guest.saveQuickEntryAccount("expense","Guest")
        guest.closeGuestSession()
        assertEquals("A",store.loadQuickEntryAccount("expense"))
        store.saveQuickEntryAccount("expense",null)
        assertTrue(store.importBackupJson(json))
        assertEquals("A",store.loadQuickEntryAccount("expense"))
        assertEquals("B",store.loadQuickEntryAccount("income"))
        settings.remove("quickEntryExpenseAccount")
        settings.remove("quickEntryIncomeAccount")
        val older = JSONObject(json).put("settings",settings).toString()
        assertTrue(store.importBackupJson(older))
        assertNull(store.loadQuickEntryAccount("expense"))
        assertNull(store.loadQuickEntryAccount("income"))
        store.resetAllData()
    }
}
