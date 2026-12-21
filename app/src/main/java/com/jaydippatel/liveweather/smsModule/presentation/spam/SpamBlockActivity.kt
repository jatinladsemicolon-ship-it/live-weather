package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ActivitySmsSpamBinding
import com.jaydippatel.liveweather.databinding.ItemSmsSpamLabelBinding
import com.jaydippatel.liveweather.databinding.ItemSmsSpamRowBinding
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedContact
import com.jaydippatel.liveweather.smsModule.domain.model.BlockedKeyword
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SpamBlockActivity : BaseActivity<ActivitySmsSpamBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivitySmsSpamBinding
        get() = ActivitySmsSpamBinding::inflate

    private val viewModel: SpamBlockViewModel by viewModels()

    private lateinit var listAdapter: SpamBlockAdapter

    override fun onCreated(savedInstanceState: Bundle?) {
        setupList()
        setupToolbar()
        setupKeywordInput()
        observeViewModel()
    }

    private fun setupList() {
        listAdapter = SpamBlockAdapter(
            onNumberClick = ::confirmUnblock,
            onKeywordClick = ::confirmRemoveKeyword
        )
        binding.rvSpam.adapter = listAdapter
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
        }
    }

    private fun setupKeywordInput() {
        binding.btnAddKeyword.setOnClickListener { submitKeyword() }
        binding.etKeyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitKeyword()
                true
            } else {
                false
            }
        }
    }

    private fun submitKeyword() {
        viewModel.addKeyword(binding.etKeyword.text?.toString().orEmpty())
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: SpamBlockUiState) {
        val rows = buildList {
            add(SpamRow.Label(getString(R.string.sms_spam_numbers), isHeader = true))
            if (state.numbers.isEmpty()) {
                add(SpamRow.Label(getString(R.string.sms_spam_numbers_empty), isHeader = false))
            } else {
                state.numbers.forEach { add(SpamRow.Number(it)) }
            }
            add(SpamRow.Label(getString(R.string.sms_spam_keywords), isHeader = true))
            if (state.keywords.isEmpty()) {
                add(SpamRow.Label(getString(R.string.sms_spam_keywords_empty), isHeader = false))
            } else {
                state.keywords.forEach { add(SpamRow.Keyword(it)) }
            }
        }
        listAdapter.submitList(rows)
    }

    private fun handleEvent(event: SpamBlockEvent) {
        when (event) {
            SpamBlockEvent.KeywordAdded -> binding.etKeyword.text?.clear()
            SpamBlockEvent.ActionFailed -> showSnackbar(getString(R.string.sms_spam_action_failed))
        }
    }

    private fun confirmUnblock(contact: BlockedContact) {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return
        val label = contact.contactName?.takeIf { it.isNotBlank() } ?: contact.displayNumber
        GenericDialog.newInstance(
            title = getString(R.string.sms_spam_unblock_title),
            message = getString(R.string.sms_spam_unblock_message, label),
            positiveLabel = getString(R.string.sms_spam_unblock),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.unblock(contact.displayNumber) })
        }.show(supportFragmentManager, GenericDialog.TAG)
    }

    private fun confirmRemoveKeyword(keyword: BlockedKeyword) {
        if (supportFragmentManager.findFragmentByTag(GenericDialog.TAG) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.sms_spam_remove_keyword_title),
            message = getString(R.string.sms_spam_remove_keyword_message, keyword.keyword),
            positiveLabel = getString(R.string.sms_spam_remove),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_red)
        ).apply {
            setListeners(onConfirm = { viewModel.removeKeyword(keyword.keyword) })
        }.show(supportFragmentManager, GenericDialog.TAG)
    }
}

private sealed interface SpamRow {
    data class Label(val text: String, val isHeader: Boolean) : SpamRow
    data class Number(val contact: BlockedContact) : SpamRow
    data class Keyword(val keyword: BlockedKeyword) : SpamRow
}

private class SpamBlockAdapter(
    private val onNumberClick: (BlockedContact) -> Unit,
    private val onKeywordClick: (BlockedKeyword) -> Unit
) : ListAdapter<SpamRow, RecyclerView.ViewHolder>(Diff) {

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is SpamRow.Label -> VIEW_LABEL
        is SpamRow.Number, is SpamRow.Keyword -> VIEW_ROW
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == VIEW_LABEL) {
            LabelHolder(ItemSmsSpamLabelBinding.inflate(inflater, parent, false))
        } else {
            RowHolder(ItemSmsSpamRowBinding.inflate(inflater, parent, false), onNumberClick, onKeywordClick)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val row = getItem(position)) {
            is SpamRow.Label -> (holder as LabelHolder).bind(row)
            is SpamRow.Number -> (holder as RowHolder).bindNumber(row.contact)
            is SpamRow.Keyword -> (holder as RowHolder).bindKeyword(row.keyword)
        }
    }

    private class LabelHolder(
        private val binding: ItemSmsSpamLabelBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        fun bind(row: SpamRow.Label) {
            binding.tvLabel.text = row.text
            binding.tvLabel.setTextColor(
                ContextCompat.getColor(
                    binding.root.context,
                    if (row.isHeader) R.color.sub_text else R.color.gray_1
                )
            )
        }
    }

    private class RowHolder(
        private val binding: ItemSmsSpamRowBinding,
        onNumberClick: (BlockedContact) -> Unit,
        onKeywordClick: (BlockedKeyword) -> Unit
    ) : RecyclerView.ViewHolder(binding.root) {
        private var number: BlockedContact? = null
        private var keyword: BlockedKeyword? = null

        init {
            binding.root.setOnClickListener {
                number?.let(onNumberClick)
                keyword?.let(onKeywordClick)
            }
        }

        fun bindNumber(contact: BlockedContact) {
            number = contact
            keyword = null
            val name = contact.contactName?.takeIf { it.isNotBlank() }
            binding.tvTitle.text = name ?: contact.displayNumber
            binding.tvSubtitle.isVisible = name != null
            binding.tvSubtitle.text = contact.displayNumber
        }

        fun bindKeyword(item: BlockedKeyword) {
            keyword = item
            number = null
            binding.tvTitle.text = item.keyword
            binding.tvSubtitle.isVisible = false
        }
    }

    private object Diff : DiffUtil.ItemCallback<SpamRow>() {
        override fun areItemsTheSame(oldItem: SpamRow, newItem: SpamRow): Boolean = when {
            oldItem is SpamRow.Label && newItem is SpamRow.Label -> oldItem.text == newItem.text
            oldItem is SpamRow.Number && newItem is SpamRow.Number ->
                oldItem.contact.normalizedNumber == newItem.contact.normalizedNumber
            oldItem is SpamRow.Keyword && newItem is SpamRow.Keyword ->
                oldItem.keyword.normalizedKeyword == newItem.keyword.normalizedKeyword
            else -> false
        }

        override fun areContentsTheSame(oldItem: SpamRow, newItem: SpamRow): Boolean = oldItem == newItem
    }

    private companion object {
        const val VIEW_LABEL = 0
        const val VIEW_ROW = 1
    }
}
