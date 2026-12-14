package com.example.vipfinance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import java.util.Locale
import java.security.MessageDigest

class BankSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if(intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val messages=Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val text=messages.joinToString(" "){it.messageBody.orEmpty()}
        val lower=text.lowercase(Locale.getDefault())
        val prefs=context.getSharedPreferences("vip_finance",Context.MODE_PRIVATE)
        if(!prefs.getBoolean("sms_import_enabled",false)) return
        val bankWords=listOf("банк","оплата","покупка","списание","зачисление","card","payment","purchase","debit","credit")
        if(bankWords.none{lower.contains(it)}) return
        val amountMatches=Regex("""(?i)(\d[\d ]*(?:[.,]\d{1,2})?)\s*(?:₽|руб(?:лей|ля)?|rub|р\.)""").findAll(text).toList()
        if(amountMatches.size!=1) return
        val amount=amountMatches.single().groupValues[1].replace(" ","").replace(',','.').toDoubleOrNull()?.takeIf{it>0} ?: return
        if(lower.contains("баланс") && !lower.contains("покуп") && !lower.contains("спис") && !lower.contains("зачис") && !lower.contains("пополн")) return
        val income=lower.contains("зачис")||lower.contains("credit")||lower.contains("пополн")
        val expense=lower.contains("оплат")||lower.contains("покуп")||lower.contains("спис")||lower.contains("debit")||lower.contains("purchase")||lower.contains("payment")
        if(income==expense) return
        val store=FinanceStore(context)
        val accounts=store.loadAccounts()
        val visible=accounts.filter{!it.hidden}
        val lastFour=Regex("""(?:\*{2,}|x{2,})(\d{4})""",RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)
        val account=if(lastFour!=null) visible.singleOrNull{it.name.endsWith(lastFour)} else visible.singleOrNull()
        account ?: return
        val digest=MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString(""){"%02x".format(it)}
        val seen=prefs.getStringSet("sms_seen",emptySet()).orEmpty()
        if(digest in seen) return
        val tx=store.loadTransactions().toMutableList()
        val id=System.currentTimeMillis().let{candidate->if(tx.none{it.id==candidate})candidate else (tx.maxOfOrNull{it.id}?:candidate)+1}
        tx.add(Transaction(id=id,title="Банковское SMS",amount=amount,income=income,accountName=account.name,category=store.resolveCategoryWithRules(text, income, store.loadCategories()) ?: if(income)"Доход" else "Импорт SMS",timestamp=System.currentTimeMillis(),currency=account.currency,note=text.take(160),balanceApplied=true))
        store.saveTransactions(tx)
        val updated=accounts.map{if(it.name==account.name)it.copy(balance=it.balance+if(income)amount else -amount)else it}
        store.saveAccounts(updated)
        prefs.edit().putStringSet("sms_seen",(seen+digest).toList().takeLast(500).toSet()).apply()
    }
}
