package com.akauwal.intruderalert

import com.akauwal.intruderalert.security.PasswordRules
import com.akauwal.intruderalert.security.RecoveryKey
import org.junit.Assert.*
import org.junit.Test

class RecoveryAndRulesTest {
    @Test fun recoveryKeyFormat() {
        val k = RecoveryKey.generate()
        assertTrue(Regex("^[A-Z2-9]{4}(-[A-Z2-9]{4}){3}\$").matches(k))
        assertFalse(k.contains('O') || k.contains('I') || k.contains('0') || k.contains('1'))
    }
    @Test fun recoveryKeysAreUnique() {
        assertNotEquals(RecoveryKey.generate(), RecoveryKey.generate())
    }
    @Test fun normalizeIgnoresCaseDashesSpaces() {
        assertEquals("ABCD2345", RecoveryKey.normalize(" abcd-2345 "))
    }
    @Test fun passwordRules() {
        assertNotNull(PasswordRules.validate("abc"))
        assertNull(PasswordRules.validate("abcd"))
        assertNotNull(PasswordRules.validate("abcd", "abce"))
        assertNull(PasswordRules.validate("abcd", "abcd"))
        assertNotNull(PasswordRules.validate("x".repeat(65)))
    }
}
