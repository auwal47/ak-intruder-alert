package com.akauwal.intruderalert.security

object PasswordRules {
    const val MIN_LENGTH = 4
    const val MAX_LENGTH = 64

    /** Returns an error message, or null if the password is acceptable. */
    fun validate(password: String, confirm: String? = null): String? = when {
        password.length < MIN_LENGTH -> "Use at least $MIN_LENGTH characters."
        password.length > MAX_LENGTH -> "Use at most $MAX_LENGTH characters."
        confirm != null && password != confirm -> "Passwords do not match."
        else -> null
    }
}
