package com.jaydippatel.liveweather.recentAppsModule.presentation

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemRecentAppBinding

class RecentAppsAdapter(
    private val onAppClick: (RecentAppUi) -> Unit
) : ListAdapter<RecentAppUi, RecentAppsAdapter.Holder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        return Holder(
            ItemRecentAppBinding.inflate(LayoutInflater.from(parent.context), parent, false),
            onAppClick
        )
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    class Holder(
        private val binding: ItemRecentAppBinding,
        private val onAppClick: (RecentAppUi) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: RecentAppUi) {
            binding.ivAppIcon.setImageDrawable(item.icon)
            binding.tvAppLabel.text = item.label
            binding.root.contentDescription = item.label
            binding.root.setOnClickListener { onAppClick(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<RecentAppUi>() {
        override fun areItemsTheSame(oldItem: RecentAppUi, newItem: RecentAppUi): Boolean {
            return oldItem.packageName == newItem.packageName
        }

        override fun areContentsTheSame(oldItem: RecentAppUi, newItem: RecentAppUi): Boolean {
            return oldItem.packageName == newItem.packageName &&
                oldItem.label == newItem.label &&
                oldItem.lastOpenedTime == newItem.lastOpenedTime
        }
    }
}
