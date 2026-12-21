package com.jaydippatel.liveweather.smsModule.presentation.archive

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivityArchiveBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationAdapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class ArchiveActivity : BaseActivity<ActivityArchiveBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityArchiveBinding
        get() = ActivityArchiveBinding::inflate

    private val viewModel: ArchiveViewModel by viewModels()

    private lateinit var listAdapter: SmsConversationAdapter

    override fun onBackPress(): Boolean {
        val current = viewModel.uiState.value as? ArchiveUiState.Content
        if (current?.isSelectionMode == true) {
            viewModel.clearSelection()
            return true
        }
        return false
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupRecyclerView()
        applyNormalToolbar()
        observeViewModel()
    }

    private fun setupRecyclerView() {
        listAdapter = SmsConversationAdapter(
            onItemClick = { item ->
                val isSelection = (viewModel.uiState.value as? ArchiveUiState.Content)?.isSelectionMode == true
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
                                recipientAddress = item.recipientAddress
                            )
                        )
                    }
                }
            },
            onItemLongClick = { _, item ->
                val isSelection = (viewModel.uiState.value as? ArchiveUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            }
        )
        with(binding) {
            rvArchived.adapter = listAdapter
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    renderState(state)
                }
            }
        }
    }

    private fun renderState(state: ArchiveUiState) {
        with(binding) {
            rvArchived.isVisible = state is ArchiveUiState.Content
            tvEmptyState.isVisible = state is ArchiveUiState.Empty

            if (state is ArchiveUiState.Content) {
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
            setTitle(R.string.sms_archive_title)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
        }
    }

    private fun applySelectionToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_archive_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                bgRes = R.drawable.bg_sms_circle_button,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setRightAction1(
                iconRes = R.drawable.ic_sms_archive,
                bgRes = android.R.color.transparent,
                contentDescription = getString(R.string.sms_archive_unarchive_cd)
            ) {
                viewModel.unarchiveSelected()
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
        const val TAG_DELETE_DIALOG = "tag_archive_delete_dialog"
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
