package com.example.vipfinance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class BankSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION || !BankReviewRepository.smsEnabled(context)) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return
        val sender = messages.first().originatingAddress.orEmpty()
        if (BankReview.smsBank(sender) == null || messages.any { it.originatingAddress != sender }) return
        val text = messages.joinToString("") { it.messageBody.orEmpty() }
        val timestamp = messages.minOf { it.timestampMillis }
        runCatching {
            BankReviewRepository.fromSms(sender, text, timestamp)?.let { BankReviewRepository.ingest(context, listOf(it)) }
        }
    }
}
