package com.example.vipfinance

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlin.math.abs

/** Visual consumption state only; it never changes the underlying budget or the ledger. */
internal enum class BudgetLevel {
    NORMAL, CAUTION, URGENT, EXHAUSTED, EXCEEDED, INVALID
}

internal data class BudgetUsage(
    val level: BudgetLevel,
    val statusLabel: String,
    val percentLabel: String,
    val progress: Float
) {
    val valid: Boolean get() = level != BudgetLevel.INVALID

    companion object {
        fun invalid(reason: String) = BudgetUsage(BudgetLevel.INVALID, reason, "—", 0f)
    }
}

/**
 * Thresholds are based on the unrounded fraction. The tiny ULP tolerance avoids treating
 * sums such as 0.1+0.2 as an exceeded limit instead of precisely exhausted.
 * Display rounds DOWN to one decimal so 99.99% never becomes a misleading "100%".
 */
internal fun budgetUsage(spent: Double, limit: Double): BudgetUsage {
    if (!limit.isFinite() || limit <= 0.0) return BudgetUsage.invalid("Лимит не задан или некорректен")
    if (!spent.isFinite() || spent < 0.0) return BudgetUsage.invalid("Нет данных для оценки")

    val ratio = spent / limit
    val snapped = listOf(.75, .90, 1.0).firstOrNull { threshold ->
        abs(ratio - threshold) <= 4 * Math.ulp(threshold)
    }
    val actual = snapped ?: ratio
    val level = when {
        actual > 1.0 -> BudgetLevel.EXCEEDED
        actual == 1.0 -> BudgetLevel.EXHAUSTED
        actual >= .90 -> BudgetLevel.URGENT
        actual >= .75 -> BudgetLevel.CAUTION
        else -> BudgetLevel.NORMAL
    }
    val label = when (level) {
        BudgetLevel.NORMAL -> "В норме"
        BudgetLevel.CAUTION -> "Приближается к лимиту"
        BudgetLevel.URGENT -> "Почти исчерпан"
        BudgetLevel.EXHAUSTED -> "Лимит исчерпан"
        BudgetLevel.EXCEEDED -> "Лимит превышен"
        BudgetLevel.INVALID -> error("Invalid values return earlier")
    }
    // Avoid Int/Long saturation and Double overflow when an old import has an extremely small
    // valid limit. A full bar means >=100%, while the text keeps the true usage above 100%.
    val hundred = BigDecimal("100")
    val percent = (if (snapped != null) BigDecimal.valueOf(snapped).multiply(hundred)
        else BigDecimal.valueOf(spent).multiply(hundred)
            .divide(BigDecimal.valueOf(limit), 1, RoundingMode.DOWN)).stripTrailingZeros()
    val percentText = if (level == BudgetLevel.EXCEEDED && percent.compareTo(hundred) <= 0) ">100%"
        else if (percent.precision() - percent.scale() > 12) {
            // Impractically large values still communicate a non-overflowing lower bound.
            "≥" + percent.round(MathContext(5, RoundingMode.DOWN)).toEngineeringString().replace('.', ',') + "%"
        } else percent.toPlainString().replace('.', ',') + "%"
    return BudgetUsage(level, label, percentText, actual.coerceIn(0.0, 1.0).toFloat())
}
