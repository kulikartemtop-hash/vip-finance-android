package com.example.vipfinance

/** The app currently models interest as a one-time percentage surcharge, not annual accrual. */
fun Debt.interestSurcharge(): Double =
    if (interest) amount.coerceAtLeast(0.0) * interestRate.coerceAtLeast(0.0) / 100.0 else 0.0

fun Debt.totalDue(): Double = (amount + interestSurcharge()).coerceAtLeast(0.0)

fun Debt.outstanding(): Double = (totalDue() - paid).coerceAtLeast(0.0)
