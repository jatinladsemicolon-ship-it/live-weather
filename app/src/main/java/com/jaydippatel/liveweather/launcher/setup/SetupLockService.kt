package com.jaydippatel.liveweather.launcher.setup

import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R

/**
 * Foreground service started when the user leaves the default-home setup screen
 * via Home or Recents before granting ROLE_HOME.
 *
 * Posts a high-priority ongoing notification with a full-screen intent and
 * retries bringing the setup screen back to the foreground until resumed or
 * the user completes/cancels the flow.
 */
class SetupLockService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var tries = 0

    private val retryRunnable = object : Runnable {
        override fun run() {
            if (shouldStop()) {
                stopSelf()
                return
            }
            bringSetupToFront()
            tries++
            if (tries < MAX_TRIES) {
                handler.postDelayed(this, RETRY_GAP_MS)
            } else {
                stopSelf()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startAsForeground()
        if (shouldStop()) {
            stopSelf()
            return START_NOT_STICKY
        }
        tries = 0
        handler.removeCallbacks(retryRunnable)
        bringSetupToFront()
        handler.postDelayed(retryRunnable, RETRY_GAP_MS)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(retryRunnable)
        try {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    private fun shouldStop(): Boolean =
        LauncherHelper.isDefaultLauncher(this) || SetupPrefs.isDefaultPickerLaunched(this)

    private fun startAsForeground() {
        ensureChannel()
        val contentIntent = setupPendingIntent(NOTIF_ID)
        val fullScreenIntent = setupPendingIntent(NOTIF_ID + 1)
        val appLabel = packageManager.getApplicationLabel(applicationInfo)
        val smallIcon = applicationInfo.icon.takeIf { it != 0 } ?: android.R.drawable.ic_dialog_info

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(smallIcon)
            .setContentTitle(appLabel)
            .setContentText(getString(R.string.setup_keep_foreground_body))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(true)

        if (contentIntent != null) {
            builder.setContentIntent(contentIntent)
        }
        if (fullScreenIntent != null) {
            builder.setFullScreenIntent(fullScreenIntent, true)
        }

        val notification = builder.build()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIF_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (_: Exception) {
            try {
                startForeground(NOTIF_ID, notification)
            } catch (_: Exception) {
            }
        }
    }

    private fun bringSetupToFront() {
        if (shouldStop()) return
        val intent = setupIntent() ?: return
        val options = backgroundStartOptions()
        try {
            if (options != null) {
                startActivity(intent, options)
            } else {
                startActivity(intent)
            }
        } catch (_: Exception) {
            try {
                startActivity(intent)
            } catch (_: Exception) {
            }
        }
        try {
            val targetClassName = intent.component?.className
            val am = getSystemService(ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.firstOrNull {
                it.taskInfo?.baseIntent?.component?.className == targetClassName
            }?.moveToFront()
        } catch (_: Exception) {
        }
        try {
            val pending = setupPendingIntent(NOTIF_ID + 2) ?: return
            if (options != null) {
                pending.send(this, 0, null, null, null, null, options)
            } else {
                pending.send()
            }
        } catch (_: Exception) {
        }
    }

    private fun setupIntent(): Intent? {
        return SetupFlowIntents.intentForStep(
            this,
            SetupFlowLauncher.SetupStep.LAUNCHER_PERMISSION
        )?.apply {
            addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
    }

    private fun setupPendingIntent(requestCode: Int): PendingIntent? {
        val intent = setupIntent() ?: return null
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun backgroundStartOptions(): Bundle? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return null
        return ActivityOptions.makeBasic().apply {
            setPendingIntentBackgroundActivityStartMode(
                ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            )
        }.toBundle()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channelName = getString(R.string.setup_keep_foreground_channel)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                channelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = channelName
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
        )
    }

    companion object {
        private const val CHANNEL_ID = "setup_lock_foreground_v1"
        private const val NOTIF_ID = 91_002
        private const val MAX_TRIES = 20
        private const val RETRY_GAP_MS = 200L

        fun start(context: Context) {
            if (LauncherHelper.isDefaultLauncher(context)) return
            if (SetupPrefs.isDefaultPickerLaunched(context)) return
            val app = context.applicationContext
            val intent = Intent(app, SetupLockService::class.java)
            try {
                ContextCompat.startForegroundService(app, intent)
            } catch (_: Exception) {
                try {
                    app.startService(intent)
                } catch (_: Exception) {
                }
            }
        }

        fun stop(context: Context) {
            val app = context.applicationContext
            try {
                app.stopService(Intent(app, SetupLockService::class.java))
            } catch (_: Exception) {
            }
            try {
                NotificationManagerCompat.from(app).cancel(NOTIF_ID)
            } catch (_: Exception) {
            }
        }
    }
}
