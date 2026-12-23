package com.jaydippatel.liveweather.contactModule.presentation.block

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.ListAdapter
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.common.presentation.dialog.GenericDialog
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.BlockedCallNumber
import com.jaydippatel.liveweather.databinding.ActivityCallBlockBinding
import com.jaydippatel.liveweather.databinding.DialogCallAddBlockedNumberBinding
import com.jaydippatel.liveweather.smsModule.presentation.selectcontact.SelectContactActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class CallBlockActivity : BaseActivity<ActivityCallBlockBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityCallBlockBinding
        get() = ActivityCallBlockBinding::inflate

    private val viewModel: CallBlockViewModel by viewModels()

    private val listAdapter: ListAdapter<BlockedCallNumber, BlockedNumberAdapter.BlockedNumberViewHolder> =
        BlockedNumberAdapter { item -> confirmUnblock(item) }

    private var activeDialogBinding: DialogCallAddBlockedNumberBinding? = null
    private var pickedContactName: String? = null
    private var pickedContactNumber: String? = null

    private val contactPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val number = result.data?.getStringExtra(SelectContactActivity.EXTRA_RESULT_NUMBER).orEmpty().trim()
        val name = result.data?.getStringExtra(SelectContactActivity.EXTRA_RESULT_NAME)?.trim()?.takeIf { it.isNotEmpty() }
        if (number.isEmpty()) return@registerForActivityResult
        pickedContactName = name
        pickedContactNumber = number
        activeDialogBinding?.let { dialogBinding ->
            dialogBinding.tvError.isVisible = false
            dialogBinding.etPhoneNumber.setText(number)
            dialogBinding.etPhoneNumber.setSelection(number.length)
        }
    }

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
        if (activeDialogBinding != null) return
        val dialogBinding = DialogCallAddBlockedNumberBinding.inflate(layoutInflater)
        activeDialogBinding = dialogBinding
        pickedContactName = null
        pickedContactNumber = null

        val dialog = Dialog(this).apply {
            setContentView(dialogBinding.root)
            setCanceledOnTouchOutside(true)
            setOnDismissListener {
                activeDialogBinding = null
                pickedContactName = null
                pickedContactNumber = null
            }
        }

        fun submit() {
            val raw = dialogBinding.etPhoneNumber.text?.toString()?.trim().orEmpty()
            val digits = raw.filter { it.isDigit() }
            if (digits.length < MIN_PHONE_DIGITS) {
                dialogBinding.tvError.setText(R.string.sms_spam_number_invalid_error)
                dialogBinding.tvError.isVisible = true
                dialogBinding.etPhoneNumber.requestFocus()
                return
            }
            val alreadyBlocked = viewModel.uiState.value.numbers.any { existing ->
                val existingDigits = existing.normalizedNumber.filter { it.isDigit() }
                existingDigits.isNotEmpty() && existingDigits == digits
            }
            if (alreadyBlocked) {
                dialogBinding.tvError.setText(R.string.sms_spam_number_duplicate_error)
                dialogBinding.tvError.isVisible = true
                dialogBinding.etPhoneNumber.requestFocus()
                return
            }
            val contactName = pickedContactName?.takeIf { raw == pickedContactNumber }
            viewModel.blockNumber(raw, contactName)
            dialog.dismiss()
        }

        with(dialogBinding) {
            etPhoneNumber.doAfterTextChanged {
                tvError.isVisible = false
                if (it?.toString()?.trim() != pickedContactNumber) {
                    pickedContactName = null
                }
            }
            btnPickContact.setOnClickListener {
                val intent = Intent(this@CallBlockActivity, SelectContactActivity::class.java).apply {
                    putExtra(SelectContactActivity.EXTRA_RETURN_RESULT, true)
                    putExtra(SelectContactActivity.EXTRA_TITLE, getString(R.string.contact_block_add))
                }
                contactPickerLauncher.launch(intent)
            }
            btnCancel.setOnClickListener { dialog.dismiss() }
            btnSave.setOnClickListener { submit() }
            etPhoneNumber.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit()
                    true
                } else {
                    false
                }
            }
        }

        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val screenWidth = resources.displayMetrics.widthPixels
            val maxWidth = (360 * resources.displayMetrics.density).toInt()
            setLayout(minOf((screenWidth * 0.88f).toInt(), maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        dialogBinding.etPhoneNumber.post {
            dialogBinding.etPhoneNumber.requestFocus()
            dialog.window?.let { win ->
                WindowInsetsControllerCompat(win, dialogBinding.etPhoneNumber)
                    .show(WindowInsetsCompat.Type.ime())
            }
        }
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
        const val MIN_PHONE_DIGITS = 3
    }
}
