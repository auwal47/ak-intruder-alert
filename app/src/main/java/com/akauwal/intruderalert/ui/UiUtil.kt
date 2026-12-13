package com.akauwal.intruderalert.ui

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.view.ViewGroup
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Locale

object UiUtil {
    /** Blocks screenshots / recent-apps previews for sensitive screens. */
    fun secureWindow(activity: Activity) {
        activity.window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
    }

    fun formatDuration(ms: Long): String {
        val s = ms / 1000
        return String.format(Locale.US, "%d:%02d", s / 60, s % 60)
    }

    /** Fade + slide-up each direct child of the container, one after another. */
    fun staggerIn(container: ViewGroup) {
        for (i in 0 until container.childCount) {
            val v = container.getChildAt(i)
            v.alpha = 0f
            v.translationY = 40f
            v.animate().alpha(1f).translationY(0f).setStartDelay(80L * i).setDuration(380).start()
        }
    }

    fun pulse(v: View) {
        ObjectAnimator.ofFloat(v, View.ALPHA, 1f, 0.2f).apply {
            duration = 650; repeatMode = ValueAnimator.REVERSE; repeatCount = ValueAnimator.INFINITE; start()
        }
    }

    /** Shows the recovery key once. The window is FLAG_SECURE so it cannot be screenshotted. */
    fun showRecoveryKey(activity: Activity, key: String, onDone: () -> Unit) {
        val dialog: AlertDialog = MaterialAlertDialogBuilder(activity)
            .setTitle("Your recovery key")
            .setMessage("Write this key on paper and keep it safe. It is the ONLY way to reset a forgotten password and it will not be shown again.\n\n$key")
            .setCancelable(false)
            .setPositiveButton("I have saved it") { _, _ -> onDone() }
            .create()
        dialog.window?.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        dialog.show()
    }
}
