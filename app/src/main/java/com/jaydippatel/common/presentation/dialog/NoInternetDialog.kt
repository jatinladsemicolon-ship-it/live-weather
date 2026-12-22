package com.jaydippatel.common.presentation.dialog

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.setFragmentResult
import com.jaydippatel.common.extension.hasInternetConnection
import com.jaydippatel.common.extension.openNetworkSettings
import com.jaydippatel.liveweather.databinding.DialogNoInternetBinding

class NoInternetDialog : DialogFragment() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isCancelable = requireArguments().getBoolean(ARG_CANCELABLE, true)
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogNoInternetBinding.inflate(layoutInflater)
        val cancelable = requireArguments().getBoolean(ARG_CANCELABLE, true)
        with(binding) {
            btnNoInternetRefresh.setOnClickListener {
                setFragmentResult(REQUEST_KEY, bundleOf(RESULT_ACTION to ACTION_REFRESH))
                dismiss()
            }
            btnNoInternetSettings.setOnClickListener {
                requireContext().openNetworkSettings()
                if (cancelable) {
                    dismiss()
                }
            }
        }
        return Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCancelable(cancelable)
            setCanceledOnTouchOutside(cancelable)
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

    companion object {
        const val TAG = "no_internet_dialog"
        const val REQUEST_KEY = "no_internet_dialog_result"
        const val RESULT_ACTION = "action"
        const val ACTION_REFRESH = "refresh"

        private const val ARG_CANCELABLE = "cancelable"

        fun newInstance(cancelable: Boolean): NoInternetDialog {
            return NoInternetDialog().apply {
                arguments = bundleOf(ARG_CANCELABLE to cancelable)
            }
        }

        fun show(fragmentManager: FragmentManager, cancelable: Boolean) {
            if (fragmentManager.isStateSaved) return
            if (fragmentManager.findFragmentByTag(TAG) != null) return
            newInstance(cancelable).show(fragmentManager, TAG)
        }

        fun showIfOffline(
            context: Context,
            fragmentManager: FragmentManager,
            cancelable: Boolean,
            onOnlineError: () -> Unit
        ) {
            if (!context.hasInternetConnection()) {
                show(fragmentManager, cancelable)
            } else {
                onOnlineError()
            }
        }
    }
}
