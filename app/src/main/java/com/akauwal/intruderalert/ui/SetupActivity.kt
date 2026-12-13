package com.akauwal.intruderalert.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivitySetupBinding
import com.akauwal.intruderalert.security.PasswordRules
import com.akauwal.intruderalert.security.RecoveryKey
import com.akauwal.intruderalert.security.Session
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** First-run password creation. */
class SetupActivity : AppCompatActivity() {
    private lateinit var b: ActivitySetupBinding
    private lateinit var store: SecureStore

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        Session.unlock()
        startActivity(Intent(this, DashboardActivity::class.java))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiUtil.secureWindow(this)
        store = SecureStore(this)
        if (store.hasPassword()) { finish(); return }
        b = ActivitySetupBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.saveButton.setOnClickListener { save() }
    }

    private fun save() {
        val pw = b.passInput.text.toString()
        val err = PasswordRules.validate(pw, b.confirmInput.text.toString())
        if (err != null) {
            b.errorText.visibility = View.VISIBLE; b.errorText.text = err; return
        }
        store.setPassword(pw)
        val key = RecoveryKey.generate()
        store.setRecoveryKey(key)
        UiUtil.showRecoveryKey(this, key) { askCamera() }
    }

    private fun askCamera() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Camera access")
            .setMessage("To record a short video of someone who enters a wrong password, the app needs camera access. Recording happens only while the lock screen is open, with a visible REC indicator, and videos never leave your phone.\n\nYou can skip this and still use the password lock.")
            .setCancelable(false)
            .setPositiveButton("Allow") { _, _ -> cameraPermission.launch(Manifest.permission.CAMERA) }
            .setNegativeButton("Not now") { _, _ ->
                Session.unlock()
                startActivity(Intent(this, DashboardActivity::class.java)); finish()
            }.show()
    }
}
