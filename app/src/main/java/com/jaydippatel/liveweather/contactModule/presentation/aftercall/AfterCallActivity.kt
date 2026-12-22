package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.LayoutInflater
import android.view.View
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallLauncher
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallViewModel
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.common.extension.areUiAnimatorsEnabled
import com.jaydippatel.common.extension.hideDialogCard
import com.jaydippatel.common.extension.prepareDialogCardEnter
import com.jaydippatel.common.extension.showDialogCard
import com.jaydippatel.common.AppLogger
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.presentation.profile.NumberProfileActivity
import com.jaydippatel.liveweather.databinding.ActivityAfterCallBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AfterCallActivity : BaseActivity<ActivityAfterCallBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAfterCallBinding
        get() = ActivityAfterCallBinding::inflate

    private val viewModel: AfterCallViewModel by viewModels()
    private val outgoingCallViewModel: OutgoingCallViewModel by viewModels()
    private var pendingCallNumber: String? = null

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val number = pendingCallNumber
        pendingCallNumber = null
        if (grants[Manifest.permission.CALL_PHONE] == true && !number.isNullOrBlank()) {
            placeOutgoingCallAfterPermission(number)
        } else {
            showSnackbar(getString(R.string.contact_call_permission_needed))
        }
    }
    private val listAdapter = AfterCallHistoryAdapter()
    private var boundPhotoUri: String? = null
    private var isClosing = false
    private var hasPlayedEnter = false

    private val contactEditorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refresh()
    }

    override fun isLightStatusBar(): Boolean = false

    override fun isLightNavigationBar(): Boolean = false

    override fun onCreated(savedInstanceState: Bundle?) {
        AppLogger.d(
            AFTER_CALL_TAG,
            "AfterCallActivity.onCreated number=${intent.getStringExtra(EXTRA_NUMBER)} endedAt=${intent.getLongExtra(EXTRA_ENDED_AT, 0L)} restored=${savedInstanceState != null}"
        )
        setupViews()
        observeViewModel()
        hideUntilReady()
    }

    override fun onBackPress(): Boolean {
        dismissAfterCall()
        return true
    }

    private fun setupViews() {
        with(binding) {
            rvCallHistory.adapter = listAdapter
            rootAfterCall.setOnClickListener { dismissAfterCall() }
            cardAfterCall.setOnClickListener { }
            btnClose.setOnClickListener { dismissAfterCall() }
            btnEmptyClose.setOnClickListener { dismissAfterCall() }
            layoutAvatar.setOnClickListener { openProfile() }
            layoutProfileHeader.setOnClickListener { openProfile() }
            btnViewProfile.setOnClickListener { openProfile() }
            btnActionCall.setOnClickListener { viewModel.callAgain() }
            btnActionMessage.setOnClickListener { openMessage() }
            btnActionSave.setOnClickListener { openContactEditor() }
            btnActionMore.setOnClickListener { anchor -> showMoreMenu(anchor) }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: AfterCallUiState) {
        AppLogger.d(AFTER_CALL_TAG, "AfterCallActivity.renderState state=${state::class.java.simpleName}")
        with(binding) {
            layoutLoading.isVisible = false
            layoutEmpty.isVisible = false
            layoutContent.isVisible = state is AfterCallUiState.Content
            if (state is AfterCallUiState.Content) {
                playEnterAnimation()
            }
            val content = state as? AfterCallUiState.Content ?: return@with

            tvCaller.text = content.displayName.ifBlank {
                getString(R.string.contact_after_call_private_number)
            }
            val typeLabel = getString(callTypeLabelRes(content.callType))
            val durationText = formatDuration(content.durationSeconds)
            tvCallSummary.text = if (durationText != null) {
                getString(R.string.contact_after_call_summary_with_duration, typeLabel, durationText)
            } else {
                typeLabel
            }

            bindAvatar(content)

            val isSaved = content.savedContactId != null && content.savedContactId > 0L
            ivActionSave.setImageResource(
                if (isSaved) R.drawable.ic_contact_person else R.drawable.ic_sms_user_add
            )

            val hasLogs = content.recentLogs.isNotEmpty()
            rvCallHistory.isVisible = hasLogs
            tvNoCallLogs.isVisible = !hasLogs
            listAdapter.submitList(content.recentLogs)
        }
    }

    private fun handleEvent(event: AfterCallEvent) {
        when (event) {
            is AfterCallEvent.ShowMessage -> showSnackbar(getString(event.messageRes))
            is AfterCallEvent.PlaceCall -> placeOutgoingCall(event.number)
            AfterCallEvent.Close -> {
                AppLogger.d(AFTER_CALL_TAG, "AfterCallActivity received Close, finishing without showing card")
                finish()
            }
        }
    }

    private fun placeOutgoingCall(number: String) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE)
            != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED
        ) {
            pendingCallNumber = number
            callPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE
                )
            )
            return
        }
        placeOutgoingCallAfterPermission(number)
    }

    private fun placeOutgoingCallAfterPermission(number: String) {
        OutgoingCallLauncher.place(
            activity = this,
            viewModel = outgoingCallViewModel,
            number = number
        ) {
            showSnackbar(getString(R.string.contact_call_unavailable))
        }
    }

    private fun bindAvatar(content: AfterCallUiState.Content) {
        with(binding) {
            tvAvatarLetter.text = avatarLetter(content.displayName)
            val photo = content.photoUri?.takeIf { it.isNotBlank() }
            boundPhotoUri = photo
            ivAvatar.dispose()
            ivAvatar.setImageDrawable(null)
            tvAvatarLetter.isVisible = true
            if (photo == null) {
                ivAvatar.isVisible = false
                return@with
            }
            ivAvatar.isVisible = true
            ivAvatar.load(photo) {
                transformations(CircleCropTransformation())
                listener(
                    onSuccess = { _, _ ->
                        if (boundPhotoUri == photo) {
                            tvAvatarLetter.isVisible = false
                        }
                    },
                    onError = { _, _ ->
                        if (boundPhotoUri == photo) {
                            ivAvatar.isVisible = false
                            tvAvatarLetter.isVisible = true
                        }
                    }
                )
            }
        }
    }

    private fun openProfile() {
        val content = viewModel.uiState.value as? AfterCallUiState.Content ?: return
        if (content.number.isBlank()) {
            showSnackbar(getString(R.string.contact_profile_unavailable))
            return
        }
        startActivity(
            NumberProfileActivity.createIntent(
                context = this,
                number = content.number,
                title = content.displayName
            )
        )
    }

    private fun openMessage() {
        val content = viewModel.uiState.value as? AfterCallUiState.Content ?: return
        val conversationId = content.number.filter { it.isDigit() || it == '+' }.ifBlank { content.number }
        if (conversationId.isBlank()) return
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = conversationId,
                title = content.displayName,
                recipientAddress = content.number
            )
        )
    }

    private fun openContactEditor() {
        val content = viewModel.uiState.value as? AfterCallUiState.Content ?: return
        if (content.number.isBlank()) return
        val savedId = content.savedContactId
        val intent = if (savedId != null && savedId > 0L) {
            Intent(Intent.ACTION_EDIT).apply {
                data = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, savedId.toString())
            }
        } else {
            Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                putExtra(ContactsContract.Intents.Insert.PHONE, content.number)
                if (content.displayName.isNotBlank() && content.displayName != content.number) {
                    putExtra(ContactsContract.Intents.Insert.NAME, content.displayName)
                }
            }
        }
        try {
            contactEditorLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_profile_unavailable))
        }
    }

    private fun showMoreMenu(anchor: View) {
        val content = viewModel.uiState.value as? AfterCallUiState.Content ?: return
        if (content.number.isBlank()) return
        val items = listOf(
            PopupMenuItem(
                iconRes = R.drawable.ic_sms_block,
                title = getString(
                    if (content.isBlocked) R.string.contact_profile_unblock else R.string.contact_profile_block
                ),
                titleColorRes = if (content.isBlocked) null else R.color.sms_red,
                iconTintRes = if (content.isBlocked) null else R.color.sms_red,
                onClick = { showBlockConfirmation(content) }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_contact_action_info,
                title = getString(R.string.contact_profile_copy),
                onClick = { copyNumber(content.number) }
            ),
            PopupMenuItem(
                iconRes = R.drawable.ic_share,
                title = getString(R.string.contact_after_call_share_contact),
                onClick = { shareContact(content) }
            )
        )
        GenericPopupMenu.show(anchor = anchor, items = items, animateAnchor = false)
    }

    private fun showBlockConfirmation(content: AfterCallUiState.Content) {
        if (supportFragmentManager.findFragmentByTag(TAG_BLOCK_DIALOG) != null) return
        val blocked = content.isBlocked
        GenericDialog.newInstance(
            title = getString(
                if (blocked) R.string.contact_profile_unblock_title else R.string.contact_profile_block_title
            ),
            message = getString(
                if (blocked) R.string.contact_profile_unblock_message else R.string.contact_profile_block_message
            ),
            positiveLabel = getString(
                if (blocked) R.string.contact_profile_unblock else R.string.contact_profile_block
            ),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(
                this,
                if (blocked) R.color.sms_primary else R.color.sms_red
            )
        ).apply {
            setListeners(onConfirm = {
                if (blocked) viewModel.unblockNumber() else viewModel.blockNumber()
            })
        }.show(supportFragmentManager, TAG_BLOCK_DIALOG)
    }

    private fun copyNumber(number: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("phone", number))
        showSnackbar(getString(R.string.contact_profile_copied))
    }

    private fun shareContact(content: AfterCallUiState.Content) {
        val name = content.displayName.takeIf { it.isNotBlank() && it != content.number }
            ?: getString(R.string.contact_after_call_unknown)
        val body = getString(R.string.contact_after_call_share_body, name, content.number)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            startActivity(Intent.createChooser(intent, getString(R.string.contact_after_call_share_contact)))
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_profile_unavailable))
        }
    }

    private fun callTypeLabelRes(type: CallType): Int = when (type) {
        CallType.INCOMING -> R.string.contact_history_incoming
        CallType.OUTGOING -> R.string.contact_history_outgoing
        CallType.MISSED -> R.string.contact_history_missed
        CallType.BLOCKED -> R.string.contact_history_blocked
        CallType.REJECTED -> R.string.contact_history_rejected
    }

    private fun formatDuration(seconds: Long): String? {
        if (seconds <= 0L) return null
        val mins = (seconds / 60L).toInt()
        val remSecs = (seconds % 60L).toInt()
        return when {
            mins > 0 && remSecs > 0 -> getString(R.string.contact_after_call_duration_min_sec, mins, remSecs)
            mins > 0 -> getString(R.string.contact_after_call_duration_min, mins)
            else -> getString(R.string.contact_after_call_duration, remSecs)
        }
    }

    private fun avatarLetter(seed: String): String {
        val letter = seed.firstOrNull { it.isLetter() }
        return letter?.uppercaseChar()?.toString() ?: "#"
    }

    private fun hideUntilReady() {
        AppLogger.d(AFTER_CALL_TAG, "AfterCallActivity hideUntilReady, card kept invisible until content")
        with(binding) {
            rootAfterCall.alpha = 0f
            cardAfterCall.prepareDialogCardEnter()
            layoutLoading.isVisible = false
        }
    }

    private fun playEnterAnimation() {
        if (hasPlayedEnter) return
        hasPlayedEnter = true
        AppLogger.d(AFTER_CALL_TAG, "AfterCallActivity playEnterAnimation, showing after-call card")
        with(binding) {
            if (!cardAfterCall.areUiAnimatorsEnabled()) {
                rootAfterCall.alpha = 1f
                cardAfterCall.alpha = 1f
                cardAfterCall.scaleX = 1f
                cardAfterCall.scaleY = 1f
                return
            }
            rootAfterCall.animate()
                .alpha(1f)
                .setDuration(220L)
                .start()
            cardAfterCall.showDialogCard()
        }
    }

    private fun dismissAfterCall() {
        if (isClosing) return
        isClosing = true
        AppLogger.d(AFTER_CALL_TAG, "AfterCallActivity dismissAfterCall")
        with(binding) {
            if (!cardAfterCall.areUiAnimatorsEnabled()) {
                finish()
                return
            }
            rootAfterCall.animate()
                .alpha(0f)
                .setDuration(220L)
                .start()
            cardAfterCall.hideDialogCard {
                finish()
            }
        }
    }

    companion object {
        const val EXTRA_NUMBER = "extra_after_call_number"
        const val EXTRA_ENDED_AT = "extra_after_call_ended_at"
        private const val TAG_BLOCK_DIALOG = "tag_after_call_block"
        private const val AFTER_CALL_TAG = "AfterCall"

        fun createIntent(
            context: Context,
            number: String? = null,
            endedAtMillis: Long = 0L
        ): Intent {
            return Intent(context, AfterCallActivity::class.java).apply {
                if (!number.isNullOrBlank()) {
                    putExtra(EXTRA_NUMBER, number)
                }
                if (endedAtMillis > 0L) {
                    putExtra(EXTRA_ENDED_AT, endedAtMillis)
                }
            }
        }
    }
}
