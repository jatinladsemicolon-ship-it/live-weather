package com.jaydippatel.liveweather.presentation.permissions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.databinding.ActivityLocationPermissionBinding
import com.jaydippatel.liveweather.databinding.DialogBackgroundLocationRationaleBinding
import com.jaydippatel.liveweather.databinding.DialogLocationServicesBinding
import com.jaydippatel.liveweather.presentation.home.MainActivity
import com.jaydippatel.liveweather.presentation.search.SearchLocationActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class LocationPermissionActivity : BaseActivity<ActivityLocationPermissionBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityLocationPermissionBinding
        get() = ActivityLocationPermissionBinding::inflate

    override fun shouldHideNavigationBar(): Boolean = true

    private val viewModel: LocationPermissionViewModel by viewModels()
    private var settingsDialog: AlertDialog? = null
    private var backgroundLocationDialog: AlertDialog? = null
    private var locationServicesDialog: AlertDialog? = null
    private var isRedirectedToSettings: Boolean = false

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val foregroundGranted = fineGranted || coarseGranted
        val backgroundGranted = hasBackgroundLocationPermission()
        val locationServiceEnabled = isLocationServiceEnabled()

        viewModel.onPermissionResult(
            foregroundGranted = foregroundGranted,
            backgroundGranted = backgroundGranted,
            isLocationServiceEnabled = locationServiceEnabled
        )
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeUiState()
    }

    override fun onResume() {
        super.onResume()
        if (isRedirectedToSettings) {
            isRedirectedToSettings = false
            viewModel.onReturnedFromSettings(
                foregroundGranted = hasForegroundLocationPermission(),
                backgroundGranted = hasBackgroundLocationPermission(),
                isLocationServiceEnabled = isLocationServiceEnabled()
            )
        }
    }

    override fun onDestroy() {
        dismissAllLocationDialogs()
        super.onDestroy()
    }

    private fun dismissAllLocationDialogs() {
        settingsDialog?.dismiss()
        settingsDialog = null
        backgroundLocationDialog?.dismiss()
        backgroundLocationDialog = null
        locationServicesDialog?.dismiss()
        locationServicesDialog = null
    }

    private fun setupViews() {
        binding.btnUseMyLocation.setOnClickListener {
            viewModel.onUseMyLocationClicked(
                hasForegroundLocationPermission(),
                hasBackgroundLocationPermission(),
                shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) ||
                    shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION),
                isLocationServiceEnabled()
            )
        }
        binding.btnSearchManually.setOnClickListener {
            viewModel.onSearchManuallyClicked()
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        if (state.showSettingsDialog) {
                            showSettingsDialog()
                        } else {
                            settingsDialog?.dismiss()
                            settingsDialog = null
                        }

                        if (state.showBackgroundLocationDialog) {
                            showBackgroundLocationDialog()
                        } else {
                            backgroundLocationDialog?.dismiss()
                            backgroundLocationDialog = null
                        }

                        if (state.showLocationServicesDialog) {
                            showLocationServicesDialog()
                        } else {
                            locationServicesDialog?.dismiss()
                            locationServicesDialog = null
                        }
                    }
                }
                launch {
                    viewModel.uiEvent.collect { event ->
                        when (event) {
                            LocationPermissionUiEvent.RequestLocationPermissions -> {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                            LocationPermissionUiEvent.NavigateToMain -> {
                                launchActivity<MainActivity>(finishCurrent = true)
                                finish()
                            }
                            LocationPermissionUiEvent.NavigateToSearch -> {
                                launchActivity<SearchLocationActivity>()
                            }
                            LocationPermissionUiEvent.ShowPermissionDeniedMessage -> {
                                showSnackbar(getString(R.string.location_permission_denied))
                            }
                            LocationPermissionUiEvent.OpenAppSettings -> {
                                openAppSettings()
                            }
                            LocationPermissionUiEvent.OpenBackgroundLocationSettings -> {
                                openBackgroundLocationSettings()
                            }
                            LocationPermissionUiEvent.OpenLocationSourceSettings -> {
                                openLocationSourceSettings()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun isLocationServiceEnabled(): Boolean {
        val locationManager = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        val gpsEnabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
        val networkEnabled = locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        return gpsEnabled || networkEnabled
    }

    private fun hasForegroundLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    private fun hasBackgroundLocationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_BACKGROUND_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun showSettingsDialog() {
        if (settingsDialog?.isShowing == true) return
        settingsDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.location_permission_settings_title)
            .setMessage(R.string.location_permission_settings_message)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                viewModel.onSettingsDialogDismissed()
                openAppSettings()
            }
            .setNegativeButton(R.string.cancel) { _, _ ->
                viewModel.onSettingsDialogDismissed()
            }
            .setOnDismissListener {
                viewModel.onSettingsDialogDismissed()
            }
            .show()
    }

    private fun showLocationServicesDialog() {
        if (locationServicesDialog?.isShowing == true) return
        val dialogBinding = DialogLocationServicesBinding.inflate(layoutInflater)
        locationServicesDialog = MaterialAlertDialogBuilder(this)
            .setView(dialogBinding.root)
            .create().apply {
                window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }

        dialogBinding.btnTurnOnGps.setOnClickListener {
            locationServicesDialog?.dismiss()
            viewModel.onTurnOnGpsFromDialogClicked()
        }
        dialogBinding.btnSearchManually.setOnClickListener {
            locationServicesDialog?.dismiss()
            viewModel.onSearchManuallyFromGpsDialogClicked()
        }

        locationServicesDialog?.setOnDismissListener {
            viewModel.onSettingsDialogDismissed()
        }
        locationServicesDialog?.show()
        locationServicesDialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    private fun showBackgroundLocationDialog() {
        if (backgroundLocationDialog?.isShowing == true) return
        val dialogBinding = DialogBackgroundLocationRationaleBinding.inflate(layoutInflater)
        dialogBinding.tvExplanation.text = buildBackgroundLocationExplanation()

        backgroundLocationDialog = MaterialAlertDialogBuilder(this)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create().apply {
                window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }

        dialogBinding.btnAllow.setOnClickListener {
            backgroundLocationDialog?.dismiss()
            viewModel.onGrantInSettingsClicked()
        }

        dialogBinding.btnDontAllow.setOnClickListener {
            backgroundLocationDialog?.dismiss()
            viewModel.onContinueToAppClicked(isLocationServiceEnabled())
        }

        backgroundLocationDialog?.show()
    }

    private fun buildBackgroundLocationExplanation(): CharSequence {
        val fullText = getString(R.string.background_location_explanation)
        val highlightedText = getString(R.string.background_location_allow_all_the_time)
        val start = fullText.indexOf(highlightedText)
        if (start < 0) return fullText

        return SpannableString(fullText).apply {
            setSpan(
                ForegroundColorSpan(
                    ContextCompat.getColor(this@LocationPermissionActivity, com.jaydippatel.liveweather.R.color.dialog_primary)
                ),
                start,
                start + highlightedText.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            setSpan(
                StyleSpan(Typeface.BOLD),
                start,
                start + highlightedText.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun openAppSettings() {
        isRedirectedToSettings = true
        startActivity(appDetailsSettingsIntent())
    }

    private fun openLocationSourceSettings() {
        isRedirectedToSettings = true
        startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    private fun openBackgroundLocationSettings() {
        isRedirectedToSettings = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val permissionSettingsIntent = Intent(ACTION_MANAGE_APP_PERMISSION).apply {
                putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_PERMISSION_NAME, Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }
            try {
                startActivity(permissionSettingsIntent)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall back to the supported app details screen on devices without this route.
            } catch (_: SecurityException) {
                // The system permission screen may be unavailable to third-party apps.
            }
        }
        startActivity(appDetailsSettingsIntent())
    }

    private fun appDetailsSettingsIntent(): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null)
    )

    private companion object {
        const val ACTION_MANAGE_APP_PERMISSION = "android.intent.action.MANAGE_APP_PERMISSION"
        const val EXTRA_PERMISSION_NAME = "android.intent.extra.PERMISSION_NAME"
    }
}
