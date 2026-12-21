package com.jaydippatel.liveweather.presentation.language

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.databinding.ActivityLanguageBinding
import com.jaydippatel.liveweather.domain.model.AppLanguage
import com.jaydippatel.liveweather.presentation.permissions.LocationPermissionActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class LanguageActivity : BaseActivity<ActivityLanguageBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityLanguageBinding
        get() = ActivityLanguageBinding::inflate

    private val viewModel: LanguageViewModel by viewModels()

    private val languageAdapter: LanguageAdapter by lazy {
        val accentColorRes = intent.getIntExtra(EXTRA_ACCENT_COLOR_RES, 0).takeIf { it != 0 }
            ?: R.color.primary
        val rippleColorRes = intent.getIntExtra(EXTRA_ACCENT_RIPPLE_COLOR_RES, 0).takeIf { it != 0 }
            ?: R.color.primary_light
        LanguageAdapter(
            accentColorRes = accentColorRes,
            accentRippleColorRes = rippleColorRes
        ) { selectedCode ->
            viewModel.onLanguageSelected(selectedCode)
        }
    }

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeUiState()
    }

    override fun onStart() {
        super.onStart()
        if (binding.laConfirmHint.isVisible) binding.laConfirmHint.playAnimation()
    }

    override fun onStop() {
        binding.laConfirmHint.cancelAnimation()
        super.onStop()
    }

    private fun setupViews() {
        binding.rvLanguages.apply {
            adapter = languageAdapter
            itemAnimator = null
        }

        binding.laConfirmHint.isVisible =
            intent.getBooleanExtra(EXTRA_SHOW_CONFIRM_HINT, false)
        applyConfirmButtonTheme()
        binding.btnConfirm.setOnClickListener {
            binding.laConfirmHint.cancelAnimation()
            binding.laConfirmHint.isVisible = false
            viewModel.onConfirmClicked()
        }
    }

    private fun observeUiState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        languageAdapter.submitList(state.languages)
                        binding.btnConfirm.isEnabled = !state.isSaving
                    }
                }
                launch {
                    viewModel.uiEvent.collect { event ->
                        when (event) {
                            is LanguageUiEvent.ApplyLocaleAndFinish -> {
                                applyAppLocale(event.languageCode)
                                if (intent.getBooleanExtra(EXTRA_RETURN_TO_SETTINGS, false)) {
                                    finish()
                                } else {
                                    launchActivity<LocationPermissionActivity>(finishCurrent = true)
                                }
                            }
//                            is LanguageUiEvent.ApplyLocaleAndFinish -> {
//                                if (intent.getBooleanExtra(EXTRA_RETURN_TO_SETTINGS, false)) {
//                                    finish()
//                                } else {
//                                    launchActivity<LocationPermissionActivity>(finishCurrent = true)
//                                }
//
//                                applyAppLocale(event.languageCode)
//                            }
                            LanguageUiEvent.ShowSaveError -> {
                                showSnackbar(getString(R.string.language_save_error))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun applyConfirmButtonTheme() {
        val accentColorRes = intent.getIntExtra(EXTRA_ACCENT_COLOR_RES, 0)
        if (accentColorRes != 0) {
            binding.btnConfirm.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(this, accentColorRes))
        }
        val rippleColorRes = intent.getIntExtra(EXTRA_ACCENT_RIPPLE_COLOR_RES, 0)
        if (rippleColorRes != 0) {
            binding.btnConfirm.rippleColor =
                ColorStateList.valueOf(ContextCompat.getColor(this, rippleColorRes))
        }
    }

    private fun applyAppLocale(languageCode: String) {
        val locales = if (languageCode == AppLanguage.CODE_DEFAULT) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(languageCode)
        }
        AppCompatDelegate.setApplicationLocales(locales)
        finish()
    }

//private fun applyAppLocale(languageCode: String) {
//    val locales = if (languageCode == AppLanguage.CODE_DEFAULT) {
//        LocaleListCompat.getEmptyLocaleList()
//    } else {
//        LocaleListCompat.forLanguageTags(languageCode)
//    }
//
//    val currentTags = AppCompatDelegate.getApplicationLocales().toLanguageTags()
//    val newTags = locales.toLanguageTags()
//
//    if (currentTags == newTags) return
//
//    AppCompatDelegate.setApplicationLocales(locales)
//}

    companion object {
        const val EXTRA_SHOW_CONFIRM_HINT = "extra_show_confirm_language_hint"
        const val EXTRA_RETURN_TO_SETTINGS = "extra_return_to_settings"
        const val EXTRA_ACCENT_COLOR_RES = "extra_accent_color_res"
        const val EXTRA_ACCENT_RIPPLE_COLOR_RES = "extra_accent_ripple_color_res"
    }
}
