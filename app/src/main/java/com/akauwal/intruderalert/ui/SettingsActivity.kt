package com.akauwal.intruderalert.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.data.RecordingStore
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivitySettingsBinding
import com.akauwal.intruderalert.security.PasswordRules
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class SettingsActivity : BaseSecureActivity() {
    private lateinit var b: ActivitySettingsBinding
    private lateinit var store: SecureStore

    private val cameraPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { updateCamera() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = SecureStore(this)
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)

        b.recordSwitch.isChecked = store.recordingEnabled
        b.recordSwitch.setOnCheckedChangeListener { _, on -> store.recordingEnabled = on }

        when (store.clipSeconds) { 5 -> b.clip5.isChecked = true; 15 -> b.clip15.isChecked = true; else -> b.clip10.isChecked = true }
        b.clipGroup.setOnCheckedChangeListener { _, id ->
            store.clipSeconds = when (id) { b.clip5.id -> 5; b.clip15.id -> 15; else -> 10 }
        }

        b.cameraButton.setOnClickListener {
            if (hasCamera()) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            } else cameraPermission.launch(Manifest.permission.CAMERA)
        }
        b.changePasswordButton.setOnClickListener { showChangePassword() }
        b.resetStatsButton.setOnClickListener {
            store.resetStats(); Toast.makeText(this, "Counter reset.", Toast.LENGTH_SHORT).show()
        }
        b.deleteAllButton.setOnClickListener {
            MaterialAlertDialogBuilder(this)
                .setTitle("Delete all recordings?").setMessage("This cannot be undone.")
                .setPositiveButton("Delete all") { _, _ ->
                    RecordingStore(this).deleteAll(); Toast.makeText(this, "Deleted.", Toast.LENGTH_SHORT).show()
                }.setNegativeButton("Cancel", null).show()
        }
    }

    override fun onResume() { super.onResume(); updateCamera() }

    private fun hasCamera() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    private fun updateCamera() {
        b.cameraStatus.text = if (hasCamera()) "Camera permission: granted" else "Camera permission: NOT granted — recording cannot work"
        b.cameraButton.text = if (hasCamera()) "Open system app settings" else "Grant camera permission"
    }

    private fun showChangePassword() {
        val pad = (20 * resources.displayMetrics.density).toInt()
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad / 2, pad, 0) }
        fun field(hint: String) = EditText(this).apply {
            this.hint = hint
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }.also { box.addView(it) }
        val current = field("Current password")
        val newPw = field("New password")
        val confirm = field("Confirm new password")

        val dialog = MaterialAlertDialogBuilder(this).setTitle("Change password").setView(box)
            .setPositiveButton("Change", null).setNegativeButton("Cancel", null).create()
        dialog.setOnShowListener {
            dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                val err = when {
                    !store.verifyPassword(current.text.toString()) -> "Current password is incorrect."
                    else -> PasswordRules.validate(newPw.text.toString(), confirm.text.toString())
                }
                if (err != null) { Toast.makeText(this, err, Toast.LENGTH_SHORT).show(); return@setOnClickListener }
                store.setPassword(newPw.text.toString())
                Toast.makeText(this, "Password changed.", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
            }
        }
        dialog.show()
    }
}
