package com.jaydippatel.liveweather.presentation.home

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityMainBinding
import com.jaydippatel.liveweather.launcher.setup.LauncherHelper
import com.jaydippatel.liveweather.launcher.setup.SetupPrefs
import com.jaydippatel.liveweather.launcher.setup.SetupStateValidator
import com.jaydippatel.liveweather.presentation.permissions.ObPermissionActivity
import com.jaydippatel.liveweather.presentation.radar.RadarMapFragment
import com.jaydippatel.liveweather.presentation.search.SearchLocationActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : BaseActivity<ActivityMainBinding>(), MainTabNavigator {

    override val bindingInflater: (LayoutInflater) -> ActivityMainBinding
        get() = ActivityMainBinding::inflate

    private val homeViewModel: HomeViewModel by viewModels()

    override fun onBackPress(): Boolean {
        if (binding.bottomNavigation.selectedItemId != R.id.nav_home) {
            selectTab(R.id.nav_home)
            return true
        }
        return false
    }

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onResume() {
        super.onResume()
        if (!LauncherHelper.isDefaultLauncher(this)) {
            launchActivity<ObPermissionActivity>(finishCurrent = true)
            return
        }
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        SetupStateValidator.markMainIntroCompleted(this)
        SetupPrefs.markOnboardingCompleted(this)
        setupBottomNavigationInsets()
        setupBottomNavigation()
        if (savedInstanceState == null) {
            selectTab(resolveNotificationTab(intent))
        } else {
            homeViewModel.loadInitialWeatherIfNeeded()
        }
        val handled = handleLocationIntent(intent)
        if (!handled) {
            fetchGpsLocationIfPermitted()
        }
    }

    private fun setupBottomNavigationInsets() {
        val root = binding.root
        val bottomNavigation = binding.bottomNavigation
        val initialBottomNavigationPadding = bottomNavigation.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val statusBars = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(
                statusBars.left,
                statusBars.top,
                statusBars.right,
                0
            )
            insets
        }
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
                initialBottomNavigationPadding + bottomInset
            )
            insets
        }
        ViewCompat.requestApplyInsets(root)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra(EXTRA_NOTIFICATION_TAB_ID)) {
            selectTab(resolveNotificationTab(intent))
        }
        handleLocationIntent(intent)
    }

    private fun resolveNotificationTab(intent: Intent): Int {
        val requestedTab = intent.getIntExtra(EXTRA_NOTIFICATION_TAB_ID, R.id.nav_home)
        return when (requestedTab) {
            R.id.nav_hourly, R.id.nav_daily, R.id.nav_radar -> requestedTab
            else -> R.id.nav_home
        }
    }

    override fun selectTab(tabId: Int) {
        if (binding.bottomNavigation.selectedItemId != tabId) {
            binding.bottomNavigation.selectedItemId = tabId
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
        val existing = supportFragmentManager.findFragmentByTag(tag)
        val fragment: Fragment = existing ?: when (tabId) {
            R.id.nav_home -> HomeFragment()
            R.id.nav_hourly -> HourlyForecastFragment()
            R.id.nav_daily -> DailyForecastFragment()
            R.id.nav_radar -> RadarMapFragment()
            else -> HomeFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, fragment, tag)
            .commit()
    }

    private fun handleLocationIntent(intent: Intent?): Boolean {
        val extras = intent?.extras ?: return false
        val lat = extras.getDouble(SearchLocationActivity.EXTRA_LAT, Double.NaN)
        val lon = extras.getDouble(SearchLocationActivity.EXTRA_LON, Double.NaN)
        val cityName = extras.getString(SearchLocationActivity.EXTRA_CITY_NAME).orEmpty()

        val query = when {
            !lat.isNaN() && !lon.isNaN() -> "$lat,$lon"
            cityName.isNotBlank() -> cityName
            else -> return false
        }
        if (intent.getBooleanExtra(EXTRA_TEMPORARY_CITY_SELECTION, false)) {
            homeViewModel.loadWeatherTemporarily(query)
        } else {
            homeViewModel.loadWeatherForSelection(query)
        }
        return true
    }

    @Suppress("DEPRECATION")
    private fun fetchGpsLocationIfPermitted() {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!fineGranted && !coarseGranted) return

        val locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return
        val gpsLocation = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER)
        val networkLocation = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        val lastLocation = gpsLocation ?: networkLocation

        if (lastLocation != null) {
            val gpsQuery = "${lastLocation.latitude},${lastLocation.longitude}"
            homeViewModel.loadWeatherForCurrentLocation(gpsQuery)
        } else {
            val provider = when {
                locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
                locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
                else -> null
            }
            if (provider != null) {
                runCatching {
                    locationManager.requestLocationUpdates(
                        provider,
                        0L,
                        0f,
                        object : LocationListener {
                            override fun onLocationChanged(location: Location) {
                                locationManager.removeUpdates(this)
                                val gpsQuery = "${location.latitude},${location.longitude}"
                                homeViewModel.loadWeatherForCurrentLocation(gpsQuery)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
                            override fun onProviderEnabled(provider: String) {}
                            override fun onProviderDisabled(provider: String) {}
                        },
                        mainLooper
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_TEMPORARY_CITY_SELECTION = "extra_temporary_city_selection"
        const val EXTRA_NOTIFICATION_TAB_ID = "extra_notification_tab_id"
    }
}
