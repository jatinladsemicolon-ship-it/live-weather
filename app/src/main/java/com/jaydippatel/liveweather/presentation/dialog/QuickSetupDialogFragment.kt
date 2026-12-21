package com.jaydippatel.liveweather.presentation.dialog

import android.app.Dialog
import android.content.DialogInterface
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import androidx.core.graphics.drawable.toDrawable
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.data.preference.AppPreferences
import com.jaydippatel.liveweather.databinding.DialogQuickSetupBinding
import com.jaydippatel.liveweather.databinding.DialogUnitOptionsBinding
import com.jaydippatel.liveweather.databinding.ItemSettingsRowBinding
import com.jaydippatel.liveweather.databinding.ItemUnitOptionBinding
import com.jaydippatel.liveweather.presentation.settings.UnitSetting
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings
import com.jaydippatel.liveweather.presentation.settings.WeatherSettingsPreferences
import com.jaydippatel.liveweather.presentation.splash.SplashViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class QuickSetupDialogFragment : DialogFragment() {

    @Inject
    lateinit var appPreferences: AppPreferences

    private val settings by lazy { WeatherSettingsPreferences(appPreferences) }
    private var _binding: DialogQuickSetupBinding? = null
    private val binding: DialogQuickSetupBinding
        get() = _binding ?: throw IllegalStateException(
            "ViewBinding accessed before onCreateView or after onDestroyView"
        )

    private val rowBindings = mutableMapOf<UnitSetting, ItemSettingsRowBinding>()
    private var optionsDialog: Dialog? = null

    var onDismissCallback: (() -> Unit)? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogQuickSetupBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        isCancelable = false

        createRows()
        observeSettings()

        binding.btnDone.setOnClickListener {
            markQuickSetupCompletedAndDismiss()
        }
    }

    private fun createRows() {
        binding.layoutQuickSetupRows.removeAllViews()
        rowBindings.clear()

        UnitSetting.entries.forEachIndexed { index, setting ->
            val row = ItemSettingsRowBinding.inflate(
                layoutInflater,
                binding.layoutQuickSetupRows,
                false
            )
            row.tvSettingsRowTitle.setText(setting.titleRes)
            row.ivSettingsRowIcon.setImageResource(setting.iconRes)
            row.settingsRowDivider.isVisible = index != UnitSetting.entries.lastIndex
            row.settingsRowContent.setOnClickListener { showOptions(setting) }
            binding.layoutQuickSetupRows.addView(row.root)
            rowBindings[setting] = row
        }
    }

    private fun observeSettings() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                settings.observeDisplaySettings().collect { displayState ->
                    UnitSetting.entries.forEach { setting ->
                        rowBindings[setting]?.tvSettingsRowValue?.apply {
                            text = setting.value(displayState)
                            isVisible = true
                        }
                    }
                }
            }
        }
    }

    private fun showOptions(setting: UnitSetting) {
        viewLifecycleOwner.lifecycleScope.launch {
            val current = runCatching {
                settings.observeDisplaySettings().first()
            }.getOrNull() ?: return@launch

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
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        option.save(settings)
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (_: Exception) {
                    }
                }
                optionsDialog?.dismiss()
            }
            dialogBinding.layoutDialogOptions.addView(optionBinding.root)
            optionBinding.dividerOption.isVisible = index != setting.options.lastIndex
        }

        optionsDialog?.dismiss()
        val dialog = Dialog(requireContext()).apply {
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
    }

    private fun markQuickSetupCompletedAndDismiss() {
        viewLifecycleOwner.lifecycleScope.launch {
            appPreferences.putBoolean(SplashViewModel.KEY_QUICK_SETUP_COMPLETED, true)
            dismissAllowingStateLoss()
        }
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        parentFragmentManager.setFragmentResult(RESULT_DISMISSED, Bundle.EMPTY)
        onDismissCallback?.invoke()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            val width = (resources.displayMetrics.widthPixels * 0.90f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDestroyView() {
        optionsDialog?.dismiss()
        optionsDialog = null
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val TAG = "QuickSetupDialog"
        const val RESULT_DISMISSED = "quick_setup_dialog_dismissed"
    }
}
