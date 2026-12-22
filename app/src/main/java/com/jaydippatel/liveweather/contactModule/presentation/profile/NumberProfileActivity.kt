package com.jaydippatel.liveweather.contactModule.presentation.profile

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import coil.dispose
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallLauncher
import com.jaydippatel.liveweather.contactModule.presentation.call.OutgoingCallViewModel
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.presentation.dialer.CallHistoryActivity
import com.jaydippatel.liveweather.databinding.ActivityNumberProfileBinding
import com.jaydippatel.liveweather.presentation.common.GenericPopupMenu
import com.jaydippatel.liveweather.presentation.common.PopupMenuItem
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NumberProfileActivity : BaseActivity<ActivityNumberProfileBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityNumberProfileBinding
        get() = ActivityNumberProfileBinding::inflate

    private val viewModel: NumberProfileViewModel by viewModels()
    private val outgoingCallViewModel: OutgoingCallViewModel by viewModels()
    private var pendingCall = false

    private val callPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val shouldCall = pendingCall
        pendingCall = false
        if (shouldCall && grants[Manifest.permission.CALL_PHONE] == true) {
            placeCallAfterPermission()
        } else if (shouldCall) {
            showSnackbar(getString(R.string.contact_call_permission_needed))
        }
    }

    private val addContactLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshSavedState()
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshSavedState()
    }

    private fun setupViews() {
        with(binding) {
            tvNumberTitle.text = viewModel.title
            tvPhoneNumber.text = viewModel.number
            val showNumber = viewModel.title != viewModel.number
            tvProfileNumber.isVisible = showNumber
            tvProfileNumber.text = viewModel.number
            bindAvatar(photoUri = null)
            btnBack.setOnClickListener { finish() }
            btnStar.setOnClickListener { viewModel.toggleFavorite() }
            btnMore.setOnClickListener { showMenu(it) }
            btnCall.setOnClickListener { placeCall() }
            btnMessage.setOnClickListener { openMessage() }
            btnBlock.setOnClickListener { confirmBlock(viewModel.uiState.value.isBlocked) }
            btnPhoneMessage.setOnClickListener { openMessage() }
            btnCopy.setOnClickListener { copyNumber() }
            btnHistory.setOnClickListener { openHistory() }
            btnShare.setOnClickListener { shareContact() }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { render(it) } }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is NumberProfileEvent.ShowMessage ->
                                showSnackbar(getString(event.messageRes))
                            NumberProfileEvent.Close -> finish()
                        }
                    }
                }
            }
        }
    }

    private fun render(state: NumberProfileUiState) {
        with(binding) {
            btnStar.setImageResource(
                if (state.isFavorite) R.drawable.ic_city_star_selected else R.drawable.ic_city_star_unselected
            )
            tvBlock.setText(
                if (state.isBlocked) R.string.contact_profile_unblock else R.string.contact_profile_block_action
            )
            bindAvatar(state.photoUri)
        }
    }

    private fun bindAvatar(photoUri: String?) {
        with(binding) {
            val seed = viewModel.title.ifBlank { viewModel.number }
            tvAvatarLetter.text = avatarLetter(seed)
            tvAvatarLetter.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(this@NumberProfileActivity, avatarColor(seed)))
            }
            ivAvatar.dispose()
            ivAvatar.setImageDrawable(null)
            if (photoUri.isNullOrBlank()) {
                ivAvatar.isVisible = false
                tvAvatarLetter.isVisible = true
                return
            }
            tvAvatarLetter.isVisible = true
            ivAvatar.isVisible = true
            ivAvatar.load(photoUri) {
                transformations(CircleCropTransformation())
                listener(
                    onSuccess = { _, _ -> tvAvatarLetter.isVisible = false },
                    onError = { _, _ ->
                        ivAvatar.isVisible = false
                        tvAvatarLetter.isVisible = true
                    }
                )
            }
        }
    }

    private fun avatarLetter(seed: String): String {
        val letter = seed.firstOrNull { it.isLetter() }
        return letter?.uppercaseChar()?.toString() ?: "#"
    }

    private fun avatarColor(seed: String): Int {
        val colors = intArrayOf(
            R.color.sms_avatar_purple,
            R.color.sms_avatar_pink,
            R.color.sms_avatar_blue,
            R.color.sms_avatar_orange,
            R.color.sms_avatar_red,
            R.color.sms_avatar_cyan
        )
        return colors[kotlin.math.abs(seed.hashCode()) % colors.size]
    }

    private fun showMenu(anchor: android.view.View) {
        val state = viewModel.uiState.value
        val blockTitle = if (state.isBlocked) {
            R.string.contact_profile_unblock
        } else {
            R.string.contact_profile_block
        }
        GenericPopupMenu.show(
            anchor = anchor,
            animateAnchor = false,
            items = listOf(
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_user_add,
                    title = getString(
                        if (state.isSaved) {
                            R.string.contact_profile_edit
                        } else {
                            R.string.contact_profile_add_contact
                        }
                    ),
                    onClick = { openContactEditor() }
                ),
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_copy,
                    title = getString(R.string.contact_profile_copy),
                    onClick = { copyNumber() }
                ),
                PopupMenuItem(
                    iconRes = R.drawable.ic_sms_block,
                    title = getString(blockTitle),
                    onClick = { confirmBlock(state.isBlocked) }
                ),
                PopupMenuItem(
                    iconRes = R.drawable.ic_popup_delete,
                    title = getString(R.string.contact_profile_delete),
                    iconTintRes = R.color.sms_red,
                    titleColorRes = R.color.sms_red,
                    onClick = { confirmDeleteContact() }
                ),
                PopupMenuItem(
                    iconRes = R.drawable.ic_delete_history,
                    title = getString(R.string.contact_profile_delete_history),
                    onClick = { confirmDeleteHistory() }
                )
            )
        )
    }

    private fun confirmDeleteContact() {
        if (!viewModel.uiState.value.isSaved) {
            showSnackbar(getString(R.string.contact_profile_favorite_unsaved))
            return
        }
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE_CONTACT) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_profile_delete_title),
            message = getString(R.string.contact_profile_delete_message),
            positiveLabel = getString(R.string.contact_profile_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteContact() })
        }.show(supportFragmentManager, TAG_DELETE_CONTACT)
    }

    private fun shareContact() {
        val name = viewModel.title
        val number = viewModel.number
        val body = if (name.isBlank() || name == number) number else "$name\n$number"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, body)
        }
        try {
            startActivity(Intent.createChooser(intent, getString(R.string.contact_profile_share)))
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_profile_unavailable))
        }
    }

    private fun confirmBlock(blocked: Boolean) {
        if (supportFragmentManager.findFragmentByTag(TAG_BLOCK) != null) return
        GenericDialog.newInstance(
            title = getString(
                if (blocked) {
                    R.string.contact_profile_unblock_title
                } else {
                    R.string.contact_profile_block_title
                }
            ),
            message = getString(
                if (blocked) {
                    R.string.contact_profile_unblock_message
                } else {
                    R.string.contact_profile_block_message
                }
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
        }.show(supportFragmentManager, TAG_BLOCK)
    }

    private fun confirmDeleteHistory() {
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_history_delete_title),
            message = getString(R.string.contact_history_delete_message),
            positiveLabel = getString(R.string.contact_history_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteCallHistory() })
        }.show(supportFragmentManager, TAG_DELETE)
    }

    private fun placeCall() {
        if (!hasPermission(Manifest.permission.CALL_PHONE) ||
            !hasPermission(Manifest.permission.READ_PHONE_STATE)
        ) {
            pendingCall = true
            callPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.READ_PHONE_STATE
                )
            )
            return
        }
        placeCallAfterPermission()
    }

    private fun placeCallAfterPermission() {
        OutgoingCallLauncher.place(
            activity = this,
            viewModel = outgoingCallViewModel,
            number = viewModel.number
        ) {
            showSnackbar(getString(R.string.contact_call_unavailable))
        }
    }

    private fun openMessage() {
        val number = viewModel.number
        if (number.isBlank()) return
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = number.filter { it.isDigit() || it == '+' }.ifBlank { number },
                title = viewModel.title,
                recipientAddress = number
            )
        )
    }

    private fun openContactEditor() {
        val savedId = viewModel.uiState.value.savedContactId
        val intent = if (savedId != null && savedId > 0L) {
            Intent(Intent.ACTION_EDIT).apply {
                data = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, savedId.toString())
            }
        } else {
            Intent(Intent.ACTION_INSERT).apply {
                type = ContactsContract.Contacts.CONTENT_TYPE
                putExtra(ContactsContract.Intents.Insert.PHONE, viewModel.number)
                if (viewModel.title.isNotBlank() && viewModel.title != viewModel.number) {
                    putExtra(ContactsContract.Intents.Insert.NAME, viewModel.title)
                }
            }
        }
        try {
            addContactLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            showSnackbar(getString(R.string.contact_profile_unavailable))
        }
    }

    private fun copyNumber() {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("phone", viewModel.number))
        showSnackbar(getString(R.string.contact_profile_copied))
    }

    private fun openHistory() {
        startActivity(
            Intent(this, CallHistoryActivity::class.java).apply {
                putExtra(CallHistoryActivity.EXTRA_NUMBER, viewModel.number)
                putExtra(CallHistoryActivity.EXTRA_TITLE, viewModel.title)
            }
        )
    }

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        const val EXTRA_NUMBER = "extra_number_profile_number"
        const val EXTRA_TITLE = "extra_number_profile_title"
        private const val TAG_BLOCK = "tag_number_profile_block"
        private const val TAG_DELETE = "tag_number_profile_delete"
        private const val TAG_DELETE_CONTACT = "tag_number_profile_delete_contact"

        fun createIntent(context: Context, number: String, title: String): Intent {
            return Intent(context, NumberProfileActivity::class.java).apply {
                putExtra(EXTRA_NUMBER, number)
                putExtra(EXTRA_TITLE, title)
            }
        }
    }
}
