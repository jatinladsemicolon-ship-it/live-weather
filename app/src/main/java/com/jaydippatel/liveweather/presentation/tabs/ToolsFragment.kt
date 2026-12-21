package com.jaydippatel.liveweather.presentation.tabs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseFragment
import com.jaydippatel.liveweather.alarmclockModule.presentation.shell.AlarmClockActivity
import com.jaydippatel.liveweather.alarmclockModule.presentation.shell.AlarmClockPagerAdapter
import com.jaydippatel.liveweather.calculatorModule.presentation.calculator.CalculatorActivity
import com.jaydippatel.liveweather.calendarModule.presentation.CalendarActivity
import com.jaydippatel.liveweather.databinding.FragmentToolsBinding
import com.jaydippatel.liveweather.flashlightModule.FlashLightActivity
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ToolsFragment : BaseFragment<FragmentToolsBinding>() {

    override val bindingInflater: (LayoutInflater, ViewGroup?, Boolean) -> FragmentToolsBinding
        get() = FragmentToolsBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) = with(binding) {
        layoutCalculator.setOnClickListener {
            requireContext().launchActivity<CalculatorActivity>()
        }
        layoutCalendar.setOnClickListener {
            requireContext().launchActivity<CalendarActivity>()
        }
        layoutAlarm.setOnClickListener {
            requireContext().launchActivity<AlarmClockActivity>()
        }
        layoutWorldClock.setOnClickListener {
            requireContext().launchActivity<AlarmClockActivity> {
                putInt(AlarmClockActivity.EXTRA_START_PAGE, AlarmClockPagerAdapter.PAGE_CLOCK)
            }
        }
        layoutFlashlight.setOnClickListener {
            requireContext().launchActivity<FlashLightActivity>()
        }
        layoutAppLibrary.setOnClickListener {
            (activity as? LauncherShellHost)?.openAppLibrary()
        }
    }
}
