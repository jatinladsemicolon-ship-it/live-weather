package com.jaydippatel.common.presentation.shimmer

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.widget.GridLayout
import androidx.core.content.withStyledAttributes
import com.jaydippatel.liveweather.R

class SkeletonListLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ShimmerLayout(context, attrs, defStyleAttr) {

    private val grid = GridLayout(context).apply {
        layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private var itemLayoutRes: Int = 0
    private var columns: Int = 1
    private var lastWidth: Int = 0
    private var lastHeight: Int = 0

    init {
        addView(grid)
        context.withStyledAttributes(attrs, R.styleable.SkeletonListLayout, defStyleAttr, 0) {
            itemLayoutRes = getResourceId(R.styleable.SkeletonListLayout_skeletonItemLayout, 0)
            columns = getInt(
                R.styleable.SkeletonListLayout_skeletonColumns,
                resources.getInteger(R.integer.shimmer_skeleton_columns)
            ).coerceAtLeast(1)
        }
        grid.columnCount = columns
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w != lastWidth || h != lastHeight) {
            lastWidth = w
            lastHeight = h
            rebuildItems()
        }
    }

    fun setSkeletonItemLayout(layoutRes: Int) {
        if (itemLayoutRes == layoutRes) return
        itemLayoutRes = layoutRes
        rebuildItems()
    }

    fun setSkeletonColumns(columnCount: Int) {
        val next = columnCount.coerceAtLeast(1)
        if (columns == next) return
        columns = next
        grid.columnCount = columns
        rebuildItems()
    }

    private fun rebuildItems() {
        if (itemLayoutRes == 0 || width <= 0 || height <= 0) return

        val inflater = LayoutInflater.from(context)
        val sample = inflater.inflate(itemLayoutRes, grid, false)
        val itemWidth = (width / columns).coerceAtLeast(1)
        sample.measure(
            MeasureSpec.makeMeasureSpec(itemWidth, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        )
        val itemHeight = sample.measuredHeight.coerceAtLeast(1)
        val rows = ((height + itemHeight - 1) / itemHeight).coerceAtLeast(1)
        val needed = rows * columns

        if (grid.childCount == needed) return

        grid.removeAllViews()
        repeat(needed) {
            val item = inflater.inflate(itemLayoutRes, grid, false)
            item.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            item.isFocusable = false
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = GridLayout.LayoutParams.WRAP_CONTENT
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
            }
            grid.addView(item, params)
        }
        hideSkeletonChildren(this)
    }
}
