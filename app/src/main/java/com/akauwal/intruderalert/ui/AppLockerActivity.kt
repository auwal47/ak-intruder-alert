package com.akauwal.intruderalert.ui

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.databinding.ActivityAppLockerBinding
import com.akauwal.intruderalert.service.AppLockerService

class AppLockerActivity : BaseSecureActivity() {

    private lateinit var b: ActivityAppLockerBinding
    private val selectedApps = mutableSetOf<String>()

    private val preferences by lazy {
        getSharedPreferences("ak_app_locker", Context.MODE_PRIVATE)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        b = ActivityAppLockerBinding.inflate(layoutInflater)
        setContentView(b.root)

        selectedApps.addAll(
            preferences.getStringSet("protected_apps", emptySet()) ?: emptySet()
        )

        b.usageAccessButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        b.overlayAccessButton.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
        }

        b.saveAppsButton.setOnClickListener {
            saveSelectedApps()
        }

        b.startProtectionButton.setOnClickListener {
            startProtection()
        }

        b.stopProtectionButton.setOnClickListener {
            stopProtection()
        }

        loadApps()
        updatePermissionStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::b.isInitialized) updatePermissionStatus()
    }

    private fun saveSelectedApps() {
        preferences.edit()
            .putStringSet("protected_apps", selectedApps.toSet())
            .apply()

        Toast.makeText(
            this,
            "Protected app selections saved",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun updatePermissionStatus() {
        b.permissionStatus.text =
            if (hasUsageAccess()) {
                "Usage Access: ENABLED"
            } else {
                "Usage Access: NOT ENABLED — tap the button above."
            }

        b.protectionStatus.text = when {
            !Settings.canDrawOverlays(this) ->
                "Display over other apps permission is required."
            !hasUsageAccess() ->
                "Usage Access permission is required."
            else ->
                "Permissions are ready. Select apps and start protection."
        }
    }

    private fun startProtection() {
        saveSelectedApps()

        if (!SecureStore(this).hasPassword()) {
            Toast.makeText(
                this,
                "Set your AK Intruder Alert password first.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (selectedApps.isEmpty()) {
            Toast.makeText(
                this,
                "Select at least one app to protect.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        if (!hasUsageAccess()) {
            Toast.makeText(
                this,
                "Enable Usage Access first.",
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "Enable Display over other apps first.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val intent = Intent(this, AppLockerService::class.java).apply {
            action = AppLockerService.ACTION_START
        }

        try {
            ContextCompat.startForegroundService(this, intent)
            preferences.edit().putBoolean("protection_enabled", true).apply()
            b.protectionStatus.text = "Starting AK App Locker..."
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Could not start protection: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun stopProtection() {
        val intent = Intent(this, AppLockerService::class.java).apply {
            action = AppLockerService.ACTION_STOP
        }

        try {
            startService(intent)
            preferences.edit().putBoolean("protection_enabled", false).apply()
            b.protectionStatus.text = "Stopping protection..."
        } catch (e: Exception) {
            Toast.makeText(
                this,
                "Could not stop protection: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun loadApps() {
        b.appList.removeAllViews()

        val launcherIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy {
                it.loadLabel(packageManager).toString().lowercase()
            }

        for (app in apps) {
            val appPackage = app.activityInfo.packageName

            val checkBox = CheckBox(this).apply {
                text = app.loadLabel(packageManager).toString()
                textSize = 16f
                setTextColor(getColor(com.akauwal.intruderalert.R.color.white))
                isChecked = selectedApps.contains(appPackage)
                setPadding(8, 12, 8, 12)

                setOnCheckedChangeListener { _, checked ->
                    if (checked) {
                        selectedApps.add(appPackage)
                    } else {
                        selectedApps.remove(appPackage)
                    }
                }
            }

            b.appList.addView(
                checkBox,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        if (apps.isEmpty()) {
            val message = TextView(this).apply {
                text = "No launchable apps found."
                setTextColor(getColor(com.akauwal.intruderalert.R.color.white))
            }
            b.appList.addView(message)
        }
    }
}
