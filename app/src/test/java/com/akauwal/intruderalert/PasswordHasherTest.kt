package com.akauwal.intruderalert

import com.akauwal.intruderalert.security.PasswordHasher
import org.junit.Assert.*
import org.junit.Test

class PasswordHasherTest {
    // Low iteration count keeps unit tests fast; production uses DEFAULT_ITERATIONS.
    private val fast = 1_000

    @Test fun correctPasswordVerifies() {
        val h = PasswordHasher.create("Gold#1234", fast)
        assertTrue(PasswordHasher.verify("Gold#1234", h))
    }
    @Test fun wrongPasswordRejected() {
        val h = PasswordHasher.create("Gold#1234", fast)
        assertFalse(PasswordHasher.verify("gold#1234", h))
        assertFalse(PasswordHasher.verify("", h))
    }
    @Test fun saltIsRandomPerHash() {
        assertNotEquals(PasswordHasher.create("same", fast), PasswordHasher.create("same", fast))
    }
    @Test fun hashDoesNotContainPlaintext() {
        assertFalse(PasswordHasher.create("MySecret99", fast).contains("MySecret99"))
    }
    @Test fun malformedStoredValueIsRejectedNotCrashing() {
        assertFalse(PasswordHasher.verify("x", "garbage"))
        assertFalse(PasswordHasher.verify("x", "10:!!!:???"))
        assertFalse(PasswordHasher.verify("x", "abc:AAAA:AAAA"))
    }
    @Test fun defaultIterationsRoundTrip() {
        assertTrue(PasswordHasher.verify("pin1", PasswordHasher.create("pin1")))
    }
}
