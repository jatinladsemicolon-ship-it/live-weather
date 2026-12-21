package com.jaydippatel.liveweather.launcher.settings

import android.os.Bundle
import androidx.core.view.isVisible
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.databinding.ActivityDrawerSettingBinding
import com.jaydippatel.liveweather.R
import java.util.Locale

class DrawerPrefsActivity :
    BaseSettingsActivity<ActivityDrawerSettingBinding>(ActivityDrawerSettingBinding::inflate) {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.btnBack.setOnClickListener { finish() }

        val currentCols = launcherConfig.drawerColumnCount.coerceIn(3, 7)
        if (launcherConfig.drawerColumnCount != currentCols) {
            launcherConfig.drawerColumnCount = currentCols
        }

        setupLabels()
        setupTextSize()
        setupIconSize()
        setupDrawerColumnCount()
        setupShowSearchBar()
        setupAutoOpenKeyboard()
        setupCloseAppDrawer()
        setupFastScroller()
        updatePreviewGrid(currentCols)
    }

    private fun updatePreviewGrid(columnCount: Int) {
        LauncherPrefsPreviewHelper.populatePreviewGrid(
            context = this,
            container = binding.llPreview,
            columnCount = columnCount,
            iconSizeDp = MIN_ICON_SIZE + binding.sbIconSize.progress,
            textSp = (MIN_TEXT_SIZE + binding.sbTextSize.progress).toFloat(),
            showLabels = binding.swShowLabels.isChecked,
            textColor = binding.tvDrawerColumnCountValue.currentTextColor
        )
    }

    private fun setupLabels() {
        val isShow = launcherConfig.showDrawerAppLabels
        binding.swShowLabels.isChecked = isShow
        updateLabelsVisibility(isShow)
        binding.swShowLabels.setOnCheckedChangeListener { _, isChecked ->
            if (launcherConfig.showDrawerAppLabels != isChecked) {
                launcherConfig.showDrawerAppLabels = isChecked
                updateLabelsVisibility(isChecked)
                markDrawerSettingsChanged()
            }
        }
        binding.cardLabels.setOnClickListener { binding.swShowLabels.toggle() }
    }

    private fun updateLabelsVisibility(showLabels: Boolean) {
        LauncherPrefsPreviewHelper.updateLabelsVisibility(binding.llPreview, showLabels)
        binding.lyTextsize.isVisible = showLabels
        binding.tvLabelsSubtitle.text =
            if (showLabels) getString(R.string.show_app_names) else getString(R.string.hide_app_names)
    }

    private fun setupTextSize() {
        LauncherPrefsPreviewHelper.bindSizeSeekBar(
            seekBar = binding.sbTextSize,
            valueLabel = binding.tvTextSizeValue,
            formatRes = R.string.size_pt_format,
            min = MIN_TEXT_SIZE,
            max = MAX_TEXT_SIZE,
            current = launcherConfig.drawerTextSize
        ) { size, fromUser ->
            LauncherPrefsPreviewHelper.updatePreviewTextSize(binding.llPreview, size)
            if (fromUser) {
                launcherConfig.drawerTextSize = size
                markDrawerSettingsChanged()
            }
        }
    }

    private fun setupIconSize() {
        LauncherPrefsPreviewHelper.bindSizeSeekBar(
            seekBar = binding.sbIconSize,
            valueLabel = binding.tvIconSizeValue,
            formatRes = R.string.size_dp_format,
            min = MIN_ICON_SIZE,
            max = MAX_ICON_SIZE,
            current = launcherConfig.drawerIconSize
        ) { size, fromUser ->
            LauncherPrefsPreviewHelper.updatePreviewIconSize(binding.llPreview, size)
            if (fromUser) {
                launcherConfig.drawerIconSize = size
                markDrawerSettingsChanged()
            }
        }
    }

    private fun setupDrawerColumnCount() {
        val currentCols = launcherConfig.drawerColumnCount.coerceIn(3, 7)
        binding.tvDrawerColumnCountValue.text = String.format(Locale.getDefault(), "%d", currentCols)
        val columnOptions = listOf("3", "4", "5", "6", "7")
        binding.cardDrawerColumnCount.setOnClickListener {
            val initialIndex = columnOptions.indexOf(launcherConfig.drawerColumnCount.toString())
                .coerceAtLeast(0)
            OptionRadioDialog(
                activity = this,
                title = getString(R.string.app_drawer_column_count),
                options = columnOptions,
                selectedIndex = initialIndex
            ) { selectedIndex ->
                val newCount = columnOptions[selectedIndex].toInt()
                launcherConfig.drawerColumnCount = newCount
                binding.tvDrawerColumnCountValue.text = String.format(Locale.getDefault(), "%d", newCount)

                val optimalIconSize = LauncherPrefsPreviewHelper.optimalIconSize(newCount)
                launcherConfig.drawerIconSize = optimalIconSize
                binding.sbIconSize.progress = optimalIconSize - MIN_ICON_SIZE
                binding.tvIconSizeValue.text = getString(R.string.size_dp_format, optimalIconSize)

                val optimalTextSize = LauncherPrefsPreviewHelper.optimalTextSize(newCount)
                launcherConfig.drawerTextSize = optimalTextSize
                binding.sbTextSize.progress = optimalTextSize - MIN_TEXT_SIZE
                binding.tvTextSizeValue.text = getString(R.string.size_pt_format, optimalTextSize)

                updatePreviewGrid(newCount)
                markDrawerSettingsChanged()
            }.show()
        }
    }

    private fun setupShowSearchBar() {
        binding.swShowSearchBar.isChecked = launcherConfig.showSearchBar
        binding.cardAutoOpenKeyboard.isVisible = launcherConfig.showSearchBar
        binding.swShowSearchBar.setOnCheckedChangeListener { _, isChecked ->
            if (launcherConfig.showSearchBar != isChecked) {
                launcherConfig.showSearchBar = isChecked
                binding.cardAutoOpenKeyboard.isVisible = isChecked
                markDrawerSettingsChanged()
            }
        }
        binding.cardShowSearchBar.setOnClickListener { binding.swShowSearchBar.toggle() }
    }

    private fun setupAutoOpenKeyboard() {
        binding.swAutoOpenKeyboard.isChecked = launcherConfig.autoShowKeyboardInAppDrawer
        binding.swAutoOpenKeyboard.setOnCheckedChangeListener { _, isChecked ->
            if (launcherConfig.autoShowKeyboardInAppDrawer != isChecked) {
                launcherConfig.autoShowKeyboardInAppDrawer = isChecked
                markDrawerSettingsChanged()
            }
        }
        binding.cardAutoOpenKeyboard.setOnClickListener { binding.swAutoOpenKeyboard.toggle() }
    }

    private fun setupCloseAppDrawer() {
        binding.swCloseAppDrawer.isChecked = launcherConfig.closeAppDrawer
        binding.swCloseAppDrawer.setOnCheckedChangeListener { _, isChecked ->
            if (launcherConfig.closeAppDrawer != isChecked) {
                launcherConfig.closeAppDrawer = isChecked
                markDrawerSettingsChanged()
            }
        }
        binding.cardCloseAppDrawer.setOnClickListener { binding.swCloseAppDrawer.toggle() }
    }

    private fun setupFastScroller() {
        binding.swFastScroller.isChecked = launcherConfig.showDrawerFastScroller
        binding.swFastScroller.setOnCheckedChangeListener { _, isChecked ->
            if (launcherConfig.showDrawerFastScroller != isChecked) {
                launcherConfig.showDrawerFastScroller = isChecked
                markDrawerSettingsChanged()
            }
        }
        binding.cardFastScroller.setOnClickListener { binding.swFastScroller.toggle() }
    }

    private fun markDrawerSettingsChanged() {
        launcherConfig.wasDrawerSettingsChanged = true
    }

    companion object {
        private const val MIN_TEXT_SIZE = 8
        private const val MAX_TEXT_SIZE = 28
        private const val MIN_ICON_SIZE = 32
        private const val MAX_ICON_SIZE = 120
    }
}
