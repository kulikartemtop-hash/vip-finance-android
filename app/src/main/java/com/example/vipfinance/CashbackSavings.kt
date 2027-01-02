package com.example.vipfinance

import java.util.Calendar
import java.util.Locale
import java.text.SimpleDateFormat
import kotlin.math.min
import kotlin.math.max
import kotlin.math.round

internal data class CashbackQuote(val rule: CashbackRule, val amount: Double, val remaining: Double?)
internal data class CashbackSummary(val earned: Double, val forecast: Double, val missed: Double, val byRule: Map<Long, Double>)
internal fun cashbackMonth(time: Long): Long = Calendar.getInstance().apply {
    timeInMillis = time; set(Calendar.DAY_OF_MONTH, 1)
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
private fun cashbackNextMonth(time: Long): Long = Calendar.getInstance().apply {timeInMillis = cashbackMonth(time); add(Calendar.MONTH, 1)}.timeInMillis
private fun cashbackConvert(value: Double, from: String, to: String, auto: Boolean, rates: Map<String,Double>): Double? {
    if (!value.isFinite()) return null
    if (from == to) return value
    if (!auto || rates[from]?.let { it.isFinite() && it > 0 } != true || rates[to]?.let { it.isFinite() && it > 0 } != true) return null
    return (value / rates.getValue(from) * rates.getValue(to)).takeIf { it.isFinite() }
}
private fun cost(t: Transaction) = t.splitTotal ?: t.amount
private fun purchase(t: Transaction) = !t.income && t.operationType == "expense" && t.reimbursementDebtId == null && t.category != "Цели" && cost(t).isFinite() && cost(t)>0
internal fun cashbackQuotes(rules: List<CashbackRule>, accounts: List<Account>, category: String, amount: Double, currency: String,
    used: Map<Long,Double>, now: Long, auto: Boolean, rates: Map<String,Double>, includeHidden:Boolean=false): List<CashbackQuote> {
    if (!amount.isFinite() || amount<=0) return emptyList()
    return rules.mapNotNull { r ->
        val a = accounts.singleOrNull { it.name == r.accountName && (includeHidden || !it.hidden) } ?: return@mapNotNull null
        if (now < r.validFrom || now > r.validUntil || (r.category != "Все покупки" && !r.category.equals(category,true)) || r.percent !in 0.000001..100.0) return@mapNotNull null
        val local = cashbackConvert(amount,currency,a.currency,auto,rates) ?: return@mapNotNull null
        val remaining = r.monthlyCap?.takeIf { it.isFinite() && it >= 0 }?.let { max(0.0,it-(used[r.id] ?: 0.0)) }
        val raw = local*r.percent/100
        val capped = min(raw,remaining ?: raw)
        val payout = cashbackConvert(round(capped*100)/100,a.currency,currency,auto,rates) ?: return@mapNotNull null
        CashbackQuote(r,payout,remaining)
    }.groupBy { it.rule.accountName }.mapNotNull { (_,list) -> list.maxByOrNull { it.amount } }.sortedByDescending { it.amount }
}
internal fun cashbackSummary(rules: List<CashbackRule>, accounts:List<Account>, tx:List<Transaction>, currency:String, auto:Boolean, rates:Map<String,Double>, now:Long): CashbackSummary {
    val used=mutableMapOf<Long,Double>(); var earned=0.0; var forecast=0.0; var missed=0.0
    tx.filter(::purchase).filter { it.timestamp >= cashbackMonth(now) && it.timestamp < cashbackNextMonth(now) }.sortedWith(compareBy<Transaction>{it.timestamp}.thenBy{it.id}).forEach { t ->
        val quotes=cashbackQuotes(rules, accounts, t.category,cost(t),t.currency,used,t.timestamp,auto,rates,true)
        val actual=quotes.find { it.rule.accountName==t.accountName }
        val localAmount=actual?.amount ?: 0.0
        val actualAccount=accounts.find { it.name==t.accountName }
        val localCredit=actualAccount?.let { cashbackConvert(localAmount,t.currency,it.currency,auto,rates) }
        val converted=cashbackConvert(localAmount,t.currency,currency,auto,rates) ?: 0.0
        if(t.timestamp<=now && t.balanceApplied) {
            earned+=converted
            missed+=cashbackConvert(max(0.0,(quotes.firstOrNull()?.amount ?: 0.0)-localAmount),t.currency,currency,auto,rates) ?: 0.0
        } else if(t.timestamp>now) forecast+=converted
        if (actual!=null && localCredit!=null && (t.balanceApplied || t.timestamp>now)) used[actual.rule.id]=(used[actual.rule.id]?:0.0)+localCredit
    }
    // Recommendations must subtract only earned purchases, not planned future transactions.
    val actualUsed=mutableMapOf<Long,Double>()
    tx.filter(::purchase).filter { it.balanceApplied && it.timestamp in cashbackMonth(now)..now }.sortedWith(compareBy<Transaction>{it.timestamp}.thenBy{it.id}).forEach { t ->
        val q=cashbackQuotes(rules,accounts,t.category,cost(t),t.currency,actualUsed,t.timestamp,auto,rates,true).find { it.rule.accountName==t.accountName } ?: return@forEach
        val a=accounts.find { it.name==t.accountName } ?: return@forEach
        val v=cashbackConvert(q.amount,t.currency,a.currency,auto,rates) ?: return@forEach
        actualUsed[q.rule.id]=(actualUsed[q.rule.id]?:0.0)+v
    }
    return CashbackSummary(earned,forecast,missed,actualUsed)
}
internal fun cashbackDate(text:String, end:Boolean=false): Long? = runCatching {
    val fmt=SimpleDateFormat("dd.MM.yyyy",Locale.ROOT).apply { isLenient=false }
    val t=fmt.parse(text.trim()) ?: return null
    if (fmt.format(t)!=text.trim()) return null
    Calendar.getInstance().apply { time=t; if(end){set(Calendar.HOUR_OF_DAY,23);set(Calendar.MINUTE,59);set(Calendar.SECOND,59);set(Calendar.MILLISECOND,999)} }.timeInMillis
}.getOrNull()
internal data class CashbackImport(val category:String, val percent:Double, val cap:Double?, val from:Long?, val until:Long?)
internal fun parseCashbackText(raw:String,categories:List<String>): List<CashbackImport> {
    val percent=Regex("""(?<![\d.,])(\d{1,2}(?:[.,]\d{1,2})?|100)\s*%""")
    val cap=Regex("""(?iu)(?:лимит|не более)\s*[:=]?\s*(\d[\d\s]*(?:[.,]\d{1,2})?)\s*(?:₽|руб\.?|RUB)""")
    val date=Regex("""\d{2}\.\d{2}\.\d{4}""")
    return raw.lines().mapNotNull { line ->
        val norm=line.lowercase(Locale.ROOT).replace('ё','е')
        val cats=(categories+"Все покупки").distinct().filter { norm.contains(it.lowercase(Locale.ROOT).replace('ё','е')) }
        val pct=percent.findAll(line).toList().singleOrNull()?.groupValues?.get(1)?.replace(',','.')?.toDoubleOrNull()?.takeIf{it>0 && it<=100} ?: return@mapNotNull null
        val cat=cats.singleOrNull() ?: return@mapNotNull null
        val c=cap.find(line)?.groupValues?.get(1)?.replace(Regex("""\s+"""),"")?.replace(',','.')?.toDoubleOrNull()
        val dates=date.findAll(line).map { it.value }.toList()
        CashbackImport(cat,pct,c,if(dates.size==2 && norm.contains("с ")) cashbackDate(dates[0]) else null,if(norm.contains("до ") && dates.isNotEmpty()) cashbackDate(dates.last(),true) else null)
    }.distinct()
}
internal fun merchantCategories(query:String, tx:List<Transaction>): List<String> {
    val q=query.trim().lowercase(Locale.ROOT)
    if(q.length<2) return emptyList()
    return tx.filter(::purchase).filter{it.balanceApplied && it.timestamp<=System.currentTimeMillis() && it.title.lowercase(Locale.ROOT).contains(q)}.groupingBy{it.category}.eachCount().entries.sortedByDescending{it.value}.map{it.key}
}
