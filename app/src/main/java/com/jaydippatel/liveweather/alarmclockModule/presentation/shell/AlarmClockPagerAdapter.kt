package com.jaydippatel.liveweather.alarmclockModule.presentation.shell

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.jaydippatel.liveweather.alarmclockModule.presentation.alarm.AlarmFragment
import com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock.WorldClockFragment

class AlarmClockPagerAdapter(activity: FragmentActivity) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = 2

    override fun createFragment(position: Int): Fragment {
        return if (position == PAGE_ALARM) AlarmFragment() else WorldClockFragment()
    }

    companion object {
        const val PAGE_ALARM = 0
        const val PAGE_CLOCK = 1
    }
}
