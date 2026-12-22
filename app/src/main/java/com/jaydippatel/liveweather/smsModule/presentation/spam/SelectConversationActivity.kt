package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsSelectConversationsBinding
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsConversationAdapter
import com.jaydippatel.liveweather.smsModule.presentation.inbox.SmsUiPrefs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SelectConversationActivity : BaseActivity<ActivitySmsSelectConversationsBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsSelectConversationsBinding
        get() = ActivitySmsSelectConversationsBinding::inflate

    private val viewModel: SelectConversationViewModel by viewModels()

    private lateinit var listAdapter: SmsConversationAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupList()
        setupToolbar(selectedCount = 0)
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
            onItemClick = { item -> viewModel.toggleSelection(item.id) },
            onItemLongClick = { _, item -> viewModel.toggleSelection(item.id) }
        )
        binding.rvConversations.adapter = listAdapter
    }

    private fun setupToolbar(selectedCount: Int) {
        with(binding.toolbar) {
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
            hideRightAction3()
            if (selectedCount > 0) {
                setTitle(getString(R.string.sms_spam_selected_count, selectedCount))
                setRightTextAction(R.string.sms_spam_done, R.color.sms_primary) {
                    val (numbers, names) = viewModel.selectedEntries()
                    setResult(
                        RESULT_OK,
                        Intent().apply {
                            putStringArrayListExtra(EXTRA_RESULT_NUMBERS, numbers)
                            putStringArrayListExtra(EXTRA_RESULT_NAMES, names)
                        }
                    )
                    finish()
                }
            } else {
                setTitle(R.string.sms_spam_select_conversations_title)
                hideRightTextAction()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    with(binding) {
                        rvConversations.isVisible = !state.isEmpty
                        tvEmpty.isVisible = state.isEmpty
                        listAdapter.submitList(state.conversations)
                        listAdapter.updateSelection(isSelectionMode = true, selectedIds = state.selectedIds)
                        setupToolbar(selectedCount = state.selectedIds.size)
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_EXISTING_NUMBERS = "extra_existing_numbers"
        const val EXTRA_RESULT_NUMBERS = "extra_result_numbers"
        const val EXTRA_RESULT_NAMES = "extra_result_names"

        fun createIntent(
            context: Context,
            existingBlockedNumbers: ArrayList<String> = arrayListOf()
        ): Intent = Intent(context, SelectConversationActivity::class.java).apply {
            putStringArrayListExtra(EXTRA_EXISTING_NUMBERS, existingBlockedNumbers)
        }
    }
}
