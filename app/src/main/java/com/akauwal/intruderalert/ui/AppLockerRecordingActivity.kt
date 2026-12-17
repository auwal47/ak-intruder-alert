package com.akauwal.intruderalert.ui

import android.Manifest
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

    private lateinit var b: ActivityAppLockerRecordingBinding
    private lateinit var store: SecureStore
    private lateinit var recorder: IntruderRecorder

    private val cameraPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startRecording()
            } else {
                showMessage("Camera permission denied. No recording was made.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        b = ActivityAppLockerRecordingBinding.inflate(layoutInflater)
        setContentView(b.root)

        store = SecureStore(this)
        recorder = IntruderRecorder(this, RecordingStore(this))

        b.stopRecordingButton.setOnClickListener {
            if (recorder.isActive) {
                b.stopRecordingButton.isEnabled = false
                b.stopRecordingButton.text = "SAVING VIDEO..."
                recorder.stop()
            } else {
                finish()
            }
        }

        if (!store.recordingEnabled) {
            showMessage("Intruder recording is disabled in Settings.")
            return
        }

        if (ContextCompat.checkSelfPermission(
                this, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startRecording()
        } else {
            b.recordingStatus.text = "CAMERA PERMISSION REQUIRED"
            b.recordingMessage.text =
                "Allow camera permission to record this failed unlock attempt."
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startRecording() {
        b.recordingStatus.text = "STARTING CAMERA..."
        b.recordingMessage.text = "Please keep this screen open while recording."

        recorder.start(store.clipSeconds, object : IntruderRecorder.Listener {
            override fun onStarted() {
                b.recordingStatus.text = "RECORDING IN PROGRESS"
                b.recordingIndicator.visibility = View.VISIBLE
                b.stopRecordingButton.visibility = View.VISIBLE
                b.stopRecordingButton.isEnabled = true
                b.stopRecordingButton.text = "STOP RECORDING"
            }

            override fun onFinished(file: File) {
                b.recordingIndicator.visibility = View.GONE
                b.recordingStatus.text = "RECORDING SAVED"
                b.recordingMessage.text =
                    "The video has been saved in your Recordings section."
                b.stopRecordingButton.visibility = View.VISIBLE
                b.stopRecordingButton.isEnabled = true
                b.stopRecordingButton.text = "CLOSE"
            }

            override fun onError(message: String) {
                showMessage("Recording could not start: $message")
            }
        })
    }

    private fun showMessage(message: String) {
        b.recordingIndicator.visibility = View.GONE
        b.recordingStatus.text = "RECORDING UNAVAILABLE"
        b.recordingMessage.text = message
        b.stopRecordingButton.visibility = View.VISIBLE
        b.stopRecordingButton.isEnabled = true
        b.stopRecordingButton.text = "CLOSE"
    }

    override fun onStop() {
        if (::recorder.isInitialized && recorder.isActive) {
            recorder.stop()
        }
        super.onStop()
    }
}
