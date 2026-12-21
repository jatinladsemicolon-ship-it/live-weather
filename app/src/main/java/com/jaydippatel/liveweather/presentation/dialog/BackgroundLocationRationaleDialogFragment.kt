package com.jaydippatel.liveweather.presentation.dialog

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.databinding.DialogBackgroundLocationRationaleBinding
import com.jaydippatel.liveweather.R

class BackgroundLocationRationaleDialogFragment : DialogFragment() {

    private var _binding: DialogBackgroundLocationRationaleBinding? = null
    private val binding: DialogBackgroundLocationRationaleBinding
        get() = _binding ?: throw IllegalStateException(
            "ViewBinding accessed before onCreateView or after onDestroyView"
        )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogBackgroundLocationRationaleBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.tvExplanation.text = buildExplanation()
        binding.btnDontAllow.setOnClickListener { dispatchChoice(CHOICE_DONT_ALLOW) }
        binding.btnAllow.setOnClickListener { dispatchChoice(CHOICE_ALLOW) }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (resources.displayMetrics.widthPixels * 0.70f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun buildExplanation(): CharSequence {
        val fullText = getString(R.string.background_location_explanation)
        val highlightedText = getString(R.string.background_location_allow_all_the_time)
        val start = fullText.indexOf(highlightedText)
        if (start < 0) return fullText

        return SpannableString(fullText).apply {
            setSpan(
                ForegroundColorSpan(
                    ContextCompat.getColor(requireContext(), com.jaydippatel.liveweather.R.color.dialog_primary)
                ),
                start,
                start + highlightedText.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            setSpan(
                android.text.style.StyleSpan(Typeface.BOLD),
                start,
                start + highlightedText.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }

    private fun dispatchChoice(choice: String) {
        parentFragmentManager.setFragmentResult(
            RESULT_KEY,
            Bundle().apply { putString(RESULT_CHOICE, choice) }
        )
        dismiss()
    }

    companion object {
        const val TAG = "BackgroundLocationRationaleDialog"
        const val RESULT_KEY = "background_location_rationale_choice"
        const val RESULT_CHOICE = "choice"
        const val CHOICE_ALLOW = "allow"
        const val CHOICE_DONT_ALLOW = "dont_allow"
    }
}
