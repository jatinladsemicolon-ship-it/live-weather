package com.jaydippatel.common.presentation.dialog

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioGroup
import androidx.annotation.DrawableRes
import androidx.appcompat.widget.AppCompatRadioButton
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.core.widget.CompoundButtonCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.DialogSingleChoiceBinding

data class SingleChoiceOption(
    val label: CharSequence,
    @param:DrawableRes val iconRes: Int? = null
)

object SingleChoiceDialog {

    fun show(
        context: Context,
        title: CharSequence,
        items: Array<out CharSequence>,
        checkedIndex: Int,
        positiveButton: CharSequence,
        negativeButton: CharSequence,
        onConfirmed: (Int) -> Unit
    ): Dialog = showOptions(
        context = context,
        title = title,
        items = items.map { SingleChoiceOption(label = it) },
        checkedIndex = checkedIndex,
        positiveButton = positiveButton,
        negativeButton = negativeButton,
        showButtons = true,
        radioOnEnd = false,
        onConfirmed = onConfirmed
    )

    fun showOptions(
        context: Context,
        title: CharSequence,
        items: List<SingleChoiceOption>,
        checkedIndex: Int,
        positiveButton: CharSequence? = null,
        negativeButton: CharSequence? = null,
        showButtons: Boolean = false,
        radioOnEnd: Boolean = true,
        onConfirmed: (Int) -> Unit
    ): Dialog {
        val binding = DialogSingleChoiceBinding.inflate(LayoutInflater.from(context))
        var selected = checkedIndex.coerceIn(0, items.lastIndex.coerceAtLeast(0))
        val paddingH = context.resources.getDimensionPixelSize(R.dimen.single_choice_item_padding_h)
        val paddingV = context.resources.getDimensionPixelSize(R.dimen.single_choice_item_padding_v)
        val radio = ContextCompat.getDrawable(context, R.drawable.radio_single_choice)
        val dialog = Dialog(context).apply {
            setContentView(binding.root)
            setCanceledOnTouchOutside(true)
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }

        with(binding) {
            tvTitle.text = title
            layoutButtons.isVisible = showButtons
            if (showButtons) {
                btnNegative.text = negativeButton ?: ""
                btnPositive.text = positiveButton ?: ""
            }

            items.forEachIndexed { index, option ->
                val radioDrawable = radio?.constantState?.newDrawable()?.mutate()
                val leadingDrawable = option.iconRes?.let { ContextCompat.getDrawable(context, it) }

                val button = AppCompatRadioButton(context).apply {
                    id = index + 1
                    text = option.label
                    gravity = Gravity.CENTER_VERTICAL
                    includeFontPadding = false
                    setTextColor(ContextCompat.getColor(context, R.color.text))
                    textSize = 16f
                    typeface = ResourcesCompat.getFont(context, R.font.inter)
                    isChecked = index == selected
                    layoutParams = RadioGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    )

                    if (radioOnEnd) {
                        buttonDrawable = null
                        CompoundButtonCompat.setButtonTintList(this, null)
                        compoundDrawablePadding = paddingH
                        setPaddingRelative(0, paddingV, 0, paddingV)
                        setCompoundDrawablesRelativeWithIntrinsicBounds(
                            leadingDrawable,
                            null,
                            radioDrawable,
                            null
                        )
                    } else {
                        CompoundButtonCompat.setButtonTintList(this, null)
                        buttonDrawable = radioDrawable
                        setPaddingRelative(paddingH, paddingV, 0, paddingV)
                        if (leadingDrawable != null) {
                            compoundDrawablePadding = paddingH
                            setCompoundDrawablesRelativeWithIntrinsicBounds(
                                leadingDrawable,
                                null,
                                null,
                                null
                            )
                        }
                    }

                    if (!showButtons) {
                        setOnClickListener {
                            onConfirmed(index)
                            dialog.dismiss()
                        }
                    }
                }
                rgChoices.addView(button)
            }

            rgChoices.setOnCheckedChangeListener { _, checkedId ->
                if (checkedId > 0) selected = checkedId - 1
            }
            btnNegative.setOnClickListener { dialog.dismiss() }
            btnPositive.setOnClickListener {
                onConfirmed(selected)
                dialog.dismiss()
            }
            Unit
        }

        dialog.show()
        dialog.window?.let { window ->
            val width = (context.resources.displayMetrics.widthPixels * 0.86f).toInt()
            window.setLayout(width, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        return dialog
    }
}
