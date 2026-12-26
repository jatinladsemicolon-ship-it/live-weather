package com.jaydippatel.liveweather.Receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.jaydippatel.liveweather.recentAppsModule.data.RecentAppsLaunchRecorder

/**
 * Listens for package installation, removal, and updates.
 * Fragments register listeners to refresh app lists when packages change.
 */
public object PackageChangeReceiver : BroadcastReceiver() {

    private val listeners = mutableSetOf<(Context, String, String) -> Unit>()
    private val registeredContexts = mutableSetOf<Context>()

    fun addListener(listener: (Context, String, String) -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: (Context, String, String) -> Unit) {
        listeners.remove(listener)
    }

    fun register(context: Context) {
        if (registeredContexts.contains(context)) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_FULLY_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        context.applicationContext.registerReceiver(this, filter)
        registeredContexts.add(context)
    }

    fun unregister(context: Context) {
        if (!registeredContexts.contains(context)) return
        try {
            context.applicationContext.unregisterReceiver(this)
        } catch (_: Exception) {}
        registeredContexts.remove(context)
    }

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action ?: return
        val packageName = intent.data?.schemeSpecificPart ?: return
        val replacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        if (!replacing &&
            (action == Intent.ACTION_PACKAGE_REMOVED || action == Intent.ACTION_PACKAGE_FULLY_REMOVED)
        ) {
            RecentAppsLaunchRecorder.removePackage(context, packageName)
        }
        listeners.forEach { it(context, action, packageName) }
    }
}
