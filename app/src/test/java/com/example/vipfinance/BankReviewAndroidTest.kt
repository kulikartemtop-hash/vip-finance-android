package com.example.vipfinance

import android.Manifest
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], manifest = Config.NONE)
class BankReviewAndroidTest {
    private lateinit var c: Context
    private val now get() = System.currentTimeMillis()
    @Before fun setup() {
        c=RuntimeEnvironment.getApplication()
        c.getSharedPreferences("vip_finance",Context.MODE_PRIVATE).edit().clear().commit()
        BankReviewRepository.clear(c)
    }
    @After fun cleanup() { BankReviewRepository.clear(c) }

    @Test fun persistenceAndReviewDoesNotMutateLedger() {
        val store=FinanceStore(c)
        store.saveAccounts(listOf(Account("Сбер 4582", 500.0)))
        val a=BankReviewRepository.fromSms("900","Покупка карта 4582 100 ₽. Баланс 400 ₽", now)!!
        BankReviewRepository.ingest(c,listOf(a))
        assertEquals(500.0,store.loadAccounts().single().balance,0.001)
        assertTrue(store.loadTransactions().isEmpty())
        assertEquals(1,BankReviewRepository.visible(c).size)
        val f=File(c.noBackupFilesDir,"bank-review-v1.json")
        assertTrue(f.exists())
        assertFalse(f.readText().contains("Покупка карта 4582 100 ₽"))
        BankReviewRepository.resolve(c,a.id,true)
        assertTrue(BankReviewRepository.visible(c).single().operationResolved)
        assertFalse(BankReviewRepository.visible(c).single().balanceResolved)
        BankReviewRepository.resolve(c,a.id,false)
        BankReviewRepository.ingest(c,listOf(a))
        assertTrue(BankReviewRepository.visible(c).isEmpty())
        assertEquals(500.0,store.loadAccounts().single().balance,0.001)
    }
    @Test fun settingsAndRecentHistoryReadOnlyKnownSenders() {
        val app=RuntimeEnvironment.getApplication()
        val shadow=Shadows.shadowOf(app)
        shadow.grantPermissions(Manifest.permission.READ_SMS,Manifest.permission.RECEIVE_SMS)
        BankReviewRepository.setSmsEnabled(c,true)
        BankReviewRepository.setHours(c,48)
        val bodyReads=mutableListOf<String>()
        val messageAt=now-25*BANK_HOUR
        val provider=object:ContentProvider(){
            override fun onCreate()=true
            override fun query(uri:Uri,projection:Array<out String>?,selection:String?,selectionArgs:Array<out String>?,sortOrder:String?):Cursor{
                val cols=projection!!.map{it}.toTypedArray()
                val out=MatrixCursor(cols)
                if(cols.contentEquals(arrayOf("_id","address","date","date_sent"))){
                    val cutoff=selectionArgs!!.single().toLong()
                    assertTrue(now-cutoff in (48*BANK_HOUR-5000)..(48*BANK_HOUR+5000))
                    val t=messageAt
                    out.addRow(arrayOf<Any>(1,"900",t,t))
                    out.addRow(arrayOf<Any>(2,"+79999999999",t,t))
                    out.addRow(arrayOf<Any>(3,"OFD.RU",t,t))
                }else{
                    val id=selectionArgs!!.single()
                    bodyReads.add(id)
                    out.addRow(arrayOf(if(id=="1") "Покупка карта 4582 100 ₽. Баланс 400 ₽" else "Электронный чек покупки 75 ₽"))
                }
                return out
            }
            override fun getType(uri:Uri):String?=null
            override fun insert(uri:Uri,values:ContentValues?):Uri?=null
            override fun delete(uri:Uri,selection:String?,selectionArgs:Array<out String>?)=0
            override fun update(uri:Uri,values:ContentValues?,selection:String?,selectionArgs:Array<out String>?)=0
        }
        ShadowContentResolver.registerProviderInternal("sms",provider)
        BankReviewRepository.scanSms(c)
        assertEquals(listOf("1","3"),bodyReads)
        assertEquals(2,BankReviewRepository.visible(c).size)
        BankReviewRepository.scanSms(c)
        assertEquals(2,BankReviewRepository.visible(c).size)
        BankReviewRepository.setHours(c,24)
        assertTrue(BankReviewRepository.visible(c).isEmpty())
    }

