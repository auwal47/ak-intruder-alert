package com.akauwal.intruderalert.ui

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.inputmethod.EditorInfo
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.akauwal.intruderalert.camera.IntruderRecorder
import com.akauwal.intruderalert.data.RecordingStore
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivityLockBinding
import com.akauwal.intruderalert.security.AttemptPolicy
import com.akauwal.intruderalert.security.Session
import java.io.File

class LockActivity : AppCompatActivity() {

    private lateinit var b: ActivityLockBinding
    private lateinit var store: SecureStore
    private lateinit var recorder: IntruderRecorder
    private val handler = Handler(Looper.getMainLooper())
    private var verificationRunning = false

    private val permission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            updateCameraNote()
        }

    private val countdown = object : Runnable {
        override fun run() {
            if (verificationRunning) {
                handler.postDelayed(this, 500)
                return
            }

            val left = AttemptPolicy.remainingMillis(
                store.consecutiveFailed,
                store.lastFailedAt,
                System.currentTimeMillis()
            )

            if (left > 0) {
                b.unlockButton.isEnabled = false
                b.unlockButton.text =
                    "LOCKED — try again in ${(left + 999) / 1000}s"
                handler.postDelayed(this, 500)
            } else {
                b.unlockButton.isEnabled = true
                b.unlockButton.text = "UNLOCK"
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        store = SecureStore(this)

        if (!store.hasPassword()) {
            startActivity(Intent(this, SetupActivity::class.java))
            finish()
            return
        }

        UiUtil.secureWindow(this)
        b = ActivityLockBinding.inflate(layoutInflater)
        setContentView(b.root)

        recorder = IntruderRecorder(this, RecordingStore(this))

        b.unlockProgress.visibility = View.GONE

        b.unlockButton.setOnClickListener { attemptUnlock() }

        b.passwordInput.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_DONE) {
                attemptUnlock()
                true
            } else {
                false
            }
        }

        b.forgotLink.setOnClickListener {
            startActivity(Intent(this, RecoveryActivity::class.java))
        }

        b.aboutLink.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        b.cameraNote.setOnClickListener {
            permission.launch(Manifest.permission.CAMERA)
        }

        UiUtil.pulse(b.recDot)
    }

    override fun onResume() {
        super.onResume()

        if (!::b.isInitialized) return

        updateCameraNote()
        handler.post(countdown)
    }

    private fun updateCameraNote() {
        val missing = store.recordingEnabled && !recorder.hasPermission()

        b.cameraNote.visibility =
            if (missing) View.VISIBLE else View.GONE

        b.cameraNote.text =
            "Camera permission is off — intruder recording is disabled.\nTap here to allow it."
    }

    private fun attemptUnlock() {
        if (verificationRunning) return

        val now = System.currentTimeMillis()

        if (AttemptPolicy.remainingMillis(
                store.consecutiveFailed,
                store.lastFailedAt,
                now
            ) > 0
        ) {
            handler.post(countdown)
            return
        }

        val input = b.passwordInput.text?.toString().orEmpty()

        if (input.isBlank()) {
            b.errorText.visibility = View.VISIBLE
            b.errorText.text = "Please enter your password."
            return
        }

        verificationRunning = true
        b.unlockButton.isEnabled = false
        b.unlockProgress.visibility = View.VISIBLE
        b.errorText.visibility = View.GONE

        Thread({
            val valid = try {
                store.verifyPassword(input)
            } catch (_: Exception) {
                false
            }

            handler.post {
                if (isFinishing || isDestroyed) return@post

                verificationRunning = false
                b.unlockProgress.visibility = View.GONE
                b.unlockButton.isEnabled = true

                if (valid) {
                    store.registerSuccess()
                    recorder.stop()
                    Session.unlock()

                    startActivity(
                        Intent(this, DashboardActivity::class.java)
                    )
                    finish()
                } else {
                    store.registerFailure(System.currentTimeMillis())

                    b.passwordInput.text?.clear()
                    b.errorText.visibility = View.VISIBLE
                    b.errorText.text = "Incorrect password."

                    handler.post(countdown)
                    startRecording()
                }
            }
        }, "PasswordVerification").start()
    }

    private fun startRecording() {
        if (!store.recordingEnabled) return

        if (!recorder.hasPermission()) {
            updateCameraNote()
            return
        }

        recorder.start(store.clipSeconds, object : IntruderRecorder.Listener {
            override fun onStarted() {
                b.recIndicator.visibility = View.VISIBLE
            }

            override fun onFinished(file: File) {
                b.recIndicator.visibility = View.GONE
            }

            override fun onError(message: String) {
                b.recIndicator.visibility = View.GONE
                b.errorText.text = "Incorrect password. ($message)"
            }
        })
    }

    override fun onStop() {
        super.onStop()

        if (::recorder.isInitialized) {
            recorder.stop()
        }

        handler.removeCallbacks(countdown)
    }
}
