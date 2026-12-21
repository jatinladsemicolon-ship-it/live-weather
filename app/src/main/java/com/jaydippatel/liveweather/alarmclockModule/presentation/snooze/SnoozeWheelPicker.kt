package com.jaydippatel.liveweather.alarmclockModule.presentation.snooze

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSnoozeWheelValueBinding

class SnoozeWheelPicker @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : RecyclerView(context, attrs, defStyleAttr) {

    private val snapHelper = LinearSnapHelper()
    private val listAdapter = WheelAdapter()
    private val layout = LinearLayoutManager(context, VERTICAL, false)

    private var minValue = 0
    private var rangeSize = 1
    private var active = true
    private var lastEmitted = 0

    var onValueChanged: ((Int) -> Unit)? = null
    var onActivated: (() -> Unit)? = null

    val value: Int
        get() = valueAt(snappedPosition())

    init {
        layoutManager = layout
        adapter = listAdapter
        snapHelper.attachToRecyclerView(this)
        overScrollMode = OVER_SCROLL_NEVER
        isNestedScrollingEnabled = false
        clipToPadding = true
        setHasFixedSize(true)
        addOnScrollListener(object : OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                if (newState == SCROLL_STATE_IDLE) emitValue()
            }
        })
    }

    fun setup(min: Int, max: Int, initial: Int) {
        minValue = min
        rangeSize = (max - min + 1).coerceAtLeast(1)
        lastEmitted = initial.coerceIn(min, max)
        listAdapter.notifyDataSetChanged()
        val start = (LOOP / 2) * rangeSize + (lastEmitted - minValue)
        post { layout.scrollToPositionWithOffset(start, 0) }
    }

    fun setActive(isActive: Boolean) {
        if (active == isActive) return
        active = isActive
        val first = layout.findFirstVisibleItemPosition()
        val last = layout.findLastVisibleItemPosition()
        if (first >= 0 && last >= first) {
            listAdapter.notifyItemRangeChanged(first, last - first + 1)
        }
    }

    override fun onInterceptTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN) onActivated?.invoke()
        return super.onInterceptTouchEvent(e)
    }

    private fun emitValue() {
        val next = value
        if (next == lastEmitted) return
        lastEmitted = next
        onValueChanged?.invoke(next)
    }

    private fun snappedPosition(): Int {
        val snapView = snapHelper.findSnapView(layout) ?: return layout.findFirstVisibleItemPosition()
        return getChildAdapterPosition(snapView).coerceAtLeast(0)
    }

    private fun valueAt(position: Int): Int {
        if (rangeSize <= 0) return minValue
        val index = ((position % rangeSize) + rangeSize) % rangeSize
        return minValue + index
    }

    private inner class WheelAdapter : Adapter<WheelAdapter.Holder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val binding = ItemSnoozeWheelValueBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            )
            return Holder(binding)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.bind(valueAt(position))
        }

        override fun getItemCount(): Int = rangeSize * LOOP

        inner class Holder(
            private val binding: ItemSnoozeWheelValueBinding
        ) : ViewHolder(binding.root) {

            fun bind(number: Int) = with(binding.tvValue) {
                text = String.format("%02d", number)
                setTextColor(
                    ContextCompat.getColor(
                        context,
                        if (active) R.color.alarm_primary else R.color.icon_secondary
                    )
                )
            }
        }
    }

    private companion object {
        const val LOOP = 201
    }
}
