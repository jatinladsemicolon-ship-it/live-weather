package com.jaydippatel.liveweather.presentation.tabs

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
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.databinding.ItemDialerHomeFavoriteBinding

sealed interface DialerFavoriteItem {
    data class Person(val contact: Contact, val colorRes: Int) : DialerFavoriteItem
    data object AddButton : DialerFavoriteItem
}

class DialerFavoriteAdapter(
    private val onContactClick: (Contact) -> Unit,
    private val onAddClick: () -> Unit
) : ListAdapter<DialerFavoriteItem, DialerFavoriteAdapter.FavoriteViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FavoriteViewHolder {
        val binding = ItemDialerHomeFavoriteBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return FavoriteViewHolder(binding, onContactClick, onAddClick)
    }

    override fun onBindViewHolder(holder: FavoriteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class FavoriteViewHolder(
        private val binding: ItemDialerHomeFavoriteBinding,
        private val onContactClick: (Contact) -> Unit,
        private val onAddClick: () -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {

        private var current: DialerFavoriteItem? = null

        init {
            binding.root.setOnClickListener {
                when (val item = current) {
                    is DialerFavoriteItem.Person -> onContactClick(item.contact)
                    DialerFavoriteItem.AddButton -> onAddClick()
                    null -> Unit
                }
            }
        }

        fun bind(item: DialerFavoriteItem) {
            current = item
            with(binding) {
                when (item) {
                    is DialerFavoriteItem.Person -> {
                        ivAddIcon.isVisible = false
                        val name = item.contact.name.ifBlank { item.contact.phoneNumber }
                        tvFavoriteName.text = name.substringBefore(" ")
                        tvAvatarLetter.text = name.firstOrNull { it.isLetter() }
                            ?.uppercaseChar()?.toString() ?: "#"
                        tvAvatarLetter.background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(ContextCompat.getColor(root.context, item.colorRes))
                        }
                        val photo = item.contact.photoUri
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
                    DialerFavoriteItem.AddButton -> {
                        ivAvatar.isVisible = false
                        tvAvatarLetter.isVisible = false
                        ivAddIcon.isVisible = true
                        tvFavoriteName.setText(R.string.dialer_favorite_add)
                    }
                }
            }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<DialerFavoriteItem>() {
            override fun areItemsTheSame(
                oldItem: DialerFavoriteItem,
                newItem: DialerFavoriteItem
            ): Boolean = when {
                oldItem is DialerFavoriteItem.Person && newItem is DialerFavoriteItem.Person ->
                    oldItem.contact.id == newItem.contact.id &&
                        oldItem.contact.phoneNumber == newItem.contact.phoneNumber
                oldItem is DialerFavoriteItem.AddButton && newItem is DialerFavoriteItem.AddButton -> true
                else -> false
            }

            override fun areContentsTheSame(
                oldItem: DialerFavoriteItem,
                newItem: DialerFavoriteItem
            ): Boolean = oldItem == newItem
        }
    }
}
