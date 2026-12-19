package com.akauwal.intruderalert.receiver

import android.app.AppOpsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.service.AppLockerService
import java.io.File

class BootReceiver : BroadcastReceiver() {

    private fun saveLog(context: Context, message: String) {
        try {
            File(context.filesDir, "boot_diagnostic.txt")
                .appendText("${System.currentTimeMillis()}: $message\n")
        } catch (_: Exception) {
        }
    }

    override fun onReceive(context: Context, intent: Intent?) {
        saveLog(context, "Receiver triggered: ${intent?.action}")

        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) {
            saveLog(context, "Unexpected action")
            return
        }

        val prefs = context.getSharedPreferences(
            "ak_app_locker",
            Context.MODE_PRIVATE
        )

        if (!prefs.getBoolean("protection_enabled", false)) {
            saveLog(context, "Protection is OFF")
            return
        }

        saveLog(context, "Protection is ON")

        if (!Settings.canDrawOverlays(context)) {
            saveLog(context, "Overlay permission missing")
            return
        }

        val ops = context.getSystemService(Context.APP_OPS_SERVICE)
            as AppOpsManager

        val usageAccess = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED

        if (!usageAccess) {
            saveLog(context, "Usage Access missing")
            return
        }

        saveLog(context, "Permissions available")

        val serviceIntent = Intent(
            context,
            AppLockerService::class.java
        ).apply {
            action = AppLockerService.ACTION_START
        }

        try {
            ContextCompat.startForegroundService(context, serviceIntent)
            saveLog(context, "Service start requested")
        } catch (e: Exception) {
            saveLog(context, "Service start failed: ${e.javaClass.simpleName}: ${e.message}")
        }
    }
}
