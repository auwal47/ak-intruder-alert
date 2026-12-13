package com.akauwal.intruderalert.security

import android.os.SystemClock

/** In-memory unlock state. Auto-locks if the app stays in the background longer than GRACE_MS. */
object Session {
    const val GRACE_MS = 30_000L
    @Volatile private var unlocked = false
    @Volatile private var backgroundedAt = 0L

    fun unlock() { unlocked = true; backgroundedAt = 0L }
    fun lock() { unlocked = false }

    fun isUnlocked(): Boolean { evaluate(); return unlocked }
    fun onBackgrounded() { backgroundedAt = SystemClock.elapsedRealtime() }
    fun onForegrounded() { evaluate(); backgroundedAt = 0L }

    private fun evaluate() {
        val t = backgroundedAt
        if (unlocked && t != 0L && SystemClock.elapsedRealtime() - t > GRACE_MS) unlocked = false
    }
}
