package com.example.vipfinance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/** QA only: ask Android to unbind the live listener while the user's grant stays intact. */
class PushRecoveryQaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.example.vipfinance.QA_UNBIND_PUSH") return
        val field = BankNotificationListener::class.java.getDeclaredField("connected")
        field.isAccessible = true
        val listener = field.get(null) as? BankNotificationListener ?: error("No live listener for QA")
        Log.i("VipBankPush", "QA listener unbind requested")
        listener.requestUnbind()
    }
}
