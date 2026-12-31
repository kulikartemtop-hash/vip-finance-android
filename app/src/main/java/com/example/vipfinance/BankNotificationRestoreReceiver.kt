package com.example.vipfinance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Package replacement keeps the user's existing permission; ask Android to restore the listener. */
class BankNotificationRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            BankNotificationListener.ensureConnected(context)
        }
    }
}
