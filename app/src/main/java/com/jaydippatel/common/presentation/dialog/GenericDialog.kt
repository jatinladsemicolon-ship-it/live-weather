package com.jaydippatel.common.presentation.dialog

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.databinding.DialogGenericBinding

class GenericDialog : DialogFragment() {

    private var onConfirmListener: (() -> Unit)? = null
    private var onCancelListener: (() -> Unit)? = null

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogGenericBinding.inflate(layoutInflater)
        val args = requireArguments()

        binding.tvGenericTitle.text = args.getString(ARG_TITLE).orEmpty()
        binding.tvGenericMessage.text = args.getString(ARG_MESSAGE).orEmpty()

        val negativeLabel = args.getString(ARG_NEGATIVE_LABEL) ?: "Cancel"
        val positiveLabel = args.getString(ARG_POSITIVE_LABEL) ?: "Delete"
        val positiveTextColor = args.getInt(ARG_POSITIVE_TEXT_COLOR, Color.parseColor("#EF4444"))

        binding.btnGenericCancel.text = negativeLabel
        binding.btnGenericConfirm.text = positiveLabel
        binding.btnGenericConfirm.setTextColor(positiveTextColor)

        binding.btnGenericCancel.setOnClickListener {
            onCancelListener?.invoke()
            dismiss()
        }

        binding.btnGenericConfirm.setOnClickListener {
            onConfirmListener?.invoke()
            dismiss()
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
            setLayout(minOf((screenWidth * 0.88f).toInt(), maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    fun setListeners(onCancel: (() -> Unit)? = null, onConfirm: () -> Unit) {
        onCancelListener = onCancel
        onConfirmListener = onConfirm
    }

    companion object {
        const val TAG = "generic_dialog"

        private const val ARG_TITLE = "title"
        private const val ARG_MESSAGE = "message"
        private const val ARG_POSITIVE_LABEL = "positive_label"
        private const val ARG_NEGATIVE_LABEL = "negative_label"
        private const val ARG_POSITIVE_TEXT_COLOR = "positive_text_color"

        fun newInstance(
            title: String,
            message: String,
            positiveLabel: String = "Delete",
            negativeLabel: String = "Cancel",
            positiveTextColor: Int = Color.parseColor("#EF4444")
        ): GenericDialog {
            return GenericDialog().apply {
                arguments = Bundle().apply {
                    putString(ARG_TITLE, title)
                    putString(ARG_MESSAGE, message)
                    putString(ARG_POSITIVE_LABEL, positiveLabel)
                    putString(ARG_NEGATIVE_LABEL, negativeLabel)
                    putInt(ARG_POSITIVE_TEXT_COLOR, positiveTextColor)
                }
            }
        }
    }
}
