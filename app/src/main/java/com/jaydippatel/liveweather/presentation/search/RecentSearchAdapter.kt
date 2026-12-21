package com.jaydippatel.liveweather.presentation.search

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemRecentSearchBinding
import com.jaydippatel.liveweather.domain.model.LocationSearchItem

class RecentSearchAdapter(
    private val onItemClick: (LocationSearchItem) -> Unit
) : ListAdapter<LocationSearchItem, RecentSearchAdapter.RecentSearchViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecentSearchViewHolder {
        val binding = ItemRecentSearchBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return RecentSearchViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: RecentSearchViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class RecentSearchViewHolder(
        private val binding: ItemRecentSearchBinding,
        private val onItemClick: (LocationSearchItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentItem: LocationSearchItem? = null

        init {
            binding.cardRecentSearch.setOnClickListener {
                currentItem?.let(onItemClick)
            }
        }

        fun bind(item: LocationSearchItem) {
            currentItem = item
            binding.tvCityName.text = item.name
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<LocationSearchItem>() {
            override fun areItemsTheSame(
                oldItem: LocationSearchItem,
                newItem: LocationSearchItem
            ): Boolean = oldItem.name == newItem.name &&
                oldItem.lat == newItem.lat &&
                oldItem.lon == newItem.lon

            override fun areContentsTheSame(
                oldItem: LocationSearchItem,
                newItem: LocationSearchItem
            ): Boolean = oldItem == newItem
        }
    }
}

