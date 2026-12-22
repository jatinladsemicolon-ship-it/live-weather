package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogSmsAddBlockedEntryBinding

enum class BlockedEntryInputMode {
    KEYWORD,
    PHONE_NUMBER
}

class AddBlockedEntryDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogSmsAddBlockedEntryBinding.inflate(layoutInflater)
        val modeName = arguments?.getString(ARG_MODE) ?: BlockedEntryInputMode.KEYWORD.name
        val mode = BlockedEntryInputMode.valueOf(modeName)
        val existingValues = arguments?.getStringArrayList(ARG_EXISTING).orEmpty()

        val dialog = Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
        }

        with(binding) {
            if (mode == BlockedEntryInputMode.KEYWORD) {
                tvTitle.setText(R.string.sms_spam_add_keyword_title)
                etInput.setHint(R.string.sms_spam_keyword_hint)
                etInput.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            } else {
                tvTitle.setText(R.string.sms_spam_add_number_title)
                etInput.setHint(R.string.sms_spam_number_hint)
                etInput.inputType = InputType.TYPE_CLASS_PHONE
                etInput.filters = arrayOf(InputFilter.LengthFilter(MAX_PHONE_LENGTH))
            }

            fun submit() {
                val raw = etInput.text?.toString()?.trim().orEmpty()
                if (mode == BlockedEntryInputMode.KEYWORD) {
                    if (raw.isEmpty()) {
                        etInput.error = getString(R.string.sms_spam_keyword_empty_error)
                        etInput.requestFocus()
                        return
                    }
                    if (existingValues.any { it.equals(raw, ignoreCase = true) }) {
                        etInput.error = getString(R.string.sms_spam_keyword_duplicate_error)
                        etInput.requestFocus()
                        return
                    }
                } else {
                    val digits = raw.filter { it.isDigit() }
                    if (digits.length < MIN_PHONE_DIGITS) {
                        etInput.error = getString(R.string.sms_spam_number_invalid_error)
                        etInput.requestFocus()
                        return
                    }
                    val exists = existingValues.any { existing ->
                        val existingDigits = existing.filter { it.isDigit() }
                        existingDigits.isNotEmpty() && existingDigits == digits
                    }
                    if (exists) {
                        etInput.error = getString(R.string.sms_spam_number_duplicate_error)
                        etInput.requestFocus()
                        return
                    }
                }
                parentFragmentManager.setFragmentResult(
                    REQUEST_KEY,
                    bundleOf(
                        RESULT_MODE to mode.name,
                        RESULT_VALUE to raw
                    )
                )
                dismiss()
            }

            btnCancel.setOnClickListener { dismiss() }
            btnSave.setOnClickListener { submit() }
            etInput.setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_DONE) {
                    submit()
                    true
                } else {
                    false
                }
            }
        }

        return dialog
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (resources.displayMetrics.widthPixels * 0.86f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    companion object {
        const val TAG = "AddBlockedEntryDialog"
        const val REQUEST_KEY = "add_blocked_entry_request"
        const val RESULT_MODE = "add_blocked_entry_mode"
        const val RESULT_VALUE = "add_blocked_entry_value"

        private const val ARG_MODE = "arg_mode"
        private const val ARG_EXISTING = "arg_existing"
        private const val MIN_PHONE_DIGITS = 3
        private const val MAX_PHONE_LENGTH = 15

        fun newInstance(
            mode: BlockedEntryInputMode,
            existingValues: List<String>
        ): AddBlockedEntryDialogFragment = AddBlockedEntryDialogFragment().apply {
            arguments = bundleOf(
                ARG_MODE to mode.name,
                ARG_EXISTING to ArrayList(existingValues)
            )
        }
    }
}
