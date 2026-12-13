package com.akauwal.intruderalert.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.akauwal.intruderalert.R
import com.akauwal.intruderalert.databinding.ActivityAboutBinding

/** Public screen (reachable from the lock screen): no sensitive data here. */
class AboutActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityAboutBinding.inflate(layoutInflater)
        setContentView(b.root)
        val version = try { packageManager.getPackageInfo(packageName, 0).versionName } catch (e: Exception) { "1.0" }
        b.versionText.text = "Version $version"
        b.callButton.setOnClickListener { open(Intent.ACTION_DIAL, "tel:" + getString(R.string.dev_phone)) }
        b.whatsappButton.setOnClickListener { open(Intent.ACTION_VIEW, "https://wa.me/2349168041310") }
        b.websiteButton.setOnClickListener { open(Intent.ACTION_VIEW, getString(R.string.dev_site)) }
    }

    private fun open(action: String, uri: String) {
        try { startActivity(Intent(action, Uri.parse(uri))) }
        catch (e: ActivityNotFoundException) { Toast.makeText(this, "No app available to open this.", Toast.LENGTH_SHORT).show() }
    }
}
