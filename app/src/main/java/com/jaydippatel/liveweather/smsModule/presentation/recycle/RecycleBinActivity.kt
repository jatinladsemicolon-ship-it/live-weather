package com.jaydippatel.liveweather.smsModule.presentation.recycle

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
import com.jaydippatel.liveweather.databinding.ActivitySmsRecycleBinBinding
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationAdapter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class RecycleBinActivity : BaseActivity<ActivitySmsRecycleBinBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsRecycleBinBinding
        get() = ActivitySmsRecycleBinBinding::inflate

    private val viewModel: RecycleBinViewModel by viewModels()

    private lateinit var listAdapter: SmsConversationAdapter

    override fun onBackPress(): Boolean {
        val current = viewModel.uiState.value as? RecycleBinUiState.Content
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
                val isSelection = (viewModel.uiState.value as? RecycleBinUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            },
            onItemLongClick = { _, item ->
                val isSelection = (viewModel.uiState.value as? RecycleBinUiState.Content)?.isSelectionMode == true
                if (isSelection) {
                    viewModel.toggleSelection(item.id)
                } else {
                    viewModel.enterSelectionMode(item.id)
                }
            }
        )
        binding.rvRecycleBin.adapter = listAdapter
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

    private fun renderState(state: RecycleBinUiState) {
        with(binding) {
            rvRecycleBin.isVisible = state is RecycleBinUiState.Content
            tvEmptyState.isVisible = state is RecycleBinUiState.Empty

            if (state is RecycleBinUiState.Content) {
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
            setTitle(R.string.sms_recycle_bin_title)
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
            setTitle(R.string.sms_recycle_bin_title)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                bgRes = R.drawable.bg_sms_circle_button,
                contentDescription = getString(R.string.sms_inbox_clear_selection_cd)
            ) {
                viewModel.clearSelection()
            }
            setRightAction1(
                iconRes = R.drawable.ic_restore,
                bgRes = android.R.color.transparent,
                contentDescription = getString(R.string.sms_recycle_bin_restore_cd)
            ) {
                showRestoreConfirmation()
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

    private fun showRestoreConfirmation() {
        if (supportFragmentManager.findFragmentByTag(TAG_RESTORE_DIALOG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_recycle_bin_restore_title),
            message = getString(R.string.sms_recycle_bin_restore_message),
            positiveLabel = getString(R.string.sms_recycle_bin_restore_cd),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.restoreSelected() })
        }.show(supportFragmentManager, TAG_RESTORE_DIALOG)
    }

    private fun showDeleteConfirmation() {
        if (supportFragmentManager.findFragmentByTag(TAG_DELETE_DIALOG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_recycle_bin_delete_title),
            message = getString(R.string.sms_recycle_bin_delete_message),
            positiveLabel = getString(R.string.sms_inbox_action_delete),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.deleteSelected() })
        }.show(supportFragmentManager, TAG_DELETE_DIALOG)
    }

    private companion object {
        const val TAG_RESTORE_DIALOG = "tag_recycle_bin_restore"
        const val TAG_DELETE_DIALOG = "tag_recycle_bin_delete"
    }
}
