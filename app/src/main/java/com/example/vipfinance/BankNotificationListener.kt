package com.example.vipfinance

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class BankNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = this
        Log.i("VipBankPush", "Listener connected")
        // Refresh outstanding notifications immediately; never read other apps' message text.
        scanActive()
        linkState.value = connected === this
    }

    override fun onListenerDisconnected() {
        if (connected === this) {
            connected = null
            linkState.value = false
        }
        super.onListenerDisconnected()
        Log.i("VipBankPush", "Listener disconnected")
        ensureConnected(applicationContext)
    }

    override fun onDestroy() {
        if (connected === this) {
            connected = null
            linkState.value = false
        }
        super.onDestroy()
        ensureConnected(applicationContext)
    }

    private fun readNotification(sbn: StatusBarNotification): BankAlert? {
        val bank = SUPPORTED_BANKS[sbn.packageName] ?: return null
        val extras = sbn.notification.extras ?: return null
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.bigText")?.toString()?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequence("android.text")?.toString()?.takeIf { it.isNotBlank() }
            ?: extras.getCharSequenceArray("android.textLines")?.joinToString("\n").orEmpty()
        return BankReview.parse(bank, "$title $body".trim(), sbn.postTime, "Push", sbn.key)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        runCatching { readNotification(sbn)?.let { BankReviewRepository.ingest(applicationContext, listOf(it)) } }
    }

    private fun scanActive(): BankScanSource {
        // A stale callback reference can remain briefly after the system binder dies.
        val active = runCatching { activeNotifications }.getOrNull()
        if (active == null) {
            if (connected === this) {
                connected = null
                linkState.value = false
            }
            ensureConnected(applicationContext)
            return BankScanSource(BankScanStatus.CONNECTING)
        }
        val result = runCatching {
            val cutoff = System.currentTimeMillis() - BankReviewRepository.hours(applicationContext) * BANK_HOUR
            val candidates = active.filter { it.postTime >= cutoff }.mapNotNull(::readNotification)
            BankReviewRepository.ingest(applicationContext, candidates)
            candidates.size
        }
        return result.fold({ BankScanSource(BankScanStatus.READY, it) }, { BankScanSource(BankScanStatus.FAILED) })
    }

    companion object {
        @Volatile private var connected: BankNotificationListener? = null
        private val linkState = MutableStateFlow(false)
        internal val connectionState = linkState.asStateFlow()
        private val main = Handler(Looper.getMainLooper())

        // One bounded retry series per process. Permission is checked again for every attempt.
        // No service is started manually and no permission is requested or changed here.
        private val retryLock = Any()
        private var retryRunning = false
        private val retryDelays = longArrayOf(0L, 1800L, 3500L)

        internal fun ensureConnected(context: Context) {
            val app = context.applicationContext
            if (connected != null || !isEnabled(app)) return
            synchronized(retryLock) {
                if (retryRunning) return
                retryRunning = true
            }
            fun finish() { synchronized(retryLock) { retryRunning = false } }
            fun attempt(index: Int) {
                main.postDelayed({
                    if (connected != null || !isEnabled(app)) {
                        finish()
                    } else {
                        runCatching {
                            NotificationListenerService.requestRebind(ComponentName(app, BankNotificationListener::class.java))
                            Log.i("VipBankPush", "Listener rebind requested")
                        }
                        if (index + 1 < retryDelays.size) attempt(index + 1) else finish()
                    }
                }, retryDelays[index])
            }
            attempt(0)
        }

        internal fun scanRecent(context: Context): BankScanSource {
            if (!isEnabled(context)) return BankScanSource(BankScanStatus.PERMISSION)
            val listener = connected
            if (listener == null) {
                ensureConnected(context)
                return BankScanSource(BankScanStatus.CONNECTING)
            }
            return listener.scanActive()
        }

        /** Wait for an actual listener connection, not just for permission or an arbitrary 800ms delay. */
        internal suspend fun awaitScan(context: Context, timeoutMs: Long = 6500L): BankScanSource {
            val deadline = SystemClock.elapsedRealtime() + timeoutMs
            var result = scanRecent(context)
            while (result.status == BankScanStatus.CONNECTING && SystemClock.elapsedRealtime() < deadline) {
                delay(400L)
                result = scanRecent(context)
            }
            return if (result.status == BankScanStatus.CONNECTING) BankScanSource(BankScanStatus.FAILED) else result
        }

        // Compatibility for callers that only need a best-effort refresh.
        fun scanRecent() { connected?.scanActive() }
        internal fun isConnected() = connected != null

        val SUPPORTED_BANKS = mapOf(
            "com.idamob.tinkoff.android" to "Т-Банк",
            "ru.sberbankmobile" to "Сбер",
            "ru.alfabank.mobile.android" to "Альфа-Банк",
            "ru.vtb24.mobilebanking.android" to "ВТБ",
            "ru.ozon.fintech.finance" to "Озон Банк",
            "ru.raiffeisennews" to "Райффайзен",
            "com.yandex.bank" to "Яндекс Пэй",
            "ru.gazprombank.android.mobilebank.app" to "Газпромбанк",
            "com.revolut.revolut" to "Revolut"
        )

        fun isEnabled(context: Context): Boolean = runCatching {
            val target = ComponentName(context, BankNotificationListener::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                context.getSystemService(NotificationManager::class.java)?.isNotificationListenerAccessGranted(target) == true
            } else {
                val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
                enabled.split(':').any { ComponentName.unflattenFromString(it) == target }
            }
        }.getOrDefault(false)

        fun openSettings(context: Context) {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }
    }
}
