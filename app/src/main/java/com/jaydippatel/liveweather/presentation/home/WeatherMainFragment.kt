package com.jaydippatel.liveweather.presentation.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.jaydippatel.liveweather.launcher.ui.main.MainFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityMainBinding
import com.jaydippatel.liveweather.presentation.radar.RadarMapFragment
import dagger.hilt.android.AndroidEntryPoint

/**
 * Embedded 4-tab weather UI hosted inside [com.jaydippatel.launcher.ui.main.MainFragment]
 * when the user swipes right from the launcher home screen.
 */
@AndroidEntryPoint
class WeatherMainFragment : Fragment(), MainTabNavigator, MainFragment.WeatherTabHost {

    private var _binding: ActivityMainBinding? = null
    private val binding get() = _binding!!

    private val homeViewModel: HomeViewModel by activityViewModels()
    private var pendingTabId: Int? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = ActivityMainBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupBottomNavigationInsets()
        setupBottomNavigation()
        if (savedInstanceState == null) {
            selectTab(pendingTabId ?: R.id.nav_home)
            pendingTabId = null
        }
        homeViewModel.loadInitialWeatherIfNeeded()
    }

    private fun setupBottomNavigationInsets() {
        val bottomNavigation = binding.bottomNavigation
        val initialBottomPadding = bottomNavigation.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomNavigation) { view, insets ->
            val bottomInset = if (insets.isVisible(WindowInsetsCompat.Type.navigationBars())) {
                insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            } else {
                0
            }
            view.setPadding(
                view.paddingLeft,
                view.paddingTop,
                view.paddingRight,
                initialBottomPadding + bottomInset
            )
            insets
        }
        ViewCompat.requestApplyInsets(bottomNavigation)
    }

    override fun selectWeatherTab(tabIndex: Int) {
        val tabId = when (tabIndex) {
            MainFragment.TAB_HOURLY -> R.id.nav_hourly
            MainFragment.TAB_DAILY -> R.id.nav_daily
            MainFragment.TAB_RADAR -> R.id.nav_radar
            else -> R.id.nav_home
        }
        if (_binding == null) {
            pendingTabId = tabId
        } else {
            selectTab(tabId)
        }
    }

    override fun handleBackPress(): Boolean {
        val current = _binding ?: return false
        if (current.bottomNavigation.selectedItemId != R.id.nav_home) {
            selectTab(R.id.nav_home)
            return true
        }
        return false
    }

    override fun selectTab(tabId: Int) {
        val current = _binding ?: return
        if (current.bottomNavigation.selectedItemId != tabId) {
            current.bottomNavigation.selectedItemId = tabId
        } else {
            showFragmentForTab(tabId)
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            showFragmentForTab(item.itemId)
            true
        }
    }

    private fun showFragmentForTab(tabId: Int) {
        val tag = "tab_$tabId"
        val existing = childFragmentManager.findFragmentByTag(tag)
        val fragment: Fragment = existing ?: when (tabId) {
            R.id.nav_home -> HomeFragment()
            R.id.nav_hourly -> HourlyForecastFragment()
            R.id.nav_daily -> DailyForecastFragment()
            R.id.nav_radar -> RadarMapFragment()
            else -> HomeFragment()
        }
        childFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment, tag)
            .commit()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }
}
