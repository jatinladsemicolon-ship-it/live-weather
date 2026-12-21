package com.jaydippatel.liveweather.launcher.views

import android.content.Context
import android.text.TextPaint
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.util.DOCK_COLUMNS
import kotlin.math.ceil

class HomeScreenBandMetrics(
    context: Context,
    val width: Int,
    val height: Int,
    val cols: Int,
    val rows: Int,
    showLabels: Boolean,
    textSizeSp: Float,
    iconSizeDp: Int,
    topReservedPx: Int = 0,
    private val bottomReservedPx: Int = 0
) {
    private val res = context.resources
    private val density = res.displayMetrics.density

    val dockBottomPadding: Int = res.getDimensionPixelSize(R.dimen._12sdp)
    val dockHeight: Int = (72 * density).toInt()
    val dockHMargin: Int = res.getDimensionPixelSize(R.dimen._16sdp)
    val dockItemInset: Int = res.getDimensionPixelSize(R.dimen._4sdp)
    val arrowHeight: Int = res.getDimensionPixelSize(R.dimen._16sdp)
    val searchHeight: Int = res.getDimensionPixelSize(R.dimen._48sdp)
    val searchHMargin: Int = res.getDimensionPixelSize(R.dimen._16sdp)
    val searchGap: Int = res.getDimensionPixelSize(R.dimen._8sdp)
    val cellWidth: Int = if (cols > 0) width / cols else width
    val dockInnerWidth: Int = (width - dockHMargin * 2).coerceAtLeast(0)
    val dockCellWidth: Int = if (DOCK_COLUMNS > 0) dockInnerWidth / DOCK_COLUMNS else dockInnerWidth

    val dockBottom: Int get() = (height - bottomReservedPx - dockBottomPadding).coerceAtLeast(dockHeight)
    val dockTop: Int get() = dockBottom - dockHeight
    val arrowBottom: Int get() = dockTop
    val arrowTop: Int get() = arrowBottom - arrowHeight
    val searchBottom: Int get() = arrowTop - searchGap
    val searchTop: Int get() = searchBottom - searchHeight
    val workspaceCeiling: Int = (topReservedPx + searchGap).coerceAtLeast(searchGap)
    val row0Bottom: Int get() = searchTop - searchGap
    val rowHeight: Int = computeRowHeight(showLabels, textSizeSp, iconSizeDp)
    val row0Top: Int get() = row0Bottom - rowHeight

    val totalRows: Int
        get() {
            val safeRowHeight = rowHeight.coerceAtLeast(1)
            val available = (row0Bottom - workspaceCeiling).coerceAtLeast(0)
            val fit = available / safeRowHeight
            val rowCap = maxOf(10, rows.coerceIn(2, 10))
            return fit.coerceIn(1, rowCap)
        }

    fun workspaceTop(row: Int): Int = (row0Top - (row * rowHeight)).coerceAtLeast(workspaceCeiling)

    fun workspaceBottom(row: Int): Int = workspaceTop(row) + rowHeight

    fun resolveCell(x: Float, y: Float): Triple<Int, Int, Boolean> {
        if (y >= dockTop) {
            val innerX = (x - dockHMargin).coerceIn(0f, dockInnerWidth.toFloat())
            val col = (innerX / dockCellWidth.coerceAtLeast(1)).toInt().coerceIn(0, DOCK_COLUMNS - 1)
            return Triple(col, 0, true)
        }
        val col = (x / cellWidth.coerceAtLeast(1)).toInt().coerceIn(0, (cols - 1).coerceAtLeast(0))
        val safeRowHeight = rowHeight.coerceAtLeast(1)
        val maxRow = (totalRows - 1).coerceAtLeast(0)
        val row = when {
            y >= row0Top -> 0
            y <= workspaceCeiling -> maxRow
            else -> {
                val dist = (row0Top - y).toInt()
                if (dist <= 0) 0 else ((dist - 1) / safeRowHeight) + 1
            }
        }.coerceIn(0, maxRow)
        return Triple(col, row, false)
    }

    private fun computeRowHeight(showLabels: Boolean, textSizeSp: Float, iconSizeDp: Int): Int {
        val iconPx = (iconSizeDp * density).toInt()
        val cellPaddingPx = res.getDimensionPixelSize(R.dimen._4sdp) * 2
        val labelMarginPx = if (showLabels) res.getDimensionPixelSize(R.dimen._2sdp) else 0
        val labelPx = if (showLabels) labelHeightPx(textSizeSp) else 0
        return (iconPx + cellPaddingPx + labelMarginPx + labelPx)
            .coerceAtLeast((52 * density).toInt())
            .coerceAtLeast(1)
    }

    private fun labelHeightPx(textSizeSp: Float): Int {
        val paint = TextPaint()
        paint.textSize = textSizeSp.coerceAtLeast(8f) * res.displayMetrics.scaledDensity
        val fm = paint.fontMetrics
        val lineHeight = ceil((fm.descent - fm.ascent + fm.leading).toDouble()).toInt()
        val shadowPad = res.getDimensionPixelSize(R.dimen._2sdp)
        return lineHeight.coerceAtLeast(paint.textSize.toInt()) + shadowPad
    }
}
