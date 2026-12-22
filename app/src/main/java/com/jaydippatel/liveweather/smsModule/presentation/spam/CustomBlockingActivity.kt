package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.content.Context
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
import com.jaydippatel.liveweather.databinding.ActivitySmsCustomBlockingBinding
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CustomBlockingActivity : BaseActivity<ActivitySmsCustomBlockingBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsCustomBlockingBinding
        get() = ActivitySmsCustomBlockingBinding::inflate

    private val viewModel: CustomBlockingViewModel by viewModels()

    private lateinit var listAdapter: CustomBlockingAdapter

    private val selectContactsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val numbers = result.data?.getStringArrayListExtra(SelectContactActivity.EXTRA_RESULT_NUMBERS)
            .orEmpty()
        val names = result.data?.getStringArrayListExtra(SelectContactActivity.EXTRA_RESULT_NAMES)
            .orEmpty()
        val entries = numbers.mapIndexed { index, number ->
            number to names.getOrNull(index)
        }
        viewModel.blockNumbers(entries)
    }

    private val selectConversationsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val numbers = result.data?.getStringArrayListExtra(SelectConversationActivity.EXTRA_RESULT_NUMBERS)
            .orEmpty()
        val names = result.data?.getStringArrayListExtra(SelectConversationActivity.EXTRA_RESULT_NAMES)
            .orEmpty()
        val entries = numbers.mapIndexed { index, number ->
            number to names.getOrNull(index)
        }
        viewModel.blockNumbers(entries)
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupToolbar()
        setupList()
        setupListeners()
        setupDialogResultListeners()
        observeViewModel()
    }

    private fun setupToolbar() {
        with(binding.toolbar) {
            setTitle(R.string.sms_spam_custom_blocking_title)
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

    private fun setupList() {
        listAdapter = CustomBlockingAdapter(
            onRemoveKeyword = ::confirmRemoveKeyword,
            onUnblockNumber = ::confirmUnblockNumber
        )
        binding.rvEntries.adapter = listAdapter
    }

    private fun setupListeners() {
        with(binding) {
            tabKeywords.setOnClickListener {
                viewModel.selectTab(CustomBlockingTab.KEYWORDS)
            }
            tabNumbers.setOnClickListener {
                viewModel.selectTab(CustomBlockingTab.NUMBERS)
            }
            fabAdd.setOnClickListener { openAddForActiveTab() }
            btnEmptyAdd.setOnClickListener { openAddForActiveTab() }
        }
    }

    private fun setupDialogResultListeners() {
        supportFragmentManager.setFragmentResultListener(
            AddBlockedEntryDialogFragment.REQUEST_KEY,
            this
        ) { _, bundle ->
            val modeName = bundle.getString(AddBlockedEntryDialogFragment.RESULT_MODE)
                ?: return@setFragmentResultListener
            val value = bundle.getString(AddBlockedEntryDialogFragment.RESULT_VALUE)
                ?: return@setFragmentResultListener
            when (BlockedEntryInputMode.valueOf(modeName)) {
                BlockedEntryInputMode.KEYWORD -> viewModel.addKeyword(value)
                BlockedEntryInputMode.PHONE_NUMBER -> viewModel.blockNumbers(listOf(value to null))
            }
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
                        if (event is CustomBlockingEvent.ActionFailed) {
                            showSnackbar(getString(R.string.sms_spam_action_failed))
                        }
                    }
                }
            }
        }
    }

    private fun renderState(state: CustomBlockingUiState) {
        val isKeywords = state.activeTab == CustomBlockingTab.KEYWORDS
        val rows = if (isKeywords) {
            state.keywords.map { CustomBlockingRow.KeywordItem(it) }
        } else {
            state.numbers.map { CustomBlockingRow.NumberItem(it) }
        }
        val isEmpty = rows.isEmpty()

        with(binding) {
            val activeTextColor = ContextCompat.getColor(this@CustomBlockingActivity, R.color.white)
            val inactiveTextColor = ContextCompat.getColor(this@CustomBlockingActivity, R.color.gray_1)

            if (isKeywords) {
                tabKeywords.setBackgroundResource(R.drawable.bg_sms_segmented_active)
                tabKeywords.setTextColor(activeTextColor)
                tabNumbers.background = null
                tabNumbers.setTextColor(inactiveTextColor)
                ivEmptyIcon.setImageResource(R.drawable.ic_sms_keyboard)
                tvEmptyTitle.setText(R.string.sms_spam_keywords_empty)
                tvEmptyDesc.setText(R.string.sms_spam_keywords_empty_desc)
                btnEmptyAdd.setText(R.string.sms_spam_add_keyword_cta)
            } else {
                tabNumbers.setBackgroundResource(R.drawable.bg_sms_segmented_active)
                tabNumbers.setTextColor(activeTextColor)
                tabKeywords.background = null
                tabKeywords.setTextColor(inactiveTextColor)
                ivEmptyIcon.setImageResource(R.drawable.ic_contact_person)
                tvEmptyTitle.setText(R.string.sms_spam_numbers_empty)
                tvEmptyDesc.setText(R.string.sms_spam_numbers_empty_desc)
                btnEmptyAdd.setText(R.string.sms_spam_add_number_cta)
            }

            layoutListContainer.isVisible = !isEmpty
            layoutEmpty.isVisible = isEmpty
            fabAdd.isVisible = !isEmpty
            listAdapter.submitList(rows)
        }
    }

    private fun openAddForActiveTab() {
        val currentTab = viewModel.uiState.value.activeTab
        if (currentTab == CustomBlockingTab.KEYWORDS) {
            showAddKeywordDialog()
        } else {
            showAddSourceDialog()
        }
    }

    private fun showAddKeywordDialog() {
        if (supportFragmentManager.findFragmentByTag(AddBlockedEntryDialogFragment.TAG) != null) return
        val existing = viewModel.uiState.value.keywords.map { it.keyword }
        AddBlockedEntryDialogFragment.newInstance(
            mode = BlockedEntryInputMode.KEYWORD,
            existingValues = existing
        ).show(supportFragmentManager, AddBlockedEntryDialogFragment.TAG)
    }

    private fun showAddSourceDialog() {
        if (supportFragmentManager.findFragmentByTag(AddBlockSourceDialogFragment.TAG) != null) return
        AddBlockSourceDialogFragment.newInstance()
            .show(supportFragmentManager, AddBlockSourceDialogFragment.TAG)
    }

    private fun showAddManualNumberDialog() {
        if (supportFragmentManager.findFragmentByTag(AddBlockedEntryDialogFragment.TAG) != null) return
        val existing = viewModel.uiState.value.numbers.map { it.displayNumber }
        AddBlockedEntryDialogFragment.newInstance(
            mode = BlockedEntryInputMode.PHONE_NUMBER,
            existingValues = existing
        ).show(supportFragmentManager, AddBlockedEntryDialogFragment.TAG)
    }

    private fun launchContactPicker() {
        val existing = ArrayList(viewModel.uiState.value.numbers.map { it.displayNumber })
        val intent = Intent(this, SelectContactActivity::class.java).apply {
            putExtra(SelectContactActivity.EXTRA_TITLE, getString(R.string.sms_spam_source_contacts))
            putExtra(SelectContactActivity.EXTRA_RETURN_RESULT, true)
            putExtra(SelectContactActivity.EXTRA_SELECTION_MODE, true)
            putStringArrayListExtra(SelectContactActivity.EXTRA_EXISTING_NUMBERS, existing)
        }
        selectContactsLauncher.launch(intent)
    }

    private fun launchConversationPicker() {
        val existing = ArrayList(viewModel.uiState.value.numbers.map { it.displayNumber })
        selectConversationsLauncher.launch(
            SelectConversationActivity.createIntent(
                context = this,
                existingBlockedNumbers = existing
            )
        )
    }

    private fun confirmRemoveKeyword(keyword: BlockedKeyword) {
        if (supportFragmentManager.findFragmentByTag(TAG_REMOVE_KEYWORD) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_spam_remove_keyword_title),
            message = getString(R.string.sms_spam_remove_keyword_message, keyword.keyword),
            positiveLabel = getString(R.string.sms_spam_remove),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.removeKeyword(keyword.keyword) })
        }.show(supportFragmentManager, TAG_REMOVE_KEYWORD)
    }

    private fun confirmUnblockNumber(contact: BlockedContact) {
        if (supportFragmentManager.findFragmentByTag(TAG_UNBLOCK_NUMBER) != null) return
        val label = contact.contactName?.takeIf { it.isNotBlank() } ?: contact.displayNumber
        GenericDialog.newInstance(
            title = getString(R.string.sms_spam_unblock_title),
            message = getString(R.string.sms_spam_unblock_message, label),
            positiveLabel = getString(R.string.sms_spam_unblock),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.unblockNumber(contact.displayNumber) })
        }.show(supportFragmentManager, TAG_UNBLOCK_NUMBER)
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "extra_initial_tab"
        private const val TAG_REMOVE_KEYWORD = "tag_spam_remove_keyword"
        private const val TAG_UNBLOCK_NUMBER = "tag_spam_unblock_number"

        fun createIntent(
            context: Context,
            initialTab: CustomBlockingTab = CustomBlockingTab.KEYWORDS
        ): Intent = Intent(context, CustomBlockingActivity::class.java).apply {
            putExtra(EXTRA_INITIAL_TAB, initialTab.name)
        }
    }
}
