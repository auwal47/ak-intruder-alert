package com.akauwal.intruderalert.receiver

import android.app.AppOpsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.akauwal.intruderalert.service.AppLockerService

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val prefs = context.getSharedPreferences(
            "ak_app_locker",
            Context.MODE_PRIVATE
        )

        if (!prefs.getBoolean("protection_enabled", false)) return

        if (!Settings.canDrawOverlays(context)) return

        val ops = context.getSystemService(Context.APP_OPS_SERVICE)
            as AppOpsManager

        val usageAccess = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        ) == AppOpsManager.MODE_ALLOWED

        if (!usageAccess) return

        val serviceIntent = Intent(
            context,
            AppLockerService::class.java
        ).apply {
            action = AppLockerService.ACTION_START
        }

        try {
            ContextCompat.startForegroundService(context, serviceIntent)
        } catch (_: Exception) {
            // Android may prevent startup; the user can start protection manually.
        }
    }
}
