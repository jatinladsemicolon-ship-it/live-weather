package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemSelectContactChipBinding
import com.jaydippatel.liveweather.databinding.ItemSelectContactHeaderBinding
import com.jaydippatel.liveweather.databinding.ItemSelectContactRowBinding

class SelectContactAdapter(
    private val onPersonClick: (SelectContactPerson) -> Unit,
    private val onSendToClick: (String) -> Unit
) : ListAdapter<SelectContactListItem, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is SelectContactListItem.Header -> TYPE_HEADER
        is SelectContactListItem.Person -> TYPE_PERSON
        is SelectContactListItem.SendTo -> TYPE_SEND
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HEADER -> HeaderHolder(
                ItemSelectContactHeaderBinding.inflate(inflater, parent, false)
            )
            TYPE_SEND -> SendHolder(
                ItemSelectContactRowBinding.inflate(inflater, parent, false),
                onSendToClick
            )
            else -> PersonHolder(
                ItemSelectContactRowBinding.inflate(inflater, parent, false),
                onPersonClick
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is SelectContactListItem.Header -> (holder as HeaderHolder).bind(item)
            is SelectContactListItem.Person -> (holder as PersonHolder).bind(item)
            is SelectContactListItem.SendTo -> (holder as SendHolder).bind(item)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is PersonHolder) {
            holder.clearImage()
        } else if (holder is SendHolder) {
            holder.clearImage()
        }
    }

    private class HeaderHolder(
        private val binding: ItemSelectContactHeaderBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SelectContactListItem.Header) {
            binding.tvSection.text = when (val section = item.section) {
                SelectContactSection.Favorite ->
                    binding.root.context.getString(R.string.sms_select_contact_favorite)
                is SelectContactSection.Letter -> section.value
            }
        }
    }

    private class PersonHolder(
        private val binding: ItemSelectContactRowBinding,
        onPersonClick: (SelectContactPerson) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        private var person: SelectContactPerson? = null
        private var boundPhotoUri: String? = null

        init {
            binding.root.setOnClickListener {
                person?.let(onPersonClick)
            }
        }

        fun clearImage() {
            boundPhotoUri = null
            binding.ivPhoto.dispose()
            binding.ivPhoto.setImageDrawable(null)
        }

        fun bind(item: SelectContactListItem.Person) {
            person = item.contact
            with(binding) {
                tvName.text = item.contact.name
                tvNumber.text = item.contact.number
                tvInitial.text = item.initial
                tvInitial.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, item.avatarColorRes)
                )
                val photo = item.contact.photoUri?.takeIf { it.isNotBlank() }
                boundPhotoUri = photo
                ivPhoto.dispose()
                ivPhoto.setImageDrawable(null)
                tvInitial.isVisible = true
                if (photo == null) {
                    ivPhoto.isVisible = false
                } else {
                    ivPhoto.isVisible = true
                    ivPhoto.load(photo) {
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                if (boundPhotoUri == photo) {
                                    ivPhoto.isVisible = false
                                    tvInitial.isVisible = true
                                }
                            },
                            onSuccess = { _, _ ->
                                if (boundPhotoUri == photo) {
                                    tvInitial.isVisible = false
                                }
                            }
                        )
                    }
                }
                ivSelected.isVisible = item.selectionVisible
                ivSelected.setImageResource(
                    if (item.selected) {
                        R.drawable.ic_sms_radio_selected
                    } else {
                        R.drawable.ic_sms_radio_unselected
                    }
                )
                ivSelected.contentDescription = root.context.getString(
                    if (item.selected) {
                        R.string.sms_select_contact_selected_cd
                    } else {
                        R.string.sms_select_contact_not_selected_cd
                    }
                )
            }
        }
    }

    private class SendHolder(
        private val binding: ItemSelectContactRowBinding,
        onSendToClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        private var number: String = ""

        init {
            binding.root.setOnClickListener { onSendToClick(number) }
        }

        fun clearImage() {
            binding.ivPhoto.dispose()
            binding.ivPhoto.setImageDrawable(null)
        }

        fun bind(item: SelectContactListItem.SendTo) {
            number = item.number
            with(binding) {
                tvName.text = root.context.getString(R.string.sms_select_contact_send_to, item.number)
                tvNumber.text = item.number
                tvInitial.text = "#"
                tvInitial.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, R.color.sms_primary)
                )
                ivPhoto.dispose()
                ivPhoto.setImageDrawable(null)
                ivPhoto.isVisible = false
                tvInitial.isVisible = true
                ivSelected.isVisible = false
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<SelectContactListItem>() {
        override fun areItemsTheSame(
            oldItem: SelectContactListItem,
            newItem: SelectContactListItem
        ): Boolean = when {
            oldItem is SelectContactListItem.Header && newItem is SelectContactListItem.Header ->
                oldItem.section == newItem.section
            oldItem is SelectContactListItem.Person && newItem is SelectContactListItem.Person ->
                oldItem.contact.id == newItem.contact.id &&
                    oldItem.contact.number == newItem.contact.number
            oldItem is SelectContactListItem.SendTo && newItem is SelectContactListItem.SendTo ->
                true
            else -> false
        }

        override fun areContentsTheSame(
            oldItem: SelectContactListItem,
            newItem: SelectContactListItem
        ): Boolean = oldItem == newItem
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_PERSON = 1
        const val TYPE_SEND = 2
    }
}

class SelectContactChipAdapter(
    private val onChipClick: (String) -> Unit
) : ListAdapter<SelectContactChip, SelectContactChipAdapter.Holder>(ChipDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val binding = ItemSelectContactChipBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return Holder(binding, onChipClick)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        holder.bind(getItem(position))
    }

    class Holder(
        private val binding: ItemSelectContactChipBinding,
        onChipClick: (String) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        private var key: String = ""

        init {
            binding.root.setOnClickListener { onChipClick(key) }
        }

        fun bind(item: SelectContactChip) {
            key = item.key
            with(binding) {
                tvChipName.text = item.name
                tvChipInitial.text = item.initial
                tvChipInitial.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, item.avatarColorRes)
                )
            }
        }
    }

    private object ChipDiff : DiffUtil.ItemCallback<SelectContactChip>() {
        override fun areItemsTheSame(oldItem: SelectContactChip, newItem: SelectContactChip): Boolean =
            oldItem.key == newItem.key

        override fun areContentsTheSame(oldItem: SelectContactChip, newItem: SelectContactChip): Boolean =
            oldItem == newItem
    }
}
