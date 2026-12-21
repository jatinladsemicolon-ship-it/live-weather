package com.jaydippatel.liveweather.alarmclockModule.presentation.snooze

import android.app.Dialog
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import androidx.core.graphics.drawable.toDrawable
import androidx.fragment.app.DialogFragment
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogSnoozeCustomBinding

class SnoozeCustomTimeDialogFragment : DialogFragment() {

    private var hourSelected = true
    private var resultDispatched = false

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val binding = DialogSnoozeCustomBinding.inflate(layoutInflater)
        val totalMinutes = requireArguments().getInt(ARG_MINUTES).coerceAtLeast(0)
        val hour = (totalMinutes / 60).coerceIn(MIN_HOUR, MAX_HOUR)
        val minute = (totalMinutes % 60).coerceIn(MIN_MINUTE, MAX_MINUTE)

        with(binding.hourPicker) {
            setup(MIN_HOUR, MAX_HOUR, hour)
            onActivated = {
                hourSelected = true
                renderSelection(binding)
            }
            onValueChanged = { updateSaveEnabled(binding) }
        }
        with(binding.minutePicker) {
            setup(MIN_MINUTE, MAX_MINUTE, minute)
            onActivated = {
                hourSelected = false
                renderSelection(binding)
            }
            onValueChanged = { updateSaveEnabled(binding) }
        }
        binding.boxHour.setOnClickListener {
            hourSelected = true
            renderSelection(binding)
        }
        binding.boxMinute.setOnClickListener {
            hourSelected = false
            renderSelection(binding)
        }
        binding.btnCancel.setOnClickListener { dispatch(saved = false, minutes = 0) }
        binding.btnSave.setOnClickListener {
            dispatch(saved = true, minutes = totalMinutes(binding))
        }
        renderSelection(binding)
        updateSaveEnabled(binding)

        return Dialog(requireContext()).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
            setOnCancelListener { dispatch(saved = false, minutes = 0) }
        }
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.apply {
            setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
            val width = (resources.displayMetrics.widthPixels * 0.88f).toInt()
            setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
    }

    private fun renderSelection(binding: DialogSnoozeCustomBinding) = with(binding) {
        boxHour.setBackgroundResource(
            if (hourSelected) R.drawable.bg_snooze_time_field_selected
            else R.drawable.bg_snooze_time_field_unselected
        )
        boxMinute.setBackgroundResource(
            if (hourSelected) R.drawable.bg_snooze_time_field_unselected
            else R.drawable.bg_snooze_time_field_selected
        )
        hourPicker.setActive(hourSelected)
        minutePicker.setActive(!hourSelected)
    }

    private fun updateSaveEnabled(binding: DialogSnoozeCustomBinding) = with(binding.btnSave) {
        isEnabled = totalMinutes(binding) > 0
        alpha = if (isEnabled) 1f else 0.45f
    }

    private fun totalMinutes(binding: DialogSnoozeCustomBinding): Int {
        return binding.hourPicker.value * 60 + binding.minutePicker.value
    }

    private fun dispatch(saved: Boolean, minutes: Int) {
        if (resultDispatched) return
        resultDispatched = true
        parentFragmentManager.setFragmentResult(
            REQUEST_KEY,
            Bundle().apply {
                putBoolean(RESULT_SAVED, saved)
                putInt(RESULT_MINUTES, minutes)
            }
        )
        dismissAllowingStateLoss()
    }

    companion object {
        const val TAG = "SnoozeCustomTimeDialog"
        const val REQUEST_KEY = "snooze_custom_time"
        const val RESULT_SAVED = "saved"
        const val RESULT_MINUTES = "minutes"
        private const val ARG_MINUTES = "minutes"
        private const val MIN_HOUR = 0
        private const val MAX_HOUR = 12
        private const val MIN_MINUTE = 0
        private const val MAX_MINUTE = 59

        fun newInstance(minutes: Int) = SnoozeCustomTimeDialogFragment().apply {
            arguments = Bundle().apply { putInt(ARG_MINUTES, minutes) }
        }
    }
}
