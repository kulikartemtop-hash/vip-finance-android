package com.example.vipfinance

import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.Date
import java.util.TimeZone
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

/** Material3 DatePicker dates are midnight UTC, not local midnight. Convert via
 * UTC calendar components so the chosen civil date is stable in every time zone. */
internal fun subscriptionPickerMillis(value: String): Long? {
    val clean = value.trim()
    val format = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).apply {
        isLenient = false
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val pos = ParsePosition(0)
    val parsed = format.parse(clean, pos) ?: return null
    return parsed.time.takeIf { pos.index == clean.length }
}

internal fun subscriptionPickerDate(millis: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))

internal const val MAX_SUBSCRIPTION_INTERVAL = 999
internal fun subscriptionInterval(sub: Subscription) = sub.intervalCount.coerceIn(1, MAX_SUBSCRIPTION_INTERVAL)
internal fun subscriptionPeriodLabel(sub: Subscription): String {
    val n = subscriptionInterval(sub)
    if (n == 1) return sub.period
    val unit = when (sub.period) { "День" -> "дн."; "Неделя" -> "нед."; "Год" -> "г."; else -> "мес." }
    return "Каждые $n $unit"
}
internal fun subscriptionMonthlyEquivalent(sub: Subscription, amount: Double): Double = amount / subscriptionInterval(sub) *
    when (sub.period) { "День" -> 365.2425 / 12.0; "Неделя" -> 365.2425 / (12.0 * 7.0); "Год" -> 1.0 / 12.0; else -> 1.0 }

internal fun subscriptionOccurrence(sub: Subscription, first: Long, index: Int): Long {
    val anchor = Calendar.getInstance().apply { timeInMillis = first }
    if (index == 0) return first
    val n = Math.multiplyExact(index, subscriptionInterval(sub))
    val targetDay = sub.anchorDay.takeIf { it in 1..31 } ?: anchor.get(Calendar.DAY_OF_MONTH)
    return (anchor.clone() as Calendar).apply {
        when (sub.period) {
            "День" -> add(Calendar.DAY_OF_YEAR, n)
            "Неделя" -> add(Calendar.DAY_OF_YEAR, Math.multiplyExact(n, 7))
            else -> {
                set(Calendar.DAY_OF_MONTH, 1)
                if (sub.period == "Год") add(Calendar.YEAR, n) else add(Calendar.MONTH, n)
                set(Calendar.DAY_OF_MONTH, minOf(targetDay, getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
        }
    }.timeInMillis
}

/** Estimate a starting index; a couple of extra candidates cover time-zone/DST differences. */
private fun subscriptionStartIndex(sub: Subscription, first: Long, fromDay: Long): Int {
    val anchor = Calendar.getInstance().apply { timeInMillis = first }
    val start = Calendar.getInstance().apply { timeInMillis = fromDay }
    val monthDiff = (start.get(Calendar.YEAR) - anchor.get(Calendar.YEAR)) * 12 + start.get(Calendar.MONTH) - anchor.get(Calendar.MONTH)
    val diff = when (sub.period) {
        "День" -> (fromDay - first) / 86_400_000L
        "Неделя" -> (fromDay - first) / (7L * 86_400_000L)
        "Год" -> (monthDiff / 12).toLong()
        else -> monthDiff.toLong()
    }
    return (diff / subscriptionInterval(sub) - 2).coerceIn(0, Int.MAX_VALUE.toLong()).toInt()
}

internal fun subscriptionDates(sub: Subscription, from: Long, through: Long): List<Long> {
    if (!sub.active || !sub.amount.isFinite() || sub.amount <= 0.0 || through < from) return emptyList()
    val first = subscriptionDate(sub.nextDate) ?: return emptyList()
    val fromDay = startOfDay(Calendar.getInstance().apply { timeInMillis = from }).timeInMillis
    var index = subscriptionStartIndex(sub, first, fromDay)
    return buildList {
        while (true) {
            val date = runCatching { subscriptionOccurrence(sub, first, index) }.getOrNull() ?: break
            if (date > through) break
            if (date >= fromDay) add(date)
            index++
        }
    }
}

/** Recording a debit settles one billing cycle, so an early payment also advances its due date.
 * Overdue recurring cycles roll to the first future date instead of fabricating past debits. */
internal fun subscriptionAfterCharge(sub: Subscription, now: Long): Subscription {
    val first = subscriptionDate(sub.nextDate) ?: return sub
    val today = startOfDay(Calendar.getInstance().apply { timeInMillis = now }).timeInMillis
    val threshold = maxOf(first, today)
    var index = subscriptionStartIndex(sub, first, threshold).coerceAtLeast(1)
    while (true) {
        val date = runCatching { subscriptionOccurrence(sub, first, index++) }.getOrNull() ?: return sub
        if (date > threshold) return sub.copy(
            nextDate = SimpleDateFormat("dd.MM.yyyy", Locale.ROOT).format(Date(date)),
            anchorDay = sub.anchorDay.takeIf { it in 1..31 } ?: Calendar.getInstance().apply { timeInMillis = first }.get(Calendar.DAY_OF_MONTH)
        )
    }
}

/** Edit in place; preserve identity, pause state, category, artwork and existing
 * month-end anchor unless the user selects a different first date or time unit. */
internal fun subscriptionWithEdits(
    old: Subscription, name: String, amount: Double, currency: String,
    accountName: String, period: String, nextDate: String, intervalCount: Int
): Subscription = old.copy(
    name = name.trim(), amount = amount, currency = currency, accountName = accountName,
    period = period, nextDate = nextDate.trim(),
    intervalCount = intervalCount.coerceIn(1, MAX_SUBSCRIPTION_INTERVAL),
    anchorDay = if (old.nextDate == nextDate.trim() && old.period == period) old.anchorDay else 0
)

internal data class SubscriptionPayment(val subscription: Subscription, val date: Long)
internal fun normalizedSubscriptionName(name: String) = name.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")
internal fun subscriptionMatchesTransaction(sub: Subscription, tx: Transaction): Boolean =
    !tx.income && tx.operationType != "transfer" && normalizedSubscriptionName(sub.name) == normalizedSubscriptionName(tx.title) &&
        sub.currency == tx.currency && abs(sub.amount - tx.amount) < 0.005 &&
        (sub.accountName.isBlank() || sub.accountName == tx.accountName)

/** Do not forecast a due date for a matching payment already settled that day. */
internal fun subscriptionPayments(subscriptions: List<Subscription>, transactions: List<Transaction>, from: Long, through: Long, now: Long, coverPlanned: Boolean = false): List<SubscriptionPayment> {
    val paid = transactions.filter { (it.balanceApplied && it.timestamp <= now) || (coverPlanned && !it.balanceApplied) }.toMutableList()
    return subscriptions.flatMap { sub -> subscriptionDates(sub, from, through).map { SubscriptionPayment(sub, it) } }
        .sortedBy { it.date }.filter { payment ->
            val idx = paid.indexOfFirst { tx -> subscriptionMatchesTransaction(payment.subscription, tx) &&
                startOfDay(Calendar.getInstance().apply { timeInMillis = tx.timestamp }).timeInMillis == payment.date }
            if (idx >= 0) { paid.removeAt(idx); false } else true
        }
}
