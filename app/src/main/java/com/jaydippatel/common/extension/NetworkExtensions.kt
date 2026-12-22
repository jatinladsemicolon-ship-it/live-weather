package com.jaydippatel.common.extension

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings

fun Context.hasInternetConnection(): Boolean {
    val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

fun Context.openNetworkSettings() {
    val wirelessSettings = Intent(Settings.ACTION_WIRELESS_SETTINGS)
    if (wirelessSettings.resolveActivity(packageManager) != null) {
        startActivity(wirelessSettings)
        return
    }
    runCatching { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
}
