package com.jaydippatel.liveweather.launcher

import android.content.Intent
import android.os.Bundle
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher
import com.jaydippatel.liveweather.launcher.store.HomeGridStore
import dagger.hilt.android.AndroidEntryPoint

/**
 * Primary `CATEGORY_HOME` / `CATEGORY_LAUNCHER` entry-point activity.
 *
 * Inherits the two-page launcher shell from [LauncherHostActivity] and coordinates
 * first-launch gesture hints and onboarding resume state.
 */
@AndroidEntryPoint
class LauncherActivity : LauncherHostActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        scheduleFirstLaunchGestureHintsIfNeeded()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasCategory(Intent.CATEGORY_HOME)) {
            showHomeSlide(animate = false)
            gestureHintsController.onHomeIntentWhileActive()
        }
        // Recents Home/All Apps extras are handled by LauncherHostActivity.onNewIntent.
        scheduleFirstLaunchGestureHintsIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        showFirstLaunchGestureHintsIfNeeded()
    }

    private fun scheduleFirstLaunchGestureHintsIfNeeded() {
        if (HomeGridStore(this).homeGestureHintsCompleted) return
        binding.root.post { showFirstLaunchGestureHintsIfNeeded() }
    }

    private fun showFirstLaunchGestureHintsIfNeeded() {
        if (HomeGridStore(this).homeGestureHintsCompleted) return
        gestureHintsController.maybeStart(ignoreSetupIncomplete = true)
    }

    fun resolveNextPendingSetupStep(): SetupFlowLauncher.SetupStep =
        SetupFlowLauncher.resolveNextStep(this)

    fun isFirstRunSetupIncomplete(): Boolean =
        SetupFlowLauncher.isSetupIncomplete(this)
}
