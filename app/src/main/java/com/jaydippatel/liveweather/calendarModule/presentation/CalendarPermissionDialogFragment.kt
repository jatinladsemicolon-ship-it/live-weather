package com.jaydippatel.liveweather.calendarModule.presentation

import android.content.DialogInterface
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogCalendarPermissionBinding

class CalendarPermissionDialogFragment : DialogFragment() {

    interface Host {
        fun onCalendarPermissionAllow()
        fun onCalendarPermissionDontAllow()
    }

    private var _binding: DialogCalendarPermissionBinding? = null
    private val binding: DialogCalendarPermissionBinding
        get() = _binding ?: error("ViewBinding accessed before onCreateView or after onDestroyView")

    private var choiceDelivered = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogCalendarPermissionBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) = with(binding) {
        isCancelable = true
        val appName = getString(com.jaydippatel.liveweather.R.string.app_name)
        val fullTitle = getString(R.string.calendar_permission_title, appName)
        tvTitle.text = boldName(fullTitle, appName)
        btnAllow.setOnClickListener { deliverAllow() }
        btnDontAllow.setOnClickListener { deliverDontAllow() }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (resources.displayMetrics.widthPixels * 0.88f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onCancel(dialog: DialogInterface) {
        deliverDontAllow()
        super.onCancel(dialog)
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun deliverAllow() {
        if (choiceDelivered) return
        choiceDelivered = true
        (activity as? Host)?.onCalendarPermissionAllow()
    }

    private fun deliverDontAllow() {
        if (choiceDelivered) return
        choiceDelivered = true
        (activity as? Host)?.onCalendarPermissionDontAllow()
    }

    private fun boldName(fullTitle: String, appName: String): CharSequence {
        val start = fullTitle.indexOf(appName)
        if (start < 0) return fullTitle
        return SpannableString(fullTitle).apply {
            setSpan(
                StyleSpan(Typeface.BOLD),
                start,
                start + appName.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
    }
}
