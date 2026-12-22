package com.jaydippatel.liveweather.presentation.settings

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.ImageViewCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.BuildConfig
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.data.repository.LanguageRepositoryImpl
import com.jaydippatel.liveweather.databinding.ActivitySettingsBinding
import com.jaydippatel.liveweather.databinding.ItemSettingsRowBinding
import com.jaydippatel.liveweather.presentation.cities.ManageCitiesActivity
import com.jaydippatel.liveweather.presentation.dialog.RateUsDialogFragment
import com.jaydippatel.liveweather.presentation.language.LanguageActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SettingsActivity : BaseActivity<ActivitySettingsBinding>() {

    private var languageValue: TextView? = null

    override val bindingInflater: (LayoutInflater) -> ActivitySettingsBinding
        get() = ActivitySettingsBinding::inflate

    override fun onCreated(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        binding.tvAppVersion.text = getString(R.string.settings_version, BuildConfig.VERSION_NAME)
        addPersonalizationRows()
        addAppearanceRows()
        observeLanguage()
    }

    private fun addPersonalizationRows() {
        val rows = listOf(
            SettingRow(R.string.units_formats_title, R.drawable.ic_detail_dew_point) {
                launchActivity<UnitsFormatsActivity>()
            },
            SettingRow(R.string.settings_location, R.drawable.ic_st_location) {
                launchActivity<ManageCitiesActivity>()
            },
            SettingRow(R.string.notifications_title, R.drawable.ic_st_notification) {
                launchActivity<NotificationsActivity>()
            },
            SettingRow(
                R.string.settings_language,
                R.drawable.ic_st_language,
                getString(R.string.settings_language_english)
            ) {
                launchActivity<LanguageActivity> {
                    putBoolean(LanguageActivity.EXTRA_RETURN_TO_SETTINGS, true)
                }
            }
        )
        rows.forEachIndexed { index, row ->
            val rowBinding = addRow(binding.layoutPersonalizationRows, row, index != rows.lastIndex)
            if (row.titleRes == R.string.settings_language) {
                languageValue = rowBinding.tvSettingsRowValue
            }
        }
    }

    private fun addAppearanceRows() {
        val rows = listOf(
            SettingRow(R.string.share_app, R.drawable.ic_share) { shareApp() },
            SettingRow(R.string.rate_app, R.drawable.ic_city_star_unselected) { rateApp() },
            SettingRow(R.string.privacy_policy, R.drawable.ic_privacy, onClick = null)
        )
        rows.forEachIndexed { index, row ->
            addRow(binding.layoutAppearanceRows, row, index != rows.lastIndex)
        }
    }

    private fun addRow(
        container: android.widget.LinearLayout,
        item: SettingRow,
        showDivider: Boolean
    ): ItemSettingsRowBinding {
        val row = ItemSettingsRowBinding.inflate(layoutInflater, container, false)
        row.tvSettingsRowTitle.setText(item.titleRes)
        row.ivSettingsRowIcon.setImageResource(item.iconRes)
        ImageViewCompat.setImageTintList(
            row.ivSettingsRowIcon,
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.dark))
        )
        row.ivSettingsRowChevron.isVisible = item.onClick != null
        row.settingsRowDivider.isVisible = showDivider
        item.value?.let {
            row.tvSettingsRowValue.text = it
            row.tvSettingsRowValue.isVisible = true
        }
        item.onClick?.let { click ->
            row.settingsRowContent.apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { click() }
            }
        }
        container.addView(row.root)
        return row
    }

    private fun observeLanguage() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                appPreferences.getString(
                    LanguageRepositoryImpl.KEY_SELECTED_LANGUAGE,
                    "default"
                ).collect { code ->
                    val languageRes = when (code) {
                        "en" -> R.string.settings_language_english
                        "hi" -> R.string.settings_language_hindi
                        "es" -> R.string.settings_language_spanish
                        "fr" -> R.string.settings_language_french
                        "pt" -> R.string.settings_language_portuguese
                        else -> R.string.settings_language_default
                    }
                    languageValue?.setText(languageRes)
                }
            }
        }
    }

    private fun shareApp() {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                Intent.EXTRA_TEXT,
                getString(
                    R.string.share_app_message,
                    "https://play.google.com/store/apps/details?id=$packageName"
                )
            )
        }
        startActivity(Intent.createChooser(shareIntent, getString(R.string.share_app)))
    }

    private fun rateApp() {
        if (supportFragmentManager.findFragmentByTag(RateUsDialogFragment.TAG) != null) return
        RateUsDialogFragment().show(supportFragmentManager, RateUsDialogFragment.TAG)
    }

    private data class SettingRow(
        val titleRes: Int,
        val iconRes: Int,
        val value: String? = null,
        val onClick: (() -> Unit)?
    )
}
