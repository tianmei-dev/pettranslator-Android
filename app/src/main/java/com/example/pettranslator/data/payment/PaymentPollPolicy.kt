package com.example.pettranslator.data.payment

/**
 * Bounded order polling cadence.
 *
 * - PENDING_PAYMENT / PAID / UNKNOWN: every 2s for the first 60s, then every 10s.
 * - Consecutive failures back off 2 → 5 → 10 → 30s.
 * - FULFILLED / EXPIRED stop automatic polling.
 * - Sessions longer than [MAX_SESSION_MS] also stop (finite retries / duration).
 */
object PaymentPollPolicy {
    const val FAST_INTERVAL_MS = 2_000L
    const val FAST_WINDOW_MS = 60_000L
    const val SLOW_INTERVAL_MS = 10_000L
    const val MAX_SESSION_MS = 5 * 60_000L
    private val FAILURE_BACKOFF_MS = longArrayOf(2_000L, 5_000L, 10_000L, 30_000L)

    /** @return delay before the next automatic query, or null to stop automatic polling. */
    fun nextDelayMillis(
        status: PaymentOrderStatus,
        elapsedInSessionMillis: Long,
        consecutiveFailures: Int,
    ): Long? {
        if (status == PaymentOrderStatus.FULFILLED || status == PaymentOrderStatus.EXPIRED) return null
        if (elapsedInSessionMillis >= MAX_SESSION_MS) return null
        if (consecutiveFailures > 0) {
            return FAILURE_BACKOFF_MS[(consecutiveFailures - 1).coerceAtMost(FAILURE_BACKOFF_MS.lastIndex)]
        }
        return if (elapsedInSessionMillis < FAST_WINDOW_MS) FAST_INTERVAL_MS else SLOW_INTERVAL_MS
    }
}
