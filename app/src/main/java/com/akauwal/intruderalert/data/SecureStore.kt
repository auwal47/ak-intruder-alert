package com.akauwal.intruderalert.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.akauwal.intruderalert.security.PasswordHasher
import com.akauwal.intruderalert.security.RecoveryKey

/** Encrypted (AES-256, Android Keystore) storage for the password hash and security counters. */
class SecureStore(context: Context) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context.applicationContext,
        "ak_secure_prefs",
        MasterKey.Builder(context.applicationContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun hasPassword() = prefs.contains(K_PASS)
    fun setPassword(password: String) { prefs.edit().putString(K_PASS, PasswordHasher.create(password)).commit() }
    fun verifyPassword(password: String): Boolean =
        prefs.getString(K_PASS, null)?.let { PasswordHasher.verify(password, it) } ?: false

    fun setRecoveryKey(key: String) {
        prefs.edit().putString(K_RECOVERY, PasswordHasher.create(RecoveryKey.normalize(key))).commit()
    }
    fun verifyRecoveryKey(key: String): Boolean =
        prefs.getString(K_RECOVERY, null)?.let { PasswordHasher.verify(RecoveryKey.normalize(key), it) } ?: false

    var totalFailed: Int
        get() = prefs.getInt(K_TOTAL, 0)
        private set(v) { prefs.edit().putInt(K_TOTAL, v).commit() }
    var consecutiveFailed: Int
        get() = prefs.getInt(K_CONSEC, 0)
        private set(v) { prefs.edit().putInt(K_CONSEC, v).commit() }
    var lastFailedAt: Long
        get() = prefs.getLong(K_LAST, 0L)
        private set(v) { prefs.edit().putLong(K_LAST, v).commit() }

    var recordingEnabled: Boolean
        get() = prefs.getBoolean(K_REC_ON, true)
        set(v) { prefs.edit().putBoolean(K_REC_ON, v).apply() }
    var clipSeconds: Int
        get() = prefs.getInt(K_CLIP, 10)
        set(v) { prefs.edit().putInt(K_CLIP, v).apply() }

    fun registerFailure(now: Long) {
        consecutiveFailed += 1
        totalFailed += 1
        lastFailedAt = now
    }
    fun registerSuccess() { consecutiveFailed = 0 }
    fun resetStats() { totalFailed = 0; consecutiveFailed = 0; lastFailedAt = 0L }

    private companion object {
        const val K_PASS = "pw"; const val K_RECOVERY = "rk"
        const val K_TOTAL = "fail_total"; const val K_CONSEC = "fail_consec"; const val K_LAST = "fail_last"
        const val K_REC_ON = "rec_on"; const val K_CLIP = "clip_s"
    }
}
