package com.jaydippatel.liveweather.presentation.splash

import android.animation.ValueAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.animation.PathInterpolator
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.databinding.ActivitySplashBinding
import com.jaydippatel.liveweather.presentation.home.MainActivity
import com.jaydippatel.liveweather.presentation.permissions.LocationPermissionActivity
import com.jaydippatel.liveweather.presentation.permissions.ObPermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SplashActivity : BaseActivity<ActivitySplashBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySplashBinding
        get() = ActivitySplashBinding::inflate

    private val viewModel: SplashViewModel by viewModels()
    private var progressAnimator: ValueAnimator? = null

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onBackPress(): Boolean = true

    override fun onCreated(savedInstanceState: Bundle?) {
        startProgressAnimation()
        observeUiState()
    }

    override fun onDestroy() {
        progressAnimator?.cancel()
        progressAnimator = null
        super.onDestroy()
    }

    private fun startProgressAnimation() {
        progressAnimator?.cancel()
        progressAnimator = ValueAnimator.ofInt(0, PROGRESS_MAX).apply {
            duration = SplashViewModel.SPLASH_DURATION_MS
            interpolator = PathInterpolator(0.4f, 0f, 0.2f, 1f)
            addUpdateListener { animator ->
                binding.progressLoading.setProgress(animator.animatedValue as Int, false)
            }
            start()
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiEvent.collect { event ->
                    when (event) {
                        SplashUiEvent.NavigateToObPermission -> {
                            launchActivity<ObPermissionActivity>(finishCurrent = true)
                        }
                        SplashUiEvent.NavigateToLocationPermission -> {
                            launchActivity<LocationPermissionActivity>(finishCurrent = true)
                        }
                        SplashUiEvent.NavigateToMain -> {
                            launchActivity<MainActivity>(finishCurrent = true)
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val PROGRESS_MAX = 1000
    }
}
