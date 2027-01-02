package com.example.vipfinance

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],manifest=Config.NONE)
class CloudPersonalBackupTest {
    private val secret="случайные-сильные-слова-2027"

    @Test fun passphraseAndAuthenticatedEnvelopeAreStrict() {
        assertFalse(CloudBackupCrypto.validPassphrase("12345678901"))
        assertFalse(CloudBackupCrypto.validPassphrase(" ".repeat(20)))
        assertTrue(CloudBackupCrypto.validPassphrase(secret))
        val first=CloudBackupCrypto.encrypt("private ledger",secret)
        val second=CloudBackupCrypto.encrypt("private ledger",secret)
        assertNotEquals(first.getString("salt"),second.getString("salt"))
        assertNotEquals(first.getString("iv"),second.getString("iv"))
        assertFalse(first.toString().contains("private ledger"))
        assertEquals("private ledger",CloudBackupCrypto.decrypt(first,secret))
        assertNull(CloudBackupCrypto.decrypt(first,"wrong-long-passphrase"))
        val mod=JSONObject(first.toString())
        val data=mod.getString("data")
        mod.put("data",(if(data[0]=='A') "B" else "A")+data.drop(1))
        assertNull(CloudBackupCrypto.decrypt(mod,secret))
        mod.put("iterations",600001)
        assertNull(CloudBackupCrypto.decrypt(mod,secret))
        assertTrue(runCatching { CloudBackupCrypto.encrypt("x".repeat(CloudBackupCrypto.MAX_PLAIN_BYTES+1),secret) }.isFailure)
    }

    @Test fun api24Pbkdf2FallbackMatchesStandardProviderWithUtf8() {
        val salt=ByteArray(16){it.toByte()}
        val spec=PBEKeySpec(secret.toCharArray(),salt,5,256)
        val expected=SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        assertArrayEquals(expected,CloudBackupCrypto.pbkdf2Fallback(secret,salt,5))
    }

    @Test fun portableExportDropsRawBankAndDeviceSecretsAndPreservesOrdinaryLocalData() {
        val store=FinanceStore(RuntimeEnvironment.getApplication())
        store.resetAllData()
        store.saveAccounts(listOf(Account("Personal",999.5)))
        store.saveTransactions(listOf(Transaction(title="Receipt",amount=15.0,income=false,accountName="Personal",receiptUri="content://private/receipt")))
        store.saveScreenSecurity(true);store.savePushAutoAdd(true)
        val raw=JSONObject(store.exportBackupJson()).apply {
            put("app_pin","SECRET_PIN"); put("token","SECRET_TOKEN"); put("rawBankNotification","SECRET_BANK")
            getJSONObject("settings").put("pin","SECRET_SETTINGS_PIN")
            getJSONArray("transactions").getJSONObject(0).put("rawText","SECRET_RAW")
        }.toString()
        val portable=CloudBackupCrypto.portableJson(raw)
        assertFalse(portable.contains("SECRET"))
        assertFalse(portable.contains("receiptUri"))
        assertFalse(portable.contains("screenSecurity"))
        assertFalse(portable.contains("pushAutoAdd"))
        val result=JSONObject(CloudBackupCrypto.prepareRestore(portable,store.exportBackupJson()))
        assertEquals("Personal",result.getJSONArray("accounts").getJSONObject(0).getString("name"))
        assertTrue(result.getJSONObject("settings").getBoolean("screenSecurity"))
        assertTrue(result.getJSONObject("settings").getBoolean("pushAutoAdd"))
        val withLocal=JSONObject(CloudBackupCrypto.prepareRestore(raw,store.exportBackupJson(),true))
        assertEquals("content://private/receipt",withLocal.getJSONArray("transactions").getJSONObject(0).getString("receiptUri"))
        store.resetAllData()
    }

