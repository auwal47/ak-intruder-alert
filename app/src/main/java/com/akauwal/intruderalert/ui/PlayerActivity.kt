package com.akauwal.intruderalert.ui

import android.os.Bundle
import android.widget.MediaController
import android.widget.Toast
import com.akauwal.intruderalert.data.RecordingStore
import com.akauwal.intruderalert.databinding.ActivityPlayerBinding
import java.io.File

class PlayerActivity : BaseSecureActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiUtil.secureWindow(this)
        val b = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(b.root)
        val file = File(intent.getStringExtra(EXTRA_PATH).orEmpty())
        if (!RecordingStore(this).isInside(file) || !file.exists()) {
            Toast.makeText(this, "Recording not found.", Toast.LENGTH_SHORT).show(); finish(); return
        }
        val mc = MediaController(this).also { it.setAnchorView(b.video) }
        b.video.setMediaController(mc)
        b.video.setVideoPath(file.absolutePath)
        b.video.setOnErrorListener { _, _, _ ->
            Toast.makeText(this, "Cannot play this video.", Toast.LENGTH_SHORT).show(); true
        }
        b.video.setOnPreparedListener { b.video.start() }
    }

    companion object { const val EXTRA_PATH = "path" }
}
