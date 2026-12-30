package com.example.vipfinance

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class BankNotificationListener : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        connected = this
        scanActive()
    }

    override fun onListenerDisconnected() {
        if (connected === this) connected = null
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        if (connected === this) connected = null
        super.onDestroy()
    }

    private fun readNotification(sbn: StatusBarNotification): BankAlert? {
        val bank = SUPPORTED_BANKS[sbn.packageName] ?: return null
        val extras = sbn.notification.extras ?: return null
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.bigText")?.toString()
            ?: extras.getCharSequence("android.text")?.toString().orEmpty()
        return BankReview.parse(bank, "$title $body".trim(), sbn.postTime, "Push", sbn.key)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        runCatching { readNotification(sbn)?.let { BankReviewRepository.ingest(applicationContext, listOf(it)) } }
    }

    private fun scanActive() {
        runCatching {
            val cutoff = System.currentTimeMillis() - BankReviewRepository.hours(applicationContext) * BANK_HOUR
            val candidates = activeNotifications.orEmpty().filter { it.postTime >= cutoff }.mapNotNull(::readNotification)
            BankReviewRepository.ingest(applicationContext, candidates)
        }
    }

    companion object {
        @Volatile private var connected: BankNotificationListener? = null
        fun scanRecent() { connected?.scanActive() }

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
            val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
            val flat = ComponentName(context, BankNotificationListener::class.java).flattenToString()
            enabled.contains(flat) || enabled.contains(context.packageName)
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
