package com.jaydippatel.liveweather.presentation.airquality

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemAqiCategoryBinding
import com.jaydippatel.liveweather.domain.model.AirQualityLevel
import com.jaydippatel.liveweather.R

internal class AirQualityCategoryAdapter(
    private val currentLevel: AirQualityLevel
) : ListAdapter<AirQualityCategory, AirQualityCategoryAdapter.CategoryViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val binding = ItemAqiCategoryBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return CategoryViewHolder(binding, currentLevel)
    }

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    internal class CategoryViewHolder(
        private val binding: ItemAqiCategoryBinding,
        private val currentLevel: AirQualityLevel
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: AirQualityCategory) {
            val context = binding.root.context
            binding.ivCategoryIcon.setImageResource(item.iconRes)
            binding.tvCategoryName.text = context.getString(item.titleRes)
            binding.tvCategoryName.setTextColor(context.getColor(item.colorRes))
            binding.tvCategoryRange.setText(item.rangeRes)
            binding.tvCategoryDescription.setText(item.descriptionRes)

            val isCurrent = item.level == currentLevel
            binding.root.contentDescription = context.getString(
                R.string.aqi_category_accessibility,
                context.getString(item.titleRes),
                context.getString(item.rangeRes),
                context.getString(item.descriptionRes),
                if (isCurrent) context.getString(R.string.aqi_current_category) else ""
            )
            binding.dividerCategory.isVisible = item.level != AirQualityLevel.HAZARDOUS
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<AirQualityCategory>() {
            override fun areItemsTheSame(
                oldItem: AirQualityCategory,
                newItem: AirQualityCategory
            ): Boolean = oldItem.level == newItem.level

            override fun areContentsTheSame(
                oldItem: AirQualityCategory,
                newItem: AirQualityCategory
            ): Boolean = oldItem == newItem
        }
    }
}
