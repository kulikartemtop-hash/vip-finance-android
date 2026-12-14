package com.example.vipfinance

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.security.MessageDigest
import java.util.Locale

class BankNotificationListener : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        val bankName = SUPPORTED_BANKS[pkg] ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.bigText")?.toString()
            ?: extras.getCharSequence("android.text")?.toString().orEmpty()
        val combined = "$title $body".trim()
        if (combined.length < 4) return

        processBankText(applicationContext, bankName, combined)
    }

    companion object {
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

        fun processBankText(context: Context, bankName: String, text: String): PendingPushTx? {
            val lower = text.lowercase(Locale.getDefault()).replace('ё', 'е')
            // Ignore promotional or OTP messages
            if (listOf("код подтвержд", "никому не сообщ", "пароль", "одноразов", "промокод").any { lower.contains(it) }) return null

            val amountMatch = Regex("""([+-]?\s*\d[\d\s\u00A0]*(?:[.,]\d{1,2})?)\s*(₽|руб(?:лей|ля|\.)?|rub|р\.|\$|usd|€|eur)""", RegexOption.IGNORE_CASE)
                .find(text) ?: return null
            val rawNum = amountMatch.groupValues[1].replace("\u00A0", "").replace(" ", "").replace(',', '.')
            val amount = kotlin.math.abs(rawNum.toDoubleOrNull() ?: return null)
            if (amount <= 0.0) return null

            val isIncome = rawNum.startsWith("+") ||
                listOf("пополнен", "зачислен", "перевод от", "поступление", "возврат", "кэшбэк", "пришли").any { lower.contains(it) }
            val isExpense = rawNum.startsWith("-") ||
                listOf("покупк", "оплат", "списан", "выдача", "перевод на", "платеж").any { lower.contains(it) }
            if (!isIncome && !isExpense) return null

            val store = FinanceStore(context)
            val prefs = context.getSharedPreferences("vip_finance", Context.MODE_PRIVATE)
            val digest = MessageDigest.getInstance("SHA-256")
                .digest("$bankName|$text".toByteArray())
                .joinToString("") { "%02x".format(it) }
            val seen = prefs.getStringSet("push_seen", emptySet()).orEmpty()
            if (digest in seen) return null
            prefs.edit().putStringSet("push_seen", (seen + digest).toList().takeLast(300).toSet()).apply()

            val accounts = store.loadAccounts().filter { !it.hidden }.ifEmpty { store.loadAccounts() }
            val matchedAcc = accounts.firstOrNull { acc ->
                val al = acc.name.lowercase(Locale.getDefault())
                val bl = bankName.lowercase(Locale.getDefault())
                al.contains(bl.take(4)) || bl.contains(al.take(4)) ||
                    (bl.contains("т-банк") && (al.contains("тиньк") || al.contains("т-банк")))
            } ?: accounts.firstOrNull()

            // Extract merchant or clean title
            val merchant = Regex("""(?:в|at|·|•|\.|—)\s*([A-Za-zА-Яа-я0-9][A-Za-zА-Яа-я0-9\s._-]{2,28})""")
                .find(text)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { m -> !listOf("баланс", "доступно", "карта", "счет").any { m.lowercase().contains(it) } }
                ?: if (isIncome) "Поступление ($bankName)" else "Покупка ($bankName)"

            val categories = store.loadCategories()
            val guessedCat = store.resolveCategoryWithRules(merchant, isIncome, categories)
                ?: VoiceTransactionParser.parseSingle(merchant, accounts, categories)?.transaction?.category
                ?: if (isIncome) "Прочие доходы" else "Покупки"

            val pending = PendingPushTx(
                id = System.currentTimeMillis(),
                bankName = bankName,
                title = merchant.replaceFirstChar { it.uppercase(Locale.getDefault()) },
                amount = amount,
                income = isIncome,
                accountName = matchedAcc?.name.orEmpty(),
                category = guessedCat,
                currency = matchedAcc?.currency ?: store.loadCurrency(),
                timestamp = System.currentTimeMillis(),
                rawText = text.take(180)
            )

            if (store.loadPushAutoAdd() && matchedAcc != null) {
                val txList = store.loadTransactions()
                val newTx = Transaction(
                    id = pending.id,
                    title = pending.title,
                    amount = pending.amount,
                    income = pending.income,
                    accountName = matchedAcc.name,
                    category = pending.category,
                    timestamp = pending.timestamp,
                    currency = matchedAcc.currency,
                    operationType = if (pending.income) "income" else "expense",
                    note = "Автопилот ($bankName)"
                )
                store.saveTransactions(txList + newTx)
                val updatedAccs = store.loadAccounts().map { a ->
                    if (a.name == matchedAcc.name) a.copy(balance = a.balance + if (pending.income) pending.amount else -pending.amount) else a
                }
                store.saveAccounts(updatedAccs)
                BalanceWidget.updateAll(context)
            } else {
                val queue = store.loadPendingPushes()
                store.savePendingPushes((listOf(pending) + queue).take(30))
            }
            return pending
        }
    }
}
