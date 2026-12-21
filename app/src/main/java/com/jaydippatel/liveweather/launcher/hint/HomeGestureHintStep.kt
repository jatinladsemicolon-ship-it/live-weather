package com.jaydippatel.liveweather.launcher.hint

/**
 * The three gesture steps shown in the first-launch tutorial overlay.
 *
 * Order matters — steps are shown in [index] order:
 *   0. SWIPE_RIGHT_WEATHER  — swipe left-to-right on the Desktop to reach the weather / onboarding screen
 *   1. SWIPE_LEFT_LIBRARY   — swipe right-to-left to reach the App Library
 *   2. SWIPE_UP_DRAWER      — swipe up to open the full All-Apps drawer
 */
enum class HomeGestureHintStep(val index: Int) {
    SWIPE_RIGHT_WEATHER(0),
    SWIPE_LEFT_LIBRARY(1),
    SWIPE_UP_DRAWER(2);

    companion object {
        fun fromIndex(index: Int): HomeGestureHintStep =
            entries.firstOrNull { it.index == index.coerceIn(0, 2) } ?: SWIPE_RIGHT_WEATHER
    }
}

/**
 * User gesture actions that advance the tutorial state machine.
 */
enum class HomeGestureHintAction {
    SWIPE_RIGHT_TO_WEATHER,
    SWIPE_LEFT_TO_LIBRARY,
    SWIPE_UP_TO_DRAWER
}
