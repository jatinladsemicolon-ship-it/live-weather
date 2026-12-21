package com.jaydippatel.liveweather.presentation.search

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemLocationResultBinding
import com.jaydippatel.liveweather.domain.model.LocationSearchItem

class LocationResultAdapter(
    private val onItemClick: (LocationSearchItem) -> Unit
) : ListAdapter<LocationSearchItem, LocationResultAdapter.LocationResultViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LocationResultViewHolder {
        val binding = ItemLocationResultBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LocationResultViewHolder(binding, onItemClick)
    }

    override fun onBindViewHolder(holder: LocationResultViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class LocationResultViewHolder(
        private val binding: ItemLocationResultBinding,
        private val onItemClick: (LocationSearchItem) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var currentItem: LocationSearchItem? = null

        init {
            binding.cardLocationResult.setOnClickListener {
                currentItem?.let(onItemClick)
            }
        }

        fun bind(item: LocationSearchItem) {
            currentItem = item
            binding.tvCityName.text = item.name
            val subtitle = item.formattedSubtitle
            binding.tvRegionCountry.text = subtitle
            binding.tvRegionCountry.isVisible = subtitle.isNotEmpty()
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