    @Test fun notificationListenerCapturesOnlySupportedBankAndNeverChangesBalance() {
        val store=FinanceStore(c)
        store.saveAccounts(listOf(Account("VTB-4582", 1000.0)))
        val service=org.robolectric.Robolectric.buildService(BankNotificationListener::class.java).create().get()
        fun post(pkg:String, id:Int, body:String) {
            val n=android.app.Notification.Builder(service,"qa")
                .setContentTitle("QA").setContentText(body)
                .setStyle(android.app.Notification.BigTextStyle().bigText(body)).build()
            val sbn=android.service.notification.StatusBarNotification(pkg,pkg,id,null,1000,0,0,n,android.os.Process.myUserHandle(),now)
            service.onNotificationPosted(sbn)
        }
        post("com.example.other",1,"Покупка карта 4582 250 ₽ Баланс 700 ₽")
        post("ru.vtb24.mobilebanking.android",2,"Код 1234. Покупка 900 ₽. Никому не сообщайте")
        assertTrue(BankReviewRepository.visible(c).isEmpty())
        post("ru.vtb24.mobilebanking.android",3,"Покупка карта 4582 250 ₽ Баланс 700 ₽")
        val a=BankReviewRepository.visible(c).single()
        assertEquals("ВТБ",a.bank)
        assertEquals(250.0,a.amount!!,0.001)
        assertEquals(700.0,a.balance!!,0.001)
        assertEquals(1000.0,store.loadAccounts().single().balance,0.001)
        assertTrue(store.loadTransactions().isEmpty())
        service.onDestroy()
    }

    @Test fun conflictingSameMerchantPurchasesAndBalanceTimestampPersist() {
        val at = now - 120_000
        val first = BankReview.parse("Сбер","Покупка карта 4582 100 ₽ в Магнит. Баланс 900 ₽",at,"Push","first")!!
        val second = BankReviewRepository.fromSms("900","Покупка карта 4582 100 ₽ в Магнит. Баланс 800 ₽",at + 60_000)!!
        BankReviewRepository.ingest(c,listOf(first))
        BankReviewRepository.resolve(c,first.id,true)
        BankReviewRepository.resolve(c,first.id,false)
        BankReviewRepository.ingest(c,listOf(second))
        val pending = BankReviewRepository.visible(c).single()
        assertEquals(second.id,pending.id)
        assertFalse(pending.operationResolved)
        assertEquals(800.0,pending.balance!!,0.001)
        BankReviewRepository.ingest(c,listOf(first,second))
        assertEquals(1,BankReviewRepository.visible(c).size)
        val repeated = BankReview.parse("Сбер","Покупка карта 4582 100 ₽ в Магнит. Баланс 800 ₽",at + 90_000,"Push","repeat")!!
        BankReviewRepository.ingest(c,listOf(repeated))
        val merged = BankReviewRepository.visible(c).single()
        assertEquals(second.timestamp,merged.timestamp)
        assertEquals(repeated.timestamp,merged.balanceTime)
        assertEquals(setOf("SMS","Push"),merged.sources)
        // Simulate v18.4 queued JSON: absence of the new observation timestamp must remain readable.
        val file = File(c.noBackupFilesDir,"bank-review-v1.json")
        val json = org.json.JSONArray(file.readText())
        for (i in 0 until json.length()) json.getJSONObject(i).remove("balanceObservedAt")
        file.writeText(json.toString())
        val oldFormat = BankReviewRepository.visible(c).single()
        assertEquals(second.id,oldFormat.id)
        assertEquals(second.timestamp,oldFormat.balanceTime)
    }
}
