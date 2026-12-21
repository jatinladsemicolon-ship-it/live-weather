package com.jaydippatel.liveweather.presentation.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemDailyDateChipBinding
import com.jaydippatel.liveweather.domain.model.DailyForecastItem
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter

internal class DailyDateSelectorAdapter(
    private val onDateClick: (String) -> Unit
) : ListAdapter<DailyDateSelectorRow, DailyDateSelectorAdapter.DateViewHolder>(DiffCallback) {

    fun submitDates(
        items: List<DailyForecastItem>,
        selectedDate: String?
    ) {
        submitList(
            items.map { item ->
                DailyDateSelectorRow(
                    item = item,
                    weekday = WeatherDisplayFormatter.formatDateWeekday(item.date),
                    date = WeatherDisplayFormatter.formatMonthDay(item.date),
                    selected = item.date == selectedDate
                )
            }
        )
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DateViewHolder =
        DateViewHolder(
            ItemDailyDateChipBinding.inflate(
                LayoutInflater.from(parent.context),
                parent,
                false
            ),
            onDateClick
        )

    override fun onBindViewHolder(holder: DateViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DateViewHolder(
        private val binding: ItemDailyDateChipBinding,
        private val onDateClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var boundDate: String? = null

        init {
            binding.layoutDateChip.setOnClickListener {
                boundDate?.let(onDateClick)
            }
        }

        fun bind(row: DailyDateSelectorRow) {
            boundDate = row.item.date
            val context = binding.root.context
            binding.tvDateChipWeekday.text = row.weekday
            binding.tvDateChipDate.text = row.date
            binding.layoutDateChip.setBackgroundResource(
                if (row.selected) R.drawable.bg_daily_date_selected
                else R.drawable.bg_daily_date_unselected
            )
            binding.tvDateChipWeekday.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (row.selected) android.R.color.white else com.jaydippatel.liveweather.R.color.dark
                )
            )
            binding.tvDateChipDate.setTextColor(
                ContextCompat.getColor(
                    context,
                    if (row.selected) android.R.color.white else com.jaydippatel.liveweather.R.color.gray_1
                )
            )
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<DailyDateSelectorRow>() {
            override fun areItemsTheSame(
                oldItem: DailyDateSelectorRow,
                newItem: DailyDateSelectorRow
            ): Boolean = oldItem.item.date == newItem.item.date

            override fun areContentsTheSame(
                oldItem: DailyDateSelectorRow,
                newItem: DailyDateSelectorRow
            ): Boolean = oldItem == newItem
        }
    }
}

internal data class DailyDateSelectorRow(
    val item: DailyForecastItem,
    val weekday: String,
    val date: String,
    val selected: Boolean
)
