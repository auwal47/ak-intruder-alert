package com.akauwal.intruderalert.ui

import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.akauwal.intruderalert.data.RecordingStore
import com.akauwal.intruderalert.databinding.ActivityRecordingsBinding
import com.akauwal.intruderalert.databinding.ItemRecordingBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

data class RecordingItem(val file: File, val thumb: Bitmap?, val durationMs: Long, val appName: String)

class RecordingsActivity : BaseSecureActivity() {
    private lateinit var b: ActivityRecordingsBinding
    private lateinit var store: RecordingStore
    private val executor = Executors.newSingleThreadExecutor()
    private val adapter = RecordingAdapter(
        onPlay = { f -> startActivity(Intent(this, PlayerActivity::class.java).putExtra(PlayerActivity.EXTRA_PATH, f.absolutePath)) },
        onDelete = { f -> confirmDelete(f) }
    )

    private val pickFolder = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@registerForActivityResult
        executor.execute {
            val n = store.exportAll(uri)
            runOnUiThread { Toast.makeText(this, "Exported $n video(s).", Toast.LENGTH_LONG).show() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        UiUtil.secureWindow(this)
        store = RecordingStore(this)
        b = ActivityRecordingsBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = adapter
        b.exportButton.setOnClickListener { pickFolder.launch(null) }
    }

    override fun onResume() { super.onResume(); if (!isFinishing) load() }

    private fun load() {
        executor.execute {
            val items = store.list().map { f ->
                val r = MediaMetadataRetriever()
                var thumb: Bitmap? = null
                var dur = 0L
                try {
                    r.setDataSource(f.absolutePath)
                    dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    thumb = r.getFrameAtTime(0)?.let { Bitmap.createScaledBitmap(it, 192, 144, true) }
                } catch (_: Exception) {
                } finally { try { r.release() } catch (_: Exception) {} }
                RecordingItem(f, thumb, dur, store.appName(f))
            }
            runOnUiThread {
                adapter.submit(items)
                b.emptyText.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                b.storageText.text = "${items.size} recording(s) • ${Formatter.formatShortFileSize(this, store.totalBytes())} used"
            }
        }
    }

    private fun confirmDelete(f: File) {
        MaterialAlertDialogBuilder(this)
            .setTitle("Delete recording?")
            .setMessage("This cannot be undone.")
            .setPositiveButton("Delete") { _, _ -> store.delete(f); load() }
            .setNegativeButton("Cancel", null).show()
    }

    override fun onDestroy() { super.onDestroy(); executor.shutdown() }
}

class RecordingAdapter(
    private val onPlay: (File) -> Unit,
    private val onDelete: (File) -> Unit
) : RecyclerView.Adapter<RecordingAdapter.VH>() {
    private var items: List<RecordingItem> = emptyList()
    private val dateFmt = SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())

    class VH(val b: ItemRecordingBinding) : RecyclerView.ViewHolder(b.root)

    fun submit(list: List<RecordingItem>) { items = list; notifyDataSetChanged() }
    override fun getItemCount() = items.size
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemRecordingBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(h: VH, position: Int) {
        val it = items[position]
        val d = Date(it.file.lastModified())
        h.b.thumb.setImageBitmap(it.thumb)
        h.b.duration.text = UiUtil.formatDuration(it.durationMs)
        h.b.date.text = dateFmt.format(d)
        h.b.appName.text = "Attempted app: ${it.appName}"
        h.b.time.text = timeFmt.format(d)
        h.b.size.text = Formatter.formatShortFileSize(h.b.root.context, it.file.length())
        h.b.playButton.setOnClickListener { _ -> onPlay(it.file) }
        h.b.deleteButton.setOnClickListener { _ -> onDelete(it.file) }
        h.b.root.setOnClickListener { _ -> onPlay(it.file) }
    }
}
