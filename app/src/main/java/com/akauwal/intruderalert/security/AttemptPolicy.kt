package com.akauwal.intruderalert.security

/** Brute-force protection: first attempts are free, then growing lockouts (max 5 minutes). */
object AttemptPolicy {
    const val FREE_ATTEMPTS = 4
    private const val STEP_MS = 30_000L
    private const val MAX_MS = 300_000L

    fun lockoutMillis(consecutiveFailures: Int): Long =
        if (consecutiveFailures <= FREE_ATTEMPTS) 0L
        else minOf(STEP_MS * (consecutiveFailures - FREE_ATTEMPTS), MAX_MS)

    fun remainingMillis(consecutiveFailures: Int, lastFailureAt: Long, now: Long): Long =
        maxOf(0L, lastFailureAt + lockoutMillis(consecutiveFailures) - now)
}
