package com.example.vipfinance

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.AtomicFile
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Local, normalized and explicitly excluded from Android automatic backups. No raw SMS/push text is stored. */
internal object BankReviewRepository {
    private const val PREFS = "vip_finance"
    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun hours(c: Context) = prefs(c).getInt("bank_review_hours", BANK_DEFAULT_HOURS).takeIf { it in BANK_WINDOWS } ?: BANK_DEFAULT_HOURS
    fun setHours(c: Context, hours: Int) { if (hours in BANK_WINDOWS) prefs(c).edit().putInt("bank_review_hours", hours).apply() }
    fun smsEnabled(c: Context) = prefs(c).getBoolean("sms_import_enabled", false)
    fun setSmsEnabled(c: Context, enabled: Boolean) { prefs(c).edit().putBoolean("sms_import_enabled", enabled).apply() }
    fun canReadSms(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
    fun canReceiveSms(c: Context) = ContextCompat.checkSelfPermission(c, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    private fun file(c: Context) = AtomicFile(File(c.noBackupFilesDir, "bank-review-v1.json"))

    private fun read(c: Context): List<BankAlert> {
        val f = file(c)
        if (!f.baseFile.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(String(f.readFully(), Charsets.UTF_8))
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                val aliases = o.optJSONArray("aliases") ?: JSONArray()
                BankAlert(o.getString("id"), o.getString("bank"), o.optString("card"),
                    o.getString("title"), if (o.isNull("amount")) null else o.getDouble("amount"),
                    if (o.isNull("income")) null else o.getBoolean("income"),
                    if (o.isNull("balance")) null else o.getDouble("balance"),
                    o.getString("currency"), o.getLong("timestamp"), o.getString("source"),
                    (0 until aliases.length()).map { aliases.getString(it) }.toSet() + o.getString("id"),
                    o.optBoolean("operationResolved"), o.optBoolean("balanceResolved"),
                    o.optJSONArray("sources")?.let { sources -> (0 until sources.length()).map { sources.getString(it) }.toSet() } ?: setOf(o.getString("source")),
                    if (o.isNull("balance")) null else o.optLong("balanceObservedAt", o.getLong("timestamp")))
            }
        }.getOrDefault(emptyList())
    }
    private fun write(c: Context, alerts: List<BankAlert>) {
        val array = JSONArray()
        alerts.filter { it.timestamp >= System.currentTimeMillis() - 14L * 24 * BANK_HOUR }
            .sortedByDescending { it.timestamp }.take(2500).forEach { a ->
                array.put(JSONObject().apply {
                    put("id", a.id); put("bank", a.bank); put("card", a.card); put("title", a.title)
                    put("amount", a.amount ?: JSONObject.NULL); put("income", a.income ?: JSONObject.NULL)
                    put("balance", a.balance ?: JSONObject.NULL); put("currency", a.currency)
                    put("timestamp", a.timestamp); put("source", a.source); put("aliases", JSONArray(a.aliases.toList()))
                    put("balanceObservedAt", a.balanceObservedAt ?: JSONObject.NULL)
                    put("operationResolved", a.operationResolved); put("balanceResolved", a.balanceResolved); put("sources", JSONArray(a.sources.toList()))
                })
            }
        val f = file(c)
        var stream: java.io.FileOutputStream? = null
        try {
            stream = f.startWrite()
            stream.write(array.toString().toByteArray(Charsets.UTF_8))
            f.finishWrite(stream)
        } catch (e: Exception) {
            stream?.let { f.failWrite(it) }
            throw e
        }
    }

    @Synchronized fun ingest(c: Context, candidates: List<BankAlert>) {
        if (candidates.isEmpty()) return
        val before = read(c)
        val now = System.currentTimeMillis()
        val after = candidates.filter { it.timestamp in (now - 72 * BANK_HOUR)..(now + 60_000) }
            .fold(before, BankReview::merge)
        if (after != before) write(c, after)
    }
    @Synchronized fun visible(c: Context): List<BankAlert> = BankReview.visible(read(c), System.currentTimeMillis(), hours(c))
    @Synchronized fun resolve(c: Context, id: String, operation: Boolean) {
        val before = read(c)
        write(c, before.map { if (it.id == id) {
            if (operation) it.copy(operationResolved = true) else it.copy(balanceResolved = true)
        } else it })
    }
    @Synchronized fun clear(c: Context) { file(c).delete(); BankCheckHistoryStore.clear(c) }

    // Live SMS and inbox backfill use the same normalized sender/timestamp fingerprint.
    fun fromSms(sender: String, text: String, timestamp: Long): BankAlert? {
        val bank = BankReview.smsBank(sender) ?: return null
        return BankReview.parse(bank, text, timestamp, "SMS", bank)
    }

    fun scanSms(c: Context): BankScanSource {
        if (!smsEnabled(c)) return BankScanSource(BankScanStatus.DISABLED)
        if (!canReadSms(c)) return BankScanSource(BankScanStatus.PERMISSION)
        val cutoff = System.currentTimeMillis() - hours(c) * BANK_HOUR
        val candidates = mutableListOf<BankAlert>()
        // Query recent sender/date metadata first. Read message bodies only for recognized bank/receipt senders.
        val result = runCatching {
            val inbox = c.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf("_id", "address", "date", "date_sent"), "date >= ?", arrayOf(cutoff.toString()), "date DESC") ?: error("SMS inbox unavailable")
            inbox.use { cursor ->
                while (cursor.moveToNext()) {
                    if (candidates.size >= 1000) break
                    val id = cursor.getLong(0)
                    val sender = cursor.getString(1).orEmpty()
                    val date = cursor.getLong(3).takeIf { it > 0 } ?: cursor.getLong(2)
                    if (BankReview.smsBank(sender) == null) continue
                    c.contentResolver.query(Telephony.Sms.Inbox.CONTENT_URI, arrayOf("body"),
                        "_id = ?", arrayOf(id.toString()), null)?.use { body ->
                        if (body.moveToFirst()) fromSms(sender, body.getString(0).orEmpty(), date)?.let(candidates::add)
                    }
                }
            }
            ingest(c, candidates)
        }
        return BankScanSource(if (result.isSuccess) BankScanStatus.READY else BankScanStatus.FAILED, candidates.size)
    }

    fun migrateLegacy(c: Context, store: FinanceStore) {
        val old = store.loadPendingPushes()
        if (old.isEmpty()) return
        val converted = old.map { p ->
            BankReview.parse(p.bankName, p.rawText, p.timestamp, "Старый пуш", p.id.toString())
                ?: BankAlert(BankReview.hash("legacy|${p.id}|${p.bankName}"), p.bankName, "",
                    if (p.income) "Поступление" else "Покупка", p.amount.takeIf { it.isFinite() && it > 0 }, p.income,
                    null, p.currency, p.timestamp, "Старый пуш")
        }
        ingest(c, converted)
        // Historical queue only; existing account/transaction ledger is untouched.
        store.savePendingPushes(emptyList())
    }
}
