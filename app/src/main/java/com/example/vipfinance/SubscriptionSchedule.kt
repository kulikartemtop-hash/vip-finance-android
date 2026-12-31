package com.example.vipfinance

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

/** Local calendar dates, never an actual debit. Each later date is anchored to the first
 * due date so Jan 31 -> Feb 28/29 -> Mar 31 rather than drifting to Mar 28/29. */
internal fun subscriptionDate(value: String): Long? {
    val clean = value.trim()
    val format = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).apply { isLenient = false }
    val pos = ParsePosition(0)
    val parsed = format.parse(clean, pos) ?: return null
    if (pos.index != clean.length) return null
    return startOfDay(Calendar.getInstance().apply { time = parsed }).timeInMillis
}

internal fun subscriptionDates(sub: Subscription, from: Long, through: Long): List<Long> {
    if (!sub.active || !sub.amount.isFinite() || sub.amount <= 0.0 || through < from) return emptyList()
    val first = subscriptionDate(sub.nextDate) ?: return emptyList()
    val fromDay = startOfDay(Calendar.getInstance().apply { timeInMillis = from }).timeInMillis
    val anchor = Calendar.getInstance().apply { timeInMillis = first }
    val rangeStart = Calendar.getInstance().apply { timeInMillis = fromDay }
    val monthDiff = (rangeStart.get(Calendar.YEAR) - anchor.get(Calendar.YEAR)) * 12 +
        rangeStart.get(Calendar.MONTH) - anchor.get(Calendar.MONTH)
    var index = when (sub.period) {
        "Неделя" -> ((fromDay - first) / (7L * 86_400_000L)).toInt() - 2
        "Год" -> monthDiff / 12 - 1
        else -> monthDiff - 1
    }.coerceAtLeast(0)
    return buildList {
        while (true) {
            val date = (anchor.clone() as Calendar).apply {
                when (sub.period) {
                    "Неделя" -> add(Calendar.DAY_OF_YEAR, index * 7)
                    "Год" -> add(Calendar.YEAR, index)
                    else -> add(Calendar.MONTH, index)
                }
            }.timeInMillis
            if (date > through) break
            if (date >= fromDay) add(date)
            index++
        }
    }
}

internal data class SubscriptionPayment(val subscription: Subscription, val date: Long)
private fun normalizedSubscriptionName(name: String) = name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
internal fun subscriptionMatchesTransaction(sub: Subscription, tx: Transaction): Boolean =
    !tx.income && tx.operationType != "transfer" && normalizedSubscriptionName(sub.name) == normalizedSubscriptionName(tx.title) &&
        sub.currency == tx.currency && abs(sub.amount - tx.amount) < 0.005 &&
        (sub.accountName.isBlank() || sub.accountName == tx.accountName)

/** Do not forecast a due date for a matching payment already settled that day. */
internal fun subscriptionPayments(subscriptions: List<Subscription>, transactions: List<Transaction>, from: Long, through: Long, now: Long): List<SubscriptionPayment> {
    val paid = transactions.filter { it.balanceApplied && it.timestamp <= now }.toMutableList()
    return subscriptions.flatMap { sub -> subscriptionDates(sub, from, through).map { SubscriptionPayment(sub, it) } }
        .sortedBy { it.date }.filter { payment ->
            val idx = paid.indexOfFirst { tx -> subscriptionMatchesTransaction(payment.subscription, tx) &&
                startOfDay(Calendar.getInstance().apply { timeInMillis = tx.timestamp }).timeInMillis == payment.date }
            if (idx >= 0) { paid.removeAt(idx); false } else true
        }
}
