package com.jaydippatel.liveweather.recentAppsModule.presentation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityRecentAppsBinding
import com.jaydippatel.liveweather.launcher.LauncherActivity
import com.jaydippatel.liveweather.launcher.LauncherHostActivity
import com.jaydippatel.liveweather.launcher.util.AppManager
import dagger.hilt.android.AndroidEntryPoint
import java.lang.ref.WeakReference
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RecentAppsActivity : BaseActivity<ActivityRecentAppsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityRecentAppsBinding
        get() = ActivityRecentAppsBinding::inflate

    private val viewModel: RecentAppsViewModel by viewModels()
    private val listAdapter = RecentAppsAdapter { app ->
        ignoreRecentsUntil = SystemClock.uptimeMillis() + IGNORE_RECENTS_AFTER_LAUNCH_MS
        viewModel.launchApp(app.packageName) { packageName ->
            AppManager.launchApp(this, packageName)
        }
    }

    private var systemDialogReceiverRegistered = false
    private var ignoreRecentsUntil = 0L

    private val systemDialogReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != Intent.ACTION_CLOSE_SYSTEM_DIALOGS) return
            when (intent.getStringExtra(EXTRA_REASON)) {
                REASON_RECENT_APPS -> onRecentsSignal()
                REASON_HOME_KEY -> openHome()
            }
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        activeInstance = WeakReference(this)
        registerSystemDialogReceiver()
        setupList()
        setupClicks()
        observeViewModel()
        viewModel.reload()
    }

    override fun onResume() {
        super.onResume()
        viewModel.reload()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.reload()
    }

    override fun onBackPress(): Boolean {
        finish()
        return true
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_APP_SWITCH) {
            if (event.action == KeyEvent.ACTION_DOWN &&
                event.repeatCount == 0 &&
                SystemClock.uptimeMillis() >= ignoreRecentsUntil
            ) {
                releaseForSystemRecents()
            }
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onDestroy() {
        if (systemDialogReceiverRegistered) {
            runCatching { unregisterReceiver(systemDialogReceiver) }
            systemDialogReceiverRegistered = false
        }
        if (activeInstance?.get() === this) {
            activeInstance = null
        }
        super.onDestroy()
    }

    private fun setupList() {
        binding.rvRecentApps.layoutManager =
            LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.rvRecentApps.adapter = listAdapter
        binding.rvRecentApps.itemAnimator = null
    }

    private fun setupClicks() {
        binding.btnClose.setOnClickListener { viewModel.onClose() }
        binding.rowAllApps.setOnClickListener { viewModel.onAllApps() }
        binding.rowHomeScreen.setOnClickListener { viewModel.onHome() }
        binding.btnGrantUsageAccess.setOnClickListener { viewModel.onGrantUsageAccess() }
        binding.btnClearRecent.setOnClickListener { confirmClear() }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: RecentAppsUiState) {
        listAdapter.submitList(state.apps)
        binding.rvRecentApps.isVisible = state.apps.isNotEmpty()
        binding.layoutEmpty.isVisible = state.isEmpty
        binding.layoutUsageAccess.isVisible = state.showUsageAccessPrompt
        binding.btnClearRecent.isVisible = state.apps.isNotEmpty()
    }

    private fun handleEvent(event: RecentAppsEvent) {
        when (event) {
            RecentAppsEvent.CloseScreen -> finish()
            RecentAppsEvent.OpenAllApps -> openAllApps()
            RecentAppsEvent.OpenHome -> openHome()
            RecentAppsEvent.OpenUsageAccessSettings -> openUsageAccessSettings()
            RecentAppsEvent.LaunchFailed -> showToast(getString(R.string.recent_apps_launch_failed))
        }
    }

    private fun confirmClear() {
        GenericDialog.newInstance(
            title = getString(R.string.recent_apps_clear_title),
            message = getString(R.string.recent_apps_clear_message),
            positiveLabel = getString(R.string.recent_apps_clear_confirm),
            negativeLabel = getString(R.string.cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.city_remove)
        ).apply {
            setListeners(onConfirm = { viewModel.clearHistory() })
        }.show(supportFragmentManager, TAG_CLEAR)
    }

    private fun onRecentsSignal() {
        if (isFinishing || isDestroyed) return
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (SystemClock.uptimeMillis() < ignoreRecentsUntil) return
        releaseForSystemRecents()
    }

    private fun releaseForSystemRecents() {
        if (isFinishing || isDestroyed) return
        markHandOffToSystemRecents()
        finish()
        overridePendingTransition(0, 0)
    }

    private fun openAllApps() {
        startActivity(
            Intent(this, LauncherActivity::class.java).apply {
                putExtra(LauncherHostActivity.EXTRA_OPEN_ALL_APPS, true)
                addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            }
        )
        finish()
    }

    private fun openHome() {
        startActivity(
            Intent(this, LauncherActivity::class.java).apply {
                addCategory(Intent.CATEGORY_HOME)
                addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
        )
        finish()
        overridePendingTransition(0, 0)
    }

    private fun openUsageAccessSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    private fun registerSystemDialogReceiver() {
        try {
            ContextCompat.registerReceiver(
                this,
                systemDialogReceiver,
                IntentFilter(Intent.ACTION_CLOSE_SYSTEM_DIALOGS),
                ContextCompat.RECEIVER_EXPORTED
            )
            systemDialogReceiverRegistered = true
        } catch (_: Exception) {
        }
    }

    companion object {
        const val EXTRA_OPEN_ALL_APPS = "extra_open_all_apps"
        private const val TAG_CLEAR = "tag_recent_apps_clear"
        private const val EXTRA_REASON = "reason"
        private const val REASON_RECENT_APPS = "recentapps"
        private const val REASON_HOME_KEY = "homekey"
        private const val IGNORE_RECENTS_AFTER_LAUNCH_MS = 1500L
        private const val HAND_OFF_TO_SYSTEM_RECENTS_MS = 2000L

        @Volatile
        private var handOffToSystemRecentsUntilUptime = 0L

        @Volatile
        private var activeInstance: WeakReference<RecentAppsActivity>? = null

        fun shouldSuppressLauncherRecentsOpen(): Boolean {
            return SystemClock.uptimeMillis() < handOffToSystemRecentsUntilUptime
        }

        private fun markHandOffToSystemRecents() {
            handOffToSystemRecentsUntilUptime =
                SystemClock.uptimeMillis() + HAND_OFF_TO_SYSTEM_RECENTS_MS
        }

        fun dismissIfOpen() {
            val activity = activeInstance?.get() ?: return
            if (activity.isFinishing || activity.isDestroyed) return
            activity.finish()
        }

        fun start(context: Context) {
            val intent = Intent(context, RecentAppsActivity::class.java).apply {
                if (context !is android.app.Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            }
            context.startActivity(intent)
        }
    }
}