    @Test fun wrongPasswordLeavesLedgerUnchangedAndActualRestoreCreatesReversibleLocalCopy() {
        val context=RuntimeEnvironment.getApplication()
        val store=FinanceStore(context)
        store.resetAllData()
        val safety=LocalBackupSafety(context)
        java.io.File(context.noBackupFilesDir,"personal_restore_safety_v1").delete()
        store.saveAccounts(listOf(Account("Remote account",1234.56)))
        store.saveTransactions(listOf(Transaction(title="Remote item",amount=125.0,income=false,accountName="Remote account")))
        val envelope=CloudBackupCrypto.encrypt(CloudBackupCrypto.portableJson(store.exportBackupJson()),secret)

        store.saveAccounts(listOf(Account("Local account",300.0)))
        store.saveTransactions(listOf(Transaction(title="Local item",amount=20.0,income=false,accountName="Local account",receiptUri="content://local/receipt")))
        store.saveScreenSecurity(true)
        store.savePin("1234")
        assertTrue(runCatching { restoreEncryptedPersonalData(store,safety,envelope,"wrong-long-passphrase") }.isFailure)
        assertEquals("Local account",store.loadAccounts().single().name)
        assertEquals("Local item",store.loadTransactions().single().title)
        assertFalse(safety.exists())

        val prepared=prepareEncryptedPersonalRestore(store,envelope,secret)
        store.saveAccounts(listOf(Account("Concurrent change",500.0)))
        assertTrue(runCatching { commitPersonalRestore(store,safety,prepared) }.isFailure)
        assertEquals("Concurrent change",store.loadAccounts().single().name)
        assertFalse(safety.exists())
        store.saveAccounts(listOf(Account("Local account",300.0)))
        restoreEncryptedPersonalData(store,safety,envelope,secret)
        assertEquals("Remote account",store.loadAccounts().single().name)
        assertEquals(1234.56,store.loadAccounts().single().balance,0.001)
        assertEquals("Remote item",store.loadTransactions().single().title)
        assertTrue(store.loadScreenSecurity())
        assertTrue(store.verifyPin("1234"))
        assertTrue(safety.exists())

        restoreEncryptedPersonalData(store,safety,safety.read(),secret,true)
        assertEquals("Local account",store.loadAccounts().single().name)
        assertEquals("Local item",store.loadTransactions().single().title)
        assertEquals("content://local/receipt",store.loadTransactions().single().receiptUri)
        assertTrue(store.verifyPin("1234"))
        store.resetAllData()
        java.io.File(context.noBackupFilesDir,"personal_restore_safety_v1").delete()
    }

