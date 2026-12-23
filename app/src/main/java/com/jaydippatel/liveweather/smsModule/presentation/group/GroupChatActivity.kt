package com.jaydippatel.liveweather.smsModule.presentation.group

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityGroupChatBinding
import com.jaydippatel.liveweather.databinding.ItemSmsMessageIncomingBinding
import com.jaydippatel.liveweather.databinding.ItemSmsMessageOutgoingBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.chat.SmsContactCardBinder
import com.jaydippatel.liveweather.smsModule.presentation.chat.SmsSharedContact
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class GroupChatActivity : BaseActivity<ActivityGroupChatBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityGroupChatBinding
        get() = ActivityGroupChatBinding::inflate

    private val viewModel: GroupChatViewModel by viewModels()

    private lateinit var listAdapter: GroupChatAdapter
    private var lastMessageId: String? = null

    override fun onCreated(savedInstanceState: Bundle?) {
        setupList()
        setupToolbar(intent.getStringExtra(EXTRA_TITLE).orEmpty())
        setupComposer()
        observeViewModel()
    }

    private fun setupList() {
        listAdapter = GroupChatAdapter(
            onContactCall = ::dialSharedContact,
            onContactMessage = ::openSharedContactChat,
            onContactSave = ::saveSharedContact
        )
        binding.rvMessages.adapter = listAdapter
        (binding.rvMessages.layoutManager as? LinearLayoutManager)?.stackFromEnd = true
    }

    private fun setupToolbar(title: String) {
        with(binding.toolbar) {
            setTitle(title)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightAction1(
                iconRes = R.drawable.ic_sms_attach_contacts,
                contentDescription = getString(R.string.sms_group_members)
            ) {
                startActivity(
                    GroupDetailsActivity.createIntent(
                        context = this@GroupChatActivity,
                        groupId = viewModel.groupId,
                        title = viewModel.uiState.value.title
                    )
                )
            }
            hideRightAction2()
            hideRightAction3()
        }
    }

    private fun setupComposer() {
        binding.btnSend.setOnClickListener { sendCurrent() }
        binding.etMessage.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrent()
                true
            } else {
                false
            }
        }
    }

    private fun sendCurrent() {
        viewModel.send(binding.etMessage.text?.toString().orEmpty())
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: GroupChatUiState) {
        binding.toolbar.setTitle(state.title)
        binding.tvEmptyState.isVisible = state.messages.isEmpty()
        binding.btnSend.isEnabled = !state.isSending
        val newestId = state.messages.lastOrNull()?.id
        listAdapter.submitList(state.messages) {
            if (newestId != null && newestId != lastMessageId) {
                binding.rvMessages.scrollToPosition(state.messages.lastIndex)
                lastMessageId = newestId
            }
        }
    }

    private fun handleEvent(event: GroupChatEvent) {
        when (event) {
            GroupChatEvent.MessageSent -> binding.etMessage.text?.clear()
            GroupChatEvent.SendFailed -> showSnackbar(getString(R.string.sms_group_chat_send_failed))
            GroupChatEvent.GroupClosed -> finish()
        }
    }

    private fun dialSharedContact(contact: SmsSharedContact) {
        val number = contact.number.trim()
        if (number.isBlank()) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)))
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
        }
    }

    private fun openSharedContactChat(contact: SmsSharedContact) {
        val number = contact.number.trim()
        if (number.isBlank()) return
        val conversationId = number.filter { it.isDigit() || it == '+' }.ifBlank { number }
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = conversationId,
                title = contact.name.ifBlank { number },
                recipientAddress = number
            )
        )
    }

    private fun saveSharedContact(contact: SmsSharedContact) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            putExtra(ContactsContract.Intents.Insert.NAME, contact.name)
            if (contact.number.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.PHONE, contact.number)
            }
        }
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_contact_card_save_unavailable))
        }
    }

    companion object {
        const val EXTRA_GROUP_ID = "extra_group_id"
        const val EXTRA_TITLE = "extra_group_title"

        fun createIntent(context: Context, groupId: String, title: String): Intent =
            Intent(context, GroupChatActivity::class.java)
                .putExtra(EXTRA_GROUP_ID, groupId)
                .putExtra(EXTRA_TITLE, title)
    }
}

private class GroupChatAdapter(
    private val onContactCall: (SmsSharedContact) -> Unit,
    private val onContactMessage: (SmsSharedContact) -> Unit,
    private val onContactSave: (SmsSharedContact) -> Unit
) : ListAdapter<GroupChatMessageUi, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int): Int =
        if (getItem(position).isIncoming) VIEW_INCOMING else VIEW_OUTGOING

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_INCOMING) {
            IncomingHolder(ItemSmsMessageIncomingBinding.inflate(inflater, parent, false))
        } else {
            OutgoingHolder(ItemSmsMessageOutgoingBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        val item = getItem(position)
        when (holder) {
            is IncomingHolder -> holder.bind(item, onContactCall, onContactMessage, onContactSave)
            is OutgoingHolder -> holder.bind(item, onContactCall, onContactMessage, onContactSave)
        }
    }

    private class IncomingHolder(
        private val binding: ItemSmsMessageIncomingBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            item: GroupChatMessageUi,
            onContactCall: (SmsSharedContact) -> Unit,
            onContactMessage: (SmsSharedContact) -> Unit,
            onContactSave: (SmsSharedContact) -> Unit
        ) {
            SmsContactCardBinder.bind(
                bodyView = binding.tvMessageBody,
                cardsContainer = binding.layoutContactCards,
                body = item.body,
                isIncoming = true,
                highlight = { it },
                selectionMode = false,
                onMessageTap = {},
                onMessageLongTap = {},
                onCall = onContactCall,
                onMessage = onContactMessage,
                onSave = onContactSave
            )
            binding.cardOtp.isVisible = false
            binding.tvTimestamp.text = item.time
        }
    }

    private class OutgoingHolder(
        private val binding: ItemSmsMessageOutgoingBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(
            item: GroupChatMessageUi,
            onContactCall: (SmsSharedContact) -> Unit,
            onContactMessage: (SmsSharedContact) -> Unit,
            onContactSave: (SmsSharedContact) -> Unit
        ) {
            SmsContactCardBinder.bind(
                bodyView = binding.tvMessageBody,
                cardsContainer = binding.layoutContactCards,
                body = item.body,
                isIncoming = false,
                highlight = { it },
                selectionMode = false,
                onMessageTap = {},
                onMessageLongTap = {},
                onCall = onContactCall,
                onMessage = onContactMessage,
                onSave = onContactSave
            )
            binding.tvTimestamp.text = item.time
            binding.layoutStatus.isVisible = false
        }
    }

    private object Diff : DiffUtil.ItemCallback<GroupChatMessageUi>() {
        override fun areItemsTheSame(oldItem: GroupChatMessageUi, newItem: GroupChatMessageUi): Boolean =
            oldItem.id == newItem.id

        override fun areContentsTheSame(oldItem: GroupChatMessageUi, newItem: GroupChatMessageUi): Boolean =
            oldItem == newItem
    }

    private companion object {
        const val VIEW_INCOMING = 0
        const val VIEW_OUTGOING = 1
    }
}
