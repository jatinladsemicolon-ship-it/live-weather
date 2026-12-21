package com.jaydippatel.liveweather.launcher.setup

import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.launcher.setup.SetupFlowLauncher.SetupStep

/**
 * Constructs navigation [Intent]s for each onboarding step.
 *
 * The `:launcher` module cannot directly import `:app` activity classes (circular
 * dependency), so intents are built using fully-qualified class-name strings and
 * [Intent.FLAG_ACTIVITY_NO_ANIMATION] to give a seamless "resume" feel.
 *
 * To add a new step: add the class name constant and a branch in [intentForStep].
 */
object SetupFlowIntents {

    // Fully-qualified class names from :app — avoids circular module dependency
    private const val CLS_OB_PERMISSION =
        "com.jaydippatel.liveweather.presentation.permissions.ObPermissionActivity"
    private const val CLS_LANGUAGE =
        "com.jaydippatel.liveweather.presentation.language.LanguageActivity"
    private const val CLS_LOCATION_PERMISSION =
        "com.jaydippatel.liveweather.presentation.permissions.LocationPermissionActivity"
    private const val CLS_MAIN =
        "com.jaydippatel.liveweather.presentation.home.MainActivity"
    private const val CLS_SPLASH =
        "com.jaydippatel.liveweather.presentation.splash.SplashActivity"

    const val EXTRA_LAUNCHED_FROM_LAUNCHER = "launched_from_launcher"
    const val EXTRA_NO_TRANSITION = "no_transition"

    fun intentForStep(context: Context, step: SetupStep): Intent? {
        val className = when (step) {
            SetupStep.LAUNCHER_PERMISSION -> CLS_OB_PERMISSION
            SetupStep.LANGUAGE            -> CLS_LANGUAGE
            SetupStep.LOCATION            -> CLS_LOCATION_PERMISSION
            SetupStep.MAIN_INTRO          -> CLS_MAIN
            SetupStep.COMPLETED           -> return null
        }
        return try {
            Intent().apply {
                setClassName(context, className)
                putExtra(EXTRA_LAUNCHED_FROM_LAUNCHER, true)
                putExtra(EXTRA_NO_TRANSITION, true)
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_NO_ANIMATION
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    fun splashIntent(context: Context): Intent =
        Intent().apply {
            setClassName(context, CLS_SPLASH)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

    /**
     * Intent used to bring the launcher home to the foreground after the user
     * completes or exits a setup screen.
     */
    fun launcherHomeIntent(context: Context, launcherActivityClass: Class<*>): Intent =
        Intent(context, launcherActivityClass).apply {
            putExtra(EXTRA_NO_TRANSITION, true)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
        }
}
