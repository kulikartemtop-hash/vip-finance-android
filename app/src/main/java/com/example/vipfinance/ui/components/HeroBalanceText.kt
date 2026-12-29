package com.example.vipfinance.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import com.example.vipfinance.money

/**
 * OEM serif fonts can lack characters such as U+20BD (ruble). Keep the
 * entire amount in the system font by default and apply Serif only to the
 * numeric suffix. The currency and minus sign use the same font as the
 * other balance cards. This preserves the luxury treatment of the digits.
 */
internal fun heroBalanceText(
    balance: Double, currency: String, hidden: Boolean, serifDigits: Boolean
): AnnotatedString {
    if (hidden) return AnnotatedString("••••••")
    val formatted = money(balance, currency)
    val digitStart = formatted.indexOfFirst { it.isDigit() }
    return buildAnnotatedString {
        append(formatted)
        if (serifDigits && digitStart >= 0) {
            addStyle(SpanStyle(fontFamily = FontFamily.Serif), digitStart, formatted.length)
        }
    }
}
