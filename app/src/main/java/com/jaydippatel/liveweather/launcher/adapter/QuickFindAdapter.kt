package com.jaydippatel.liveweather.launcher.adapter

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSmartSearchHeaderBinding
import com.jaydippatel.liveweather.databinding.ItemSmartSearchRowBinding
import com.jaydippatel.liveweather.launcher.model.AppItem

sealed class SmartSearchRow {
    data class Header(val title: String) : SmartSearchRow()
    data class Entry(
        val kind: Kind,
        val title: String,
        val subtitle: String,
        val icon: Drawable? = null,
        val iconRes: Int = R.drawable.ic_search,
        val payload: Any? = null
    ) : SmartSearchRow()

    enum class Kind { APP, WEB, RECENT }
}

class QuickFindAdapter(
    private val onEntryClick: (SmartSearchRow.Entry) -> Unit,
    private val onFillRecent: (String) -> Unit,
    private val onDeleteRecent: (String) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<SmartSearchRow>()

    fun submit(rows: List<SmartSearchRow>) {
        items.clear()
        items.addAll(rows)
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int =
        if (items.getOrNull(position) is SmartSearchRow.Header) TYPE_HEADER else TYPE_ROW

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemSmartSearchHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowHolder(ItemSmartSearchRowBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items.getOrNull(position) ?: return) {
            is SmartSearchRow.Header -> (holder as HeaderHolder).bind(item)
            is SmartSearchRow.Entry  -> (holder as RowHolder).bind(item)
        }
    }

    override fun getItemCount(): Int = items.size

    inner class HeaderHolder(private val binding: ItemSmartSearchHeaderBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SmartSearchRow.Header) {
            binding.tvSearchSection.text = item.title
        }
    }

    inner class RowHolder(private val binding: ItemSmartSearchRowBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SmartSearchRow.Entry) {
            binding.tvSearchTitle.text = item.title
            binding.tvSearchSubtitle.text = item.subtitle
            binding.tvSearchSubtitle.visibility =
                if (item.subtitle.isBlank()) View.GONE else View.VISIBLE

            val isRecent = item.kind == SmartSearchRow.Kind.RECENT
            binding.ivSearchFill.visibility = if (isRecent) View.VISIBLE else View.GONE
            binding.ivSearchDelete.visibility = if (isRecent) View.VISIBLE else View.GONE

            if (item.icon != null) {
                binding.ivSearchIcon.clearColorFilter()
                binding.ivSearchIcon.imageTintList = null
                binding.ivSearchIcon.setImageDrawable(item.icon)
                binding.ivSearchIcon.setPadding(0, 0, 0, 0)
            } else {
                val tint = ContextCompat.getColor(binding.root.context, android.R.color.white)
                val pad = binding.root.resources.getDimensionPixelSize(R.dimen._4sdp)
                binding.ivSearchIcon.setPadding(pad, pad, pad, pad)
                binding.ivSearchIcon.setImageResource(item.iconRes)
                binding.ivSearchIcon.setColorFilter(tint)
            }

            binding.root.setOnClickListener { onEntryClick(item) }
            binding.ivSearchFill.setOnClickListener {
                onFillRecent((item.payload as? String) ?: item.title)
            }
            binding.ivSearchDelete.setOnClickListener {
                onDeleteRecent((item.payload as? String) ?: item.title)
            }
        }
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ROW = 1
    }
}

fun SmartSearchRow.Entry.appItem(): AppItem? = payload as? AppItem
fun SmartSearchRow.Entry.queryText(): String = (payload as? String) ?: title
