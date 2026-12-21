package com.jaydippatel.liveweather.presentation.tabs

/**
 * The shared drawer search bar does not search. A tap reports the open tab and whether
 * the microphone was used. Each branch is where that tab's destination is opened.
 */
object DrawerSearchRedirect {

    fun open(tab: DrawerTab, @Suppress("UNUSED_PARAMETER") voice: Boolean) {
        when (tab) {
            DrawerTab.DIALER -> Unit
            DrawerTab.QUICK_ACTION -> Unit
            DrawerTab.TOOLS -> Unit
        }
    }
}
