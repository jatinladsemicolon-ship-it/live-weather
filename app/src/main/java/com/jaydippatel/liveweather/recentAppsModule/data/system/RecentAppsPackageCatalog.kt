package com.jaydippatel.liveweather.recentAppsModule.data.system

import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentAppsPackageCatalog @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun ownPackageName(): String = context.packageName

    fun isLaunchable(packageName: String): Boolean {
        val trimmed = packageName.trim()
        if (trimmed.isEmpty()) return false
        return try {
            val packageManager = context.packageManager
            if (packageManager.getLaunchIntentForPackage(trimmed) == null) return false
            packageManager.getApplicationInfo(trimmed, 0).enabled
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
