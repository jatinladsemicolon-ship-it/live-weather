package com.jaydippatel.liveweather.launcher.ui

/**
 * Contract between launcher fragments and the hosting activity ([LauncherHostActivity]).
 * Decouples Phase 3 fragments from Phase 6 activity implementation.
 */
interface LauncherShellHost {
    fun showAllApps()
    fun openAppLibrary()
    fun hideAllApps()
    fun isAllAppsOpen(): Boolean
    fun applyAllAppsSystemBars()
    fun applyWallpaperBarsIfCurrentPage()
    fun isMainFragmentSelected(): Boolean
    fun refreshLocaleIfNeeded(): Boolean
    fun shouldDeferMainPageSetup(): Boolean
    fun launchSetupForMainPage()
    fun closeMainFragment()
    fun openMainOrSetup()
    fun openWeatherTab(tabIndex: Int)
    fun addAppToHomeScreen(packageName: String): Int
}
