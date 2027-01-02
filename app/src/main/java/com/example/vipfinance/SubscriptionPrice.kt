package com.example.vipfinance

import java.util.Calendar
import kotlin.math.abs

internal data class SubscriptionPriceChange(val timestamp: Long, val previous: Double, val current: Double,
    val previousCurrency: String, val currentCurrency: String, val paymentId: Long?)
internal data class SubscriptionIncrease(val subscriptionId: Long, val paymentId: Long,
    val paymentDate: Long, val amount: Double, val previous: Double, val yearlyExtra: Double)

internal fun subscriptionPriceHistory(sub: Subscription): List<SubscriptionPriceChange> =
    sub.priceHistory.split(";").mapNotNull { item ->
        val p = item.split("|")
        if (p.size != 6) return@mapNotNull null
        val time = p[0].toLongOrNull() ?: return@mapNotNull null
        val before = p[1].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: return@mapNotNull null
        val after = p[2].toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 } ?: return@mapNotNull null
        if (!p[3].matches(Regex("[A-Z]{3}")) || !p[4].matches(Regex("[A-Z]{3}"))) return@mapNotNull null
        SubscriptionPriceChange(time, before, after, p[3], p[4], p[5].toLongOrNull()?.takeIf { it > 0 })
    }.sortedByDescending { it.timestamp }

internal fun subscriptionEvidenceIds(raw: String): Set<Long> = raw.split(",").mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0 } }.toSet()
internal fun subscriptionRememberEvidence(raw: String, id: Long): String =
    (subscriptionEvidenceIds(raw) + id).joinToString(",")

private fun subHistoryAppend(old: Subscription, new: Subscription, now: Long, paymentId: Long? = null): String {
    if (abs(old.amount - new.amount) < .005 && old.currency == new.currency) return old.priceHistory
    val change = listOf(now,old.amount,new.amount,old.currency,new.currency,paymentId ?: 0L).joinToString("|")
    return listOf(old.priceHistory, change).filter { it.isNotBlank() }.joinToString(";")
}

internal fun subscriptionEditedPrice(old: Subscription, new: Subscription, now: Long): Subscription {
    val criteriaChanged = old.name != new.name || old.accountName != new.accountName || old.currency != new.currency ||
        old.period != new.period || old.intervalCount != new.intervalCount || old.nextDate != new.nextDate || abs(old.amount-new.amount) >= .005
    return new.copy(priceHistory = subHistoryAppend(old, new, now),
        priceReviewed = old.priceReviewed, priceNotified = old.priceNotified,
        priceObservedAfter = if (criteriaChanged) now else old.priceObservedAfter)
}

private fun subDay(time: Long): Long = startOfDay(Calendar.getInstance().apply { timeInMillis = time }).timeInMillis

/** Only a real, booked, same-title/currency/account purchase on an exact billing
 * date can suggest a price increase. Ambiguous bill or subscription matches are withheld. */
private fun possibleSubscriptionPayment(sub: Subscription, t: Transaction, now: Long, ignoreBaseline: Boolean = false): Boolean {
    if (!sub.active || t.timestamp > now || t.timestamp < now - 45L * 86400000L || (!ignoreBaseline && t.timestamp <= sub.priceObservedAfter) ||
        !t.balanceApplied || t.income || t.operationType != "expense" || t.splitTotal != null || t.reimbursementDebtId != null ||
        t.amount <= 0 || !t.amount.isFinite() || sub.currency != t.currency ||
        normalizedSubscriptionName(sub.name) != normalizedSubscriptionName(t.title) ||
        (sub.accountName.isNotBlank() && sub.accountName != t.accountName)) return false
    val first = subscriptionDate(sub.nextDate) ?: return false
    val day = subDay(t.timestamp)
    // Estimate both earlier and later occurrences using local calendar dates.
    // Probe neighboring indexes to handle DST and month-end anchoring, without a long scan.
    val a = Calendar.getInstance().apply { timeInMillis=first }
    val b = Calendar.getInstance().apply { timeInMillis=day }
    val monthDiff = ((b.get(Calendar.YEAR)-a.get(Calendar.YEAR))*12 + b.get(Calendar.MONTH)-a.get(Calendar.MONTH)).toLong()
    val days = (day-first)/86400000L
    val diff = when(sub.period) { "День" -> days; "Неделя" -> days/7; "Год" -> monthDiff/12; else -> monthDiff }
    val estimated = (diff / subscriptionInterval(sub)).coerceIn(-100000,100000).toInt()
    return (estimated-2..estimated+2).any { n -> runCatching { subscriptionOccurrence(sub,first,n)==day }.getOrDefault(false) }
}

internal fun subscriptionIncreases(subscriptions: List<Subscription>, transactions: List<Transaction>, now: Long): List<SubscriptionIncrease> {
    if (subscriptions.isEmpty()) return emptyList()
    // Index both sides once. A price alert can only match the same normalized
    // merchant name and currency; unrelated transactions no longer re-normalize
    // titles for each subscription. Keep the original ambiguity check below.
    val booked = transactions.asSequence()
        .filter { it.balanceApplied && !it.income && it.timestamp <= now && it.timestamp >= now - 45L*86400000L }
        .groupBy { normalizedSubscriptionName(it.title) to it.currency }
    val subscriptionsByName = subscriptions.groupBy { normalizedSubscriptionName(it.name) to it.currency }
    return subscriptions.mapNotNull { sub ->
        if (sub.accountName.isBlank() || !sub.amount.isFinite() || sub.amount <= 0) return@mapNotNull null
        val key = normalizedSubscriptionName(sub.name) to sub.currency
        val matching = booked[key].orEmpty().filter { possibleSubscriptionPayment(sub,it,now) }
        val matchingDays = matching.groupingBy { subDay(it.timestamp) }.eachCount()
        val reviewed = subscriptionEvidenceIds(sub.priceReviewed)
        val candidates = matching.filter { t ->
            t.amount - sub.amount >= .005 &&
            t.id !in reviewed &&
            matchingDays[subDay(t.timestamp)] == 1 &&
            subscriptionsByName[key].orEmpty().count { possibleSubscriptionPayment(it,t,now,ignoreBaseline=true) } == 1
        }
        // Only newest uniquely matched charge; don't resurrect a stale higher bill after a newer bill.
        val latest = matching.maxByOrNull { it.timestamp } ?: return@mapNotNull null
        val paid = candidates.singleOrNull { it.id == latest.id } ?: return@mapNotNull null
        SubscriptionIncrease(sub.id,paid.id,paid.timestamp,paid.amount,sub.amount,
            subscriptionMonthlyEquivalent(sub, paid.amount-sub.amount)*12)
    }
}

internal fun resolveSubscriptionIncrease(sub: Subscription, increase: SubscriptionIncrease, accept: Boolean, now: Long): Subscription {
    val reviewed = subscriptionRememberEvidence(sub.priceReviewed,increase.paymentId)
    if (!accept) return sub.copy(priceReviewed = reviewed)
    val updated = sub.copy(amount=increase.amount, priceReviewed=reviewed, priceObservedAfter=now)
    val first = subscriptionDate(sub.nextDate)
    val settled = if (first != null && subDay(increase.paymentDate) >= first) subscriptionAfterCharge(updated,increase.paymentDate) else updated
    return settled.copy(priceHistory=subHistoryAppend(sub,settled,now,increase.paymentId))
}
