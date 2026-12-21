package com.jaydippatel.liveweather.presentation.tabs

enum class DrawerTab {
    DIALER,
    QUICK_ACTION,
    TOOLS;

    companion object {
        fun fromPosition(position: Int): DrawerTab = entries.getOrElse(position) { DIALER }
    }
}
