package com.jaydippatel.liveweather.smsModule.presentation.spam

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.databinding.DialogSmsAddBlockSourceBinding

enum class BlockSourceOption {
    CONVERSATIONS,
    CONTACTS,
    MANUAL
}

class AddBlockSourceDialogFragment : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogSmsAddBlockSourceBinding.inflate(layoutInflater)
        val dialog = Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
        }

        with(binding) {
            optionConversations.setOnClickListener {
                select(BlockSourceOption.CONVERSATIONS)
            }
            optionContacts.setOnClickListener {
                select(BlockSourceOption.CONTACTS)
            }
            optionManualNumber.setOnClickListener {
                select(BlockSourceOption.MANUAL)
            }
            btnCancel.setOnClickListener { dismiss() }
        }

        return dialog
    }

    private fun select(option: BlockSourceOption) {
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            bundleOf(RESULT_OPTION to option.name)
        )
        dismiss()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (resources.displayMetrics.widthPixels * 0.88f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    companion object {
        const val TAG = "AddBlockSourceDialog"
        const val REQUEST_KEY = "add_block_source_request"
        const val RESULT_OPTION = "add_block_source_option"

        fun newInstance(): AddBlockSourceDialogFragment = AddBlockSourceDialogFragment()
    }
}
