package com.example.vipfinance

import org.junit.Assert.*
import org.junit.Test

class MenuLayoutTest {
    @Test fun migrationPreservesLegacyRelativeOrderAndHiddenIds() {
        val old=listOf("Главная","Аналитика","Счета","Календарь")
        val migrated=migrateLegacyMenu(old)
        assertEquals(old,migrated.filter{it in old})
        assertFalse("Категории" in migrated)
        assertTrue(listOf("Подписки","Автопилот","Разделить чек","Кэшбэк").all { it in migrated })
        assertEquals(defaultMenuOrder,migrateLegacyMenu(null))
        assertEquals(migrated.distinct(),migrated)
    }
    @Test fun reorderAcrossGroupsHideRestoreWithoutDuplicates() {
        val moved=reorderMenuTile(defaultMenuOrder,"Аналитика","Счета")
        assertEquals("Аналитика",moved.first{it in defaultHubTiles})
        val across=reorderMenuTile(moved,"Календарь","Проекты")
        assertTrue(across.indexOf("Календарь")>across.indexOf("Проекты"))
        val hidden=hideMenuTile(across,"Счета")
        assertFalse("Счета" in hidden)
        assertEquals(across.filterNot{it=="Счета"},hidden)
        val restored=restoreMenuTile(hidden,"Счета")
        assertEquals("Счета",restored.last())
        assertEquals(restored,restoreMenuTile(restored,"Счета"))
        assertTrue("Главная" in hideMenuTile(restored,"Главная"))
    }
}
