package com.jaydippatel.liveweather.presentation.common

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.setFragmentResult
import com.jaydippatel.liveweather.databinding.DialogPermissionRequiredBinding

class PermissionRequiredDialog : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogPermissionRequiredBinding.inflate(layoutInflater)
        val args = requireArguments()
        with(binding) {
            tvPermissionTitle.text = args.getString(ARG_TITLE).orEmpty()
            tvPermissionMessage.text = args.getString(ARG_MESSAGE).orEmpty()
            btnPermissionCancel.text = args.getString(ARG_CANCEL_LABEL).orEmpty()
            btnPermissionContinue.text = args.getString(ARG_CONTINUE_LABEL).orEmpty()
            btnPermissionCancel.setOnClickListener {
                deliverResult(continued = false)
            }
            btnPermissionContinue.setOnClickListener {
                deliverResult(continued = true)
            }
        }
        return Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val screenWidth = resources.displayMetrics.widthPixels
            val maxWidth = (360 * resources.displayMetrics.density).toInt()
            setLayout(
                minOf((screenWidth * 0.88f).toInt(), maxWidth),
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    private fun deliverResult(continued: Boolean) {
        setFragmentResult(REQUEST_KEY, bundleOf(RESULT_CONTINUE to continued))
        dismiss()
    }

    companion object {
        const val TAG = "permission_required"
        const val REQUEST_KEY = "permission_required_result"
        const val RESULT_CONTINUE = "continue"

        private const val ARG_TITLE = "title"
        private const val ARG_MESSAGE = "message"
        private const val ARG_CANCEL_LABEL = "cancel_label"
        private const val ARG_CONTINUE_LABEL = "continue_label"

        fun newInstance(
            title: String,
            message: String,
            cancelLabel: String,
            continueLabel: String
        ): PermissionRequiredDialog {
            return PermissionRequiredDialog().apply {
                arguments = bundleOf(
                    ARG_TITLE to title,
                    ARG_MESSAGE to message,
                    ARG_CANCEL_LABEL to cancelLabel,
                    ARG_CONTINUE_LABEL to continueLabel
                )
            }
        }
    }
}
