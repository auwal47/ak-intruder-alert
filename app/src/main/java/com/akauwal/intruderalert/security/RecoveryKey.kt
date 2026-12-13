package com.akauwal.intruderalert.security

import java.security.SecureRandom

/** 16-character recovery key (~80 bits) shown once at setup. Format: XXXX-XXXX-XXXX-XXXX. */
object RecoveryKey {
    // No 0/O/1/I to avoid transcription mistakes.
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generate(rng: SecureRandom = SecureRandom()): String =
        (1..16).map { ALPHABET[rng.nextInt(ALPHABET.length)] }
            .joinToString("").chunked(4).joinToString("-")

    fun normalize(input: String): String = input.uppercase().filter { it.isLetterOrDigit() }
}
