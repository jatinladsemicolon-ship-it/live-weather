package com.jaydippatel.liveweather.smsModule.presentation.chat

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ViewSmsContactCardBinding
import kotlin.math.abs

object SmsContactCardBinder {

    private val avatarColors = intArrayOf(
        R.color.sms_avatar_purple,
        R.color.sms_avatar_pink,
        R.color.sms_avatar_blue,
        R.color.sms_avatar_orange,
        R.color.sms_avatar_red,
        R.color.sms_avatar_cyan
    )

    fun bind(
        bodyView: TextView,
        cardsContainer: LinearLayout,
        body: String,
        isIncoming: Boolean,
        highlight: (String) -> CharSequence,
        selectionMode: Boolean,
        onMessageTap: () -> Unit,
        onMessageLongTap: () -> Unit,
        onCall: (SmsSharedContact) -> Unit,
        onMessage: (SmsSharedContact) -> Unit,
        onSave: (SmsSharedContact) -> Unit
    ) {
        val parsed = SmsContactCardParser.parse(body)
        if (!parsed.hasContacts) {
            cardsContainer.removeAllViews()
            cardsContainer.isVisible = false
            bodyView.isVisible = true
            bodyView.text = highlight(body)
            return
        }

        val leftover = parsed.leftoverText
        bodyView.isVisible = leftover.isNotBlank()
        bodyView.text = if (leftover.isNotBlank()) highlight(leftover) else ""

        cardsContainer.isVisible = true
        val inflater = LayoutInflater.from(cardsContainer.context)
        while (cardsContainer.childCount < parsed.contacts.size) {
            cardsContainer.addView(
                ViewSmsContactCardBinding.inflate(inflater, cardsContainer, false).root
            )
        }
        while (cardsContainer.childCount > parsed.contacts.size) {
            cardsContainer.removeViewAt(cardsContainer.childCount - 1)
        }

        parsed.contacts.forEachIndexed { index, contact ->
            val card = ViewSmsContactCardBinding.bind(cardsContainer.getChildAt(index))
            bindCard(
                card = card,
                contact = contact,
                isIncoming = isIncoming,
                highlight = highlight,
                selectionMode = selectionMode,
                onMessageTap = onMessageTap,
                onMessageLongTap = onMessageLongTap,
                onCall = onCall,
                onMessage = onMessage,
                onSave = onSave
            )
            val params = card.root.layoutParams as LinearLayout.LayoutParams
            params.topMargin = if (index == 0) 0 else (8 * cardsContainer.resources.displayMetrics.density).toInt()
            card.root.layoutParams = params
        }
    }

    private fun bindCard(
        card: ViewSmsContactCardBinding,
        contact: SmsSharedContact,
        isIncoming: Boolean,
        highlight: (String) -> CharSequence,
        selectionMode: Boolean,
        onMessageTap: () -> Unit,
        onMessageLongTap: () -> Unit,
        onCall: (SmsSharedContact) -> Unit,
        onMessage: (SmsSharedContact) -> Unit,
        onSave: (SmsSharedContact) -> Unit
    ) {
        val hasNumber = contact.number.isNotBlank()
        card.root.setBackgroundResource(
            if (isIncoming) {
                R.drawable.bg_sms_contact_card_incoming
            } else {
                R.drawable.bg_sms_contact_card_outgoing
            }
        )
        card.tvContactName.text = highlight(contact.name)
        card.tvContactNumber.text = if (hasNumber) {
            highlight(contact.number)
        } else {
            card.root.context.getString(R.string.sms_contact_card_no_number)
        }
        bindAvatar(card, contact)
        card.btnContactCall.isVisible = hasNumber
        card.btnContactMessage.isVisible = hasNumber

        val longTap = android.view.View.OnLongClickListener {
            onMessageLongTap()
            true
        }
        card.root.setOnClickListener { if (selectionMode) onMessageTap() }
        card.root.setOnLongClickListener(longTap)
        card.btnContactCall.setOnClickListener {
            if (selectionMode) onMessageTap() else onCall(contact)
        }
        card.btnContactMessage.setOnClickListener {
            if (selectionMode) onMessageTap() else onMessage(contact)
        }
        card.btnContactSave.setOnClickListener {
            if (selectionMode) onMessageTap() else onSave(contact)
        }
        card.btnContactCall.setOnLongClickListener(longTap)
        card.btnContactMessage.setOnLongClickListener(longTap)
        card.btnContactSave.setOnLongClickListener(longTap)
    }

    private fun bindAvatar(card: ViewSmsContactCardBinding, contact: SmsSharedContact) {
        card.tvContactAvatar.text = contact.name.firstOrNull { it.isLetter() }
            ?.uppercaseChar()
            ?.toString()
            ?: "#"
        card.tvContactAvatar.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(
                ContextCompat.getColor(
                    card.root.context,
                    avatarColors[abs(contact.name.hashCode()) % avatarColors.size]
                )
            )
        }
        card.tvContactAvatar.isVisible = true
        card.ivContactPhoto.dispose()
        card.ivContactPhoto.setImageDrawable(null)

        val photoUri = if (contact.number.isNotBlank()) {
            SmsContactPhotoLookup.photoUri(card.root.context, contact.number)
        } else {
            null
        }
        card.ivContactPhoto.tag = photoUri
        if (photoUri.isNullOrBlank()) {
            card.ivContactPhoto.isVisible = false
            return
        }
        card.ivContactPhoto.isVisible = true
        card.ivContactPhoto.load(photoUri) {
            transformations(CircleCropTransformation())
            listener(
                onError = { _, _ ->
                    if (card.ivContactPhoto.tag == photoUri) {
                        card.ivContactPhoto.isVisible = false
                        card.tvContactAvatar.isVisible = true
                    }
                },
                onSuccess = { _, _ ->
                    if (card.ivContactPhoto.tag == photoUri) {
                        card.tvContactAvatar.isVisible = false
                    }
                }
            )
        }
    }
}
