package com.jaydippatel.liveweather.presentation.common

import android.content.Context
import android.util.AttributeSet
import android.view.LayoutInflater
import androidx.activity.ComponentActivity
import androidx.annotation.DrawableRes
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.widget.doAfterTextChanged
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.ViewAppToolbarBinding

class AppToolbar @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ConstraintLayout(context, attrs, defStyleAttr) {

    private val binding: ViewAppToolbarBinding =
        ViewAppToolbarBinding.inflate(LayoutInflater.from(context), this, true)

    init {
        if (background == null) {
            setBackgroundResource(R.color.white)
        }
        setLeftIcon(R.drawable.ic_arrow_back)
    }

    fun setTitle(title: CharSequence?) = with(binding) {
        etSearch.visibility = GONE
        tvTitle.visibility = VISIBLE
        tvTitle.text = title ?: ""
    }

    fun setLeftIcon(@DrawableRes resId: Int) = with(binding.ivLeftIcon) {
        setImageResource(resId)
        visibility = VISIBLE
        setOnClickListener {
            (context as? ComponentActivity)?.onBackPressedDispatcher?.onBackPressed()
        }
    }

    fun setOnBackClick(onClick: () -> Unit) = with(binding.ivLeftIcon) {
        setOnClickListener { onClick() }
    }

    fun hideLeftIcon() = with(binding.ivLeftIcon) {
        visibility = GONE
    }

    fun setRightAction1(@DrawableRes resId: Int, onClick: () -> Unit) = with(binding.ivRightAction1) {
        setImageResource(resId)
        visibility = VISIBLE
        setOnClickListener { onClick() }
    }

    fun hideRightAction1() = with(binding.ivRightAction1) {
        visibility = GONE
    }

    fun setRightAction2(@DrawableRes resId: Int, onClick: () -> Unit) = with(binding.ivRightAction2) {
        setImageResource(resId)
        visibility = VISIBLE
        setOnClickListener { onClick() }
    }

    fun hideRightAction2() = with(binding.ivRightAction2) {
        visibility = GONE
    }

    fun setConfirmAction(onClick: () -> Unit) = with(binding.btnConfirm) {
        visibility = VISIBLE
        setOnClickListener { onClick() }
    }

    fun hideConfirmAction() = with(binding.btnConfirm) {
        visibility = GONE
    }

    fun setConfirmEnabled(enabled: Boolean) = with(binding.btnConfirm) {
        isEnabled = enabled
        alpha = if (enabled) 1f else 0.45f
    }

    fun showSearch(hint: CharSequence, onQueryChanged: (String) -> Unit) = with(binding) {
        tvTitle.visibility = GONE
        etSearch.visibility = VISIBLE
        etSearch.hint = hint
        etSearch.doAfterTextChanged { editable ->
            onQueryChanged(editable?.toString().orEmpty())
        }
    }
}
