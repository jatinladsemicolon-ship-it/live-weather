package com.jaydippatel.liveweather.alarmclockModule.presentation.widget

import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemAlarmWheelValueBinding

class AlarmWheelPicker @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr) {

    private val snapHelper = LinearSnapHelper()
    private val listAdapter = WheelAdapter()
    private val layout = LinearLayoutManager(context, VERTICAL, false)
    private val itemHeight = resources.getDimensionPixelSize(R.dimen.alarm_wheel_item_height)
    private val selectedSize = resources.getDimension(R.dimen.alarm_wheel_selected_text)
    private val unselectedSize = resources.getDimension(R.dimen.alarm_wheel_unselected_text)
    private val selectedColor = ContextCompat.getColor(context, R.color.text)
    private val unselectedColor = ContextCompat.getColor(context, R.color.alarm_wheel_unselected)

    private var labels: List<String> = emptyList()
    private var wrap = true
    private var suppressEmit = false
    private var lastEmitted = 0
    private var scrollToken = 0

    var onValueChanged: ((Int) -> Unit)? = null

    val selectedIndex: Int
        get() = indexAt(snappedPosition())

    init {
        layout.isAutoMeasureEnabled = false
        layoutManager = layout
        adapter = listAdapter
        snapHelper.attachToRecyclerView(this)
        overScrollMode = OVER_SCROLL_NEVER
        isNestedScrollingEnabled = false
        setHasFixedSize(true)
        clipToPadding = false
        setPadding(0, itemHeight, 0, itemHeight)
        addOnScrollListener(object : OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                restyle()
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState != SCROLL_STATE_IDLE) return
                emitValue()
                recenterIfNeeded()
            }
        })
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val height = itemHeight * VISIBLE_COUNT
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY))
    }

    fun setup(values: List<String>, initialIndex: Int, wrapSelector: Boolean) {
        labels = values
        wrap = wrapSelector && values.size > 1
        lastEmitted = initialIndex.coerceIn(0, values.lastIndex.coerceAtLeast(0))
        listAdapter.notifyDataSetChanged()
        scrollToIndex(lastEmitted)
    }

    fun setSelectedIndex(index: Int) {
        val next = index.coerceIn(0, labels.lastIndex.coerceAtLeast(0))
        if (lastEmitted == next && selectedIndex == next) {
            restyle()
            return
        }
        lastEmitted = next
        suppressEmit = true
        scrollToIndex(next)
        post { suppressEmit = false }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) {
            parent.requestDisallowInterceptTouchEvent(true)
        }
        return super.onInterceptTouchEvent(e)
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_MOVE -> parent.requestDisallowInterceptTouchEvent(true)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                parent.requestDisallowInterceptTouchEvent(false)
        }
        return super.onTouchEvent(e)
    }

    private fun scrollToIndex(index: Int) {
        val position = if (wrap) (LOOP / 2) * labels.size + index else index
        val token = ++scrollToken
        post {
            if (token != scrollToken) return@post
            layout.scrollToPositionWithOffset(position, 0)
            post {
                if (token != scrollToken) return@post
                restyle()
            }
        }
    }

    private fun recenterIfNeeded() {
        if (!wrap || labels.isEmpty()) return
        val position = snappedPosition()
        val size = labels.size
        if (position in size..(size * (LOOP - 1))) return
        suppressEmit = true
        layout.scrollToPositionWithOffset((LOOP / 2) * size + indexAt(position), 0)
        post { suppressEmit = false }
    }

    private fun emitValue() {
        if (suppressEmit) return
        val next = selectedIndex
        if (next == lastEmitted) return
        lastEmitted = next
        onValueChanged?.invoke(next)
    }

    private fun restyle() {
        val selected = if (scrollState == SCROLL_STATE_IDLE) {
            lastEmitted
        } else {
            indexAt(snappedPosition())
        }
        for (i in 0 until childCount) {
            val child = getChildAt(i)
            val holder = getChildViewHolder(child) as WheelAdapter.Holder
            val position = holder.bindingAdapterPosition
            if (position == NO_POSITION) continue
            holder.applySelected(indexAt(position) == selected)
        }
    }

    private fun snappedPosition(): Int {
        val snapView = snapHelper.findSnapView(layout) ?: return layout.findFirstVisibleItemPosition()
        return getChildAdapterPosition(snapView).coerceAtLeast(0)
    }

    private fun indexAt(position: Int): Int {
        if (labels.isEmpty()) return 0
        if (!wrap) return position.coerceIn(0, labels.lastIndex)
        val size = labels.size
        return ((position % size) + size) % size
    }

    private inner class WheelAdapter : Adapter<WheelAdapter.Holder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemAlarmWheelValueBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val index = indexAt(position)
            holder.bind(labels[index])
            holder.applySelected(index == lastEmitted)
        }

        override fun getItemCount(): Int {
            if (labels.isEmpty()) return 0
            return if (wrap) labels.size * LOOP else labels.size
        }

        inner class Holder(
            private val binding: ItemAlarmWheelValueBinding
        ) : ViewHolder(binding.root) {

            fun bind(label: String) = with(binding) {
                tvValue.text = label
            }

            fun applySelected(selected: Boolean) = with(binding.tvValue) {
                setTextColor(if (selected) selectedColor else unselectedColor)
                setTextSize(
                    TypedValue.COMPLEX_UNIT_PX,
                    if (selected) selectedSize else unselectedSize
                )
            }
        }
    }

    private companion object {
        const val LOOP = 21
        const val VISIBLE_COUNT = 3
    }
}
