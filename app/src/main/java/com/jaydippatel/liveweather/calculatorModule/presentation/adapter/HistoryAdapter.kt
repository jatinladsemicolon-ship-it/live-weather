package com.jaydippatel.liveweather.calculatorModule

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.calculatorModule.data.model.CalculatorHistoryEntity
import com.jaydippatel.liveweather.databinding.ItemCalculatorHistoryBinding

class HistoryAdapter(
    private val onItemClicked: (CalculatorHistoryEntity) -> Unit,
    private val onItemLongClicked: (CalculatorHistoryEntity, View) -> Unit,
    private val onOptionsClicked: (CalculatorHistoryEntity, View) -> Unit
) : ListAdapter<CalculatorHistoryEntity, HistoryAdapter.ViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCalculatorHistoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: ViewHolder) {
        holder.resetCardTransform()
        super.onViewRecycled(holder)
    }

    inner class ViewHolder(
        private val binding: ItemCalculatorHistoryBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: CalculatorHistoryEntity) {
            resetCardTransform()
            binding.tvExpression.text = item.expression
            binding.tvResult.text = item.result

            // Animate the inner card (not the RV itemView) so float/scale is visible.
            val animatedCard = binding.cardContainer

            animatedCard.setOnClickListener { onItemClicked(item) }
            animatedCard.setOnLongClickListener {
                onItemLongClicked(item, binding.ivOptions)
                true
            }
            binding.ivOptions.setOnClickListener {
                onOptionsClicked(item, binding.ivOptions)
            }
        }

        fun resetCardTransform() {
            binding.cardContainer.apply {
                animate().cancel()
                translationY = 0f
                scaleX = 1f
                scaleY = 1f
                translationZ = 0f
            }
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<CalculatorHistoryEntity>() {
        override fun areItemsTheSame(
            oldItem: CalculatorHistoryEntity,
            newItem: CalculatorHistoryEntity
        ): Boolean = oldItem.id == newItem.id

        override fun areContentsTheSame(
            oldItem: CalculatorHistoryEntity,
            newItem: CalculatorHistoryEntity
        ): Boolean = oldItem == newItem
    }
}
