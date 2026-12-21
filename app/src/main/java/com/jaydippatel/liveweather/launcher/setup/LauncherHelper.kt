package com.jaydippatel.liveweather.launcher.setup

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.jaydippatel.common.data.preference.AppPreferencesImpl
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Checks whether this app holds the ROLE_HOME (default launcher) role and
 * exposes helpers for requesting it.
 *
 * SMS helpers from the reference are intentionally removed — Live Weather is
 * not a messaging app.
 */
object LauncherHelper {

    /**
     * Returns true when this app is the currently active home application.
     * Uses [RoleManager.ROLE_HOME] on API 29+ and falls back to resolving
     * the CATEGORY_HOME intent on older devices.
     */
    fun isDefaultLauncher(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return roleManager.isRoleHeld(RoleManager.ROLE_HOME)
                }
            } catch (_: Exception) {
            }
        }
        return isPreferredHomePackage(context)
    }

    /**
     * Builds an [Intent] that opens the system role-request dialog for ROLE_HOME.
     * Returns null if the app is already the default launcher.
     */
    fun createRequestDefaultLauncherIntent(context: Context): Intent? {
        if (isDefaultLauncher(context)) return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                val roleManager = context.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
                }
            } catch (_: Exception) {
            }
        }
        // Fallback: open the home-settings picker directly
        return Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    /**
     * Returns true when the user has previously selected a language in onboarding.
     * Reads from `:common-base` [AppPreferencesImpl] (DataStore `live_weather_prefs`).
     */
    fun isLanguageSelected(context: Context): Boolean = runBlocking {
        runCatching {
            AppPreferencesImpl(context.applicationContext)
                .getBoolean("is_language_selected", false)
                .first()
        }.getOrDefault(false)
    }

    /**
     * Returns true when location onboarding has already been shown at least once.
     * Reads from `:common-base` [AppPreferencesImpl] (DataStore `live_weather_prefs`).
     */
    fun isLocationOnboardingShown(context: Context): Boolean = runBlocking {
        runCatching {
            AppPreferencesImpl(context.applicationContext)
                .getBoolean("is_location_onboarding_shown", false)
                .first()
        }.getOrDefault(false)
    }

    /**
     * Returns the saved language code from `:common-base` [AppPreferencesImpl].
     */
    fun getSelectedLanguageCode(context: Context, default: String = "en"): String = runBlocking {
        runCatching {
            AppPreferencesImpl(context.applicationContext)
                .getString("selected_language_code", default)
                .first()
        }.getOrDefault(default)
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private fun isPreferredHomePackage(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolveInfo =
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?: return false
            val pkg = resolveInfo.activityInfo?.packageName ?: return false
            if (pkg == "android") return false
            val activityName = resolveInfo.activityInfo.name.orEmpty()
            if (activityName.contains("ResolverActivity", ignoreCase = true)) return false
            pkg == context.packageName
        } catch (_: Exception) {
            false
        }
    }
}
