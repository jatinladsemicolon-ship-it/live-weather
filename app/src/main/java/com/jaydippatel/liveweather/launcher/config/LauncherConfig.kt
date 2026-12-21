package com.jaydippatel.liveweather.launcher.config

import android.content.Context

class LauncherConfig(context: Context) {
    private val prefs =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "launcher_settings_prefs"
        private const val SEARCH_ENGINE = "search_engine"
        private const val HOME_COLUMN_COUNT = "home_column_count"
        private const val HOME_ROW_COUNT = "home_row_count"
        private const val DRAWER_COLUMN_COUNT = "drawer_column_count"
        private const val SHOW_SEARCH_BAR = "show_search_bar"
        private const val CLOSE_APP_DRAWER = "close_app_drawer"
        private const val AUTO_SHOW_KEYBOARD = "auto_show_keyboard_in_app_drawer"
        private const val SHOW_DRAWER_APP_LABELS = "show_drawer_app_labels"
        private const val SHOW_DRAWER_FAST_SCROLLER = "show_drawer_fast_scroller"
        private const val SHOW_HOME_APP_LABELS = "show_home_app_labels"
        private const val SHOW_TIME_DATE_AT_HOME = "show_time_date_at_home"
        private const val HOME_ICON_SIZE = "home_icon_size"
        private const val HOME_TEXT_SIZE = "home_text_size"
        private const val DRAWER_ICON_SIZE = "drawer_icon_size"
        private const val DRAWER_TEXT_SIZE = "drawer_text_size"
        private const val WAS_DRAWER_SETTINGS_CHANGED = "was_drawer_settings_changed"
        private const val CLOCK_TIME_FORMAT = "clock_time_format"
        private const val CLOCK_DATE_FORMAT = "clock_date_format"
        private const val CLOCK_TIME_COLOR = "clock_time_color"
        private const val CLOCK_DATE_COLOR = "clock_date_color"
        private const val RECENT_PACKAGES = "recent_packages"

