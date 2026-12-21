package com.jaydippatel.liveweather.presentation.tabs

import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter

class TabPagerAdapter(fragment: Fragment) : FragmentStateAdapter(fragment) {

    override fun getItemCount(): Int = DrawerTab.entries.size

    override fun createFragment(position: Int): Fragment {
        return when (DrawerTab.fromPosition(position)) {
            DrawerTab.DIALER -> DialerFragment()
            DrawerTab.QUICK_ACTION -> QuickActionFragment()
            DrawerTab.TOOLS -> ToolsFragment()
        }
    }
}
