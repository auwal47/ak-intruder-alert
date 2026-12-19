package com.akauwal.intruderalert.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.data.RecordingStore
import java.io.File

/**
 * Records a short front-camera clip (video only, no audio) while the lock screen is visible.
 * Works ONLY in the foreground: CameraX is bound to the Activity lifecycle, which is how
 * Android requires camera access to work. Nothing here runs in the background.
 */
class IntruderRecorder(
    private val activity: AppCompatActivity,
    private val store: RecordingStore
) {
    interface Listener {
        fun onStarted()
        fun onFinished(file: File)
        fun onError(message: String)
    }

    private val handler = Handler(Looper.getMainLooper())
    private var recording: Recording? = null
    private var stopRunnable: Runnable? = null
    var isActive = false
        private set

    fun hasPermission() = ContextCompat.checkSelfPermission(
        activity, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun start(seconds: Int, listener: Listener) {
        start(seconds, "Unknown app", listener)
    }

    fun start(seconds: Int, appName: String, listener: Listener) {
        if (isActive) return
        if (!hasPermission()) { listener.onError("Camera permission not granted."); return }
        isActive = true
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            try {
                val provider = future.get()
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(
                        Quality.SD, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD)))
                    .build()
                val capture = VideoCapture.withOutput(recorder)
                provider.unbindAll()
                provider.bindToLifecycle(activity, CameraSelector.DEFAULT_FRONT_CAMERA, capture)

                val file = store.newFile()
                store.saveAppName(file, appName)
                recording = recorder
                    .prepareRecording(activity, FileOutputOptions.Builder(file).build())
                    .start(ContextCompat.getMainExecutor(activity)) { event ->
                        when (event) {
                            is VideoRecordEvent.Start -> listener.onStarted()
                            is VideoRecordEvent.Finalize -> {
                                isActive = false
                                recording = null
                                cancelStop()
                                try { provider.unbindAll() } catch (_: Exception) {}
                                if (event.hasError() && file.length() == 0L) {
                                    file.delete()
                                    listener.onError("Recording failed (code ${event.error}).")
                                } else {
                                    listener.onFinished(file)
                                }
                            }
                        }
                    }
                stopRunnable = Runnable { recording?.stop() }.also {
                    handler.postDelayed(it, seconds * 1000L)
                }
            } catch (e: Exception) {
                isActive = false
                listener.onError("Camera unavailable: ${e.message ?: "unknown error"}")
            }
        }, ContextCompat.getMainExecutor(activity))
    }

    fun stop() { cancelStop(); recording?.stop() }

    private fun cancelStop() { stopRunnable?.let { handler.removeCallbacks(it) }; stopRunnable = null }
}
