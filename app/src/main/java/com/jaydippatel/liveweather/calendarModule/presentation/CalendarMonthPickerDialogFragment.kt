package com.jaydippatel.liveweather.calendarModule.presentation

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.GridLayout
import android.widget.TextView
import androidx.core.os.bundleOf
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogCalendarMonthPickerBinding
import java.text.DateFormatSymbols
import java.util.Locale

class CalendarMonthPickerDialogFragment : DialogFragment() {

    interface Host {
        fun onMonthPicked(year: Int, month: Int)
    }

    private var _binding: DialogCalendarMonthPickerBinding? = null
    private val binding: DialogCalendarMonthPickerBinding
        get() = _binding ?: error("ViewBinding accessed before onCreateView or after onDestroyView")

    private var pickerYear: Int = 0
    private val selectedYear: Int by lazy { requireArguments().getInt(ARG_YEAR) }
    private val selectedMonth: Int by lazy { requireArguments().getInt(ARG_MONTH) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pickerYear = savedInstanceState?.getInt(STATE_YEAR)
            ?: requireArguments().getInt(ARG_YEAR)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = DialogCalendarMonthPickerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) = with(binding) {
        btnPreviousYear.setOnClickListener {
            if (pickerYear <= MIN_YEAR) return@setOnClickListener
            pickerYear -= 1
            render()
        }
        btnNextYear.setOnClickListener {
            if (pickerYear >= MAX_YEAR) return@setOnClickListener
            pickerYear += 1
            render()
        }
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_YEAR, pickerYear)
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            val width = (resources.displayMetrics.widthPixels * 0.88f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun render() = with(binding) {
        tvYear.text = pickerYear.toString()
        val canGoBack = pickerYear > MIN_YEAR
        val canGoForward = pickerYear < MAX_YEAR
        btnPreviousYear.isEnabled = canGoBack
        btnNextYear.isEnabled = canGoForward
        btnPreviousYear.alpha = if (canGoBack) 1f else 0.3f
        btnNextYear.alpha = if (canGoForward) 1f else 0.3f

        monthGrid.removeAllViews()
        val symbols = DateFormatSymbols.getInstance()
        val cellHeight = (48 * resources.displayMetrics.density).toInt()
        for (month in 1..12) {
            val label = symbols.shortMonths[month - 1]
                .trim()
                .trimEnd('.')
                .replaceFirstChar { char ->
                    if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString()
                }
            val selected = pickerYear == selectedYear && month == selectedMonth
            val chip = TextView(requireContext()).apply {
                text = label
                gravity = Gravity.CENTER
                minHeight = cellHeight
                setTypeface(typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(
                    context.getColor(
                        if (selected) com.jaydippatel.liveweather.R.color.white
                        else com.jaydippatel.liveweather.R.color.text
                    )
                )
                if (selected) setBackgroundResource(R.drawable.bg_calendar_picker_month)
                setOnClickListener {
                    (activity as? Host)?.onMonthPicked(pickerYear, month)
                    dismiss()
                }
            }
            val params = GridLayout.LayoutParams().apply {
                width = 0
                height = cellHeight
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(6, 6, 6, 6)
            }
            monthGrid.addView(chip, params)
        }
    }

    companion object {
        private const val ARG_YEAR = "year"
        private const val ARG_MONTH = "month"
        private const val STATE_YEAR = "picker_year"
        private const val MIN_YEAR = 1970
        private const val MAX_YEAR = 2100

        fun newInstance(year: Int, month: Int): CalendarMonthPickerDialogFragment {
            return CalendarMonthPickerDialogFragment().apply {
                arguments = bundleOf(ARG_YEAR to year, ARG_MONTH to month)
            }
        }
    }
}
