package com.jaydippatel.liveweather.launcher.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.databinding.ItemCategoryFolderBinding
import com.jaydippatel.liveweather.launcher.model.AppCategoryGroup
import com.jaydippatel.liveweather.launcher.model.AppItem

class FolderGridAdapter(
    private val onFolderClick: (AppCategoryGroup) -> Unit,
    private val onAppClick: (AppItem) -> Unit,
) : RecyclerView.Adapter<FolderGridAdapter.ViewHolder>() {

    private var categories: List<AppCategoryGroup> = emptyList()

    fun submit(groups: List<AppCategoryGroup>) {
        categories = groups
        notifyDataSetChanged()
    }

    class ViewHolder(val binding: ItemCategoryFolderBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemCategoryFolderBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false,
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val cat = categories[position]
        val binding = holder.binding
        binding.tvCategoryTitle.text = cat.categoryName
        binding.cardFolder.clipToOutline = true
        binding.cardFolder.setOnClickListener { onFolderClick(cat) }
        binding.root.setOnClickListener { onFolderClick(cat) }
        val previewViews = listOf(
            binding.ivFolderIcon1,
            binding.ivFolderIcon2,
            binding.ivFolderIcon3,
            binding.ivFolderIcon4,
        )
        bindPreviewIcons(previewViews, cat.apps, onAppClick)
    }

    override fun getItemCount(): Int = categories.size

    private fun bindPreviewIcons(
        views: List<ImageView>,
        apps: List<AppItem>,
        onAppClick: (AppItem) -> Unit,
    ) {
        views.forEachIndexed { index, imageView ->
            val app = apps.getOrNull(index)
            if (app != null) {
                imageView.visibility = View.VISIBLE
                imageView.setImageDrawable(app.icon)
                imageView.imageTintList = null
                imageView.contentDescription = app.label
                imageView.isClickable = true
                imageView.isFocusable = true
                imageView.setOnClickListener { onAppClick(app) }
            } else {
                imageView.setImageDrawable(null)
                imageView.visibility = View.INVISIBLE
                imageView.setOnClickListener(null)
                imageView.isClickable = false
            }
        }
    }
}
