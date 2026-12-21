package com.jaydippatel.liveweather.launcher.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemBrowserHistoryBinding
import com.jaydippatel.liveweather.launcher.model.SearchHistory

class RecentSearchAdapter(
    private var items: List<SearchHistory>,
    private val onItemClick: (SearchHistory) -> Unit,
    private val onFillClick: (SearchHistory) -> Unit,
    private val onDeleteClick: (SearchHistory) -> Unit
) : RecyclerView.Adapter<RecentSearchAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemBrowserHistoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemBrowserHistoryBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        holder.binding.tvSearchQuery.text = item.query
        holder.itemView.setOnClickListener { onItemClick(item) }
        holder.binding.ivFillQuery.setOnClickListener { onFillClick(item) }
        holder.binding.ivDeleteHistory.setOnClickListener { onDeleteClick(item) }
    }

    override fun getItemCount(): Int = items.size

    fun updateData(newItems: List<SearchHistory>) {
        items = newItems
        notifyDataSetChanged()
    }
}
