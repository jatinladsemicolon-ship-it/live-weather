package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.os.Bundle
import android.view.LayoutInflater
import androidx.activity.viewModels
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsSpamBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SpamBlockActivity : BaseActivity<ActivitySmsSpamBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsSpamBinding
        get() = ActivitySmsSpamBinding::inflate

    private val viewModel: SpamBlockViewModel by viewModels()

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupRows()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_spam_title)
            setDefaultButtonBackground(R.drawable.bg_sms_circle_button)
            setLeftAction(
                iconRes = R.drawable.ic_arrow_back,
                contentDescription = getString(R.string.toolbar_back)
            )
            hideRightAction1()
            hideRightAction2()
            hideRightAction3()
            hideRightTextAction()
        }
    }

    private fun setupRows() {
        with(binding) {
            rowKeywords.setOnClickListener {
                startActivity(
                    CustomBlockingActivity.createIntent(
                        context = this@SpamBlockActivity,
                        initialTab = CustomBlockingTab.KEYWORDS
                    )
                )
            }
            rowBlockedNumbers.setOnClickListener {
                startActivity(
                    CustomBlockingActivity.createIntent(
                        context = this@SpamBlockActivity,
                        initialTab = CustomBlockingTab.NUMBERS
                    )
                )
            }
            rowBlockedConversations.setOnClickListener {
                launchActivity<BlockedConversationsActivity>()
            }
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state ->
                    with(binding) {
                        tvKeywordBadge.isVisible = state.keywordCount > 0
                        tvKeywordBadge.text = state.keywordCount.toString()

                        tvNumbersBadge.isVisible = state.blockedNumberCount > 0
                        tvNumbersBadge.text = state.blockedNumberCount.toString()

                        tvConversationsBadge.isVisible = state.blockedConversationCount > 0
                        tvConversationsBadge.text = state.blockedConversationCount.toString()
                    }
                }
            }
        }
    }
}
