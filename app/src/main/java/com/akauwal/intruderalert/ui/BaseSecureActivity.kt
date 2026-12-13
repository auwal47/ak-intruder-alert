package com.akauwal.intruderalert.ui

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import com.akauwal.intruderalert.security.Session

/** Any screen that extends this is only reachable after the correct password was entered. */
abstract class BaseSecureActivity : AppCompatActivity() {
    override fun onStart() {
        super.onStart()
        if (!Session.isUnlocked()) {
            startActivity(Intent(this, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
        }
    }
}
