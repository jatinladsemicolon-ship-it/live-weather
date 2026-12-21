package com.jaydippatel.liveweather.presentation.common

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.airbnb.lottie.LottieDrawable
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jaydippatel.liveweather.databinding.DialogLocationAcquiringBinding
import com.jaydippatel.liveweather.databinding.DialogLocationServicesBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

/**
 * Centralizes foreground location permission checks, GPS enable prompt,
 * active GPS/Network location acquisition, and the non-cancelable
 * loading/success Lottie dialog across city/location screens.
 */
class LocationAcquiringController(
    private val activity: AppCompatActivity,
    private val onCoordinatesAcquired: (lat: Double, lon: Double) -> Unit,
    private val onErrorMessage: (String) -> Unit,
    private val onSearchManuallyClicked: (() -> Unit)? = null
) {

    private var locationAcquiringDialog: AlertDialog? = null
    private var locationAcquiringBinding: DialogLocationAcquiringBinding? = null
    private var locationServicesDialog: AlertDialog? = null
    private var permissionSettingsDialog: AlertDialog? = null
    private var activeLocationListener: LocationListener? = null
    private var gpsTimeoutJob: Job? = null
    private var pendingGpsAfterSettings = false

    companion object {
        private val AUTO_CLOSE_DELAY = 3_000L
    }

    private val locationPermissionLauncher = activity.registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            proceedAfterPermissionGranted()
        } else {
            val canAskAgain =
                activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION) ||
                    activity.shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (canAskAgain) {
                onErrorMessage(activity.getString(R.string.location_permission_denied))
            } else {
                showPermissionSettingsDialog()
            }
        }
    }

    fun start() {
        if (hasLocationPermission()) {
            proceedAfterPermissionGranted()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    fun onResume() {
        if (pendingGpsAfterSettings && hasLocationPermission() && isLocationServiceEnabled()) {
            pendingGpsAfterSettings = false
            startAcquiringLocation()
        }
    }

    fun showResolvedAndDismiss(displayName: String, onCompleted: () -> Unit) {
        val dialogBinding = locationAcquiringBinding
        if (dialogBinding == null || locationAcquiringDialog?.isShowing != true) {
            onCompleted()
            return
        }
        dialogBinding.laLocationStatus.apply {
            setAnimation("success_done_lottie.json")
            repeatCount = 0
            playAnimation()
        }
        dialogBinding.tvLocationTitle.text = displayName
        dialogBinding.tvLocationSubtitle.setText(R.string.location_detected)

        activity.lifecycleScope.launch {
            delay(AUTO_CLOSE_DELAY)
            dismissAcquiringDialog()
            if (!activity.isFinishing && !activity.isDestroyed) {
                onCompleted()
            }
        }
    }

    fun dismissAcquiringDialog() {
        runCatching { locationAcquiringDialog?.dismiss() }
        locationAcquiringDialog = null
        locationAcquiringBinding = null
    }

    fun destroy() {
        stopActiveLocationUpdates()
        dismissAcquiringDialog()
        runCatching { locationServicesDialog?.dismiss() }
        runCatching { permissionSettingsDialog?.dismiss() }
        locationServicesDialog = null
        permissionSettingsDialog = null
    }

    private fun proceedAfterPermissionGranted() {
        if (isLocationServiceEnabled()) {
            startAcquiringLocation()
        } else {
            showLocationServicesDialog()
        }
    }

    private fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            activity,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    private fun isLocationServiceEnabled(): Boolean {
        val lm = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    }

    private fun showPermissionSettingsDialog() {
        if (permissionSettingsDialog?.isShowing == true) return
        permissionSettingsDialog = MaterialAlertDialogBuilder(activity)
            .setTitle(R.string.location_permission_settings_title)
            .setMessage(R.string.location_permission_settings_message)
            .setPositiveButton(R.string.open_settings) { _, _ ->
                pendingGpsAfterSettings = true
                runCatching {
                    activity.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", activity.packageName, null)
                        }
                    )
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showLocationServicesDialog() {
        if (locationServicesDialog?.isShowing == true) return
        val dialogBinding = DialogLocationServicesBinding.inflate(activity.layoutInflater)
        val dialog = MaterialAlertDialogBuilder(activity)
            .setView(dialogBinding.root)
            .create().apply {
                window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }
        dialogBinding.btnTurnOnGps.setOnClickListener {
            dialog.dismiss()
            pendingGpsAfterSettings = true
            runCatching {
                activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
        }
        dialogBinding.btnSearchManually.setOnClickListener {
            dialog.dismiss()
            onSearchManuallyClicked?.invoke()
        }
        locationServicesDialog = dialog
        dialog.show()
    }

    @SuppressLint("MissingPermission")
    private fun startAcquiringLocation() {
        if (!hasLocationPermission()) return
        showAcquiringDialog()

        val lm = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            dismissAcquiringDialog()
            onErrorMessage(activity.getString(R.string.location_services_disabled))
            return
        }

        val lastKnown = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
        if (lastKnown != null) {
            onCoordinatesAcquired(lastKnown.latitude, lastKnown.longitude)
            return
        }

        val provider = when {
            lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
            else -> null
        }
        if (provider == null) {
            dismissAcquiringDialog()
            showLocationServicesDialog()
            return
        }

        stopActiveLocationUpdates()
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                stopActiveLocationUpdates()
                onCoordinatesAcquired(location.latitude, location.longitude)
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        activeLocationListener = listener
        runCatching {
            lm.requestLocationUpdates(provider, 0L, 0f, listener, activity.mainLooper)
        }.onFailure {
            stopActiveLocationUpdates()
            dismissAcquiringDialog()
            onErrorMessage(activity.getString(R.string.search_location_error))
            return
        }

        gpsTimeoutJob?.cancel()
        gpsTimeoutJob = activity.lifecycleScope.launch {
                delay(AUTO_CLOSE_DELAY)
            if (activeLocationListener != null) {
                stopActiveLocationUpdates()
                dismissAcquiringDialog()
                onErrorMessage(activity.getString(R.string.search_location_error))
            }
        }
    }

    private fun stopActiveLocationUpdates() {
        gpsTimeoutJob?.cancel()
        gpsTimeoutJob = null
        val listener = activeLocationListener ?: return
        activeLocationListener = null
        val lm = activity.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        runCatching { lm?.removeUpdates(listener) }
    }

    private fun showAcquiringDialog() {
        if (locationAcquiringDialog?.isShowing == true) return
        val dialogBinding = DialogLocationAcquiringBinding.inflate(activity.layoutInflater)
        dialogBinding.laLocationStatus.apply {
            setAnimation("location_loading.lottie")
            repeatCount = LottieDrawable.INFINITE
            playAnimation()
        }
        dialogBinding.tvLocationTitle.setText(R.string.acquiring_location_title)
        dialogBinding.tvLocationSubtitle.setText(R.string.acquiring_location_subtitle)

        val dialog = MaterialAlertDialogBuilder(activity)
            .setView(dialogBinding.root)
            .setCancelable(false)
            .create().apply {
                setCancelable(false)
                setCanceledOnTouchOutside(false)
                window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            }
        locationAcquiringBinding = dialogBinding
        locationAcquiringDialog = dialog
        dialog.show()

        val maxWidth = (300 * activity.resources.displayMetrics.density).toInt()
        val targetWidth = minOf(
            (activity.resources.displayMetrics.widthPixels * 0.78f).toInt(),
            maxWidth
        )
        dialog.window?.setLayout(targetWidth, WindowManager.LayoutParams.WRAP_CONTENT)
    }
}
