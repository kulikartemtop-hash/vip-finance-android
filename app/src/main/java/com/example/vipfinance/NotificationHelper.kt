package com.example.vipfinance

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object NotificationHelper {
    private const val CHANNEL_ID = "vip_finance_reminders"
    private const val CHANNEL_NAME = "VIP Finance — Платежи и напоминания"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Уведомления о платежах, подписках и лимитах VIP Finance"
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun hasPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    fun showNotification(context: Context, id: Int, title: String, body: String) {
        if (!hasPermission(context)) return
        ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, id, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.vip_finance_icon)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(id, notification)
    }

    fun scheduleReminder(context: Context, reminder: Reminder) {
        val store = FinanceStore(context)
        if (!store.loadNotificationsEnabled() || reminder.done) {
            cancelReminder(context, reminder.id)
            return
        }
        val parsed = runCatching {
            SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).apply { isLenient = false }.parse(reminder.date)
        }.getOrNull() ?: return

        val cal = Calendar.getInstance().apply {
            time = parsed
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val triggerAt = cal.timeInMillis
        if (triggerAt <= System.currentTimeMillis()) return

        ensureChannel(context)
        val reqCode = (reminder.id % Int.MAX_VALUE).toInt()
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            putExtra("title", "⏰ ${reminder.title}")
            putExtra(
                "body",
                if (reminder.amount > 0.0) "Запланированный платёж на ${money(reminder.amount, store.loadCurrency())} (${reminder.date})"
                else "Напоминание VIP Finance на ${reminder.date}"
            )
            putExtra("notif_id", reqCode)
        }
        val pending = PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    fun cancelReminder(context: Context, reminderId: Long) {
        val reqCode = (reminderId % Int.MAX_VALUE).toInt()
        val intent = Intent(context, ReminderReceiver::class.java)
        val pending = PendingIntent.getBroadcast(
            context, reqCode, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        ) ?: return
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending)
    }

    fun rescheduleAll(context: Context, reminders: List<Reminder>) {
        reminders.forEach { scheduleReminder(context, it) }
    }
}
