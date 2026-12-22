package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.SimpleItemAnimator
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityPrivateConversationsMsgBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationAdapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class PrivateConversationsMsgActivity : BaseActivity<ActivityPrivateConversationsMsgBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityPrivateConversationsMsgBinding
        get() = ActivityPrivateConversationsMsgBinding::inflate

    private val viewModel: PrivateConversationsViewModel by viewModels()
    private lateinit var listAdapter: SmsConversationAdapter
    private var isAwaitingUnlock = false

    private val unlockLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isAwaitingUnlock = false
        if (result.resultCode == RESULT_OK) {
            binding.root.visibility = View.VISIBLE
        } else {
            finish()
        }
    }

    private val settingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == PrivateSettingsMsgActivity.RESULT_VAULT_CLEARED) {
            PrivateVaultSession.lock()
            finish()
        }
    }

    override fun onBackPress(): Boolean {
        val current = viewModel.uiState.value as? PrivateConversationsUiState.Content
        if (current?.isSelectionMode == true) {
            viewModel.clearSelection()
            return true
        }
        return false
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        PrivateVaultSession.ensureInitialized(this)
        setupRecyclerView()
        applyNormalToolbar()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        enforcePrivateVaultLock()
    }

    private fun enforcePrivateVaultLock() {
        if (PrivateVaultSession.isUnlocked) {
            binding.root.visibility = View.VISIBLE
            return
        }
        when (viewModel.isVaultPinSet.value) {
            false -> binding.root.visibility = View.VISIBLE
            true -> {
                binding.root.visibility = View.INVISIBLE
                if (!isAwaitingUnlock) {
                    isAwaitingUnlock = true
                    unlockLauncher.launch(
                        PinMsgActivity.createIntent(
                            context = this,
                            mode = PinMode.UNLOCK,
                            returnResultOnly = true
                        )
                    )
                }
            }
            null -> binding.root.visibility = View.INVISIBLE
        }
    }

    private fun setupRecyclerView() {
        listAdapter = SmsConversationAdapter(
            onItemClick = { item ->
                val isSelection = (viewModel.uiState.value as? PrivateConversationsUiState.Content)
                    ?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    if (item.id.startsWith(GROUP_CONVERSATION_PREFIX)) {
                        startActivity(
                            GroupChatActivity.createIntent(
                                context = this,
                                groupId = item.id.removePrefix(GROUP_CONVERSATION_PREFIX),
                                title = item.title
                            )
                        )
                    } else {
                        startActivity(
                            ComposeActivity.createIntent(
                                context = this,
                                conversationId = item.id,
                                title = item.title,
                                recipientAddress = item.recipientAddress,
                                isPrivate = true
                            )
                        )
                    }
                }
            },
            onItemLongClick = { _, item ->
                val isSelection = (viewModel.uiState.value as? PrivateConversationsUiState.Content)
                    ?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            }
        )
        with(binding) {
            rvPrivateConversations.adapter = listAdapter
            (rvPrivateConversations.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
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
                    viewModel.isVaultPinSet.collect {
                        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                            enforcePrivateVaultLock()
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: PrivateConversationsUiState) {
        with(binding) {
            rvPrivateConversations.isVisible = state is PrivateConversationsUiState.Content
            tvEmptyState.isVisible = state is PrivateConversationsUiState.Empty

            if (state is PrivateConversationsUiState.Content) {
                listAdapter.submitList(state.conversations)
                listAdapter.updateSelection(state.isSelectionMode, state.selectedIds)
                if (state.isSelectionMode) {
                    applySelectionToolbar()
                } else {
                    applyNormalToolbar()
                }
            } else {
                applyNormalToolbar()
            }
        }
    }

    private fun applyNormalToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_private_title)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            setRightAction1(
                iconRes = R.drawable.ic_sms_settings,
                contentDescription = getString(R.string.sms_private_settings_cd)
            ) {
                settingsLauncher.launch(Intent(this@PrivateConversationsMsgActivity, PrivateSettingsMsgActivity::class.java))
            }
            hideRightAction2()
        }
    }

    private fun applySelectionToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_private_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                bgRes = R.drawable.bg_sms_circle_button,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setRightAction1(
                iconRes = R.drawable.ic_unlock,
                bgRes = android.R.color.transparent,
                contentDescription = getString(R.string.sms_private_unhide_cd)
            ) {
                viewModel.removeSelectedFromPrivate()
            }
            setRightAction2(
                iconRes = R.drawable.ic_sms_delete_outline,
                bgRes = android.R.color.transparent,
                contentDescription = getString(R.string.sms_inbox_action_delete)
            ) {
                showDeleteConfirmation()
            }
        }
    }

    private fun showDeleteConfirmation() {
        GenericDialog.newInstance(
            title = getString(R.string.sms_inbox_delete_selected_title),
            message = getString(R.string.sms_inbox_delete_selected_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteSelected() })
        }.show(supportFragmentManager, TAG_DELETE_DIALOG)
    }

    private companion object {
        const val TAG_DELETE_DIALOG = "tag_private_delete_dialog"
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
