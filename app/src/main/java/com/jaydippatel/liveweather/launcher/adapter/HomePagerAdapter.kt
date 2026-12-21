package com.jaydippatel.liveweather.launcher.adapter

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.jaydippatel.liveweather.launcher.setup.LauncherHelper
import com.jaydippatel.liveweather.presentation.tabs.RightDrawerFragment


/**
 * ViewPager2 adapter for the two-page launcher home.
 *
 * Page layout:
 *   PAGE_HOME (0)        → [DesktopPageFragment]  — Default landing; set via setCurrentItem(PAGE_HOME, false)
 *   PAGE_APP_LIBRARY (1) → [AppFolderFragment]    — Reached by swiping right-to-left
 *
 * The weather-app / onboarding screen (PAGE_MAIN) is NOT a real pager page.
 * It opens via the swipe-right gesture handler in [HomeShellActivity] which either:
 *   • resumes the next pending onboarding step (if incomplete), or
 *   • shows [MainFragment] inside the activity (if onboarding is complete).
 *
 * [getItemId] encodes the saved locale tag so the adapter recreates fragments
 * when the user changes language mid-session.
 */
class HomePagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    private val languageTag: String = LauncherHelper.getSelectedLanguageCode(activity)

    override fun getItemCount(): Int = 2

    override fun createFragment(position: Int): Fragment {
        return when (position) {
            PAGE_HOME        -> com.jaydippatel.liveweather.launcher.ui.desktop.DesktopPageFragment()
            PAGE_APP_LIBRARY -> RightDrawerFragment()
            else             -> com.jaydippatel.liveweather.launcher.ui.desktop.DesktopPageFragment()
        }
    }

    override fun getItemId(position: Int): Long {
        return (languageTag.hashCode().toLong() shl 8) or position.toLong()
    }

    override fun containsItem(itemId: Long): Boolean {
        val tagHash  = (itemId shr 8).toInt()
        val position = (itemId and 0xFF).toInt()
        return tagHash == languageTag.hashCode() && position in 0 until itemCount
    }

    companion object {
        const val PAGE_HOME        = 0
        const val PAGE_APP_LIBRARY = 1

        /**
         * Virtual constant — the weather app / onboarding screen is not a pager page;
         * it is opened by the swipe-right gesture handler in HomeShellActivity.
         */
    }
}
