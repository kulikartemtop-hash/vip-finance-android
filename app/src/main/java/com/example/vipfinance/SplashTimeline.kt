package com.example.vipfinance

/** Wall-clock animation duration, not Android's animator duration multiplier. */
internal const val SPLASH_DURATION_MS = 15_000L

internal fun splashProgress(elapsedNanos: Long): Float {
    val durationNanos = SPLASH_DURATION_MS * 1_000_000L
    if (elapsedNanos >= durationNanos) return 1f
    return (elapsedNanos.coerceAtLeast(0L).toDouble() / durationNanos).toFloat().coerceAtMost(0.99999994f)
}
