package com.jaydippatel.liveweather.calendarModule.presentation

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemCalendarDayBinding
import com.jaydippatel.liveweather.databinding.ItemCalendarWeekBinding

class CalendarWeekAdapter(
    private val onEventClicked: (Long) -> Unit
) : RecyclerView.Adapter<CalendarWeekAdapter.WeekViewHolder>() {

    private var weeks: List<CalendarWeekUi> = emptyList()

    fun submit(newWeeks: List<CalendarWeekUi>) {
        val previous = this.weeks
        if (previous == newWeeks) return
        this.weeks = newWeeks
        if (previous.size != newWeeks.size) {
            notifyDataSetChanged()
            return
        }
        for (index in newWeeks.indices) {
            if (previous[index] != newWeeks[index]) {
                notifyItemChanged(index, PAYLOAD_WEEK)
            }
        }
    }

    override fun getItemCount(): Int = weeks.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): WeekViewHolder {
        val binding = ItemCalendarWeekBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return WeekViewHolder(binding)
    }

    override fun onBindViewHolder(holder: WeekViewHolder, position: Int) {
        holder.bind(weeks[position], onEventClicked)
    }

    override fun onBindViewHolder(
        holder: WeekViewHolder,
        position: Int,
        payloads: MutableList<Any>
    ) {
        if (payloads.contains(PAYLOAD_WEEK)) {
            holder.bind(weeks[position], onEventClicked)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    class WeekViewHolder(
        private val binding: ItemCalendarWeekBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        private val dayBindings = listOf(
            binding.day0,
            binding.day1,
            binding.day2,
            binding.day3,
            binding.day4,
            binding.day5,
            binding.day6
        )

        fun bind(
            week: CalendarWeekUi,
            onEventClicked: (Long) -> Unit
        ) {
            dayBindings.forEachIndexed { index, dayBinding ->
                val day = week.days.getOrNull(index) ?: return@forEachIndexed
                bindDay(dayBinding, day, onEventClicked)
            }
        }

        private fun bindDay(
            dayBinding: ItemCalendarDayBinding,
            day: CalendarDayUi,
            onEventClicked: (Long) -> Unit
        ) = with(dayBinding) {
            tvDay.text = day.key.day.toString()
            if (day.isToday) {
                tvDay.setBackgroundResource(R.drawable.bg_calendar_today_mini)
            } else {
                tvDay.background = null
            }
            tvDay.setTextColor(
                when {
                    day.isToday -> Color.WHITE
                    day.inMonth -> root.context.getColor(com.jaydippatel.liveweather.R.color.text)
                    else -> root.context.getColor(R.color.calendar_out_of_month)
                }
            )
            bindEvent(eventFirst, tvTitleFirst, tvTimeFirst, day.events.getOrNull(0), onEventClicked)
            bindEvent(eventSecond, tvTitleSecond, tvTimeSecond, day.events.getOrNull(1), onEventClicked)
        }

        private fun bindEvent(
            container: android.view.View,
            titleView: android.widget.TextView,
            timeView: android.widget.TextView,
            event: CalendarEventUi?,
            onEventClicked: (Long) -> Unit
        ) {
            container.isVisible = event != null
            if (event == null) {
                container.setOnClickListener(null)
                return
            }
            val context = container.context
            val title = event.title.ifBlank { context.getString(R.string.calendar_no_title) }
            val time = if (event.allDay) {
                context.getString(R.string.calendar_all_day)
            } else {
                event.timeLabel.orEmpty()
            }
            titleView.text = title
            timeView.text = time
            timeView.isVisible = time.isNotEmpty()
            container.backgroundTintList = ColorStateList.valueOf(event.color)
            container.contentDescription = if (time.isEmpty()) title else "$title, $time"
            container.setOnClickListener { onEventClicked(event.eventId) }
        }
    }

    private companion object {
        const val PAYLOAD_WEEK = "week"
    }
}
