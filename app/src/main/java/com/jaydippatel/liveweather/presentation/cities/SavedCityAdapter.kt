package com.jaydippatel.liveweather.presentation.cities

import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import androidx.core.view.isVisible
import coil.load
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSavedCityBinding
import com.jaydippatel.liveweather.domain.model.SavedCity
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplayFormatter
import com.jaydippatel.liveweather.presentation.settings.WeatherDisplaySettings

class SavedCityAdapter(
    private val onRemoveClick: (SavedCity) -> Unit,
    private val onCityClick: (SavedCity) -> Unit,
    private val onDefaultClick: (SavedCity) -> Unit,
    private val onDragHandleTouch: (RecyclerView.ViewHolder) -> Unit
) : ListAdapter<SavedCity, SavedCityAdapter.SavedCityViewHolder>(DiffCallback) {

    private var displaySettings = WeatherDisplaySettings()

    var isEditing: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    private var reorderedCities: List<SavedCity> = emptyList()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SavedCityViewHolder {
        val binding = ItemSavedCityBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return SavedCityViewHolder(
            binding,
            onRemoveClick,
            onCityClick,
            onDefaultClick,
            onDragHandleTouch
        ) { displaySettings }
    }

    override fun onBindViewHolder(holder: SavedCityViewHolder, position: Int) {
        val canRemove = !isEditing && itemCount > 1
        holder.bind(getItem(position), isEditing, canRemove)
    }

    override fun onCurrentListChanged(
        previousList: MutableList<SavedCity>,
        currentList: MutableList<SavedCity>
    ) {
        super.onCurrentListChanged(previousList, currentList)
        if (previousList.size != currentList.size) {
            notifyItemRangeChanged(0, currentList.size)
        }
    }

    fun moveItem(fromPosition: Int, toPosition: Int) {
        val reordered = reorderedCities.toMutableList()
        if (fromPosition !in reordered.indices || toPosition !in reordered.indices) return
        val moved = reordered.removeAt(fromPosition)
        reordered.add(toPosition, moved)
        reorderedCities = reordered
        submitList(reorderedCities)
    }

    fun beginReorder() {
        reorderedCities = currentList.toList()
    }

    fun finishReorder(): List<SavedCity> = reorderedCities.also {
        reorderedCities = emptyList()
    }

    internal fun updateDisplaySettings(settings: WeatherDisplaySettings) {
        if (displaySettings == settings) return
        displaySettings = settings
        notifyDataSetChanged()
    }

    class SavedCityViewHolder internal constructor(
        private val binding: ItemSavedCityBinding,
        private val onRemoveClick: (SavedCity) -> Unit,
        private val onCityClick: (SavedCity) -> Unit,
        private val onDefaultClick: (SavedCity) -> Unit,
        private val onDragHandleTouch: (RecyclerView.ViewHolder) -> Unit,
        private val getDisplaySettings: () -> WeatherDisplaySettings
    ) : RecyclerView.ViewHolder(binding.root) {

        private var city: SavedCity? = null
        private var isEditing = false

        init {
            binding.root.setOnClickListener {
                if (!isEditing) city?.let(onCityClick)
            }
            binding.btnCityAction.setOnClickListener {
                city?.let(onRemoveClick)
            }
            binding.btnDefaultCity.setOnClickListener {
                city?.let(onDefaultClick)
            }
            binding.btnDragCity.setOnTouchListener { _, event ->
                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                    onDragHandleTouch(this)
                }
                false
            }
        }

        fun bind(item: SavedCity, isEditing: Boolean, canRemove: Boolean) {
            city = item
            this.isEditing = isEditing
            binding.root.isClickable = !isEditing
            binding.root.isFocusable = !isEditing
            binding.tvCityName.text = item.name
            binding.tvCitySubtitle.text = item.subtitle
            binding.tvDefaultLabel.isVisible = item.isDefault
            binding.tvDefaultLabel.text = binding.root.context.getString(R.string.default_city)
            binding.tvCityTemperature.isVisible = item.temperatureC != null
            val settings = getDisplaySettings()
            item.temperatureC?.let {
                binding.tvCityTemperature.text =
                    WeatherDisplayFormatter.formatTemperature(binding.root.context, it, settings)
            }
            binding.tvCityCondition.isVisible = !item.conditionText.isNullOrBlank()
            binding.tvCityCondition.text = item.conditionText.orEmpty()
            binding.ivCityWeather.isVisible = !item.conditionIconUrl.isNullOrBlank() && !isEditing
            binding.llDesc.isVisible = !item.conditionIconUrl.isNullOrBlank() && !isEditing

            binding.ivCityWeather.load(item.conditionIconUrl) {
                crossfade(true)
                placeholder(R.drawable.ic_hero_partly_cloudy)
            }
            binding.ivCityMarker.isVisible = item.isDefault
            binding.btnCityAction.isVisible = canRemove
            binding.btnDefaultCity.isVisible = isEditing
            binding.btnDragCity.isVisible = isEditing
            binding.btnDefaultCity.setImageResource(
                if (item.isDefault) R.drawable.ic_city_star_selected
                else R.drawable.ic_city_star_unselected
            )
            binding.btnDefaultCity.contentDescription = binding.root.context.getString(
                if (item.isDefault) R.string.default_city
                else R.string.set_default_city
            )
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<SavedCity>() {
        override fun areItemsTheSame(oldItem: SavedCity, newItem: SavedCity): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: SavedCity, newItem: SavedCity): Boolean =
            oldItem == newItem
    }
}
