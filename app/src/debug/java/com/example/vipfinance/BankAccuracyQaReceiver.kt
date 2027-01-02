package com.example.vipfinance

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Debug-only, developer-permission-protected deterministic bank fixture. */
class BankAccuracyQaReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.example.vipfinance.QA_BANK_ACCURACY") return
        val prefs = context.getSharedPreferences("bank_accuracy_qa", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val base = if (intent.getStringExtra("scenario") == "first") {
            (now - 240_000).also { prefs.edit().putLong("base", it).commit() }
        } else prefs.getLong("base", 0).takeIf { it > 0 } ?: error("Seed first scenario")
        val item = when (intent.getStringExtra("scenario")) {
            "first" -> BankReview.parse("Сбер", "Purchase card 4582 100 RUB at Market. Balance 900 RUB", base, "Push", "qa-first")
            "duplicate" -> BankReview.parse("Сбер", "Purchase card 4582 100 RUB at Market. Balance 800 RUB", base + 90_000, "Push", "qa-duplicate")
            "second" -> BankReviewRepository.fromSms("900", "Purchase card 4582 100 RUB at Market. Balance 800 RUB", base + 60_000)
            "third" -> BankReview.parse("Сбер", "Purchase card 4582 100 RUB at Other. Balance 650 RUB", now - 30_000, "Push", "qa-third")
            "newer" -> BankReview.parse("Сбер", "Card 4582. Balance 620 RUB", now, "Push", "qa-newest")
            else -> null
        }
        checkNotNull(item)
        BankReviewRepository.ingest(context, listOf(item))
    }
}
