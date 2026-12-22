package com.jaydippatel.common.extension

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible

fun View.setVisibleAnimated(
    visible: Boolean,
    duration: Long = 220L
) {
    val targetVisibility = if (visible) View.VISIBLE else View.GONE
    if (visibility == targetVisibility) return

    if (visible) expandAnimated(duration) else collapseAnimated(duration)
}

private fun View.expandAnimated(duration: Long) {
    visibility = View.VISIBLE
    alpha = 0f

    measure(
        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
    )
    val targetHeight = measuredHeight

    layoutParams.height = 0
    requestLayout()

    animate()
        .alpha(1f)
        .setDuration(duration)
        .setInterpolator(DecelerateInterpolator())
        .start()

    ValueAnimator.ofInt(0, targetHeight).apply {
        this.duration = duration
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            layoutParams.height = it.animatedValue as Int
            requestLayout()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                requestLayout()
            }
        })
        start()
    }
}

private fun View.collapseAnimated(duration: Long) {
    val startHeight = height

    animate()
        .alpha(0f)
        .setDuration(duration)
        .setInterpolator(DecelerateInterpolator())
        .start()

    ValueAnimator.ofInt(startHeight, 0).apply {
        this.duration = duration
        interpolator = DecelerateInterpolator()
        addUpdateListener {
            layoutParams.height = it.animatedValue as Int
            requestLayout()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                visibility = View.GONE
                layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
                alpha = 1f
                requestLayout()
            }
        })
        start()
    }
}

fun View.applyExpanded(
    expanded: Boolean,
    chevron: View,
    animate: Boolean = true
) {
    val targetRotation = if (expanded) 0f else -90f

    if (expanded) {
        // Cancel animation ke baad alpha 0 ya height 0 reh jati hai
        if (alpha < 1f) alpha = 1f
        if (layoutParams.height == 0) {
            layoutParams.height = ViewGroup.LayoutParams.WRAP_CONTENT
        }
        setVisibleAnimated(true)
    } else {
        setVisibleAnimated(false)
    }

    if (chevron.rotation != targetRotation) {
        if (animate) {
            chevron.animate()
                .rotation(targetRotation)
                .setDuration(220L)
                .start()
        } else {
            chevron.rotation = targetRotation
        }
    }
}

fun View.setSafeClickListener(
    @DrawableRes rippleRes: Int? = null,
    debounceMs: Long = 500L,
    onClick: (View) -> Unit
) {
    rippleRes?.let {
        background = ContextCompat.getDrawable(context, it)
    }

    var lastClickAt = 0L

    setOnClickListener { view ->
        val now = SystemClock.elapsedRealtime()
        if (now - lastClickAt < debounceMs) return@setOnClickListener

        lastClickAt = now
        onClick(view)
    }
}

private const val DEFAULT_ANIM_MS = 220L

fun View.showScaled(
    durationMs: Long = DEFAULT_ANIM_MS,
    onEnd: (() -> Unit)? = null
) {
    animate().cancel()

    if (isVisible && alpha == 1f && scaleX == 1f) {
        onEnd?.invoke()
        return
    }

    if (visibility != View.VISIBLE) {
        alpha = 0f
        scaleX = 0f
        scaleY = 0f
        visibility = View.VISIBLE
    }

    animate()
        .alpha(1f)
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(durationMs)
        .setInterpolator(DecelerateInterpolator())
        .withLayer()
        .withEndAction { onEnd?.invoke() }
        .start()
}

fun View.hideScaled(
    gone: Boolean = true,
    durationMs: Long = DEFAULT_ANIM_MS,
    onEnd: (() -> Unit)? = null
) {
    animate().cancel()

    if (visibility != View.VISIBLE) {
        onEnd?.invoke()
        return
    }

    animate()
        .alpha(0f)
        .scaleX(0f)
        .scaleY(0f)
        .setDuration(durationMs)
        .setInterpolator(AccelerateInterpolator())
        .withLayer()
        .withEndAction {
            visibility = if (gone) View.GONE else View.INVISIBLE
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            onEnd?.invoke()
        }
        .start()
}

