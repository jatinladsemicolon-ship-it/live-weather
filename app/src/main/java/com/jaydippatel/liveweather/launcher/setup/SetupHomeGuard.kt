package com.jaydippatel.liveweather.launcher.setup

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.view.KeyEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle

/**
 * Keeps the default-home onboarding activity in the foreground until this app holds ROLE_HOME.
 * Home and Recents presses re-foreground the setup screen and trigger [SetupLockService]
 * unless suppressed (e.g., system home picker or legal links are open).
 */
class SetupHomeGuard(
    private val activity: AppCompatActivity,
    private val suppressHomeGuard: () -> Boolean = { false }
) {

    private var receiverRegistered = false
    private var lastBringUptimeMs = 0L

    private val homeRecentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_CLOSE_SYSTEM_DIALOGS) return
            if (!shouldHoldForeground()) return
            val reason = intent.getStringExtra(EXTRA_REASON) ?: return
            if (reason == REASON_HOME_KEY || reason == REASON_RECENT_APPS) {
                bringSetupToFront()
            }
        }
    }

    fun onResume() {
        registerHomeRecentReceiver()
        SetupLockService.stop(activity)
    }

    fun onPause() {
        if (!shouldHoldForeground()) return
        moveOwnTaskToFront()
    }

    fun onStop() {
        unregisterHomeRecentReceiver()
        if (!shouldHoldForeground() || activity.isChangingConfigurations) return
        bringSetupToFront()
        SetupLockService.start(activity)
    }

    fun onUserLeaveHint() {
        if (!shouldHoldForeground()) return
        bringSetupToFront()
        SetupLockService.start(activity)
    }

    fun onWindowFocusChanged(hasFocus: Boolean) {
        if (hasFocus || !shouldHoldForeground()) return
        activity.window.decorView.post {
            if (!shouldHoldForeground() || activity.hasWindowFocus()) return@post
            moveOwnTaskToFront()
        }
    }

    fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (!shouldHoldForeground()) return false
        if (event.keyCode != KeyEvent.KEYCODE_HOME &&
            event.keyCode != KeyEvent.KEYCODE_APP_SWITCH
        ) {
            return false
        }
        bringSetupToFront()
        return true
    }

    fun onDestroy() {
        unregisterHomeRecentReceiver()
        SetupLockService.stop(activity)
    }

    private fun shouldHoldForeground(): Boolean {
        if (activity.isFinishing || activity.isDestroyed) return false
        if (canLeaveSetup() || isWaitingForHomePicker() || suppressHomeGuard()) return false
        return true
    }

    private fun canLeaveSetup(): Boolean = LauncherHelper.isDefaultLauncher(activity)

    private fun isWaitingForHomePicker(): Boolean = SetupPrefs.isDefaultPickerLaunched(activity)

    private fun bringSetupToFront() {
        if (activity.isFinishing || activity.isDestroyed) return
        val now = SystemClock.uptimeMillis()
        if (now - lastBringUptimeMs < BRING_DEBOUNCE_MS) {
            moveOwnTaskToFront()
            return
        }
        lastBringUptimeMs = now
        moveOwnTaskToFront()
        if (activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
            activity.hasWindowFocus()
        ) {
            return
        }
        val intent = SetupFlowIntents.intentForStep(
            activity,
            SetupFlowLauncher.SetupStep.LAUNCHER_PERMISSION
        )?.apply {
            addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        } ?: return
        try {
            activity.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    private fun moveOwnTaskToFront() {
        try {
            val manager = activity.getSystemService(ActivityManager::class.java) ?: return
            val task = manager.appTasks.firstOrNull { appTask ->
                appTask.taskInfo?.taskId == activity.taskId
            } ?: manager.appTasks.firstOrNull()
            task?.moveToFront()
        } catch (_: Exception) {
        }
    }

    private fun registerHomeRecentReceiver() {
        if (receiverRegistered || canLeaveSetup()) return
        try {
            ContextCompat.registerReceiver(
                activity,
                homeRecentReceiver,
                IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
                ContextCompat.RECEIVER_EXPORTED
            )
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterHomeRecentReceiver() {
        if (!receiverRegistered) return
        try {
            activity.unregisterReceiver(homeRecentReceiver)
        } catch (_: Exception) {
        }
        receiverRegistered = false
    }

    private companion object {
        const val BRING_DEBOUNCE_MS = 350L
        const val EXTRA_REASON = "reason"
        const val REASON_HOME_KEY = "homekey"
        const val REASON_RECENT_APPS = "recentapps"
    }
}
