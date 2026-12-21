package com.jaydippatel.liveweather.launcher.setup

import android.content.Context
import androidx.core.content.edit

/**
 * SharedPreferences-backed store for all launcher onboarding and setup state.
 *
 * Keys managed here:
 * - onboarding_completed         : user has finished every setup step
 * - continue_onboarding_after_home: launcher home opened mid-onboarding; swipe-right resumes
 * - show_launcher_on_home        : one-shot flag set when returning to home after setup step
 * - last_locked_activity         : class name of the setup screen that was interrupted
 * - set_default_completed        : user has set this app as the default launcher
 * - last_launcher_page           : last visible ViewPager2 page (persists across restarts)
 * - exited_setup_to_launcher     : user pressed back/home during onboarding
 */
object SetupPrefs {

    private const val PREFS = "launcher_setup_prefs"
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
    private const val KEY_CONTINUE_AFTER_HOME = "continue_onboarding_after_home"
    private const val KEY_SHOW_LAUNCHER_ON_HOME = "show_launcher_on_home"
    private const val KEY_LAST_LOCKED_ACTIVITY = "last_locked_activity"
    private const val KEY_SET_DEFAULT_COMPLETED = "set_default_completed"
    private const val KEY_LAST_LAUNCHER_PAGE = "last_launcher_page"
    private const val KEY_EXITED_TO_LAUNCHER = "exited_setup_to_launcher"
    private const val KEY_DEFAULT_PICKER_LAUNCHED = "default_picker_launched"

    private fun Context.prefs() = getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── Onboarding completion ──────────────────────────────────────────────────

    fun isOnboardingCompleted(context: Context): Boolean =
        context.prefs().getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun markOnboardingCompleted(context: Context) {
        context.prefs().edit(commit = true) {
            putBoolean(KEY_ONBOARDING_COMPLETED, true)
            remove(KEY_LAST_LOCKED_ACTIVITY)
            putBoolean(KEY_CONTINUE_AFTER_HOME, false)
        }
    }

    // ── Resume onboarding after landing on home ────────────────────────────────

    /**
     * Called when the user exits a setup screen to the launcher home.
     * The gesture-hint system will show the right-swipe arrow until they complete onboarding.
     */
    fun markContinueOnboardingAfterHome(context: Context) {
        context.prefs().edit(commit = true) { putBoolean(KEY_CONTINUE_AFTER_HOME, true) }
    }

    fun shouldContinueOnboardingAfterHome(context: Context): Boolean =
        context.prefs().getBoolean(KEY_CONTINUE_AFTER_HOME, false)

    /** Returns true and clears the flag atomically if the flag was set. */
    fun consumeContinueOnboardingAfterHome(context: Context): Boolean {
        val prefs = context.prefs()
        if (!prefs.getBoolean(KEY_CONTINUE_AFTER_HOME, false)) return false
        prefs.edit(commit = true) { putBoolean(KEY_CONTINUE_AFTER_HOME, false) }
        return true
    }

    // ── Show-launcher-on-next-home one-shot ────────────────────────────────────

    fun markShowLauncherOnNextHome(context: Context) {
        context.prefs().edit(commit = true) {
            putBoolean(KEY_SHOW_LAUNCHER_ON_HOME, true)
            putBoolean(KEY_CONTINUE_AFTER_HOME, false)
        }
    }

    fun peekShowLauncherOnNextHome(context: Context): Boolean =
        context.prefs().getBoolean(KEY_SHOW_LAUNCHER_ON_HOME, false)

    fun consumeShowLauncherOnNextHome(context: Context): Boolean {
        val prefs = context.prefs()
        if (!prefs.getBoolean(KEY_SHOW_LAUNCHER_ON_HOME, false)) return false
        prefs.edit(commit = true) { putBoolean(KEY_SHOW_LAUNCHER_ON_HOME, false) }
        return true
    }

    // ── Last locked setup activity ─────────────────────────────────────────────

    fun markLastLockedActivity(context: Context, activityClass: String) {
        context.prefs().edit(commit = true) { putString(KEY_LAST_LOCKED_ACTIVITY, activityClass) }
    }

    fun lastLockedActivity(context: Context): String? =
        context.prefs().getString(KEY_LAST_LOCKED_ACTIVITY, null)

    // ── Default launcher grant ─────────────────────────────────────────────────

    fun markSetDefaultCompleted(context: Context) {
        if (isSetDefaultCompleted(context)) return
        context.prefs().edit(commit = true) { putBoolean(KEY_SET_DEFAULT_COMPLETED, true) }
    }

    fun isSetDefaultCompleted(context: Context): Boolean =
        context.prefs().getBoolean(KEY_SET_DEFAULT_COMPLETED, false)

    // ── Last visible ViewPager2 page ───────────────────────────────────────────

    fun saveLastLauncherPage(context: Context, page: Int) {
        context.prefs().edit(commit = true) { putInt(KEY_LAST_LAUNCHER_PAGE, page) }
    }

    fun lastLauncherPage(context: Context, fallback: Int): Int =
        context.prefs().getInt(KEY_LAST_LAUNCHER_PAGE, fallback)

    // ── Exited-to-launcher flag ────────────────────────────────────────────────

    fun markExitedToLauncher(context: Context) {
        context.prefs().edit(commit = true) { putBoolean(KEY_EXITED_TO_LAUNCHER, true) }
    }

    fun clearExitedToLauncher(context: Context) {
        context.prefs().edit(commit = true) { putBoolean(KEY_EXITED_TO_LAUNCHER, false) }
    }

    // ── Default launcher picker continuation ──────────────────────────────────

    fun markDefaultPickerLaunched(context: Context) {
        context.prefs().edit(commit = true) { putBoolean(KEY_DEFAULT_PICKER_LAUNCHED, true) }
    }

    fun clearDefaultPickerLaunched(context: Context) {
        context.prefs().edit(commit = true) { putBoolean(KEY_DEFAULT_PICKER_LAUNCHED, false) }
    }

    fun isDefaultPickerLaunched(context: Context): Boolean =
        context.prefs().getBoolean(KEY_DEFAULT_PICKER_LAUNCHED, false)

    fun consumeDefaultPickerSuccess(context: Context, isDefaultHome: Boolean): Boolean {
        val prefs = context.prefs()
        if (!prefs.getBoolean(KEY_DEFAULT_PICKER_LAUNCHED, false)) return false
        if (!isDefaultHome) return false
        prefs.edit(commit = true) { putBoolean(KEY_DEFAULT_PICKER_LAUNCHED, false) }
        return true
    }

    fun hasExitedToLauncher(context: Context): Boolean =
        context.prefs().getBoolean(KEY_EXITED_TO_LAUNCHER, false)
}
