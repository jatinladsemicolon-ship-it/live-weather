package com.jaydippatel.liveweather.recentAppsModule.presentation

import android.content.Context
import android.content.pm.PackageManager
import com.jaydippatel.liveweather.recentAppsModule.domain.model.RecentApp
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class RecentAppsUiMapper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun map(apps: List<RecentApp>): List<RecentAppUi> {
        val packageManager = context.packageManager
        return apps.mapNotNull { app ->
            runCatching {
                val info = packageManager.getApplicationInfo(app.packageName, 0)
                RecentAppUi(
                    packageName = app.packageName,
                    label = packageManager.getApplicationLabel(info).toString(),
                    icon = packageManager.getApplicationIcon(info),
                    lastOpenedTime = app.lastOpenedTime
                )
            }.getOrNull()
        }
    }

    fun isLaunchable(packageName: String): Boolean {
        return context.packageManager.getLaunchIntentForPackage(packageName) != null
    }
}
