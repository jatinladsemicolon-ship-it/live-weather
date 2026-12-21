package com.jaydippatel.liveweather.presentation.settings

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.databinding.ActivityUnitsFormatsBinding
import com.jaydippatel.liveweather.databinding.DialogUnitOptionsBinding
import com.jaydippatel.liveweather.databinding.ItemSettingsRowBinding
import com.jaydippatel.liveweather.databinding.ItemUnitOptionBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.jaydippatel.liveweather.R

@AndroidEntryPoint
class UnitsFormatsActivity : BaseActivity<ActivityUnitsFormatsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityUnitsFormatsBinding
        get() = ActivityUnitsFormatsBinding::inflate

    private val settings by lazy { WeatherSettingsPreferences(appPreferences) }
    private val rowBindings = mutableMapOf<UnitSetting, ItemSettingsRowBinding>()

    override fun onCreated(savedInstanceState: Bundle?) {
        binding.btnBack.setOnClickListener { onBackPressedDispatcher.onBackPressed() }
        createRows()
        observeSettings()
    }

    override fun onDestroy() {
        optionsDialog?.dismiss()
        optionsDialog = null
        super.onDestroy()
    }

    private fun createRows() {
        UnitSetting.entries.forEachIndexed { index, setting ->
            val row = ItemSettingsRowBinding.inflate(
                layoutInflater,
                binding.layoutUnitRows,
                false
            )
            row.tvSettingsRowTitle.setText(setting.titleRes)
            row.ivSettingsRowIcon.setImageResource(setting.iconRes)
            row.settingsRowDivider.isVisible = index != UnitSetting.entries.lastIndex
            row.settingsRowContent.setOnClickListener { showOptions(setting) }
            binding.layoutUnitRows.addView(row.root)
            rowBindings[setting] = row
        }
    }

    private fun observeSettings() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                settings.observeDisplaySettings().collect { state ->
                    UnitSetting.entries.forEach { setting ->
                        rowBindings[setting]?.tvSettingsRowValue?.apply {
                            text = setting.value(state)
                            isVisible = true
                        }
                    }
                }
            }
        }
    }

    private fun showOptions(setting: UnitSetting) {
        lifecycleScope.launch {
            val current = try {
                settings.observeDisplaySettings().first()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Exception) {
                showSnackbar(getString(R.string.settings_load_error))
                return@launch
            }
            showOptionsDialog(setting, current)
        }
    }

    private fun showOptionsDialog(setting: UnitSetting, current: WeatherDisplaySettings) {
        val dialogBinding = DialogUnitOptionsBinding.inflate(layoutInflater)
        dialogBinding.tvDialogTitle.setText(setting.dialogTitleRes)

        setting.options.forEachIndexed { index, option ->
            val optionBinding = ItemUnitOptionBinding.inflate(
                layoutInflater,
                dialogBinding.layoutDialogOptions,
                false
            )
            optionBinding.tvOptionTitle.setText(option.titleRes)
            optionBinding.tvOptionDescription.setText(option.descriptionRes)
            optionBinding.radioOption.isChecked = option.isSelected(current)
            optionBinding.root.setOnClickListener {
                lifecycleScope.launch {
                    try {
                        option.save(settings)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                        showSnackbar(getString(R.string.settings_save_error))
                    }
                }
                optionsDialog?.dismiss()
            }
            dialogBinding.layoutDialogOptions.addView(optionBinding.root)
            optionBinding.dividerOption.isVisible = index != setting.options.lastIndex
        }

        optionsDialog?.dismiss()
        val dialog = android.app.Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(dialogBinding.root)
            setOnDismissListener {
                if (optionsDialog === this) optionsDialog = null
            }
        }
        optionsDialog = dialog
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(
                (resources.displayMetrics.widthPixels -
                    (48 * resources.displayMetrics.density).toInt()),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setGravity(Gravity.CENTER)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.5f)
        }
        val availableOptionsHeight = (resources.displayMetrics.heightPixels -
            (240 * resources.displayMetrics.density).toInt()).coerceAtLeast(160)
        dialogBinding.layoutDialogOptions.post {
            if (dialog.isShowing && dialogBinding.layoutDialogOptions.height > availableOptionsHeight) {
                dialogBinding.layoutDialogOptions.layoutParams =
                    dialogBinding.layoutDialogOptions.layoutParams.apply {
                        height = availableOptionsHeight
                    }
            }
        }
    }

    private var optionsDialog: android.app.Dialog? = null
}
