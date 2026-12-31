package com.example.vipfinance

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

internal enum class BankScanStatus { READY, DISABLED, PERMISSION, CONNECTING, FAILED }
internal data class BankScanSource(val status: BankScanStatus, val recognized: Int = 0)
internal enum class BankCheckTrigger { LAUNCH, MANUAL, RESUME, SETTINGS }
internal enum class BankDecision { RECORDED, ALREADY_RECORDED, SKIPPED, BALANCE_ADJUSTED, BALANCE_KEPT }
internal data class BankCheck(
    val at: Long,
    val trigger: BankCheckTrigger,
    val hours: Int,
    val sms: BankScanSource,
    val push: BankScanSource,
    val operations: Int,
    val balances: Int
) {
    val status: BankScanStatus get() = when {
        sms.status == BankScanStatus.READY || push.status == BankScanStatus.READY ->
            if (sms.status == BankScanStatus.FAILED || push.status == BankScanStatus.FAILED) BankScanStatus.FAILED else BankScanStatus.READY
        sms.status == BankScanStatus.FAILED || push.status == BankScanStatus.FAILED -> BankScanStatus.FAILED
        sms.status == BankScanStatus.CONNECTING || push.status == BankScanStatus.CONNECTING -> BankScanStatus.CONNECTING
        else -> BankScanStatus.PERMISSION
    }
}
internal data class BankDecisionEvent(val at: Long, val decision: BankDecision)
internal data class BankCheckHistory(val checks: List<BankCheck> = emptyList(), val decisions: List<BankDecisionEvent> = emptyList())
internal data class BankAccess(val pushEnabled: Boolean, val pushConnected: Boolean, val smsEnabled: Boolean,
                               val smsRead: Boolean, val smsReceive: Boolean)

/** Bounded, device-local aggregate history. No message text, bank/card identifiers, account, amount or alert ID. */
internal object BankCheckHistoryStore {
    private const val LIMIT = 60
    private const val RETAIN = 30L * 24 * BANK_HOUR
    private fun file(c: Context) = AtomicFile(File(c.noBackupFilesDir, "bank-check-history-v1.json"))
    private inline fun <reified T : Enum<T>> enumValue(value: String, fallback: T): T = enumValues<T>().firstOrNull { it.name == value } ?: fallback
    private fun source(o: JSONObject) = BankScanSource(enumValue(o.optString("status"), BankScanStatus.FAILED), o.optInt("recognized").coerceAtLeast(0))
    private fun sourceJson(s: BankScanSource) = JSONObject().put("status", s.status.name).put("recognized", s.recognized)
    @Synchronized fun read(c: Context): BankCheckHistory {
        val f = file(c)
        if (!f.baseFile.exists()) return BankCheckHistory()
        return runCatching {
            val o = JSONObject(String(f.readFully(), Charsets.UTF_8))
            val checks = o.optJSONArray("checks") ?: JSONArray()
            val decisions = o.optJSONArray("decisions") ?: JSONArray()
            val cutoff = System.currentTimeMillis() - RETAIN
            BankCheckHistory(
                (0 until checks.length()).mapNotNull { i -> runCatching {
                    val a = checks.getJSONObject(i)
                    BankCheck(a.getLong("at"), enumValue(a.optString("trigger"), BankCheckTrigger.RESUME),
                        a.optInt("hours", BANK_DEFAULT_HOURS).takeIf { it in BANK_WINDOWS } ?: BANK_DEFAULT_HOURS,
                        source(a.getJSONObject("sms")), source(a.getJSONObject("push")),
                        a.optInt("operations").coerceAtLeast(0), a.optInt("balances").coerceAtLeast(0))
                }.getOrNull() }.filter { it.at >= cutoff }.sortedByDescending { it.at }.take(LIMIT),
                (0 until decisions.length()).mapNotNull { i -> runCatching {
                    val a = decisions.getJSONObject(i)
                    BankDecisionEvent(a.getLong("at"), BankDecision.valueOf(a.getString("decision")))
                }.getOrNull() }.filter { it.at >= cutoff }.sortedByDescending { it.at }.take(LIMIT)
            )
        }.getOrDefault(BankCheckHistory())
    }
    private fun write(c: Context, history: BankCheckHistory) {
        val checks = JSONArray()
        history.checks.take(LIMIT).forEach { a -> checks.put(JSONObject().put("at", a.at).put("trigger", a.trigger.name)
            .put("hours", a.hours).put("sms", sourceJson(a.sms)).put("push", sourceJson(a.push))
            .put("operations", a.operations).put("balances", a.balances)) }
        val decisions = JSONArray()
        history.decisions.take(LIMIT).forEach { a -> decisions.put(JSONObject().put("at", a.at).put("decision", a.decision.name)) }
        val f = file(c)
        val data = JSONObject().put("checks", checks).put("decisions", decisions).toString().toByteArray(Charsets.UTF_8)
        var stream: java.io.FileOutputStream? = null
        try {
            stream = f.startWrite()
            stream.write(data)
            f.finishWrite(stream)
        } catch (e: Exception) {
            stream?.let { f.failWrite(it) }
            throw e
        }
    }
    @Synchronized fun check(c: Context, entry: BankCheck) {
        val h = read(c)
        write(c, h.copy(checks = (listOf(entry) + h.checks).take(LIMIT)))
    }
    @Synchronized fun decision(c: Context, action: BankDecision) {
        val h = read(c)
        write(c, h.copy(decisions = (listOf(BankDecisionEvent(System.currentTimeMillis(), action)) + h.decisions).take(LIMIT)))
    }
    @Synchronized fun clear(c: Context) { file(c).delete() }
    fun access(c: Context) = BankAccess(BankNotificationListener.isEnabled(c), BankNotificationListener.isConnected(),
        BankReviewRepository.smsEnabled(c), BankReviewRepository.canReadSms(c), BankReviewRepository.canReceiveSms(c))
}
