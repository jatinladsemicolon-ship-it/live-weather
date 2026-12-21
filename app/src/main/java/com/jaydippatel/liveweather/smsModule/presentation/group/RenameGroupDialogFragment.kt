package com.jaydippatel.liveweather.smsModule.presentation.group

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogQuickResponseBinding

class RenameGroupDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogQuickResponseBinding.inflate(layoutInflater)
        val dialog = Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
        }
        val currentName = arguments?.getString(ARG_NAME).orEmpty()

        fun submit() {
            val input = binding.etQuickResponse.text?.toString()?.trim().orEmpty()
            parentFragmentManager.setFragmentResult(REQUEST_KEY, bundleOf(RESULT_NAME to input))
            dismiss()
        }

        with(binding) {
            tvTitle.setText(R.string.sms_group_rename)
            etQuickResponse.setText(currentName)
            etQuickResponse.setSelection(currentName.length)
            etQuickResponse.hint = getString(R.string.sms_group_name_hint)
            etQuickResponse.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            etQuickResponse.maxLines = 1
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
        const val TAG = "RenameGroupDialog"
        const val REQUEST_KEY = "rename_group_request"
        const val RESULT_NAME = "rename_group_name"
        private const val ARG_NAME = "arg_group_name"

        fun newInstance(name: String): RenameGroupDialogFragment =
            RenameGroupDialogFragment().apply {
                arguments = bundleOf(ARG_NAME to name)
            }
    }
}
