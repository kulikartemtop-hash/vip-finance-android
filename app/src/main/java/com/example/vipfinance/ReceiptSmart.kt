package com.example.vipfinance

import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

internal data class ReceiptItem(val name:String, val quantity:Double, val unitPrice:Double, val lineTotal:Double, val category:String, val unit:String = "шт")
internal data class SavedReceipt(val id:Long,val merchant:String,val timestamp:Long,val currency:String,val total:Double,val items:List<ReceiptItem>,val transactionId:Long? = null,val fiscalKey:String = "")
internal data class FiscalReceipt(val timestamp:Long,val total:Double,val key:String)
internal fun receiptDate(text:String):Long? = runCatching {
    val f=SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.ROOT).apply { isLenient=false }
    f.parse(text)?.time?.takeIf { f.format(Date(it)) == text }
}.getOrNull()
internal fun receiptDateString(time:Long)=SimpleDateFormat("dd.MM.yyyy HH:mm",Locale.ROOT).format(Date(time))
internal fun receiptNumber(text:String):Double? = text.trim().replace(" ","").replace(',','.').toDoubleOrNull()?.takeIf{it.isFinite() && it>0 && it<=1e12}
internal fun parseFiscalReceipt(raw:String):FiscalReceipt? = runCatching {
    val parts=raw.trim().split('&').map { it.split('=',limit=2) }
    require(parts.all { it.size==2 } && parts.map{it[0]}.distinct().size==parts.size)
    val map=parts.associate{it[0] to it[1]}
    require(map["n"]=="1")
    val time=map.getValue("t")
    val f=SimpleDateFormat(if(time.length==13) "yyyyMMdd'T'HHmm" else "yyyyMMdd'T'HHmmss",Locale.ROOT).apply{isLenient=false}
    val at=f.parse(time)!!.time
    require(f.format(Date(at))==time)
    val total=receiptNumber(map.getValue("s"))!!
    val ids=listOf("fn","i","fp").map{ map.getValue(it).also{v-> require(v.matches(Regex("[0-9]{1,20}"))) }}
    FiscalReceipt(at,total,ids.joinToString(":"))
}.getOrNull()

// Conservative item recognition: only explicit quantity × unit price + total, or
// named line with exact money amount. Totals, tax and fiscal metadata are excluded.
internal fun parseReceiptItems(text:String,categories:List<Category>):List<ReceiptItem> {
    val explicit=Regex("""^(.+?)\s+(\d+(?:[.,]\d+)?)\s*(кг|г|л|шт|мл)?\s*[xх×*]\s*(\d+[.,]\d{2})\s+[=]?\s*(\d+[.,]\d{2})\s*(?:₽|руб\.?)?$""",RegexOption.IGNORE_CASE)
    val single=Regex("""^(.+?)\s+(\d+[.,]\d{2})\s*(?:₽|руб\.?)?$""",RegexOption.IGNORE_CASE)
    val ignored=Regex("""^(итог|итого|всего|сумма|оплат|безнал|налич|сдача|ндс|налог|касс|фи[сc]к|фн\b|фд\b|фп\b|инн\b|скид|дата|время|чек|приход|продавец|адрес|телефон|смена|номер|qr\b)""", RegexOption.IGNORE_CASE)
    fun category(name:String):String {
        val n=name.lowercase(Locale.ROOT)
        val hints=when {
            listOf("молок","хлеб","сыр","яйц","мяс","яблок","овощ","банан","круп","масло","кефир","чай").any{n.contains(it)} -> listOf("продукты","еда")
            listOf("шампун","мыло","порошок","салфет").any{n.contains(it)} -> listOf("быт","гигиен","покупки")
            else -> emptyList()
        }
        return categories.firstOrNull{ c -> c.kind=="expense" && hints.any{ c.name.lowercase(Locale.ROOT).contains(it) }}?.name ?: "Без категории"
    }
    return text.lineSequence().mapNotNull{ raw ->
        val l=raw.trim()
        if(ignored.containsMatchIn(l)||l.length<4) return@mapNotNull null
        explicit.matchEntire(l)?.let { m ->
            val name=m.groupValues[1].trim(); val q=receiptNumber(m.groupValues[2]); val p=receiptNumber(m.groupValues[4]);val total=receiptNumber(m.groupValues[5])
            if(q!=null&&p!=null&&total!=null&&abs(q*p-total)<=0.02&&name.any{it.isLetter()})
                return@mapNotNull ReceiptItem(name,q,p,total,category(name),m.groupValues[3].ifBlank{"шт"})
        }
        if (Regex("[xх×*]\\s*\\d",RegexOption.IGNORE_CASE).containsMatchIn(l)) return@mapNotNull null
        single.matchEntire(l)?.let{m->
            val name=m.groupValues[1].trim();val p=receiptNumber(m.groupValues[2])
            if(name.any{it.isLetter()}&&p!=null) ReceiptItem(name,1.0,p,p,category(name)) else null
        }
    }.take(200).toList()
}

internal fun receiptMatches(receipt:SavedReceipt,account:Account?,tx:List<Transaction>,saved:List<SavedReceipt>):List<Transaction> {
    val date=receiptDateString(receipt.timestamp).take(10)
    val linked=saved.mapNotNull{it.transactionId}.toSet()
    return tx.filter{t-> !t.income && t.operationType=="expense" && t.balanceApplied && t.timestamp<=System.currentTimeMillis() &&
        t.currency==receipt.currency && (account==null || t.accountName==account.name) &&
        abs((t.splitTotal ?: t.amount)-receipt.total)<0.005 &&
        receiptDateString(t.timestamp).take(10)==date && t.id !in linked }
}
internal fun receiptValid(receipt:SavedReceipt):Boolean = receipt.merchant.isNotBlank() && receipt.timestamp>0 && receipt.timestamp<=System.currentTimeMillis() &&
    receipt.total.isFinite() && receipt.total>0 && receipt.total<=1e12 && receipt.items.size<=200 &&
    receipt.items.all{it.name.isNotBlank() && it.quantity.isFinite() && it.quantity>0 && it.unitPrice.isFinite() && it.unitPrice>0 &&
        it.lineTotal.isFinite() && it.lineTotal>0 && it.unit.isNotBlank() && abs(it.quantity*it.unitPrice-it.lineTotal)<0.02}
internal fun receiptJson(r:SavedReceipt)=JSONObject().apply{
    put("id",r.id);put("merchant",r.merchant);put("timestamp",r.timestamp);put("currency",r.currency);put("total",r.total)
    if(r.transactionId!=null)put("transactionId",r.transactionId)
    put("fiscalKey",r.fiscalKey)
    put("items",JSONArray().apply{r.items.forEach{x-> put(JSONObject().apply{
        put("name",x.name);put("quantity",x.quantity);put("unitPrice",x.unitPrice);put("lineTotal",x.lineTotal);put("category",x.category);put("unit",x.unit)
    })}})
}
internal fun receiptFromJson(o:JSONObject)=SavedReceipt(o.getLong("id"),o.getString("merchant"),o.getLong("timestamp"),o.optString("currency","RUB"),o.getDouble("total"),
    (o.optJSONArray("items")?:JSONArray()).let{a->(0 until a.length()).map{i->a.getJSONObject(i).let{x->ReceiptItem(x.getString("name"),x.getDouble("quantity"),x.getDouble("unitPrice"),x.getDouble("lineTotal"),x.optString("category","Без категории"),x.optString("unit","шт"))}}},
    if(o.has("transactionId")&&!o.isNull("transactionId"))o.getLong("transactionId")else null,o.optString("fiscalKey",""))
