package com.jaydippatel.liveweather.calendarModule.presentation

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemCalendarStripMonthBinding
import com.jaydippatel.liveweather.databinding.ItemCalendarStripYearBinding

class CalendarMonthStripAdapter(
    private val onMonthClicked: (year: Int, month: Int) -> Unit
) : ListAdapter<CalendarStripItem, RecyclerView.ViewHolder>(Diff) {

    private var selectedYear: Int = -1
    private var selectedMonth: Int = -1

    /** Updates the highlight on the two chips that changed, without diffing the whole strip. */
    fun setSelected(year: Int, month: Int) {
        if (selectedYear == year && selectedMonth == month) return
        val previousYear = selectedYear
        val previousMonth = selectedMonth
        selectedYear = year
        selectedMonth = month
        val items = currentList
        if (previousYear > 0) {
            val previousIndex = indexOfMonth(items, previousYear, previousMonth)
            if (previousIndex >= 0) notifyItemChanged(previousIndex, PAYLOAD_SELECTION)
        }
        val nextIndex = indexOfMonth(items, year, month)
        if (nextIndex >= 0) notifyItemChanged(nextIndex, PAYLOAD_SELECTION)
    }

    private fun indexOfMonth(items: List<CalendarStripItem>, year: Int, month: Int): Int {
        return items.indexOfFirst { item ->
            item is CalendarStripItem.Month && item.year == year && item.month == month
        }
    }

    private fun isSelected(item: CalendarStripItem.Month): Boolean {
        return item.year == selectedYear && item.month == selectedMonth
    }

    override fun getItemViewType(position: Int): Int {
        return when (getItem(position)) {
            is CalendarStripItem.Month -> VIEW_MONTH
            is CalendarStripItem.Year -> VIEW_YEAR
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_MONTH) {
            MonthViewHolder(ItemCalendarStripMonthBinding.inflate(inflater, parent, false))
        } else {
            YearViewHolder(ItemCalendarStripYearBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is CalendarStripItem.Month -> (holder as MonthViewHolder).bind(item, isSelected(item), onMonthClicked)
            is CalendarStripItem.Year -> (holder as YearViewHolder).bind(item)
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        val item = getItem(position)
        if (payloads.isNotEmpty() && holder is MonthViewHolder && item is CalendarStripItem.Month) {
            holder.bindSelection(isSelected(item))
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    private class MonthViewHolder(
        private val binding: ItemCalendarStripMonthBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private var backgroundReady: Boolean = false

        fun bind(item: CalendarStripItem.Month, selected: Boolean, onMonthClicked: (Int, Int) -> Unit) = with(binding) {
            tvMonth.text = item.label
            bindSelection(selected)
            tvMonth.setOnClickListener { onMonthClicked(item.year, item.month) }
        }

        fun bindSelection(selected: Boolean) = with(binding) {
            // One mutated drawable per chip. Swapping the background on and off changes
            // the chip width and makes the row jump while the month is changing.
            if (!backgroundReady) {
                tvMonth.background = androidx.core.content.ContextCompat
                    .getDrawable(root.context, R.drawable.bg_calendar_month_selected)
                    ?.mutate()
                backgroundReady = true
            }
            tvMonth.background?.alpha = if (selected) 255 else 0
            tvMonth.setTextColor(
                root.context.getColor(
                    if (selected) {
                        com.jaydippatel.liveweather.R.color.primary
                    } else {
                        com.jaydippatel.liveweather.R.color.gray_1
                    }
                )
            )
        }
    }

    private class YearViewHolder(
        private val binding: ItemCalendarStripYearBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CalendarStripItem.Year) {
            binding.tvYear.text = item.label
        }
    }

    private object Diff : DiffUtil.ItemCallback<CalendarStripItem>() {
        override fun areItemsTheSame(oldItem: CalendarStripItem, newItem: CalendarStripItem): Boolean {
            return oldItem.stableId == newItem.stableId
        }

        override fun areContentsTheSame(oldItem: CalendarStripItem, newItem: CalendarStripItem): Boolean {
            return oldItem == newItem
        }

        override fun getChangePayload(oldItem: CalendarStripItem, newItem: CalendarStripItem): Any? {
            return if (oldItem is CalendarStripItem.Month && newItem is CalendarStripItem.Month) {
                PAYLOAD_SELECTION
            } else {
                null
            }
        }
    }

    private companion object {
        const val VIEW_MONTH = 0
        const val VIEW_YEAR = 1
        const val PAYLOAD_SELECTION = "selection"
    }
}
