package com.example.vipfinance

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Versioned, authenticated client-side encryption for cloud backups.
 * This is intentionally separate from the legacy export utility and does not
 * weaken or change older file backups. Neither passphrases nor decryption keys
 * ever travel to the backup endpoint.
 */
internal object CloudBackupCrypto {
    private const val FORMAT = "VIP Finance cloud backup"
    private const val VERSION = 1
    private const val ITERATIONS = 600_000
    internal const val MAX_PLAIN_BYTES = 2 * 1024 * 1024

    private val sections = mapOf(
        "accounts" to listOf("name","balance","hidden","type","currency","icon","iconColor"),
        "transactions" to listOf("id","title","amount","income","accountName","category","timestamp","currency",
            "operationType","toAccountName","note","repeat","tags","balanceApplied","transferTargetAmount",
            "recurringId","roundUpGoalId","roundUpDebit","roundUpCredit","splitTotal","reimbursementDebtId"),
        "categories" to listOf("id","name","kind","icon","color"),
        "budgets" to listOf("id","name","category","accountName","limit","currency","period","matchingMode",
            "rolloverStartMonth","rolloverLimits","monthlyAllocationChanges"),
        "debts" to listOf("id","person","amount","mine","interest","interestRate","dueDate","note","paid","currency","splitTransactionId"),
        "goals" to listOf("id","name","target","saved","currency","deadline"),
        "reminders" to listOf("id","title","amount","date","repeat","done"),
        "quickTemplates" to listOf("id","title","amount","category","accountName","income","currency"),
        "subscriptions" to listOf("id","name","amount","currency","category","accountName","period","intervalCount",
            "anchorDay","nextDate","active","icon","color","priceHistory","priceReviewed","priceNotified","priceObservedAfter"),
        "cashbackRules" to listOf("id","accountName","category","percent","monthlyCap","validFrom","validUntil"),
        "autoCategoryRules" to listOf("id","keyword","category","income"),
        "shoppingItems" to listOf("id","name","estimatedPrice","checked","category"),
        "projects" to listOf("id","name","budget","currency","tag","active","createdAt")
    )
    // Version 2 backups from older releases do not contain these new sections.
    // Keep them optional on read, but retain their complete, typed portable records when present.
    private val categoryChangeFields = listOf("txId","from","to","ruleId","keyword","fingerprint","appliedAt")
    private val receiptFields = listOf("id","merchant","timestamp","currency","total","transactionId","fiscalKey")
    private val receiptItemFields = listOf("name","quantity","unitPrice","lineTotal","category","unit")
    private val portableSettings = listOf("currency","autoConversion","theme","style","bgStyle","homeChartMode",
        "compactHistory","quickEntryIncomeAccount","quickEntryExpenseAccount","roundUpStep","roundUpGoalId",
        "menu","menuLayoutVersion","homeBlocks","rates","ratesTime")
    private val deviceSettings = listOf("hideBalances","biometricEnabled","notificationsEnabled","shakeToHide",
        "screenSecurity","pushAutoAdd","autoBackupEnabled")

    fun validPassphrase(passphrase:String):Boolean =
        passphrase.length in 12..128 && passphrase.any { !it.isWhitespace() }

    private fun select(source:JSONObject, fields:List<String>):JSONObject = JSONObject().apply {
        fields.forEach { field -> if (source.has(field)) put(field, source.get(field)) }
    }

    private val legacyReceiptNote = Regex("^[\\t ]*Чек:[\\t ]*(?:content|file)://\\S+[\\t ]*$",RegexOption.IGNORE_CASE)
    private fun portableTransaction(source:JSONObject, fields:List<String>):JSONObject = select(source,fields).apply {
        // Older FlowCenter builds stored the document URI as its own note line.
        // Leave the actual personal note (including bank reconciliation fingerprint) intact.
        val note=source.optString("note")
        if (note.lineSequence().any(legacyReceiptNote::matches)) {
            put("note",note.lineSequence().filterNot(legacyReceiptNote::matches).joinToString("\n"))
        }
    }

    /** Explicit allowlist prevents device credentials, raw bank events and receipt file URIs from leaving the phone. */
    fun portableJson(raw:String):String {
        val root = JSONObject(raw)
        require(root.optString("format") == "VIP Finance backup" && root.optInt("version") == 2)
        val out = JSONObject().put("format","VIP Finance backup").put("version",2)
        sections.forEach { (name,fields) ->
            val input = root.getJSONArray(name)
            out.put(name, JSONArray().apply {
                for (i in 0 until input.length()) {
                    val entry=input.getJSONObject(i)
                    put(if(name=="transactions") portableTransaction(entry,fields) else select(entry,fields))
                }
            })
        }
        val changes = if(root.has("autoCategoryChanges")) root.getJSONArray("autoCategoryChanges") else JSONArray()
        out.put("autoCategoryChanges", JSONArray().apply {
            for (i in 0 until changes.length()) put(select(changes.getJSONObject(i),categoryChangeFields))
        })
        val receipts = if(root.has("smartReceipts")) root.getJSONArray("smartReceipts") else JSONArray()
        out.put("smartReceipts", JSONArray().apply {
            for (i in 0 until receipts.length()) {
                val receipt = receipts.getJSONObject(i)
                val items = receipt.getJSONArray("items")
                // Parsed item text, prices and fiscal IDs only; no image URI, OCR source or raw QR is transferred.
                put(select(receipt,receiptFields).put("items",JSONArray().apply {
                    for (j in 0 until items.length()) put(select(items.getJSONObject(j),receiptItemFields))
                }))
            }
        })
        if(root.has("envelopeConfig")) out.put("envelopeConfig",select(root.getJSONObject("envelopeConfig"),
            listOf("needsPct","wantsPct","savingsPct","needsCategories","wantsCategories")))
        out.put("settings",select(root.getJSONObject("settings"),portableSettings))
        return out.toString()
    }

