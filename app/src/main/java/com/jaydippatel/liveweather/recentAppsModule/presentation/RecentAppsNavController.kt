package com.jaydippatel.liveweather.recentAppsModule.presentation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import com.jaydippatel.liveweather.launcher.setup.LauncherHelper
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost

class RecentAppsNavController(
    private val activity: AppCompatActivity,
    private val shellHost: LauncherShellHost
) {

    private val handler = Handler(Looper.getMainLooper())
    private var receiverRegistered = false
    private var lastHomeEventUptimeMs = 0L
    private var pendingRecentsRequestUptimeMs = 0L

    private val openRecentAppsPending = object : Runnable {
        override fun run() {
            val requestedAt = pendingRecentsRequestUptimeMs
            if (requestedAt == 0L) return
            if (lastHomeEventUptimeMs >= requestedAt ||
                activity.isFinishing ||
                activity.isDestroyed ||
                !LauncherHelper.isDefaultLauncher(activity) ||
                RecentAppsActivity.shouldSuppressLauncherRecentsOpen()
            ) {
                cancelPendingOpen()
                return
            }
            val launcherStillOnTop =
                activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                    activity.hasWindowFocus()
            if (launcherStillOnTop) {
                if (SystemClock.uptimeMillis() - requestedAt < RECENTS_CONFIRM_TIMEOUT_MS) {
                    handler.postDelayed(this, RECENTS_CONFIRM_POLL_MS)
                } else {
                    cancelPendingOpen()
                }
                return
            }
            openOverviewNow()
        }
    }

    private fun openOverviewNow() {
        pendingRecentsRequestUptimeMs = 0L
        handler.removeCallbacks(openRecentAppsPending)
        if (activity.isFinishing || activity.isDestroyed) return
        if (!LauncherHelper.isDefaultLauncher(activity)) return
        if (RecentAppsActivity.shouldSuppressLauncherRecentsOpen()) return
        RecentAppsActivity.start(activity)
    }

    private val systemDialogReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_CLOSE_SYSTEM_DIALOGS) return
            if (!LauncherHelper.isDefaultLauncher(activity)) return
            when (intent.getStringExtra(EXTRA_REASON)) {
                REASON_RECENT_APPS -> onSystemRecentsEvent()
                REASON_HOME_KEY -> onSystemHomeEvent()
            }
        }
    }

    fun onStart() {
        registerReceiver()
    }

    fun onPause() {
        if (pendingRecentsRequestUptimeMs != 0L) {
            openOverviewNow()
        }
    }

    fun onStop() {
        unregisterReceiver()
    }

    fun onDestroy() {
        cancelPendingOpen()
        unregisterReceiver()
    }

    fun onHomeIntent() {
        onSystemHomeEvent()
    }

    fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_APP_SWITCH) return false
        if (!LauncherHelper.isDefaultLauncher(activity)) return false
        if (event.action == KeyEvent.ACTION_DOWN &&
            event.repeatCount == 0 &&
            !activity.isFinishing &&
            !activity.isDestroyed &&
            !RecentAppsActivity.shouldSuppressLauncherRecentsOpen()
        ) {
            cancelPendingOpen()
            if (shellHost.isAllAppsOpen()) {
                shellHost.hideAllApps()
            }
            RecentAppsActivity.start(activity)
        }
        return true
    }

    private fun onSystemRecentsEvent() {
        if (activity.isFinishing || activity.isDestroyed) return
        if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        if (RecentAppsActivity.shouldSuppressLauncherRecentsOpen()) return
        val now = SystemClock.uptimeMillis()
        if (now - lastHomeEventUptimeMs < IGNORE_RECENTS_AFTER_HOME_MS) return
        cancelPendingOpen()
        if (shellHost.isAllAppsOpen()) {
            shellHost.hideAllApps()
        }
        pendingRecentsRequestUptimeMs = now
        handler.postDelayed(openRecentAppsPending, RECENTS_CONFIRM_DELAY_MS)
    }

    private fun onSystemHomeEvent() {
        lastHomeEventUptimeMs = SystemClock.uptimeMillis()
        cancelPendingOpen()
        RecentAppsActivity.dismissIfOpen()
    }

    private fun cancelPendingOpen() {
        handler.removeCallbacks(openRecentAppsPending)
        pendingRecentsRequestUptimeMs = 0L
    }

    private fun registerReceiver() {
        if (receiverRegistered) return
        try {
            ContextCompat.registerReceiver(
                activity,
                systemDialogReceiver,
                IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterReceiver() {
        if (!receiverRegistered) return
        runCatching { activity.unregisterReceiver(systemDialogReceiver) }
        receiverRegistered = false
    }

    private companion object {
        const val EXTRA_REASON = "reason"
        const val REASON_HOME_KEY = "homekey"
        const val REASON_RECENT_APPS = "recentapps"
        const val RECENTS_CONFIRM_DELAY_MS = 250L
        const val RECENTS_CONFIRM_POLL_MS = 80L
        const val RECENTS_CONFIRM_TIMEOUT_MS = 2000L
        const val IGNORE_RECENTS_AFTER_HOME_MS = 600L
    }
}
