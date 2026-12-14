package com.akauwal.intruderalert.ui

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import com.akauwal.intruderalert.databinding.ActivityAppLockerBinding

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

        b.saveAppsButton.setOnClickListener {
            preferences.edit()
                .putStringSet("protected_apps", selectedApps.toSet())
                .apply()
            Toast.makeText(this, "Protected app selections saved", Toast.LENGTH_SHORT).show()
        }

        loadApps()
        updatePermissionStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::b.isInitialized) updatePermissionStatus()
    }

    private fun updatePermissionStatus() {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            packageName
        )

        b.permissionStatus.text =
            if (mode == AppOpsManager.MODE_ALLOWED) {
                "Usage Access: ENABLED"
            } else {
                "Usage Access: NOT ENABLED — tap the button above."
            }
    }

    private fun loadApps() {
        b.appList.removeAllViews()

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = packageManager.queryIntentActivities(launcherIntent, 0)
            .filter { it.activityInfo.packageName != packageName }
            .distinctBy { it.activityInfo.packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }

        for (app in apps) {
            val appPackage = app.activityInfo.packageName
            val checkBox = CheckBox(this).apply {
                text = app.loadLabel(packageManager).toString()
                textSize = 16f
                setTextColor(getColor(com.akauwal.intruderalert.R.color.white))
                isChecked = selectedApps.contains(appPackage)
                setPadding(8, 12, 8, 12)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedApps.add(appPackage)
                    else selectedApps.remove(appPackage)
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
