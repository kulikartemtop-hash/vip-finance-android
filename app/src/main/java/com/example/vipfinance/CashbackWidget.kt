package com.example.vipfinance
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class CashbackWidget: AppWidgetProvider() {
    override fun onUpdate(context: Context, manager:AppWidgetManager, ids:IntArray) { ids.forEach { render(context,manager,it) } }
    companion object {
        private fun prefs(c:Context)=c.getSharedPreferences("cashback_widget_private",Context.MODE_PRIVATE)
        fun configure(c:Context,category:String,amount:Double,enabled:Boolean) {
            prefs(c).edit().putString("category",category).putString("amount",amount.toString()).putBoolean("enabled",enabled).apply()
            updateAll(c)
        }
        fun updateAll(c:Context) { runCatching {
            val m=AppWidgetManager.getInstance(c)
            m.getAppWidgetIds(ComponentName(c,CashbackWidget::class.java)).forEach{render(c,m,it)}
        } }
        private fun render(c:Context,m:AppWidgetManager,id:Int) {
            val s=FinanceStore(c)
            val p=prefs(c)
            val category=p.getString("category","").orEmpty()
            val amount=p.getString("amount","")?.toDoubleOrNull()?:0.0
            val show=p.getBoolean("enabled",false)&&!s.loadHideBalances()&&s.loadPin().isBlank()&&!s.loadBiometricEnabled()
            val result=if(show) runCatching {
                val now=System.currentTimeMillis();val rules=s.loadCashbackRules();val accounts=s.loadAccounts();val tx=s.loadTransactions();val cur=s.loadCurrency();val auto=s.loadAutoConversion();val rates=s.loadRates()
                val earned=cashbackSummary(rules,accounts,tx,cur,auto,rates,now)
                cashbackQuotes(rules,accounts,category,amount,cur,earned.byRule,now,auto,rates).firstOrNull{it.amount>0}?.let { it.rule.accountName to money(it.amount,cur) }
            }.getOrNull() else null
            val views=RemoteViews(c.packageName,R.layout.widget_cashback)
            val accent=when(s.loadStyle()){"royal_sapphire" -> 0xFF92C7FF.toInt(); "titanium_carbon" -> 0xFFC0C8D1.toInt(); else -> 0xFFD9B86C.toInt()}
            views.setTextColor(R.id.cashback_widget_title,accent)
            views.setTextViewText(R.id.cashback_widget_name,result?.first ?: "Открыть советник")
            views.setTextViewText(R.id.cashback_widget_detail, result?.let{"$category • возврат ${it.second}"} ?: "Настройте показ в приложении")
            val intent=Intent(c,MainActivity::class.java).apply{flags=Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP;putExtra(BalanceWidget.EXTRA_QUICK_ACTION,"cashback")}
            views.setOnClickPendingIntent(R.id.cashback_widget_root,PendingIntent.getActivity(c,1088,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            m.updateAppWidget(id,views)
        }
    }
}
