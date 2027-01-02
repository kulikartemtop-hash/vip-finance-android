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
}
