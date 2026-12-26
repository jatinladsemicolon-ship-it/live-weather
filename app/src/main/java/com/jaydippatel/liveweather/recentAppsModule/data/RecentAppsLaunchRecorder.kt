package com.jaydippatel.liveweather.recentAppsModule.data

import android.content.Context
import android.content.Intent
import com.jaydippatel.liveweather.recentAppsModule.di.RecentAppsEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Bridge for non-Hilt launcher callers such as [com.jaydippatel.liveweather.launcher.util.AppManager]
 * and [com.jaydippatel.liveweather.Receivers.PackageChangeReceiver].
 */
object RecentAppsLaunchRecorder {

    @Volatile
    private var scope: CoroutineScope? = null

    fun recordOpened(context: Context, packageName: String?) {
        val trimmed = packageName?.trim().orEmpty()
        if (trimmed.isEmpty()) return
        launch(context) { entryPoint ->
            entryPoint.recordRecentAppUseCase()(trimmed)
        }
    }

    fun recordFromIntent(context: Context, intent: Intent) {
        val packageName = intent.component?.packageName ?: intent.`package`
        recordOpened(context, packageName)
    }

    fun removePackage(context: Context, packageName: String?) {
        val trimmed = packageName?.trim().orEmpty()
        if (trimmed.isEmpty()) return
        launch(context) { entryPoint ->
            entryPoint.removeRecentAppUseCase()(trimmed)
        }
    }

    private fun launch(
        context: Context,
        block: suspend (RecentAppsEntryPoint) -> Unit
    ) {
        val appContext = context.applicationContext
        runCatching {
            val entryPoint = EntryPointAccessors.fromApplication(
                appContext,
                RecentAppsEntryPoint::class.java
            )
            scopeFor(entryPoint).launch {
                runCatching { block(entryPoint) }
            }
        }
    }

    private fun scopeFor(entryPoint: RecentAppsEntryPoint): CoroutineScope {
        scope?.let { return it }
        synchronized(this) {
            scope?.let { return it }
            val created = CoroutineScope(SupervisorJob() + entryPoint.dispatcherProvider().io)
            scope = created
            return created
        }
    }
}