    fun prepareRestore(portable:String, current:String, fromLocalSafety:Boolean=false):String {
        val safe = JSONObject(portableJson(portable))
        if (fromLocalSafety) {
            // Receipt references never leave this device, but remain recoverable in the local safety copy.
            val original = JSONObject(portable).getJSONArray("transactions")
            val restored = safe.getJSONArray("transactions")
            for (i in 0 until original.length()) {
                val entry = original.getJSONObject(i)
                if (entry.has("receiptUri")) restored.getJSONObject(i).put("receiptUri",entry.get("receiptUri"))
                if (entry.has("note")) restored.getJSONObject(i).put("note",entry.get("note"))
            }
        }
        val currentSettings = JSONObject(current).getJSONObject("settings")
        // Restoring portable data must not turn off an existing local security setting or turn on bank automation.
        val settings = safe.getJSONObject("settings")
        deviceSettings.forEach { field ->
            if (currentSettings.has(field)) settings.put(field,currentSettings.get(field))
        }
        return safe.toString()
    }

    fun encrypt(plain:String, passphrase:String):JSONObject {
        require(validPassphrase(passphrase)) { "backup_invalid_passphrase" }
        val payload = plain.toByteArray(Charsets.UTF_8)
        require(payload.size in 1..MAX_PLAIN_BYTES) { "backup_too_large" }
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase,salt), GCMParameterSpec(128,iv))
        cipher.updateAAD(FORMAT.toByteArray(Charsets.UTF_8))
        val encrypted = try { cipher.doFinal(payload) } finally { payload.fill(0) }
        return JSONObject().apply {
            put("format",FORMAT); put("version",VERSION); put("cipher","AES-256-GCM"); put("iterations",ITERATIONS)
            put("salt",b64(salt)); put("iv",b64(iv)); put("data",b64(encrypted))
        }
    }

    fun decrypt(envelope:JSONObject, passphrase:String):String? = runCatching {
        require(validPassphrase(passphrase))
        require(envelope.getString("format")==FORMAT && envelope.getInt("version")==VERSION &&
            envelope.getString("cipher")=="AES-256-GCM" && envelope.getInt("iterations")==ITERATIONS)
        require(envelope.getString("salt").length==24 && envelope.getString("iv").length==16)
        val data = envelope.getString("data")
        require(data.length in 24..2796224)
        val salt = Base64.decode(envelope.getString("salt"),Base64.NO_WRAP)
        val iv = Base64.decode(envelope.getString("iv"),Base64.NO_WRAP)
        val encrypted = Base64.decode(data,Base64.NO_WRAP)
        require(salt.size==16 && iv.size==12 && encrypted.size in 17..(MAX_PLAIN_BYTES+16))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,deriveKey(passphrase,salt),GCMParameterSpec(128,iv))
        cipher.updateAAD(FORMAT.toByteArray(Charsets.UTF_8))
        val decoded = cipher.doFinal(encrypted)
        try { String(decoded,Charsets.UTF_8) } finally { decoded.fill(0) }
    }.getOrNull()

    private fun b64(value:ByteArray):String = Base64.encodeToString(value,Base64.NO_WRAP)

    private fun deriveKey(passphrase:String,salt:ByteArray):SecretKeySpec {
        // Android API 24/25 may lack the standard PBKDF2WithHmacSHA256 provider.
        // The fallback implements RFC 8018 PBKDF2, single 32-byte block, UTF-8 input.
        val chars = passphrase.toCharArray()
        val spec = PBEKeySpec(chars,salt,ITERATIONS,256)
        chars.fill('\u0000')
        val bytes = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } catch (_:java.security.NoSuchAlgorithmException) {
            pbkdf2Fallback(passphrase,salt,ITERATIONS)
        } finally { spec.clearPassword() }
        return try { SecretKeySpec(bytes,"AES") } finally { bytes.fill(0) }
    }

    internal fun pbkdf2Fallback(passphrase:String,salt:ByteArray,iterations:Int):ByteArray {
        require(iterations>0)
        val password = passphrase.toByteArray(Charsets.UTF_8)
        val mac = Mac.getInstance("HmacSHA256")
        try { mac.init(SecretKeySpec(password,"HmacSHA256")) } finally { password.fill(0) }
        mac.update(salt)
        var u = mac.doFinal(byteArrayOf(0,0,0,1))
        val result = u.copyOf()
        repeat(iterations-1) {
            val next = mac.doFinal(u)
            u.fill(0)
            u = next
            for (i in result.indices) result[i] = (result[i].toInt() xor u[i].toInt()).toByte()
        }
        u.fill(0)
        return result
    }
}