    @Test fun currentPortableSchemaRetainsAllFinancialMetadataButNotAttachments() {
        val store=FinanceStore(RuntimeEnvironment.getApplication())
        store.resetAllData()
        val at=System.currentTimeMillis()-60_000
        val tx=Transaction(id=101,title="Shared bill",amount=30.0,income=false,accountName="QA Card",
            timestamp=at,currency="USD",category="Покупки",splitTotal=90.0,note="Dinner\nЧек: content://PRIVATE_LEGACY_ATTACHMENT",
            receiptUri="file://PRIVATE_RECEIPT_PHOTO")
        val returnTx=Transaction(id=102,title="Reimbursement",amount=20.0,income=true,accountName="QA Card",
            timestamp=at+1,currency="USD",operationType="transfer",reimbursementDebtId=110)
        val debt=Debt(id=110,person="QA Friend",amount=60.0,mine=false,paid=20.0,currency="USD",splitTransactionId=101)
        val budget=Budget(id=201,name="QA Budget",limit=500.0,currency="USD",
            rolloverStartMonth=allocationMonth(at)-1,rolloverLimits="${allocationMonth(at)-1}:50000",monthlyAllocationChanges="${allocationMonth(at)}:1200")
        val sub=Subscription(id=301,name="QA Subscription",amount=15.0,period="Месяц",nextDate="15.01.2027",currency="USD",accountName="QA Card",
            intervalCount=3,anchorDay=15,priceHistory="$at|10.0|15.0|USD|USD|111",priceReviewed="111",priceNotified="222",priceObservedAfter=at)
        val cashback=CashbackRule(id=401,accountName="QA Card",category="Groceries",percent=10.0,
            monthlyCap=75.0,validFrom=at-60000,validUntil=at+86400000)
        val change=CategoryChange(tx.id,"Другое","Покупки",9,"shared",categoryFingerprint(tx),at)
        val receipt=SavedReceipt(id=501,merchant="QA Store",timestamp=at,currency="USD",total=90.0,
            items=listOf(ReceiptItem("Milk",2.0,45.0,90.0,"Groceries","л")),transactionId=tx.id,fiscalKey="111:222:333")
        store.saveAccounts(listOf(Account("QA Card",930.0,currency="USD")))
        store.saveTransactions(listOf(tx,returnTx));store.saveDebts(listOf(debt));store.saveBudgets(listOf(budget))
        store.saveCategories(listOf(Category(1,"Другое"),Category(2,"Покупки"),Category(3,"Groceries")))
        store.saveAutoCategoryRules(listOf(AutoCategoryRule(9,"shared","Покупки")))
        store.saveSubscriptions(listOf(sub));store.saveCashbackRules(listOf(cashback))
        store.saveCategoryChanges(listOf(change));store.saveSmartReceipts(listOf(receipt))
        val original=JSONObject(store.exportBackupJson())
        original.put("rawBankNotification","PRIVATE_RAW_BANK")
        original.put("envelopeConfig",JSONObject().put("needsPct",55).put("wantsPct",25).put("savingsPct",20)
            .put("needsCategories",org.json.JSONArray(listOf("Groceries"))).put("wantsCategories",org.json.JSONArray(listOf("Другое")))
            .put("unknownDeviceField","PRIVATE_DEVICE"))
        original.getJSONArray("smartReceipts").getJSONObject(0).apply {
            put("imageUri","PRIVATE_IMAGE_URI")
            getJSONArray("items").getJSONObject(0).put("rawText","PRIVATE_RAW_OCR")
        }
        original.getJSONArray("autoCategoryChanges").getJSONObject(0).put("absentField","PRIVATE_UNKNOWN")
        val portable=CloudBackupCrypto.portableJson(original.toString())
        assertFalse(portable.contains("PRIVATE_"))
        val doc=JSONObject(portable)
        assertEquals(55,doc.getJSONObject("envelopeConfig").getInt("needsPct"))
        assertEquals("Groceries",doc.getJSONObject("envelopeConfig").getJSONArray("needsCategories").getString(0))
        fun row(document:JSONObject,id:Long):JSONObject = document.getJSONArray("transactions").let { rows ->
            (0 until rows.length()).map(rows::getJSONObject).single{it.getLong("id")==id}
        }
        assertEquals(90.0,row(doc,101).getDouble("splitTotal"),0.001)
        assertEquals(110L,row(doc,102).getLong("reimbursementDebtId"))
        assertEquals(75.0,doc.getJSONArray("cashbackRules").getJSONObject(0).getDouble("monthlyCap"),0.001)
        assertEquals(at-60000,doc.getJSONArray("cashbackRules").getJSONObject(0).getLong("validFrom"))
        assertEquals(at+86400000,doc.getJSONArray("cashbackRules").getJSONObject(0).getLong("validUntil"))
        assertEquals("Dinner",row(doc,101).getString("note"))
        val current=store.exportBackupJson()
        // The real store import retains split, debt linkage, subscription history, rollover, rules and receipt text.
        // Cashback cap import is separately covered by the FinanceStore financial integrity tests.
        store.resetAllData()
        assertTrue(store.importBackupJson(CloudBackupCrypto.prepareRestore(portable,current)))
        assertEquals(listOf(tx.copy(note="Dinner",receiptUri=""),returnTx),store.loadTransactions().sortedBy{it.id})
        assertEquals(listOf(debt),store.loadDebts())
        assertEquals(listOf(budget),store.loadBudgets())
        assertEquals(listOf(sub),store.loadSubscriptions())
        assertEquals(listOf(change),store.loadCategoryChanges())
        assertEquals(listOf(receipt),store.loadSmartReceipts())
        assertEquals(930.0,store.loadAccounts().single().balance,0.001)
        val local=CloudBackupCrypto.prepareRestore(original.toString(),current,true)
        val localTx=row(JSONObject(local),101)
        assertEquals(tx.note,localTx.getString("note"))
        assertEquals(tx.receiptUri,localTx.getString("receiptUri"))
        assertTrue(store.importBackupJson(local))
        assertEquals(listOf(tx,returnTx),store.loadTransactions().sortedBy{it.id})
        assertEquals(listOf(receipt),store.loadSmartReceipts())
        // An older version-2 encrypted document has no receipt/category change sections.
        val legacy=JSONObject(current).apply {remove("smartReceipts");remove("autoCategoryChanges")}
        val old=JSONObject(CloudBackupCrypto.prepareRestore(legacy.toString(),current))
        assertEquals(0,old.getJSONArray("smartReceipts").length())
        assertEquals(0,old.getJSONArray("autoCategoryChanges").length())
        store.resetAllData()
    }

}
