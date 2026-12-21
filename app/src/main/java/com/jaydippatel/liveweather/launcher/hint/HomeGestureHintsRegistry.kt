package com.jaydippatel.liveweather.launcher.hint

/**
 * Process-global flags that signal whether the gesture-hint tour is active.
 *
 * These are intentionally @Volatile singletons (not injected) because the tour
 * state needs to be readable from both the launcher Activity and any fragment
 * without plumbing through the DI graph.
 */
object HomeGestureHintsRegistry {

    /** True while an individual hint step overlay is visible. */
    @Volatile
    var isActive: Boolean = false

    /** True from the moment the tour starts until it fully completes or is skipped. */
    @Volatile
    var tourInProgress: Boolean = false

    fun markTourStarted() {
        tourInProgress = true
        isActive = true
    }

    fun markTourFinished() {
        tourInProgress = false
        isActive = false
    }
}