        const val DEFAULT_CLOCK_TIME_FORMAT = "12 Hour (hh:mm)"
        const val DEFAULT_CLOCK_DATE_FORMAT = "EEE, d MMMM"
        const val DEFAULT_CLOCK_TIME_COLOR = 0xFFFFFFFF.toInt()
        const val DEFAULT_CLOCK_DATE_COLOR = 0xFFFFFFFF.toInt()
    }

    var searchEngine: String
        get() = prefs.getString(SEARCH_ENGINE, "Google") ?: "Google"
        set(value) = prefs.edit().putString(SEARCH_ENGINE, value).apply()

    var homeColumnCount: Int
        get() = prefs.getInt(HOME_COLUMN_COUNT, 5).coerceIn(4, 7)
        set(value) = prefs.edit().putInt(HOME_COLUMN_COUNT, value.coerceIn(4, 7)).apply()

    var homeRowCount: Int
        get() = prefs.getInt(HOME_ROW_COUNT, 4).coerceIn(2, 10)
        set(value) = prefs.edit().putInt(HOME_ROW_COUNT, value.coerceIn(2, 10)).apply()

    var drawerColumnCount: Int
        get() = prefs.getInt(DRAWER_COLUMN_COUNT, 4).coerceIn(3, 7)
        set(value) = prefs.edit().putInt(DRAWER_COLUMN_COUNT, value.coerceIn(3, 7)).apply()

    var showSearchBar: Boolean
        get() = prefs.getBoolean(SHOW_SEARCH_BAR, true)
        set(value) = prefs.edit().putBoolean(SHOW_SEARCH_BAR, value).apply()

    var closeAppDrawer: Boolean
        get() = prefs.getBoolean(CLOSE_APP_DRAWER, true)
        set(value) = prefs.edit().putBoolean(CLOSE_APP_DRAWER, value).apply()

    var autoShowKeyboardInAppDrawer: Boolean
        get() = prefs.getBoolean(AUTO_SHOW_KEYBOARD, false)
        set(value) = prefs.edit().putBoolean(AUTO_SHOW_KEYBOARD, value).apply()

    var showDrawerAppLabels: Boolean
        get() = prefs.getBoolean(SHOW_DRAWER_APP_LABELS, true)
        set(value) = prefs.edit().putBoolean(SHOW_DRAWER_APP_LABELS, value).apply()

    var showDrawerFastScroller: Boolean
        get() = prefs.getBoolean(SHOW_DRAWER_FAST_SCROLLER, true)
        set(value) = prefs.edit().putBoolean(SHOW_DRAWER_FAST_SCROLLER, value).apply()

    var showHomeAppLabels: Boolean
        get() = prefs.getBoolean(SHOW_HOME_APP_LABELS, true)
        set(value) = prefs.edit().putBoolean(SHOW_HOME_APP_LABELS, value).apply()

    var showTimeDateAtHome: Boolean
        get() = prefs.getBoolean(SHOW_TIME_DATE_AT_HOME, true)
        set(value) = prefs.edit().putBoolean(SHOW_TIME_DATE_AT_HOME, value).apply()

    var homeIconSize: Int
        get() = prefs.getInt(HOME_ICON_SIZE, 48)
        set(value) = prefs.edit().putInt(HOME_ICON_SIZE, value).apply()

    var homeTextSize: Int
        get() = prefs.getInt(HOME_TEXT_SIZE, 12)
        set(value) = prefs.edit().putInt(HOME_TEXT_SIZE, value).apply()

    var drawerIconSize: Int
        get() = prefs.getInt(DRAWER_ICON_SIZE, 58)
        set(value) = prefs.edit().putInt(DRAWER_ICON_SIZE, value).apply()

    var drawerTextSize: Int
        get() = prefs.getInt(DRAWER_TEXT_SIZE, 11)
        set(value) = prefs.edit().putInt(DRAWER_TEXT_SIZE, value).apply()

    var wasDrawerSettingsChanged: Boolean
        get() = prefs.getBoolean(WAS_DRAWER_SETTINGS_CHANGED, false)
        set(value) = prefs.edit().putBoolean(WAS_DRAWER_SETTINGS_CHANGED, value).apply()

    var clockTimeFormat: String
        get() = prefs.getString(CLOCK_TIME_FORMAT, DEFAULT_CLOCK_TIME_FORMAT) ?: DEFAULT_CLOCK_TIME_FORMAT
        set(value) = prefs.edit().putString(CLOCK_TIME_FORMAT, value).apply()

    var clockDateFormat: String
        get() = prefs.getString(CLOCK_DATE_FORMAT, DEFAULT_CLOCK_DATE_FORMAT) ?: DEFAULT_CLOCK_DATE_FORMAT
        set(value) = prefs.edit().putString(CLOCK_DATE_FORMAT, value).apply()

    var clockTimeColor: Int
        get() = prefs.getInt(CLOCK_TIME_COLOR, DEFAULT_CLOCK_TIME_COLOR)
        set(value) = prefs.edit().putInt(CLOCK_TIME_COLOR, value).apply()

    var clockDateColor: Int
        get() = prefs.getInt(CLOCK_DATE_COLOR, DEFAULT_CLOCK_DATE_COLOR)
        set(value) = prefs.edit().putInt(CLOCK_DATE_COLOR, value).apply()

    var recentPackages: List<String>
        get() = prefs.getString(RECENT_PACKAGES, null)
            .orEmpty()
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        set(value) = prefs.edit().putString(RECENT_PACKAGES, value.joinToString(",")).apply()

    fun recordRecentApp(packageName: String, maxCount: Int = 8) {
        if (packageName.isBlank()) return
        val updated = recentPackages.toMutableList().apply {
            remove(packageName)
            add(0, packageName)
            while (size > maxCount) {
                removeAt(lastIndex)
            }
        }
        recentPackages = updated
    }

    fun resetToDefaults() {
        prefs.edit()
            .putString(SEARCH_ENGINE, "Google")
            .putInt(HOME_COLUMN_COUNT, 5)
            .putInt(HOME_ROW_COUNT, 4)
            .putInt(DRAWER_COLUMN_COUNT, 4)
            .putBoolean(SHOW_SEARCH_BAR, true)
            .putBoolean(CLOSE_APP_DRAWER, true)
            .putBoolean(AUTO_SHOW_KEYBOARD, false)
            .putBoolean(SHOW_DRAWER_APP_LABELS, true)
            .putBoolean(SHOW_DRAWER_FAST_SCROLLER, true)
            .putBoolean(SHOW_HOME_APP_LABELS, true)
            .putBoolean(SHOW_TIME_DATE_AT_HOME, true)
            .putInt(HOME_ICON_SIZE, 48)
            .putInt(HOME_TEXT_SIZE, 11)
            .putInt(DRAWER_ICON_SIZE, 48)
            .putInt(DRAWER_TEXT_SIZE, 11)
            .putBoolean(WAS_DRAWER_SETTINGS_CHANGED, true)
            .putString(CLOCK_TIME_FORMAT, DEFAULT_CLOCK_TIME_FORMAT)
            .putString(CLOCK_DATE_FORMAT, DEFAULT_CLOCK_DATE_FORMAT)
            .putInt(CLOCK_TIME_COLOR, DEFAULT_CLOCK_TIME_COLOR)
            .putInt(CLOCK_DATE_COLOR, DEFAULT_CLOCK_DATE_COLOR)
            .apply()
    }
}

val Context.launcherConfig: LauncherConfig
    get() = LauncherConfig(this)
