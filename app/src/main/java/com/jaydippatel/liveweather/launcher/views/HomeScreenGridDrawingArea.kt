package com.jaydippatel.liveweather.launcher.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R

class HomeScreenGridDrawingArea @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var highlightCol: Int = -1
    var highlightRow: Int = -1
    var isHighlightDocked: Boolean = false
    var metrics: HomeScreenBandMetrics? = null
        set(value) {
            field = value
            invalidate()
        }

    private val placeholderDrawable: Drawable? =
        ContextCompat.getDrawable(context, R.drawable.app_placeholder_square)
    private val tempRect = Rect()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val band = metrics ?: return
        if (highlightCol == -1) return

        if (isHighlightDocked) {
            val left = band.dockHMargin + highlightCol * band.dockCellWidth
            tempRect.set(
                left + 4,
                band.dockTop + band.dockItemInset + 4,
                left + band.dockCellWidth - 4,
                band.dockBottom - band.dockItemInset - 4
            )
        } else {
            val left = highlightCol * band.cellWidth
            val top = band.workspaceTop(highlightRow)
            val bottom = band.workspaceBottom(highlightRow)
            tempRect.set(left + 4, top + 4, left + band.cellWidth - 4, bottom - 4)
        }
        placeholderDrawable?.bounds = tempRect
        placeholderDrawable?.draw(canvas)
    }

    fun setHighlightCell(col: Int, row: Int, isDocked: Boolean) {
        if (highlightCol != col || highlightRow != row || isHighlightDocked != isDocked) {
            highlightCol = col
            highlightRow = row
            isHighlightDocked = isDocked
            invalidate()
        }
    }

    fun clearHighlight() {
        if (highlightCol != -1 || highlightRow != -1) {
            highlightCol = -1
            highlightRow = -1
            isHighlightDocked = false
            invalidate()
        }
    }
}
