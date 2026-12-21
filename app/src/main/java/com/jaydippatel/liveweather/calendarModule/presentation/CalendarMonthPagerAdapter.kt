package com.jaydippatel.liveweather.calendarModule.presentation

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemCalendarMonthPageBinding
import java.text.DateFormatSymbols
import java.util.Calendar

class CalendarMonthPagerAdapter(
    private val onEventClicked: (Long) -> Unit
) : RecyclerView.Adapter<CalendarMonthPagerAdapter.PageViewHolder>() {

    private var pages: List<CalendarMonthPageUi> = emptyList()
    private val sharedWeekPool = RecyclerView.RecycledViewPool().apply {
        setMaxRecycledViews(0, 18)
    }

    fun pageAt(position: Int): CalendarMonthPageUi? = pages.getOrNull(position)

    /**
     * @return true when the month sequence itself changed.
     */
    fun submit(pages: List<CalendarMonthPageUi>): Boolean {
        val previous = this.pages
        if (pages === previous) return false
        val structureChanged = previous.size != pages.size ||
            previous.indices.any { index ->
                previous[index].year != pages[index].year || previous[index].month != pages[index].month
            }
        this.pages = pages
        if (structureChanged) {
            notifyDataSetChanged()
            return true
        }
        pages.forEachIndexed { index, page ->
            if (previous[index].weeks != page.weeks) notifyItemChanged(index, PAYLOAD_WEEKS)
        }
        return false
    }

    override fun getItemCount(): Int = pages.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PageViewHolder {
        val binding = ItemCalendarMonthPageBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PageViewHolder(binding, onEventClicked, sharedWeekPool)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int) {
        holder.bind(pages[position], weeksOnly = false)
    }

    override fun onBindViewHolder(holder: PageViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.contains(PAYLOAD_WEEKS)) {
            holder.bind(pages[position], weeksOnly = true)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    class PageViewHolder(
        private val binding: ItemCalendarMonthPageBinding,
        onEventClicked: (Long) -> Unit,
        sharedWeekPool: RecyclerView.RecycledViewPool
    ) : RecyclerView.ViewHolder(binding.root) {

        private val weekAdapter = CalendarWeekAdapter(onEventClicked)
        private var weekdaysBound: Boolean = false

        init {
            binding.rvWeeks.apply {
                setRecycledViewPool(sharedWeekPool)
                setHasFixedSize(true)
                layoutManager = WeekLayoutManager(context)
                adapter = weekAdapter
                itemAnimator = null
            }
        }

        fun bind(page: CalendarMonthPageUi, weeksOnly: Boolean) {
            if (!weeksOnly && !weekdaysBound) {
                bindWeekdays()
                weekdaysBound = true
            }
            weekAdapter.submit(page.weeks)
        }

        private fun bindWeekdays() = with(binding) {
            val symbols = DateFormatSymbols.getInstance()
            val labels = listOf(tvSun, tvMon, tvTue, tvWed, tvThu, tvFri, tvSat)
            val days = listOf(
                Calendar.SUNDAY,
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY,
                Calendar.SATURDAY
            )
            labels.zip(days).forEach { (label, day) ->
                label.text = symbols.shortWeekdays[day].trimEnd('.')
            }
        }
    }

    private class WeekLayoutManager(
        context: android.content.Context
    ) : LinearLayoutManager(context) {

        override fun canScrollVertically(): Boolean = false

        override fun generateDefaultLayoutParams(): RecyclerView.LayoutParams {
            return applyRowHeight(super.generateDefaultLayoutParams())
        }

        override fun generateLayoutParams(
            c: android.content.Context?,
            attrs: android.util.AttributeSet?
        ): RecyclerView.LayoutParams {
            return applyRowHeight(super.generateLayoutParams(c, attrs))
        }

        override fun generateLayoutParams(lp: ViewGroup.LayoutParams?): RecyclerView.LayoutParams {
            return applyRowHeight(super.generateLayoutParams(lp))
        }

        override fun checkLayoutParams(lp: RecyclerView.LayoutParams?): Boolean {
            if (lp == null) return false
            val target = rowHeight()
            if (target > 0 && lp.height != target) {
                lp.height = target
            }
            return true
        }

        private fun applyRowHeight(lp: RecyclerView.LayoutParams): RecyclerView.LayoutParams {
            val target = rowHeight()
            if (target > 0) lp.height = target
            return lp
        }

        private fun rowHeight(): Int {
            val count = itemCount
            val available = height - paddingTop - paddingBottom
            return if (count > 0 && available > 0) available / count else 0
        }
    }

    private companion object {
        const val PAYLOAD_WEEKS = "weeks"
    }
}
