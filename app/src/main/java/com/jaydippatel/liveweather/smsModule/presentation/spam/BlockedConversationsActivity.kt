package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsBlockedConversationsBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationAdapter
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsUiPrefs
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class BlockedConversationsActivity : BaseActivity<ActivitySmsBlockedConversationsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsBlockedConversationsBinding
        get() = ActivitySmsBlockedConversationsBinding::inflate

    private val viewModel: BlockedConversationsViewModel by viewModels()

    private lateinit var listAdapter: SmsConversationAdapter
    private var lastSelectionMode: Boolean? = null

    private val selectContactsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val numbers = result.data?.getStringArrayListExtra(SelectContactActivity.EXTRA_RESULT_NUMBERS)
            .orEmpty()
        val names = result.data?.getStringArrayListExtra(SelectContactActivity.EXTRA_RESULT_NAMES)
            .orEmpty()
        viewModel.blockNumbers(numbers.mapIndexed { index, number -> number to names.getOrNull(index) })
    }

    private val selectConversationsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val numbers = result.data?.getStringArrayListExtra(SelectConversationActivity.EXTRA_RESULT_NUMBERS)
            .orEmpty()
        val names = result.data?.getStringArrayListExtra(SelectConversationActivity.EXTRA_RESULT_NAMES)
            .orEmpty()
        viewModel.blockNumbers(numbers.mapIndexed { index, number -> number to names.getOrNull(index) })
    }

    override fun onBackPress(): Boolean {
        val current = viewModel.uiState.value as? BlockedConversationsUiState.Content
        if (current?.isSelectionMode == true) {
            viewModel.clearSelection()
            return true
        }
        return false
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupList()
        applyNormalToolbar()
        setupDialogResultListeners()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        val colored = getSharedPreferences(SmsUiPrefs.NAME, MODE_PRIVATE)
            .getBoolean(SmsUiPrefs.KEY_COLORED_AVATAR, true)
        viewModel.setUseColoredAvatar(colored)
    }

    private fun setupList() {
        listAdapter = SmsConversationAdapter(
            onItemClick = { item ->
                val isSelection = (viewModel.uiState.value as? BlockedConversationsUiState.Content)
                    ?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    openConversation(item.id, item.title, item.recipientAddress)
                }
            },
            onItemLongClick = { _, item ->
                val isSelection = (viewModel.uiState.value as? BlockedConversationsUiState.Content)
                    ?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            }
        )
        binding.rvBlocked.adapter = listAdapter
    }

    private fun setupDialogResultListeners() {
        supportFragmentManager.setFragmentResultListener(
            AddBlockedEntryDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            val value = bundle.getString(AddBlockedEntryDialogFragment.RESULT_VALUE)
                ?: return@setFragmentResultListener
            viewModel.blockNumbers(listOf(value to null))
        }

        supportFragmentManager.setFragmentResultListener(
            AddBlockSourceDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            val optionName = bundle.getString(AddBlockSourceDialogFragment.RESULT_OPTION)
                ?: return@setFragmentResultListener
            when (BlockSourceOption.valueOf(optionName)) {
                BlockSourceOption.CONVERSATIONS -> launchConversationPicker()
                BlockSourceOption.CONTACTS -> launchContactPicker()
                BlockSourceOption.MANUAL -> showAddManualNumberDialog()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch {
                    viewModel.events.collect { event ->
                        if (event is BlockedConversationsEvent.ActionFailed) {
                            showSnackbar(getString(R.string.sms_spam_action_failed))
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: BlockedConversationsUiState) {
        with(binding) {
            rvBlocked.isVisible = state is BlockedConversationsUiState.Content
            layoutEmpty.isVisible = state is BlockedConversationsUiState.Empty

            if (state is BlockedConversationsUiState.Content) {
                val modeChanged = lastSelectionMode != state.isSelectionMode
                if (modeChanged) {
                    lastSelectionMode = state.isSelectionMode
                    if (state.isSelectionMode) {
                        applySelectionToolbar(state.selectedCount)
                    } else {
                        applyNormalToolbar()
                    }
                } else if (state.isSelectionMode) {
                    toolbar.setTitle(getString(R.string.sms_spam_selected_count, state.selectedCount))
                }
                listAdapter.submitList(state.conversations)
                listAdapter.updateSelection(state.isSelectionMode, state.selectedIds)
            } else if (lastSelectionMode != false) {
                lastSelectionMode = false
                applyNormalToolbar()
            }
        }
    }

    private fun applyNormalToolbar() {
        with(binding.toolbar) {
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setTitle(R.string.sms_spam_conversations_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightAction1(
                iconRes = R.drawable.ic_add,
                contentDescription = getString(R.string.sms_spam_block_added_cd)
            ) {
                showAddSourceDialog()
            }
            hideRightAction2()
            hideRightAction3()
            hideRightTextAction()
        }
    }

    private fun applySelectionToolbar(selectedCount: Int) {
        with(binding.toolbar) {
            setDefaultButtonBackground(android.R.color.transparent)
            setTitle(getString(R.string.sms_spam_selected_count, selectedCount))
            setLeftAction(
                iconRes = R.drawable.ic_sms_close,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setRightAction1(
                iconRes = R.drawable.ic_sms_user_add,
                contentDescription = getString(R.string.sms_spam_unblock)
            ) {
                showUnblockSelectedConfirmation()
            }
            setRightAction2(
                iconRes = R.drawable.ic_sms_delete_outline,
                contentDescription = getString(R.string.sms_inbox_action_delete)
            ) {
                showDeleteSelectedConfirmation()
            }
            hideRightAction3()
            hideRightTextAction()
        }
    }

    private fun showAddSourceDialog() {
        if (supportFragmentManager.findFragmentByTag(AddBlockSourceDialogFragment.TAG) != null) return
        AddBlockSourceDialogFragment.newInstance()
            .show(supportFragmentManager, AddBlockSourceDialogFragment.TAG)
    }

    private fun showAddManualNumberDialog() {
        if (supportFragmentManager.findFragmentByTag(AddBlockedEntryDialogFragment.TAG) != null) return
        AddBlockedEntryDialogFragment.newInstance(
            mode = BlockedEntryInputMode.PHONE_NUMBER,
            existingValues = viewModel.blockedNumbers.value
        ).show(supportFragmentManager, AddBlockedEntryDialogFragment.TAG)
    }

    private fun launchContactPicker() {
        val intent = Intent(this, SelectContactActivity::class.java).apply {
            putExtra(SelectContactActivity.EXTRA_TITLE, getString(R.string.sms_spam_source_contacts))
            putExtra(SelectContactActivity.EXTRA_RETURN_RESULT, true)
            putExtra(SelectContactActivity.EXTRA_SELECTION_MODE, true)
            putStringArrayListExtra(
                SelectContactActivity.EXTRA_EXISTING_NUMBERS,
                ArrayList(viewModel.blockedNumbers.value)
            )
        }
        selectContactsLauncher.launch(intent)
    }

    private fun launchConversationPicker() {
        selectConversationsLauncher.launch(
            SelectConversationActivity.createIntent(
                context = this,
                existingBlockedNumbers = ArrayList(viewModel.blockedNumbers.value)
            )
        )
    }

    private fun openConversation(conversationId: String, title: String, recipientAddress: String) {
        if (conversationId.startsWith(GROUP_CONVERSATION_PREFIX)) {
            startActivity(
                GroupChatActivity.createIntent(
                    context = this,
                    groupId = conversationId.removePrefix(GROUP_CONVERSATION_PREFIX),
                    title = title
                )
            )
        } else {
            startActivity(
                ComposeActivity.createIntent(
                    context = this,
                    conversationId = conversationId,
                    title = title,
                    recipientAddress = recipientAddress
                )
            )
        }
    }

    private fun showUnblockSelectedConfirmation() {
        if (supportFragmentManager.findFragmentByTag(TAG_UNBLOCK_SELECTED) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_spam_unblock_selected_title),
            message = getString(R.string.sms_spam_unblock_selected_message),
            positiveLabel = getString(R.string.sms_spam_unblock),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.unblockSelected() })
        }.show(supportFragmentManager, TAG_UNBLOCK_SELECTED)
    }

    private fun showDeleteSelectedConfirmation() {
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE_SELECTED) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_spam_delete_selected_title),
            message = getString(R.string.sms_spam_delete_selected_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteSelected() })
        }.show(supportFragmentManager, TAG_DELETE_SELECTED)
    }

    private companion object {
        const val GROUP_CONVERSATION_PREFIX = "group_"
        const val TAG_UNBLOCK_SELECTED = "tag_blocked_unblock_selected"
        const val TAG_DELETE_SELECTED = "tag_blocked_delete_selected"
    }
}