fun View.popVisible(visible: Boolean, gone: Boolean = true) {
    if (visible) showScaled() else hideScaled(gone)
}

fun View.fadeVisible(
    visible: Boolean,
    gone: Boolean = true,
    durationMs: Long = DEFAULT_ANIM_MS
) {
    animate().cancel()
    scaleX = 1f
    scaleY = 1f

    if (visible) {
        if (isVisible && alpha == 1f) return
        if (!isVisible) {
            alpha = 0f
            visibility = View.VISIBLE
        }
        animate()
            .alpha(1f)
            .setDuration(durationMs)
            .setInterpolator(DecelerateInterpolator())
            .start()
        return
    }

    if (!isVisible) return
    animate()
        .alpha(0f)
        .setDuration(durationMs)
        .setInterpolator(AccelerateInterpolator())
        .withEndAction {
            visibility = if (gone) View.GONE else View.INVISIBLE
            alpha = 1f
        }
        .start()
}

fun View.areUiAnimatorsEnabled(): Boolean {
    val durationScale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
    return durationScale > 0f
}

fun View.prepareDialogCardEnter() {
    animate().cancel()
    alpha = 0f
    scaleX = DIALOG_CARD_SCALE
    scaleY = DIALOG_CARD_SCALE
}

fun View.showDialogCard(
    durationMs: Long = DEFAULT_ANIM_MS,
    onEnd: (() -> Unit)? = null
) {
    animate().cancel()
    if (!areUiAnimatorsEnabled()) {
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        onEnd?.invoke()
        return
    }
    animate()
        .alpha(1f)
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(durationMs)
        .setInterpolator(DecelerateInterpolator())
        .withLayer()
        .withEndAction { onEnd?.invoke() }
        .start()
}

fun View.hideDialogCard(
    durationMs: Long = DEFAULT_ANIM_MS,
    onEnd: (() -> Unit)? = null
) {
    animate().cancel()
    if (!areUiAnimatorsEnabled()) {
        onEnd?.invoke()
        return
    }
    animate()
        .alpha(0f)
        .scaleX(DIALOG_CARD_SCALE)
        .scaleY(DIALOG_CARD_SCALE)
        .setDuration(durationMs)
        .setInterpolator(AccelerateInterpolator())
        .withLayer()
        .withEndAction { onEnd?.invoke() }
        .start()
}

fun View.prepareTopBannerEnter() {
    animate().cancel()
    alpha = 0f
    translationY = -height.toFloat().coerceAtLeast(1f)
}

fun View.showTopBanner(
    durationMs: Long = BANNER_ANIM_MS,
    onEnd: (() -> Unit)? = null
) {
    animate().cancel()
    if (!areUiAnimatorsEnabled()) {
        alpha = 1f
        translationY = 0f
        onEnd?.invoke()
        return
    }
    if (height == 0) {
        post { showTopBanner(durationMs, onEnd) }
        return
    }
    if (translationY == 0f && alpha == 0f) {
        translationY = -height.toFloat()
    }
    animate()
        .alpha(1f)
        .translationY(0f)
        .setDuration(durationMs)
        .setInterpolator(DecelerateInterpolator())
        .withLayer()
        .withEndAction { onEnd?.invoke() }
        .start()
}

fun View.hideTopBanner(
    durationMs: Long = BANNER_ANIM_MS,
    onEnd: (() -> Unit)? = null
) {
    animate().cancel()
    if (!areUiAnimatorsEnabled() || height == 0) {
        onEnd?.invoke()
        return
    }
    animate()
        .alpha(0f)
        .translationY(-height.toFloat())
        .setDuration(durationMs)
        .setInterpolator(AccelerateInterpolator())
        .withLayer()
        .withEndAction { onEnd?.invoke() }
        .start()
}

private const val DIALOG_CARD_SCALE = 0.94f
private const val BANNER_ANIM_MS = 240L