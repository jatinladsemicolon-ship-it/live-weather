package com.jaydippatel.liveweather.launcher.settings

import android.content.Context
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat
import com.jaydippatel.liveweather.R

/**
 * Shared preview-grid and seek-bar helpers for [HomePrefsActivity] and [DrawerPrefsActivity].
 */
internal object LauncherPrefsPreviewHelper {

    private data class PreviewItemData(val iconRes: Int, val label: String)

    private val previewPool = listOf(
        PreviewItemData(R.drawable.ic_chrome, "Google"),
        PreviewItemData(R.drawable.ic_play_store, "Play Store"),
        PreviewItemData(R.drawable.ic_youtube_app, "YouTube"),
        PreviewItemData(R.drawable.ic_gmail, "Gmail"),
        PreviewItemData(R.drawable.ic_maps, "Map"),
        PreviewItemData(R.drawable.ic_photos_pinwheel, "Photos"),
        PreviewItemData(R.drawable.ic_camera_app, "Camera")
    )

    fun populatePreviewGrid(
        context: Context,
        container: LinearLayout,
        columnCount: Int,
        iconSizeDp: Int,
        textSp: Float,
        showLabels: Boolean,
        textColor: Int
    ) {
        val count = columnCount.coerceIn(3, 7)
        container.removeAllViews()
        val density = context.resources.displayMetrics.density
        val iconPx = (iconSizeDp * density).toInt()
        val labelVisibility = if (showLabels) View.VISIBLE else View.GONE

        for (i in 0 until count) {
            val itemData = previewPool.getOrElse(i) { previewPool[0] }
            val itemLayout = LinearLayout(context).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                gravity = Gravity.CENTER
                orientation = LinearLayout.VERTICAL
            }
            val imageView = ImageView(context).apply {
                layoutParams = LinearLayout.LayoutParams(iconPx, iconPx)
                setImageResource(itemData.iconRes)
            }
            val textView = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (6 * density).toInt() }
                text = itemData.label
                textSize = textSp
                typeface = ResourcesCompat.getFont(context, com.jaydippatel.liveweather.R.font.inter)
                setTextColor(textColor)
                gravity = Gravity.CENTER
                includeFontPadding = false
                isSingleLine = true
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                visibility = labelVisibility
            }
            itemLayout.addView(imageView)
            itemLayout.addView(textView)
            container.addView(itemLayout)
        }
    }

    fun updateLabelsVisibility(container: LinearLayout, showLabels: Boolean) {
        val visibility = if (showLabels) View.VISIBLE else View.GONE
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i) as? LinearLayout
            (child?.getChildAt(1) as? TextView)?.visibility = visibility
        }
    }

    fun updatePreviewTextSize(container: LinearLayout, sizeSp: Int) {
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i) as? LinearLayout
            (child?.getChildAt(1) as? TextView)?.apply {
                textSize = sizeSp.toFloat()
                isSingleLine = true
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
        }
    }

    fun updatePreviewIconSize(container: LinearLayout, sizeDp: Int) {
        val px = (sizeDp * container.resources.displayMetrics.density).toInt()
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i) as? LinearLayout
            val imageView = child?.getChildAt(0) as? ImageView ?: continue
            imageView.layoutParams = imageView.layoutParams.apply {
                width = px
                height = px
            }
        }
    }

    fun optimalIconSize(columnCount: Int): Int = when (columnCount.coerceIn(3, 7)) {
        3 -> 72
        4 -> 64
        5 -> 54
        6 -> 46
        7 -> 42
        else -> 54
    }

    fun optimalTextSize(columnCount: Int): Int = when (columnCount.coerceIn(3, 7)) {
        3 -> 13
        4 -> 12
        5 -> 11
        6 -> 10
        7 -> 9
        else -> 11
    }

    fun bindSizeSeekBar(
        seekBar: SeekBar,
        valueLabel: TextView,
        @StringRes formatRes: Int,
        min: Int,
        max: Int,
        current: Int,
        onValueChanged: (value: Int, fromUser: Boolean) -> Unit
    ) {
        val clamped = current.coerceIn(min, max)
        seekBar.max = max - min
        seekBar.progress = clamped - min
        valueLabel.text = valueLabel.context.getString(formatRes, clamped)
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                val value = min + progress
                valueLabel.text = valueLabel.context.getString(formatRes, value)
                onValueChanged(value, fromUser)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })
    }
}
