package com.jaydippatel.liveweather.smsModule.presentation.starred

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsStarredBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageAdapter
import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageUiModel
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class StarredMessagesActivity : BaseActivity<ActivitySmsStarredBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsStarredBinding
        get() = ActivitySmsStarredBinding::inflate

    private val viewModel: StarredMessagesViewModel by viewModels()

    private lateinit var listAdapter: SmsListedMessageAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupList()
        setupToolbar()
        observeViewModel()
    }

    private fun setupList() {
        listAdapter = SmsListedMessageAdapter(
            showStar = true,
            onItemClick = ::openMessage,
            onStarClick = { viewModel.unstar(it.id) }
        )
        binding.rvStarred.adapter = listAdapter
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_settings_starred)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
            hideRightAction3()
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch {
                    viewModel.events.collect { event ->
                        if (event is StarredMessagesEvent.UnstarFailed) {
                            showSnackbar(getString(R.string.sms_starred_unstar_failed))
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: StarredMessagesUiState) {
        with(binding) {
            progressLoading.isVisible = state is StarredMessagesUiState.Loading
            rvStarred.isVisible = state is StarredMessagesUiState.Content
            tvEmptyState.isVisible = state is StarredMessagesUiState.Empty
            if (state is StarredMessagesUiState.Content) {
                listAdapter.submitList(state.messages)
            }
        }
    }

    private fun openMessage(item: SmsListedMessageUiModel) {
        if (item.conversationId.startsWith(GROUP_CONVERSATION_PREFIX)) {
            startActivity(
                GroupChatActivity.createIntent(
                    context = this,
                    groupId = item.conversationId.removePrefix(GROUP_CONVERSATION_PREFIX),
                    title = item.title
                )
            )
        } else {
            startActivity(
                ComposeActivity.createIntent(
                    context = this,
                    conversationId = item.conversationId,
                    title = item.title,
                    recipientAddress = item.recipientAddress
                )
            )
        }
    }

    private companion object {
        const val GROUP_CONVERSATION_PREFIX = "group_"
    }
}
