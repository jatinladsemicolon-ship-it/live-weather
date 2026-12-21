package com.jaydippatel.liveweather.launcher.settings

import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import com.jaydippatel.liveweather.launcher.config.launcherConfig
import com.jaydippatel.liveweather.databinding.ActivityHomeSettingBinding
import com.jaydippatel.liveweather.R
import java.util.Locale

class HomePrefsActivity :
    BaseSettingsActivity<ActivityHomeSettingBinding>(ActivityHomeSettingBinding::inflate) {

    private val colorOptions = listOf(
        "White" to "#FFFFFF",
        "Soft White" to "#E5E7EB",
        "Yellow" to "#FFD700",
        "Cyan" to "#00EEEE",
        "Green" to "#4CAF50",
        "Pink" to "#FF4081",
        "Blue" to "#2196F3",
        "Orange" to "#FF9800",
        "Red" to "#FF3B30",
        "Light Gray" to "#B0BEC5"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding.btnBack.setOnClickListener { finish() }

        val currentCols = launcherConfig.homeColumnCount.coerceIn(4, 7)
        if (launcherConfig.homeColumnCount != currentCols) {
            launcherConfig.homeColumnCount = currentCols
        }

        setupLabels()
        setupTextSize()
        setupIconSize()
        setupGridCounts()
        setupShowTimeDate()
        setupClockFormatAndColor()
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
            textColor = binding.tvColumnCountValue.currentTextColor
        )
    }

    private fun setupLabels() {
        binding.swShowLabels.isChecked = launcherConfig.showHomeAppLabels
        updateLabelsVisibility(launcherConfig.showHomeAppLabels)
        binding.swShowLabels.setOnCheckedChangeListener { _, isChecked ->
            launcherConfig.showHomeAppLabels = isChecked
            updateLabelsVisibility(isChecked)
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
            current = launcherConfig.homeTextSize
        ) { size, fromUser ->
            LauncherPrefsPreviewHelper.updatePreviewTextSize(binding.llPreview, size)
            if (fromUser) launcherConfig.homeTextSize = size
        }
    }

    private fun setupIconSize() {
        LauncherPrefsPreviewHelper.bindSizeSeekBar(
            seekBar = binding.sbIconSize,
            valueLabel = binding.tvIconSizeValue,
            formatRes = R.string.size_dp_format,
            min = MIN_ICON_SIZE,
            max = MAX_ICON_SIZE,
            current = launcherConfig.homeIconSize
        ) { size, fromUser ->
            LauncherPrefsPreviewHelper.updatePreviewIconSize(binding.llPreview, size)
            if (fromUser) launcherConfig.homeIconSize = size
        }
    }

    private fun setupGridCounts() {
        val currentCols = launcherConfig.homeColumnCount.coerceIn(4, 7)
        binding.tvColumnCountValue.text = String.format(Locale.getDefault(), "%d", currentCols)
        binding.tvRowCountValue.text = String.format(Locale.getDefault(), "%d", launcherConfig.homeRowCount)
        val columnOptions = listOf("4", "5", "6", "7")
        val rowOptions = listOf("2", "3", "4", "5", "6", "7", "8", "9", "10")

        binding.cardColumnCount.setOnClickListener {
            val initialIndex = columnOptions.indexOf(launcherConfig.homeColumnCount.toString())
                .coerceAtLeast(0)
            OptionRadioDialog(
                activity = this,
                title = getString(R.string.home_grid_column_count),
                options = columnOptions,
                selectedIndex = initialIndex
            ) { selectedIndex ->
                val newCount = columnOptions[selectedIndex].toInt()
                launcherConfig.homeColumnCount = newCount
                binding.tvColumnCountValue.text = String.format(Locale.getDefault(), "%d", newCount)

                val optimalIconSize = LauncherPrefsPreviewHelper.optimalIconSize(newCount)
                launcherConfig.homeIconSize = optimalIconSize
                binding.sbIconSize.progress = optimalIconSize - MIN_ICON_SIZE
                binding.tvIconSizeValue.text = getString(R.string.size_dp_format, optimalIconSize)

                val optimalTextSize = LauncherPrefsPreviewHelper.optimalTextSize(newCount)
                launcherConfig.homeTextSize = optimalTextSize
                binding.sbTextSize.progress = optimalTextSize - MIN_TEXT_SIZE
                binding.tvTextSizeValue.text = getString(R.string.size_pt_format, optimalTextSize)

                updatePreviewGrid(newCount)
            }.show()
        }

        binding.cardRowCount.setOnClickListener {
            val initialIndex = rowOptions.indexOf(launcherConfig.homeRowCount.toString())
                .coerceAtLeast(0)
            OptionRadioDialog(
                activity = this,
                title = getString(R.string.home_grid_row_count),
                options = rowOptions,
                selectedIndex = initialIndex
            ) { selectedIndex ->
                val newCount = rowOptions[selectedIndex].toInt()
                launcherConfig.homeRowCount = newCount
                binding.tvRowCountValue.text = String.format(Locale.getDefault(), "%d", newCount)
            }.show()
        }
    }

    private fun setupShowTimeDate() {
        val showTimeDate = launcherConfig.showTimeDateAtHome
        binding.swShowTimeDate.isChecked = showTimeDate
        binding.llTimeDateSubSettings.isVisible = showTimeDate
        binding.swShowTimeDate.setOnCheckedChangeListener { _, isChecked ->
            launcherConfig.showTimeDateAtHome = isChecked
            binding.llTimeDateSubSettings.isVisible = isChecked
        }
        binding.cardTimeDate.setOnClickListener { binding.swShowTimeDate.toggle() }
    }

    private fun setupClockFormatAndColor() {
        val timeFormats = listOf(
            "12 Hour (hh:mm)",
            "24 Hour (HH:mm)",
            "12 Hour with Seconds (hh:mm:ss)",
            "24 Hour with Seconds (HH:mm:ss)"
        )
        val dateFormats = listOf(
            "EEE, d MMMM",
            "EEEE, d MMMM yyyy",
            "dd/MM/yyyy",
            "MM/dd/yyyy",
            "yyyy-MM-dd",
            "d MMM yyyy"
        )

        bindOptionRow(
            row = binding.llTimeFormat,
            valueView = binding.tvTimeFormatValue,
            titleRes = R.string.change_time_format,
            options = timeFormats,
            current = launcherConfig.clockTimeFormat
        ) { chosen -> launcherConfig.clockTimeFormat = chosen }

        bindOptionRow(
            row = binding.llDateFormat,
            valueView = binding.tvDateFormatValue,
            titleRes = R.string.change_date_format,
            options = dateFormats,
            current = launcherConfig.clockDateFormat
        ) { chosen -> launcherConfig.clockDateFormat = chosen }

        bindColorRow(
            row = binding.llTimeColor,
            valueView = binding.tvTimeColorValue,
            titleRes = R.string.change_time_color,
            currentColor = launcherConfig.clockTimeColor,
            fallbackName = "White"
        ) { colorInt -> launcherConfig.clockTimeColor = colorInt }

        bindColorRow(
            row = binding.llDateColor,
            valueView = binding.tvDateColorValue,
            titleRes = R.string.change_date_color,
            currentColor = launcherConfig.clockDateColor,
            fallbackName = "Soft White"
        ) { colorInt -> launcherConfig.clockDateColor = colorInt }
    }

    private fun bindOptionRow(
        row: View,
        valueView: android.widget.TextView,
        titleRes: Int,
        options: List<String>,
        current: String,
        onSelected: (String) -> Unit
    ) {
        valueView.text = current
        row.setOnClickListener {
            val initialIndex = options.indexOf(valueView.text.toString()).coerceAtLeast(0)
            OptionRadioDialog(
                activity = this,
                title = getString(titleRes),
                options = options,
                selectedIndex = initialIndex
            ) { selectedIndex ->
                val chosen = options[selectedIndex]
                valueView.text = chosen
                onSelected(chosen)
            }.show()
        }
    }

    private fun bindColorRow(
        row: View,
        valueView: android.widget.TextView,
        titleRes: Int,
        currentColor: Int,
        fallbackName: String,
        onSelected: (Int) -> Unit
    ) {
        val hex = String.format("#%06X", 0xFFFFFF and currentColor)
        valueView.text = colorOptions.firstOrNull {
            it.second.equals(hex, ignoreCase = true)
        }?.first ?: fallbackName

        val names = colorOptions.map { it.first }
        row.setOnClickListener {
            val initialIndex = names.indexOf(valueView.text.toString()).coerceAtLeast(0)
            OptionRadioDialog(
                activity = this,
                title = getString(titleRes),
                options = names,
                selectedIndex = initialIndex
            ) { selectedIndex ->
                val selected = colorOptions[selectedIndex]
                valueView.text = selected.first
                onSelected(Color.parseColor(selected.second))
            }.show()
        }
    }

    companion object {
        private const val MIN_TEXT_SIZE = 8
        private const val MAX_TEXT_SIZE = 23
        private const val MIN_ICON_SIZE = 32
        private const val MAX_ICON_SIZE = 72
    }
}
