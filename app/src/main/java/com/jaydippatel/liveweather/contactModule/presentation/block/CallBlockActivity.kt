package com.jaydippatel.liveweather.contactModule.presentation.block

import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ListAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.databinding.ActivityCallBlockBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CallBlockActivity : BaseActivity<ActivityCallBlockBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCallBlockBinding
        get() = ActivityCallBlockBinding::inflate

    private val viewModel: CallBlockViewModel by viewModels()

    private val listAdapter: ListAdapter<BlockedCallNumber, BlockedNumberAdapter.BlockedNumberViewHolder> =
        BlockedNumberAdapter { item -> confirmUnblock(item) }

    override fun onCreated(savedInstanceState: Bundle?) {
        setupViews()
        observeViewModel()
    }

    private fun setupViews() {
        with(binding) {
            toolbar.setTitle(R.string.contact_block_title)
            toolbar.hideRightAction1()
            toolbar.hideRightAction2()
            toolbar.hideRightAction3()
            toolbar.setRightTextAction(
                textRes = R.string.sms_quick_add_cta,
                textColorRes = R.color.sms_primary
            ) {
                showBlockNumberDialog()
            }
            rvBlockedNumbers.adapter = listAdapter
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { renderState(it) } }
                launch { viewModel.events.collect { handleEvent(it) } }
            }
        }
    }

    private fun renderState(state: CallBlockUiState) {
        with(binding) {
            val hasRows = state.numbers.isNotEmpty()
            rvBlockedNumbers.isVisible = hasRows
            tvEmpty.isVisible = !hasRows
            listAdapter.submitList(state.numbers)
        }
    }

    private fun handleEvent(event: CallBlockEvent) {
        when (event) {
            CallBlockEvent.ActionFailed -> showSnackbar(getString(R.string.contact_block_failed))
        }
    }

    private fun showBlockNumberDialog() {
        val input = EditText(this).apply {
            hint = getString(R.string.contact_block_hint)
            inputType = InputType.TYPE_CLASS_PHONE
            imeOptions = EditorInfo.IME_ACTION_DONE
            setTextColor(ContextCompat.getColor(this@CallBlockActivity, R.color.contact_item_text))
            setHintTextColor(ContextCompat.getColor(this@CallBlockActivity, R.color.contact_item_sub_text))
            val horizontal = (20 * resources.displayMetrics.density).toInt()
            val vertical = (8 * resources.displayMetrics.density).toInt()
            setPadding(horizontal, vertical, horizontal, vertical)
        }
        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.contact_block_add)
            .setView(input)
            .setNegativeButton(R.string.sms_quick_dialog_cancel, null)
            .setPositiveButton(R.string.contact_block_add, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).apply {
                setTextColor(ContextCompat.getColor(this@CallBlockActivity, R.color.sms_primary))
                setOnClickListener {
                    val number = input.text?.toString()?.trim().orEmpty()
                    if (number.isEmpty()) {
                        input.error = getString(R.string.contact_block_hint)
                        input.requestFocus()
                        return@setOnClickListener
                    }
                    viewModel.blockNumber(number)
                    dialog.dismiss()
                }
            }
        }
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                val number = input.text?.toString()?.trim().orEmpty()
                if (number.isEmpty()) {
                    input.error = getString(R.string.contact_block_hint)
                    input.requestFocus()
                } else {
                    viewModel.blockNumber(number)
                    dialog.dismiss()
                }
                true
            } else {
                false
            }
        }
        dialog.show()
    }

    private fun confirmUnblock(item: BlockedCallNumber) {
        if (supportFragmentManager.findFragmentByTag(TAG_UNBLOCK) != null) return
        GenericDialog.newInstance(
            title = getString(R.string.contact_block_unblock_title),
            message = getString(R.string.contact_block_unblock_message),
            positiveLabel = getString(R.string.contact_block_unblock),
            negativeLabel = getString(R.string.sms_quick_dialog_cancel),
            positiveTextColor = ContextCompat.getColor(this, R.color.sms_primary)
        ).apply {
            setListeners(onConfirm = { viewModel.unblockNumber(item.normalizedNumber) })
        }.show(supportFragmentManager, TAG_UNBLOCK)
    }

    private companion object {
        const val TAG_UNBLOCK = "tag_call_unblock"
    }
}
