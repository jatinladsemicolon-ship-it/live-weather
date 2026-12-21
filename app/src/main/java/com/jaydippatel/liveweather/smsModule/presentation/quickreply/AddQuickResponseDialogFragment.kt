package com.jaydippatel.liveweather.smsModule.presentation.quickreply

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogQuickResponseBinding

class AddQuickResponseDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogQuickResponseBinding.inflate(layoutInflater)
        val dialog = Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
        }

        fun submit() {
            val input = binding.etQuickResponse.text?.toString()?.trim().orEmpty()
            if (input.isEmpty()) {
                binding.etQuickResponse.error = getString(R.string.sms_quick_empty_error)
                binding.etQuickResponse.requestFocus()
                return
            }
            parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf(RESULT_TEXT to input))
            dismiss()
        }

        with(binding) {
            btnCancel.setOnClickListener { dismiss() }
            btnSave.setOnClickListener { submit() }
            etQuickResponse.setOnEditorActionListener { _, actionId, _ ->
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
        const val TAG = "AddQuickResponseDialog"
        const val REQUEST_KEY = "add_quick_response_request"
        const val RESULT_TEXT = "add_quick_response_text"

        fun newInstance(): AddQuickResponseDialogFragment = AddQuickResponseDialogFragment()
    }
}
