package com.jaydippatel.common.presentation.dialog

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogConfirmationBinding

class ConfirmationDialogFragment : DialogFragment() {

    private var resultDispatched = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogConfirmationBinding.inflate(layoutInflater)
        val args = requireArguments()

        binding.ivConfirmationIcon.apply {
            val iconRes = args.getInt(ARG_ICON_RES)
            isVisible = iconRes != 0
            if (isVisible) {
                setImageResource(iconRes)
                val tintRes = args.getInt(ARG_ICON_TINT_RES)
                imageTintList = if (tintRes != 0) colorStateList(tintRes) else null
            }
        }
        binding.tvConfirmationTitle.text = args.getString(ARG_TITLE).orEmpty()
        binding.tvConfirmationMessage.apply {
            text = args.getString(ARG_MESSAGE).orEmpty()
            isVisible = text.isNotBlank()
        }   
        binding.btnConfirmationNegative.text = args.getString(ARG_NEGATIVE_LABEL).orEmpty()
        binding.btnConfirmationPositive.text = args.getString(ARG_POSITIVE_LABEL).orEmpty()
        binding.btnConfirmationNegative.backgroundTintList =
            colorStateList(R.color.dialog_cancel_background)
        binding.btnConfirmationPositive.backgroundTintList =
            colorStateList(args.getInt(ARG_POSITIVE_COLOR_RES))
        binding.btnConfirmationNegative.setOnClickListener { dispatchResult(false) }
        binding.btnConfirmationPositive.setOnClickListener { dispatchResult(true) }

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
            val maxWidth = (400 * resources.displayMetrics.density).toInt()
            setLayout(minOf((screenWidth * 0.88f).toInt(), maxWidth), ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onCancel(dialog: android.content.DialogInterface) {
        dispatchResult(false)
        super.onCancel(dialog)
    }

    private fun colorStateList(colorRes: Int): ColorStateList =
        ColorStateList.valueOf(ContextCompat.getColor(requireContext(), colorRes))

    private fun dispatchResult(confirmed: Boolean) {
        if (resultDispatched) return
        resultDispatched = true
        parentFragmentManager.setFragmentResult(
            requireArguments().getString(ARG_RESULT_KEY).orEmpty(),
            Bundle().apply {
                putBoolean(RESULT_CONFIRMED, confirmed)
                putBundle(RESULT_PAYLOAD, requireArguments().getBundle(ARG_RESULT_PAYLOAD))
            }
        )
        dismiss()
    }

    companion object {
        const val TAG = "confirmation_dialog"
        const val RESULT_CONFIRMED = "confirmation_dialog_confirmed"
        const val RESULT_PAYLOAD = "confirmation_dialog_payload"

        private const val ARG_TITLE = "title"
        private const val ARG_MESSAGE = "message"
        private const val ARG_ICON_RES = "icon_res"
        private const val ARG_ICON_TINT_RES = "icon_tint_res"
        private const val ARG_POSITIVE_LABEL = "positive_label"
        private const val ARG_NEGATIVE_LABEL = "negative_label"
        private const val ARG_POSITIVE_COLOR_RES = "positive_color_res"
        private const val ARG_RESULT_KEY = "result_key"
        private const val ARG_RESULT_PAYLOAD = "result_payload"

        fun newInstance(
            title: String,
            message: String? = null,
            iconRes: Int = 0,
            iconTintRes: Int = R.color.dialog_primary,
            positiveLabel: String,
            negativeLabel: String,
            positiveColorRes: Int = R.color.dialog_primary,
            resultKey: String,
            resultPayload: Bundle? = null
        ) = ConfirmationDialogFragment().apply {
            arguments = Bundle().apply {
                putString(ARG_TITLE, title)
                putString(ARG_MESSAGE, message)
                putInt(ARG_ICON_RES, iconRes)
                putInt(ARG_ICON_TINT_RES, iconTintRes)
                putString(ARG_POSITIVE_LABEL, positiveLabel)
                putString(ARG_NEGATIVE_LABEL, negativeLabel)
                putInt(ARG_POSITIVE_COLOR_RES, positiveColorRes)
                putString(ARG_RESULT_KEY, resultKey)
                putBundle(ARG_RESULT_PAYLOAD, resultPayload)
            }
        }
    }

}
