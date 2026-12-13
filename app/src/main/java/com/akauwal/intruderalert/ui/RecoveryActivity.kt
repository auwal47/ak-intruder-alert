package com.akauwal.intruderalert.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivitySetupBinding
import com.akauwal.intruderalert.security.PasswordRules
import com.akauwal.intruderalert.security.RecoveryKey

/** Forgot-password flow: recovery key -> new password -> new recovery key. */
class RecoveryActivity : AppCompatActivity() {
    private lateinit var b: ActivitySetupBinding
    private lateinit var store: SecureStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiUtil.secureWindow(this)
        store = SecureStore(this)
        b = ActivitySetupBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.title.text = "Reset password"
        b.subtitle.text = "Enter the recovery key you saved during setup."
        b.keyLayout.visibility = View.VISIBLE
        b.saveButton.text = "RESET PASSWORD"
        b.saveButton.setOnClickListener { reset() }
    }

    private fun reset() {
        val err = PasswordRules.validate(b.passInput.text.toString(), b.confirmInput.text.toString())
        if (err != null) { show(err); return }
        if (!store.verifyRecoveryKey(b.keyInput.text.toString())) { show("Recovery key is incorrect."); return }
        store.setPassword(b.passInput.text.toString())
        store.registerSuccess() // clears the lockout
        val newKey = RecoveryKey.generate()
        store.setRecoveryKey(newKey)
        UiUtil.showRecoveryKey(this, newKey) {
            startActivity(Intent(this, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
        }
    }

    private fun show(msg: String) { b.errorText.visibility = View.VISIBLE; b.errorText.text = msg }
}
