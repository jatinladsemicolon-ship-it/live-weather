package com.jaydippatel.liveweather.contactModule.presentation.recyclebin

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemRecycleBinContactBinding

class RecycleBinAdapter(
    private val onRestore: (RecycleBinRow) -> Unit
) : ListAdapter<RecycleBinRow, RecycleBinAdapter.BinViewHolder>(Diff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BinViewHolder {
        val binding = ItemRecycleBinContactBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return BinViewHolder(binding, onRestore)
    }

    override fun onBindViewHolder(holder: BinViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class BinViewHolder(
        private val binding: ItemRecycleBinContactBinding,
        private val onRestore: (RecycleBinRow) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: RecycleBinRow? = null

        init {
            binding.btnRestore.setOnClickListener {
                current?.let(onRestore)
            }
        }

        fun bind(item: RecycleBinRow) {
            current = item
            with(binding) {
                tvName.text = item.name
                val daysLeft = item.daysLeft
                tvDaysLeft.isVisible = daysLeft != null
                if (daysLeft != null) {
                    tvDaysLeft.text = root.context.getString(R.string.contact_recycle_days_left, daysLeft)
                }
                tvAvatarLetter.text = item.avatarLetter
                tvAvatarLetter.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(ContextCompat.getColor(root.context, item.avatarColorRes))
                }
                val photo = item.photoUri
                if (photo.isNullOrBlank()) {
                    ivAvatar.isVisible = false
                    tvAvatarLetter.isVisible = true
                } else {
                    ivAvatar.isVisible = true
                    ivAvatar.load(photo) {
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                ivAvatar.isVisible = false
                                tvAvatarLetter.isVisible = true
                            },
                            onSuccess = { _, _ ->
                                tvAvatarLetter.isVisible = false
                            }
                        )
                    }
                }
            }
        }
    }

    private companion object {
        val Diff = object : DiffUtil.ItemCallback<RecycleBinRow>() {
            override fun areItemsTheSame(oldItem: RecycleBinRow, newItem: RecycleBinRow): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: RecycleBinRow, newItem: RecycleBinRow): Boolean =
                oldItem == newItem
        }
    }
}
