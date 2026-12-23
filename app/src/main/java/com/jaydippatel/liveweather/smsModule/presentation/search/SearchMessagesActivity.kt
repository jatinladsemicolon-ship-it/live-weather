package com.jaydippatel.liveweather.smsModule.presentation.search

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsSearchBinding
import com.jaydippatel.liveweather.smsModule.presentation.archive.ArchiveActivity
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageAdapter
import com.jaydippatel.liveweather.smsModule.presentation.common.SmsListedMessageUiModel
import com.jaydippatel.liveweather.smsModule.presentation.group.GroupChatActivity
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMode
import com.jaydippatel.liveweather.smsModule.presentation.privatevault.PinMsgActivity
import com.jaydippatel.liveweather.smsModule.presentation.recycle.RecycleBinActivity
import com.jaydippatel.liveweather.smsModule.presentation.starred.StarredMessagesActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SearchMessagesActivity : BaseActivity<ActivitySmsSearchBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsSearchBinding
        get() = ActivitySmsSearchBinding::inflate

    private val viewModel: SearchMessagesViewModel by viewModels()

    private lateinit var listAdapter: SmsListedMessageAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupList()
        setupToolbar()
        setupShortcuts()
        setupQuery()
        observeViewModel()
        applyInitialQuery()
    }

    private fun applyInitialQuery() {
        val query = intent.getStringExtra(EXTRA_QUERY).orEmpty()
        if (query.isBlank()) {
            binding.layoutQuickShortcuts.isVisible = true
            openKeyboard()
            return
        }
        binding.layoutQuickShortcuts.isVisible = false
        binding.etQuery.setText(query)
        binding.etQuery.setSelection(query.length)
    }

    private fun openKeyboard() {
        binding.etQuery.post {
            if (isFinishing || isDestroyed) return@post
            binding.etQuery.requestFocus()
            WindowInsetsControllerCompat(window, binding.etQuery)
                .show(WindowInsetsCompat.Type.ime())
        }
    }

    private fun setupShortcuts() {
        with(binding) {
            cardShortcutStarred.setOnClickListener {
                launchActivity<StarredMessagesActivity>()
            }
            cardShortcutRecycleBin.setOnClickListener {
                launchActivity<RecycleBinActivity>()
            }
            cardShortcutArchived.setOnClickListener {
                launchActivity<ArchiveActivity>()
            }
            cardShortcutPrivate.setOnClickListener {
                viewModel.onPrivateVaultClicked()
            }
        }
    }

    private fun setupList() {
        listAdapter = SmsListedMessageAdapter(showStar = false, onItemClick = ::openMessage)
        binding.rvResults.adapter = listAdapter
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_search_title)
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

    private fun setupQuery() {
        binding.etQuery.doOnTextChanged { text, _, _, _ ->
            val value = text?.toString().orEmpty()
            binding.layoutQuickShortcuts.isVisible = value.isBlank()
            viewModel.onQueryChanged(value)
        }
        binding.etQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                viewModel.onQueryChanged(binding.etQuery.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            is SearchMessagesEvent.OpenPrivateVault -> {
                                val mode = if (event.isPinSet) PinMode.UNLOCK else PinMode.SETUP
                                startActivity(PinMsgActivity.createIntent(this@SearchMessagesActivity, mode))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: SearchMessagesUiState) {
        val hasQuery = !binding.etQuery.text.isNullOrBlank()
        with(binding) {
            layoutQuickShortcuts.isVisible = !hasQuery
            progressLoading.isVisible = hasQuery && state is SearchMessagesUiState.Loading
            rvResults.isVisible = hasQuery && state is SearchMessagesUiState.Content
            tvEmptyState.isVisible = hasQuery &&
                (state is SearchMessagesUiState.Empty || state is SearchMessagesUiState.Error)
            tvEmptyState.setText(
                when (state) {
                    SearchMessagesUiState.Error -> R.string.sms_search_failed
                    else -> R.string.sms_search_empty
                }
            )
            if (hasQuery && state is SearchMessagesUiState.Content) {
                listAdapter.updateHighlightQuery(state.query)
                listAdapter.submitList(state.messages)
            } else {
                listAdapter.updateHighlightQuery("")
                listAdapter.submitList(emptyList())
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

    companion object {
        const val EXTRA_QUERY = "extra_query"
        private const val GROUP_CONVERSATION_PREFIX = "group_"

        fun createIntent(context: Context, query: String): Intent {
            return Intent(context, SearchMessagesActivity::class.java).apply {
                putExtra(EXTRA_QUERY, query)
            }
        }
    }
}
