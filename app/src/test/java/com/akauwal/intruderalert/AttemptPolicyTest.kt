package com.akauwal.intruderalert

import com.akauwal.intruderalert.security.AttemptPolicy
import org.junit.Assert.assertEquals
import org.junit.Test

class AttemptPolicyTest {
    @Test fun firstFourAttemptsAreNotLocked() {
        for (n in 0..4) assertEquals(0L, AttemptPolicy.lockoutMillis(n))
    }
    @Test fun lockoutGrowsThenCaps() {
        assertEquals(30_000L, AttemptPolicy.lockoutMillis(5))
        assertEquals(60_000L, AttemptPolicy.lockoutMillis(6))
        assertEquals(300_000L, AttemptPolicy.lockoutMillis(14))
        assertEquals(300_000L, AttemptPolicy.lockoutMillis(500))
    }
    @Test fun remainingTimeCountsDown() {
        assertEquals(30_000L, AttemptPolicy.remainingMillis(5, 1_000, 1_000))
        assertEquals(10_000L, AttemptPolicy.remainingMillis(5, 1_000, 21_000))
        assertEquals(0L, AttemptPolicy.remainingMillis(5, 1_000, 31_000))
        assertEquals(0L, AttemptPolicy.remainingMillis(5, 1_000, 99_000))
    }
}
