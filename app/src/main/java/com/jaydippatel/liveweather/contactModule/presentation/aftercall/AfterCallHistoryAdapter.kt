package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemAfterCallHistoryBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class AfterCallHistoryAdapter :
    ListAdapter<AfterCallHistoryRow, AfterCallHistoryAdapter.HistoryViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HistoryViewHolder {
        val binding = ItemAfterCallHistoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return HistoryViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HistoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class HistoryViewHolder(
        private val binding: ItemAfterCallHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(row: AfterCallHistoryRow) {
            val context = binding.root.context
            with(binding) {
                ivCallType.setImageResource(row.iconRes)
                tvDate.text = formatDate(context, row.timestampMillis)
                val typeLabel = context.getString(row.typeLabelRes)
                val durationText = formatDuration(context, row.durationSeconds)
                tvCallMeta.text = if (durationText != null) {
                    context.getString(
                        R.string.contact_after_call_summary_with_duration,
                        typeLabel,
                        durationText
                    )
                } else {
                    typeLabel
                }
            }
        }

        private fun formatDate(context: android.content.Context, timestampMillis: Long): String {
            val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
            val fullFormat = SimpleDateFormat("d MMM, h:mm a", Locale.getDefault())
            val date = Date(timestampMillis)
            val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
            val now = Calendar.getInstance()
            val isToday = target.get(Calendar.YEAR) == now.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == now.get(Calendar.DAY_OF_YEAR)
            if (isToday) {
                return context.getString(R.string.contact_after_call_today_fmt, timeFormat.format(date))
            }
            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val isYesterday = target.get(Calendar.YEAR) == yesterday.get(Calendar.YEAR) &&
                target.get(Calendar.DAY_OF_YEAR) == yesterday.get(Calendar.DAY_OF_YEAR)
            if (isYesterday) {
                return context.getString(R.string.contact_after_call_yesterday_fmt, timeFormat.format(date))
            }
            return fullFormat.format(date)
        }

        private fun formatDuration(context: android.content.Context, seconds: Long): String? {
            if (seconds <= 0L) return null
            val mins = (seconds / 60L).toInt()
            val remSecs = (seconds % 60L).toInt()
            return when {
                mins > 0 && remSecs > 0 ->
                    context.getString(R.string.contact_after_call_duration_min_sec, mins, remSecs)
                mins > 0 ->
                    context.getString(R.string.contact_after_call_duration_min, mins)
                else ->
                    context.getString(R.string.contact_after_call_duration, remSecs)
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<AfterCallHistoryRow>() {
        override fun areItemsTheSame(oldItem: AfterCallHistoryRow, newItem: AfterCallHistoryRow): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: AfterCallHistoryRow, newItem: AfterCallHistoryRow): Boolean =
            oldItem == newItem
    }
}
