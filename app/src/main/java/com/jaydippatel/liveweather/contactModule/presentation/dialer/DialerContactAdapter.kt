package com.jaydippatel.liveweather.contactModule.presentation.dialer

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ItemDialerContactBinding
import com.jaydippatel.liveweather.databinding.ItemDialerContactSectionBinding
import kotlin.math.abs

class DialerContactAdapter(
    private val onContactClick: (DialerContactRow.Person) -> Unit
) : ListAdapter<DialerContactRow, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is DialerContactRow.Section -> TYPE_SECTION
        is DialerContactRow.Person -> TYPE_PERSON
        DialerContactRow.Spacer -> TYPE_SPACER
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_SECTION -> SectionHolder(
                ItemDialerContactSectionBinding.inflate(inflater, parent, false)
            )
            TYPE_SPACER -> SpacerHolder(parent)
            else -> PersonHolder(
                ItemDialerContactBinding.inflate(inflater, parent, false),
                onContactClick
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is DialerContactRow.Section -> (holder as SectionHolder).bind(item)
            is DialerContactRow.Person -> (holder as PersonHolder).bind(item)
            DialerContactRow.Spacer -> Unit
        }
    }

    private class SectionHolder(
        private val binding: ItemDialerContactSectionBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: DialerContactRow.Section) {
            binding.ivSectionStar.isVisible = item.favorite
            binding.tvSection.isVisible = !item.favorite
            binding.tvSection.text = item.letter
        }
    }

    private class PersonHolder(
        private val binding: ItemDialerContactBinding,
        onContactClick: (DialerContactRow.Person) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        private var person: DialerContactRow.Person? = null

        init {
            binding.root.setOnClickListener { person?.let(onContactClick) }
            binding.ivPhoto.outlineProvider = ViewOutlineProvider.BACKGROUND
            binding.ivPhoto.clipToOutline = true
            binding.ivPhoto.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
            }
        }

        fun bind(item: DialerContactRow.Person) {
            person = item
            val requestId = item.id
            with(binding) {
                root.setBackgroundResource(
                    when (item.edge) {
                        RecentCardEdge.SINGLE -> R.drawable.bg_contact_recent_single
                        RecentCardEdge.TOP -> R.drawable.bg_contact_recent_top
                        RecentCardEdge.MIDDLE -> R.drawable.bg_contact_recent_middle
                        RecentCardEdge.BOTTOM -> R.drawable.bg_contact_recent_bottom
                    }
                )
                tvName.text = item.name
                tvInitial.text = item.name.firstOrNull { it.isLetter() }
                    ?.uppercaseChar()
                    ?.toString()
                    ?: "#"
                tvInitial.isVisible = true
                tvInitial.backgroundTintList = ColorStateList.valueOf(
                    ContextCompat.getColor(root.context, avatarColor(item.name))
                )
                viewDivider.isVisible =
                    item.edge == RecentCardEdge.TOP || item.edge == RecentCardEdge.MIDDLE
                ivPhoto.tag = requestId
                val photo = item.photoUri
                if (photo.isNullOrBlank()) {
                    ivPhoto.setImageDrawable(null)
                    ivPhoto.isVisible = false
                } else {
                    ivPhoto.isVisible = true
                    ivPhoto.load(photo) {
                        transformations(CircleCropTransformation())
                        listener(
                            onSuccess = { _, _ ->
                                if (ivPhoto.tag == requestId) tvInitial.isVisible = false
                            },
                            onError = { _, _ ->
                                if (ivPhoto.tag == requestId) {
                                    ivPhoto.isVisible = false
                                    tvInitial.isVisible = true
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<DialerContactRow>() {
        override fun areItemsTheSame(oldItem: DialerContactRow, newItem: DialerContactRow): Boolean {
            return when {
                oldItem is DialerContactRow.Section && newItem is DialerContactRow.Section ->
                    oldItem.favorite == newItem.favorite && oldItem.letter == newItem.letter
                oldItem is DialerContactRow.Person && newItem is DialerContactRow.Person ->
                    oldItem.id == newItem.id
                oldItem is DialerContactRow.Spacer && newItem is DialerContactRow.Spacer -> true
                else -> false
            }
        }

        override fun areContentsTheSame(oldItem: DialerContactRow, newItem: DialerContactRow): Boolean =
            oldItem == newItem
    }

    private class SpacerHolder(parent: ViewGroup) : RecyclerView.ViewHolder(
        android.view.View(parent.context).apply {
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (96 * parent.resources.displayMetrics.density).toInt()
            )
        }
    )

    private companion object {
        const val TYPE_SECTION = 0
        const val TYPE_PERSON = 1
        const val TYPE_SPACER = 2

        private val colors = intArrayOf(
            R.color.sms_avatar_purple,
            R.color.sms_avatar_pink,
            R.color.sms_avatar_blue,
            R.color.sms_avatar_orange,
            R.color.sms_avatar_red,
            R.color.sms_avatar_cyan
        )

        fun avatarColor(name: String): Int = colors[abs(name.hashCode()) % colors.size]
    }
}
