package com.example.vipfinance

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class BalanceWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { update(context, manager, it) }
    }

    companion object {
        const val EXTRA_QUICK_ACTION = "vip_quick_action"

        fun updateAll(context: Context) {
            CashbackWidget.updateAll(context)
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, BalanceWidget::class.java))
                ids.forEach { update(context, manager, it) }
            }
        }

        fun update(context: Context, manager: AppWidgetManager, id: Int) {
            val store = FinanceStore(context)
            val accounts = store.loadAccounts().filter { !it.hidden }
            val currency = store.loadCurrency()
            val auto = store.loadAutoConversion()
            val rates = store.loadRates()
            val hide = store.loadHideBalances()

            val total = accounts.sumOf { conv(it.balance, it.currency, currency, auto, rates) }
            val balanceText = if (hide) "••••••" else money(total, currency)
            val subtitleText = "${accounts.size} активных счетов • Общий капитал"

            val views = RemoteViews(context.packageName, R.layout.widget_balance)
            views.setTextViewText(R.id.widget_title, "VIP FINANCE • PRIVATE")
            views.setTextViewText(R.id.widget_balance, balanceText)
            views.setTextViewText(R.id.widget_subtitle, subtitleText)

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context, 1001, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val addIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_ACTION, "expense")
            }
            val addPending = PendingIntent.getActivity(
                context, 1002, addIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_btn, addPending)

            manager.updateAppWidget(id, views)
        }
    }
}
