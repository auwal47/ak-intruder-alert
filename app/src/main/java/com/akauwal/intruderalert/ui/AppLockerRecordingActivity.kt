package com.akauwal.intruderalert.ui

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.camera.IntruderRecorder
import com.akauwal.intruderalert.data.RecordingStore
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivityAppLockerRecordingBinding
import java.io.File

class AppLockerRecordingActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_APP_PACKAGE = "com.akauwal.intruderalert.extra.APP_PACKAGE"
        const val ACTION_UNLOCKED = "com.akauwal.intruderalert.action.APP_LOCKER_UNLOCKED"
    }

    private var attemptedAppName = "Unknown app"

    private lateinit var b: ActivityAppLockerRecordingBinding
    private lateinit var store: SecureStore
    private lateinit var recorder: IntruderRecorder

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == ACTION_UNLOCKED) {
                finish()
            }
        }
    }

    private var unlockReceiverRegistered = false

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startRecording()
            } else {
                showStatus("Incorrect password. Camera permission denied.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        b = ActivityAppLockerRecordingBinding.inflate(layoutInflater)
        setContentView(b.root)

        androidx.core.content.ContextCompat.registerReceiver(
            this,
            unlockReceiver,
            IntentFilter(ACTION_UNLOCKED),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )
        unlockReceiverRegistered = true

        b.recordingStatus.text = "Incorrect password."
        b.recordingIndicator.visibility = View.GONE

        store = SecureStore(this)
        recorder = IntruderRecorder(this, RecordingStore(this))

        val attemptedPackage = intent.getStringExtra(EXTRA_APP_PACKAGE)
        attemptedAppName = try {
            if (attemptedPackage.isNullOrBlank()) {
                "Unknown app"
            } else {
                packageManager.getApplicationLabel(
                    packageManager.getApplicationInfo(attemptedPackage, 0)
                ).toString()
            }
        } catch (_: Exception) {
            attemptedPackage ?: "Unknown app"
        }

        if (!store.recordingEnabled) {
            showStatus("Incorrect password. Recording is disabled.")
            return
        }

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        } else {
            showStatus("Incorrect password. Camera permission required.")
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startRecording() {
        b.recordingStatus.text = "Incorrect password."

        recorder.start(store.clipSeconds, attemptedAppName, object : IntruderRecorder.Listener {
            override fun onStarted() {
                b.recordingStatus.text = "Incorrect password."
                b.recordingIndicator.text = "● REC"
                b.recordingIndicator.visibility = View.VISIBLE
            }

            override fun onFinished(file: File) {
                b.recordingIndicator.visibility = View.GONE
                b.recordingStatus.text = "Incorrect password."
            }

            override fun onError(message: String) {
                b.recordingIndicator.visibility = View.GONE
                b.recordingStatus.text =
                    "Incorrect password. Recording unavailable."
            }
        })
    }

    private fun showStatus(status: String) {
        b.recordingIndicator.visibility = View.GONE
        b.recordingStatus.text = status
    }

    override fun onDestroy() {
        if (unlockReceiverRegistered) {
            unregisterReceiver(unlockReceiver)
            unlockReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onStop() {
        if (::recorder.isInitialized && recorder.isActive) {
            recorder.stop()
        }
        super.onStop()
    }
}
