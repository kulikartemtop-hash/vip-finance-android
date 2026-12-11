package com.example.vipfinance

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

class BalanceWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }
    companion object {
        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val prefs=context.getSharedPreferences("vip_finance",Context.MODE_PRIVATE)
            val raw=prefs.getString("accounts","[]") ?: "[]"
            val currency=prefs.getString("currency","RUB") ?: "RUB"
            var total=0.0
            val accountCurrencies=mutableSetOf<String>()
            val auto=prefs.getBoolean("auto_conversion",true)
            val rates=runCatching{JSONObject(prefs.getString("rates","{}") ?: "{}").let{obj->buildMap{obj.keys().forEach{key->put(key,obj.optDouble(key))}}}}.getOrDefault(emptyMap())
            var missingRate=false
            runCatching{
                val a=JSONArray(raw)
                for(i in 0 until a.length()){
                    val o=a.getJSONObject(i)
                    if(!o.optBoolean("hidden")) {
                        val from=o.optString("currency","RUB")
                        accountCurrencies+=from
                        val value=o.optDouble("balance")
                        if(auto && from!=currency) {
                            val rate=rates[from]
                            if(rate==null || rate<=0.0 || (currency!="RUB" && rates[currency]?.let{it>0.0}!=true)) missingRate=true
                            else total+=value/rate*(if(currency=="RUB")1.0 else rates[currency]!!)
                        } else total+=value
                    }
                }
            }
            if(!auto && accountCurrencies.size>1) missingRate=true
            val symbol=when(currency){"RUB"->"₽";"GBP"->"£";"EUR"->"€";"USD"->"$";"CNY","JPY"->"¥";else->currency}
            val views=RemoteViews(context.packageName,R.layout.widget_balance)
            views.setTextViewText(R.id.widget_title,"VIP Finance")
            views.setTextViewText(R.id.widget_balance,if(missingRate)if(auto)"Нет курса валют" else "Разные валюты" else symbol+"%.2f".format(Locale.getDefault(),total))
            manager.updateAppWidget(id,views)
        }
    }
}
