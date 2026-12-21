package com.jaydippatel.liveweather.launcher.setup

import android.app.Activity
import android.content.Context

/**
 * Single entry-point for checking and advancing the launcher onboarding flow.
 *
 * Setup order for Live Weather launcher:
 *   LAUNCHER_PERMISSION → LANGUAGE → LOCATION → MAIN_INTRO → COMPLETED
 *
 * Each step maps to an existing app screen:
 *  - LAUNCHER_PERMISSION  → ObPermissionActivity  (set app as default launcher)
 *  - LANGUAGE             → LanguageActivity
 *  - LOCATION             → LocationPermissionActivity
 *  - MAIN_INTRO           → MainActivity (first weather screen visit)
 *  - COMPLETED            → DesktopPageFragment is the permanent landing page
 */
object SetupFlowLauncher {

    fun isSetupIncomplete(context: Context): Boolean =
        SetupStateValidator.resolveNextPendingStep(context) != SetupStep.COMPLETED

    fun resolveNextStep(context: Context): SetupStep =
        SetupStateValidator.resolveNextPendingStep(context)

    /**
     * Launches the next pending setup screen from [activity].
     * Returns true if a screen was started, false if setup is complete.
     */
    fun launchPendingStep(activity: Activity): Boolean {
        if (!isSetupIncomplete(activity)) return false
        val step = resolveNextStep(activity)
        if (step == SetupStep.COMPLETED) return false
        val intent = SetupFlowIntents.intentForStep(activity, step) ?: return false
        activity.startActivity(intent)
        return true
    }

    enum class SetupStep {
        LAUNCHER_PERMISSION,
        LANGUAGE,
        LOCATION,
        MAIN_INTRO,
        COMPLETED
    }
}
