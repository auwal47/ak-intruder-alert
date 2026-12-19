
package com.akauwal.intruderalert.service

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.akauwal.intruderalert.R
import com.akauwal.intruderalert.data.SecureStore
import com.akauwal.intruderalert.security.AttemptPolicy
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class AppLockerService : Service() {

    companion object {
        const val ACTION_START = "com.akauwal.intruderalert.action.START_LOCKER"
        const val ACTION_STOP = "com.akauwal.intruderalert.action.STOP_LOCKER"

        private const val CHANNEL_ID = "ak_app_locker_channel"
        private const val NOTIFICATION_ID = 4101
    }

    private val handler = Handler(Looper.getMainLooper())
    private val verifier = Executors.newSingleThreadExecutor()
    private val verificationRunning = AtomicBoolean(false)

    private lateinit var windowManager: WindowManager
    private lateinit var secureStore: SecureStore

    private var overlayView: View? = null
    private var currentPackage = ""
    private var unlockedPackage = ""
    private var lastEventTime = 0L
    private var recordingScreenLaunched = false

    private val monitor = object : Runnable {
        override fun run() {
            checkForegroundApp()
            handler.postDelayed(this, 800)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        secureStore = SecureStore(this)
        createNotificationChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {
        val prefs = getSharedPreferences("ak_app_locker", Context.MODE_PRIVATE)

        when (intent?.action) {
            ACTION_STOP -> {
                prefs.edit().putBoolean("protection_enabled", false).apply()
                stopMonitoring()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_START -> {
                prefs.edit().putBoolean("protection_enabled", true).apply()
            }

            null -> {
                if (!prefs.getBoolean("protection_enabled", false)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }

            else -> return START_NOT_STICKY
        }

        if (!secureStore.hasPassword() ||
            !Settings.canDrawOverlays(this) ||
            !hasUsageAccess()
        ) {
            prefs.edit().putBoolean("protection_enabled", false).apply()
            stopMonitoring()
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        lastEventTime = System.currentTimeMillis() - 10000L
        handler.removeCallbacks(monitor)
        handler.post(monitor)

        return START_STICKY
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

    private fun checkForegroundApp() {
        if (!hasUsageAccess() || !Settings.canDrawOverlays(this)) return

        val usageManager =
            getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager

        val now = System.currentTimeMillis()
        val events = usageManager.queryEvents(
            maxOf(lastEventTime - 1000L, now - 15000L),
            now
        )

        val event = UsageEvents.Event()
        var latestPackage = currentPackage
        var latestTime = lastEventTime

        while (events.hasNextEvent()) {
            events.getNextEvent(event)

            val isForeground = if (Build.VERSION.SDK_INT >= 29) {
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
            } else {
                @Suppress("DEPRECATION")
                event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            }

            if (isForeground && event.timeStamp >= latestTime) {
                latestTime = event.timeStamp
                latestPackage = event.packageName ?: ""
            }
        }

        if (latestTime > lastEventTime) {
            lastEventTime = latestTime
        }

        if (latestPackage.isNotBlank() &&
            latestPackage != currentPackage &&
            !(latestPackage == packageName &&
                (overlayView != null || unlockedPackage.isNotBlank()))
        ) {
            currentPackage = latestPackage
            unlockedPackage = ""
            recordingScreenLaunched = false

            if (overlayView != null) {
                removePasswordOverlay()
            }
        }

        val protectedApps = getSharedPreferences(
            "ak_app_locker",
            Context.MODE_PRIVATE
        ).getStringSet("protected_apps", emptySet()) ?: emptySet()

        val mustLock = currentPackage in protectedApps &&
            currentPackage != packageName &&
            currentPackage != unlockedPackage

        if (mustLock && overlayView == null) {
            showPasswordOverlay()
        }
    }

    private fun showPasswordOverlay() {
        if (overlayView != null ||
            !Settings.canDrawOverlays(this)
        ) return

        val view = android.view.LayoutInflater.from(this)
            .inflate(R.layout.view_app_lock_overlay, null)

        val passwordInput =
            view.findViewById<EditText>(R.id.lockerPasswordInput)
        val errorText =
            view.findViewById<TextView>(R.id.lockerErrorText)
        val unlockButton =
            view.findViewById<Button>(R.id.lockerUnlockButton)
        val progress =
            view.findViewById<ProgressBar>(R.id.lockerProgress)

        val targetPackage = currentPackage
        val defaultPasswordHint = "Enter password"

        passwordInput.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!s.isNullOrEmpty()) {
                    passwordInput.hint = defaultPasswordHint
                    errorText.visibility = View.GONE
                }
            }

            override fun afterTextChanged(s: android.text.Editable?) {}
        })

        unlockButton.setOnClickListener {
            if (!verificationRunning.compareAndSet(false, true)) {
                return@setOnClickListener
            }

            val password = passwordInput.text?.toString().orEmpty()

            if (password.isBlank()) {
                errorText.text = "Please enter your password."
                errorText.visibility = View.VISIBLE
                verificationRunning.set(false)
                return@setOnClickListener
            }

            val now = System.currentTimeMillis()
            val remaining = AttemptPolicy.remainingMillis(
                secureStore.consecutiveFailed,
                secureStore.lastFailedAt,
                now
            )

            if (remaining > 0) {
                errorText.text =
                    "Please wait ${(remaining + 999) / 1000} seconds."
                errorText.visibility = View.VISIBLE
                verificationRunning.set(false)
                return@setOnClickListener
            }

            if (!secureStore.hasPassword()) {
                errorText.text = "No password is set. Set one in the app."
                errorText.visibility = View.VISIBLE
                verificationRunning.set(false)
                return@setOnClickListener
            }

            unlockButton.isEnabled = false
            progress.visibility = View.VISIBLE
            errorText.visibility = View.GONE

            verifier.execute {
                val valid = try {
                    secureStore.verifyPassword(password)
                } catch (_: Exception) {
                    false
                }

                handler.post {
                    try {
                        if (overlayView !== view) return@post
                        if (currentPackage != targetPackage) return@post

                        if (valid) {
                            secureStore.registerSuccess()
                            unlockedPackage = targetPackage

                            val keyboard =
                                getSystemService(INPUT_METHOD_SERVICE)
                                    as InputMethodManager

                            keyboard.hideSoftInputFromWindow(
                                passwordInput.windowToken,
                                0
                            )

                            sendBroadcast(
                                Intent(
                                    com.akauwal.intruderalert.ui.AppLockerRecordingActivity.ACTION_UNLOCKED
                                ).setPackage(packageName)
                            )

                            removePasswordOverlay()

                            val launchIntent =
                                packageManager.getLaunchIntentForPackage(targetPackage)

                            if (launchIntent != null) {
                                launchIntent.addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                                )
                                try {
                                    startActivity(launchIntent)
                                } catch (e: Exception) {
                                    Toast.makeText(
                                        this,
                                        "Could not reopen protected app: ${e.message ?: "Launch failed"}",
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            } else {
                                Toast.makeText(
                                    this,
                                    "Could not find the protected app launcher.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        } else {
                            secureStore.registerFailure(
                                System.currentTimeMillis()
                            )

                            passwordInput.text?.clear()
                            passwordInput.hint = "Incorrect password"
                            errorText.visibility = View.GONE

                            if (secureStore.recordingEnabled) {
                                openRecordingScreen()
                            }
                        }
                    } finally {
                        verificationRunning.set(false)

                        if (overlayView === view) {
                            progress.visibility = View.GONE
                            unlockButton.isEnabled = true
                        }
                    }
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            softInputMode =
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }

        try {
            windowManager.addView(view, params)
            overlayView = view

            passwordInput.requestFocus()
            passwordInput.post {
                val keyboard =
                    getSystemService(INPUT_METHOD_SERVICE)
                        as InputMethodManager
                keyboard.showSoftInput(
                    passwordInput,
                    InputMethodManager.SHOW_IMPLICIT
                )
            }
        } catch (_: Exception) {
            overlayView = null
        }
    }

    private fun openRecordingScreen() {
        if (recordingScreenLaunched) return

        val target = currentPackage
        recordingScreenLaunched = true

        try {
            val intent = Intent(
                this,
                com.akauwal.intruderalert.ui.AppLockerRecordingActivity::class.java
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(
                    com.akauwal.intruderalert.ui.AppLockerRecordingActivity.EXTRA_APP_PACKAGE,
                    target
                )
            }

            // Keep the visible overlay present while requesting the Activity launch.
            startActivity(intent)

        } catch (e: Exception) {
            recordingScreenLaunched = false

            Toast.makeText(
                this,
                "Could not open recording screen: ${e.message ?: "Android blocked it"}",
                Toast.LENGTH_LONG
            ).show()

            if (currentPackage == target && overlayView == null) {
                showPasswordOverlay()
            }
        }
    }

    private fun removePasswordOverlay() {
        val view = overlayView ?: return

        try {
            windowManager.removeView(view)
        } catch (_: Exception) {
        }

        overlayView = null
    }

    private fun stopMonitoring() {
        handler.removeCallbacks(monitor)
        removePasswordOverlay()
        currentPackage = ""
        unlockedPackage = ""
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AK App Locker",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    "Shows when AK App Locker protection is running."
            }

            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentTitle("AK App Locker is active")
            .setContentText("Protected app monitoring is running.")
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    override fun onDestroy() {
        stopMonitoring()
        verifier.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
