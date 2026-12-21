package com.jaydippatel.liveweather.smsModule.presentation.profile

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityProfileBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ProfileActivity : BaseActivity<ActivityProfileBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityProfileBinding
        get() = ActivityProfileBinding::inflate

    private val viewModel: ProfileViewModel by viewModels()
    private var isRenderingSwitch = false

    private val addToContactsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshContacts()
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupActions()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_profile_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
        }
    }

    private fun setupActions() {
        with(binding) {
            btnCall.setOnClickListener {
                val state = viewModel.uiState.value
                if (state.isSavedContact) {
                    dialContact(state.phoneNumber)
                } else {
                    addToContacts(state.phoneNumber)
                }
            }
            rowAddToContacts.setOnClickListener {
                addToContacts(viewModel.uiState.value.phoneNumber)
            }
            rowNotification.setOnClickListener {
                switchNotification.toggle()
            }
            switchNotification.setOnCheckedChangeListener { _, isChecked ->
                if (!isRenderingSwitch) {
                    viewModel.setNotificationsEnabled(isChecked)
                }
            }
            rowBlock.setOnClickListener {
                if (viewModel.uiState.value.isBlocked) {
                    viewModel.unblock()
                } else {
                    showBlockConfirmation()
                }
            }
            rowDeleteConversation.setOnClickListener {
                showDeleteConfirmation()
            }
            rowArchive.setOnClickListener {
                viewModel.toggleArchive()
            }
            rowPrivate.setOnClickListener {
                viewModel.togglePrivate()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        renderState(state)
                    }
                }
                launch {
                    viewModel.events.collect { event ->
                        handleEvent(event)
                    }
                }
            }
        }
    }

    private fun renderState(state: ProfileUiState) {
        with(binding) {
            tvContactName.text = state.displayName
            if (state.isSavedContact) {
                tvPhoneNumber.text = state.phoneNumber
                tvPhoneNumber.isVisible =
                    state.phoneNumber.isNotBlank() && state.phoneNumber != state.displayName
                btnCall.setImageResource(R.drawable.ic_sms_call)
                btnCall.contentDescription = getString(R.string.sms_chat_call_cd)
            } else {
                tvPhoneNumber.setText(R.string.sms_profile_unsaved)
                tvPhoneNumber.isVisible = true
                btnCall.setImageResource(R.drawable.ic_sms_user_add)
                btnCall.contentDescription = getString(R.string.sms_profile_add_to_contacts)
            }
            rowAddToContacts.isVisible = !state.isSavedContact
            dividerAddToContacts.isVisible = !state.isSavedContact

            val accentColor = ContextCompat.getColor(this@ProfileActivity, state.avatarColorRes)
            layoutAvatar.backgroundTintList = ColorStateList.valueOf(accentColor)

            if (!state.avatarUri.isNullOrBlank()) {
                ivAvatarPhoto.isVisible = true
                ivAvatarFallback.isVisible = false
                ivAvatarPhoto.load(state.avatarUri) {
                    crossfade(true)
                    transformations(CircleCropTransformation())
                }
            } else {
                ivAvatarPhoto.isVisible = false
                ivAvatarFallback.isVisible = true
            }

            isRenderingSwitch = true
            switchNotification.isChecked = state.notificationsEnabled
            isRenderingSwitch = false

            tvBlockLabel.setText(
                if (state.isBlocked) R.string.sms_profile_unblock else R.string.sms_profile_block
            )
            tvArchiveLabel.setText(
                if (state.isArchived) R.string.sms_profile_unarchive else R.string.sms_profile_archive
            )
            tvPrivateLabel.setText(
                if (state.isPrivate) R.string.sms_private_remove_from else R.string.sms_private_move_to
            )
        }
    }

    private fun handleEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.CloseConversationFlow -> {
                setResult(RESULT_CLOSE_CHAT)
                finish()
            }
            is ProfileEvent.ShowMessage -> {
                showSnackbar(getString(event.messageResId))
            }
        }
    }

    private fun dialContact(number: String) {
        if (number.isBlank()) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_chat_dial_unavailable))
        }
    }

    private fun addToContacts(number: String) {
        if (number.isBlank()) {
            showToast(getString(R.string.sms_profile_add_contact_unavailable))
            return
        }
        try {
            val intent = Intent(Intent.ACTION_INSERT_OR_EDIT).apply {
                type = ContactsContract.Contacts.CONTENT_ITEM_TYPE
                putExtra(ContactsContract.Intents.Insert.PHONE, number)
            }
            addToContactsLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showToast(getString(R.string.sms_profile_add_contact_unavailable))
        }
    }

    private fun showBlockConfirmation() {
        GenericDialog.newInstance(
            title = getString(R.string.sms_profile_block_confirm_title),
            message = getString(R.string.sms_profile_block_confirm_message),
            positiveLabel = getString(R.string.sms_profile_block),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.confirmBlock() })
        }.show(supportFragmentManager, TAG_BLOCK_DIALOG)
    }

    private fun showDeleteConfirmation() {
        GenericDialog.newInstance(
            title = getString(R.string.sms_profile_delete_confirm_title),
            message = getString(R.string.sms_profile_delete_confirm_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.confirmDeleteConversation() })
        }.show(supportFragmentManager, TAG_DELETE_DIALOG)
    }

    companion object {
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_RECIPIENT_ADDRESS = "extra_recipient_address"
        const val RESULT_CLOSE_CHAT = 1001

        private const val TAG_BLOCK_DIALOG = "tag_profile_block"
        private const val TAG_DELETE_DIALOG = "tag_profile_delete"

        fun createIntent(
            context: Context,
            conversationId: String,
            title: String,
            recipientAddress: String
        ): Intent = Intent(context, ProfileActivity::class.java).apply {
            putExtra(EXTRA_CONVERSATION_ID, conversationId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_RECIPIENT_ADDRESS, recipientAddress)
        }
    }
}
