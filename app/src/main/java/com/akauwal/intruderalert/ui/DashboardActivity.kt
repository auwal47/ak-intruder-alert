package com.akauwal.intruderalert.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.format.DateFormat
import android.text.format.Formatter
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.data.RecordingStore
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivityDashboardBinding
import com.akauwal.intruderalert.security.Session
import java.util.Date

class DashboardActivity : BaseSecureActivity() {
    private lateinit var b: ActivityDashboardBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityDashboardBinding.inflate(layoutInflater)
        setContentView(b.root)
        b.viewRecordingsButton.setOnClickListener { startActivity(Intent(this, RecordingsActivity::class.java)) }
        b.appLockerButton.setOnClickListener { startActivity(Intent(this, AppLockerActivity::class.java)) }
        b.settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        b.aboutButton.setOnClickListener { startActivity(Intent(this, AboutActivity::class.java)) }
        b.lockButton.setOnClickListener {
            Session.lock()
            startActivity(Intent(this, LockActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            finish()
        }
        UiUtil.staggerIn(b.content)
        UiUtil.pulse(b.shieldIcon)
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing) return
        val s = SecureStore(this)
        val r = RecordingStore(this)
        val cam = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED

        when {
            s.recordingEnabled && cam -> { b.statusValue.text = "PROTECTED"; b.statusDetail.text = "Password lock and intruder recording are active." }
            !s.recordingEnabled -> { b.statusValue.text = "PARTIAL"; b.statusDetail.text = "Password lock active. Intruder recording is turned off." }
            else -> { b.statusValue.text = "PARTIAL"; b.statusDetail.text = "Password lock active. Camera permission is off." }
        }
        b.failedValue.text = s.totalFailed.toString()
        b.recordingsValue.text = r.list().size.toString()
        b.storageValue.text = Formatter.formatShortFileSize(this, r.totalBytes())
        b.lastFailedValue.text = if (s.lastFailedAt == 0L) "None"
        else DateFormat.format("dd MMM yyyy\nhh:mm a", Date(s.lastFailedAt)).toString()
    }
}
