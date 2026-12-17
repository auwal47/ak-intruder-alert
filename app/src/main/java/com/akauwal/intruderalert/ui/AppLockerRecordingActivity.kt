package com.akauwal.intruderalert.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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

    private lateinit var b: ActivityAppLockerRecordingBinding
    private lateinit var store: SecureStore
    private lateinit var recorder: IntruderRecorder

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startRecording()
            } else {
                showStatus("CAMERA PERMISSION DENIED")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        b = ActivityAppLockerRecordingBinding.inflate(layoutInflater)
        setContentView(b.root)

        store = SecureStore(this)
        recorder = IntruderRecorder(this, RecordingStore(this))

        if (!store.recordingEnabled) {
            showStatus("RECORDING DISABLED")
            return
        }

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        } else {
            b.recordingStatus.text = "CAMERA PERMISSION REQUIRED"
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startRecording() {
        b.recordingStatus.text = "STARTING CAMERA..."

        recorder.start(store.clipSeconds, object : IntruderRecorder.Listener {
            override fun onStarted() {
                b.recordingStatus.text = "RECORDING"
                b.recordingIndicator.text = "● REC"
                b.recordingIndicator.visibility = View.VISIBLE
            }

            override fun onFinished(file: File) {
                b.recordingIndicator.visibility = View.GONE
                showStatus("RECORDING SAVED")
            }

            override fun onError(message: String) {
                showStatus("RECORDING UNAVAILABLE")
            }
        })
    }

    private fun showStatus(status: String) {
        b.recordingIndicator.visibility = View.GONE
        b.recordingStatus.text = status

        Handler(Looper.getMainLooper()).postDelayed({
            if (!isFinishing) finish()
        }, 1500)
    }

    override fun onStop() {
        if (::recorder.isInitialized && recorder.isActive) {
            recorder.stop()
        }
        super.onStop()
    }
}
