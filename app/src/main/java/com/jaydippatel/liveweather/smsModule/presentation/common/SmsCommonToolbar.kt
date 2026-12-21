package com.jaydippatel.liveweather.smsModule.presentation.common

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ViewSmsCommonToolbarBinding

class   SmsCommonToolbar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val binding: ViewSmsCommonToolbarBinding =
        ViewSmsCommonToolbarBinding.inflate(LayoutInflater.from(context), this, true)

    @DrawableRes
    private var defaultButtonBackgroundRes: Int = R.drawable.bg_sms_circle_button

    init {
        if (background == null) {
            setBackgroundResource(R.color.white)
        }
        setLeftAction(R.drawable.ic_arrow_back)
    }

    fun setTitle(title: CharSequence?) = with(binding) {
        tvTitle.text = title ?: ""
    }

    fun setTitle(@StringRes titleRes: Int) = with(binding) {
        tvTitle.setText(titleRes)
    }

    fun setOnTitleClickListener(onClick: () -> Unit) = with(binding.tvTitle) {
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    fun setDefaultButtonBackground(@DrawableRes bgRes: Int) {
        defaultButtonBackgroundRes = bgRes
        with(binding) {
            btnRightAction1.setBackgroundResource(bgRes)
            btnRightAction2.setBackgroundResource(bgRes)
            btnRightAction3.setBackgroundResource(bgRes)
        }
    }

    fun setLeftAction(
        @DrawableRes iconRes: Int,
        @DrawableRes bgRes: Int = defaultButtonBackgroundRes,
        contentDescription: CharSequence? = null,
        onClick: (() -> Unit)? = null
    ) = with(binding.btnLeftAction) {
        setImageResource(iconRes)
        setBackgroundResource(bgRes)
        if (contentDescription != null) {
            this.contentDescription = contentDescription
        }
        visibility = VISIBLE
        setOnClickListener {
            if (onClick != null) {
                onClick()
            } else {
                (context as? ComponentActivity)?.onBackPressedDispatcher?.onBackPressed()
            }
        }
    }

    fun hideLeftAction() = with(binding.btnLeftAction) {
        visibility = GONE
    }

    fun setRightAction1(
        @DrawableRes iconRes: Int,
        @DrawableRes bgRes: Int = defaultButtonBackgroundRes,
        contentDescription: CharSequence? = null,
        onClick: () -> Unit
    ) = with(binding.btnRightAction1) {
        setImageResource(iconRes)
        setBackgroundResource(bgRes)
        if (contentDescription != null) {
            this.contentDescription = contentDescription
        }
        visibility = VISIBLE
        setOnClickListener { onClick() }
    }

    fun hideRightAction1() = with(binding.btnRightAction1) {
        visibility = GONE
    }

    val rightAction2View: android.view.View
        get() = binding.btnRightAction2

    fun setRightAction2(
        @DrawableRes iconRes: Int,
        @DrawableRes bgRes: Int = defaultButtonBackgroundRes,
        contentDescription: CharSequence? = null,
        onClick: () -> Unit
    ) = with(binding.btnRightAction2) {
        setImageResource(iconRes)
        setBackgroundResource(bgRes)
        if (contentDescription != null) {
            this.contentDescription = contentDescription
        }
        visibility = VISIBLE
        setOnClickListener { onClick() }
    }

    fun hideRightAction2() = with(binding.btnRightAction2) {
        visibility = GONE
    }

    fun setRightAction3(
        @DrawableRes iconRes: Int,
        @DrawableRes bgRes: Int = defaultButtonBackgroundRes,
        contentDescription: CharSequence? = null,
        onClick: (android.view.View) -> Unit
    ) = with(binding.btnRightAction3) {
        setImageResource(iconRes)
        setBackgroundResource(bgRes)
        if (contentDescription != null) {
            this.contentDescription = contentDescription
        }
        visibility = VISIBLE
        setOnClickListener { onClick(this) }
    }

    fun hideRightAction3() = with(binding.btnRightAction3) {
        visibility = GONE
    }

    fun setRightTextAction(
        @StringRes textRes: Int,
        @ColorRes textColorRes: Int = R.color.sms_primary,
        onClick: () -> Unit
    ) = with(binding.btnRightTextAction) {
        setText(textRes)
        setTextColor(ContextCompat.getColor(context, textColorRes))
        visibility = VISIBLE
        setOnClickListener { onClick() }
    }

    fun hideRightTextAction() = with(binding.btnRightTextAction) {
        visibility = GONE
    }
}
