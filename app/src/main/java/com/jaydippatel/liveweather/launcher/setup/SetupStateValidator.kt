package com.jaydippatel.liveweather.launcher.setup

import android.content.Context
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher.SetupStep

/**
 * Resolves which onboarding step is next by inspecting persisted flags in order.
 *
 * Checks in order:
 * 1. Is this app the default launcher?       → if not → LAUNCHER_PERMISSION
 * 2. Has the user selected a language?       → if not → LANGUAGE
 * 3. Has location onboarding been shown?     → if not → LOCATION
 * 4. Has the app home been visited once?     → if not → MAIN_INTRO
 * 5. Everything done                         →           COMPLETED
 */
object SetupStateValidator {

    fun resolveNextPendingStep(context: Context): SetupStep {
        if (!LauncherHelper.isDefaultLauncher(context)) return SetupStep.LAUNCHER_PERMISSION
        if (!LauncherHelper.isLanguageSelected(context))  return SetupStep.LANGUAGE
        if (!LauncherHelper.isLocationOnboardingShown(context)) return SetupStep.LOCATION
        if (!isMainIntroComplete(context) && !SetupPrefs.isOnboardingCompleted(context)) {
            return SetupStep.MAIN_INTRO
        }
        return SetupStep.COMPLETED
    }

    fun isMainIntroComplete(context: Context): Boolean {
        return context
            .getSharedPreferences("launcher_setup_prefs", Context.MODE_PRIVATE)
            .getBoolean("main_intro_completed", false)
    }

    fun markMainIntroCompleted(context: Context) {
        context
            .getSharedPreferences("launcher_setup_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("main_intro_completed", true)
            .apply()
    }
}
