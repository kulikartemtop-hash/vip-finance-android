package com.example.vipfinance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("title") ?: "Напоминание VIP Finance"
        val body = intent.getStringExtra("body") ?: "Проверьте запланированный платёж"
        val id = intent.getIntExtra("notif_id", (System.currentTimeMillis() % 100000).toInt())
        NotificationHelper.showNotification(context, id, title, body)
    }
}
