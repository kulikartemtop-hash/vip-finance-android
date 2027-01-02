package com.example.vipfinance
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.json.JSONObject

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class FamilyClientTest {
    @Test fun exactMinorUnitsAndBounds(){
        assertEquals(300000L,familyMinor("3000"))
        assertEquals(123456L,familyMinor("1234,56"))
        assertEquals(1L,familyMinor("0.01"))
        assertEquals(0L,familyMinor("0",true))
        assertEquals(-123L,familyMinor("-1,23",true))
        assertNull(familyMinor("1.234"))
        assertNull(familyMinor("1e3"))
        assertNull(familyMinor("NaN"))
        assertNull(familyMinor("-1"))
        assertNull(familyMinor("1000000000.01"))
        assertEquals("3000",familyAmount(300000))
        assertEquals("12.34",familyAmount(1234))
    }
    @Test fun snapshotUsesServerTotalsAndRoles(){
        val snap=JSONObject("""{"id":"f","name":"Family","currency":"RUB","role":"viewer","space_type":"business","actor_id":"u","month":"2027-01-01","members":[],"invites":[],"resources":[{"id":"a","kind":"account","name":"Card","amount_minor":1000000,"used_minor":700000,"archived":false,"version":1}],"entries":[],"income_minor":0,"expense_minor":300000,"saving_minor":0,"entries_count":1}""").familySnapshot()
        assertFalse(snap.canWrite)
        assertFalse(snap.owner)
        assertEquals("business",snap.space.type)
        assertEquals(700000L,snap.resources.single().used)
        assertEquals(300000L,snap.expense)
        assertEquals(1,snap.entryCount)
    }

    @Test fun clientSharesSessionVaultAndRotationAcrossScreenInstances(){
        val context=org.robolectric.RuntimeEnvironment.getApplication()
        assertSame(FamilyClient.shared(context),FamilyClient.shared(context.applicationContext))
    }
}
