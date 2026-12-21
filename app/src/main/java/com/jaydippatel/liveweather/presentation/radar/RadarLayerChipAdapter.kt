package com.jaydippatel.liveweather.presentation.radar

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemRadarLayerChipBinding
import com.jaydippatel.liveweather.domain.model.RadarWeatherLayer

internal data class RadarLayerChipItem(
    val layer: RadarWeatherLayer,
    val titleRes: Int,
    val iconRes: Int,
    val isSelected: Boolean = false
)

internal class RadarLayerChipAdapter(
    private val onLayerSelected: (RadarWeatherLayer) -> Unit
) : ListAdapter<RadarLayerChipItem, RadarLayerChipAdapter.LayerChipViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LayerChipViewHolder {
        val binding = ItemRadarLayerChipBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LayerChipViewHolder(binding, onLayerSelected)
    }

    override fun onBindViewHolder(holder: LayerChipViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class LayerChipViewHolder(
        private val binding: ItemRadarLayerChipBinding,
        private val onLayerSelected: (RadarWeatherLayer) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: RadarLayerChipItem) {
            val context = binding.root.context
            val selectedColor = ContextCompat.getColor(context, R.color.dialog_primary)
            val unselectedColor = ContextCompat.getColor(context, R.color.dark)

            binding.root.apply {
                text = context.getString(item.titleRes)
                setIconResource(item.iconRes)
                iconTint = ColorStateList.valueOf(
                    if (item.isSelected) selectedColor else unselectedColor
                )
                setTextColor(if (item.isSelected) selectedColor else unselectedColor)
                backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(
                        context,
                        if (item.isSelected) {
                            R.color.location_chip_bg
                        } else {
                            R.color.surface_bg
                        }
                    )
                )
                contentDescription = context.getString(item.titleRes)
                setOnClickListener { onLayerSelected(item.layer) }
            }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<RadarLayerChipItem>() {
            override fun areItemsTheSame(
                oldItem: RadarLayerChipItem,
                newItem: RadarLayerChipItem
            ): Boolean = oldItem.layer == newItem.layer

            override fun areContentsTheSame(
                oldItem: RadarLayerChipItem,
                newItem: RadarLayerChipItem
            ): Boolean = oldItem == newItem
        }
    }
}
