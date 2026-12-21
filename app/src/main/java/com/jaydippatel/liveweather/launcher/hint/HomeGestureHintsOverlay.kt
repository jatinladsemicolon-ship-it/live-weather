package com.jaydippatel.liveweather.launcher.hint

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import androidx.core.view.isVisible
import com.airbnb.lottie.LottieAnimationView
import com.airbnb.lottie.LottieDrawable
import com.jaydippatel.liveweather.R

/**
 * Full-screen overlay that renders the first-launch gesture tutorial.
 *
 * Layout: overlay_home_gesture_hints.xml (included in activity_launcher.xml)
 *
 * Touch handling: only the Skip and Next buttons consume touches; everything
 * else falls through so the user can still interact with the launcher beneath.
 *
 * Animation: each step uses a Lottie JSON (swipe_right / swipe_left / swipe_up)
 * that loops indefinitely until the step is completed or skipped.
 */
class HomeGestureHintsOverlay @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    interface Callbacks {
        fun onSkipClicked()
        fun onNextClicked()
    }

    var callbacks: Callbacks? = null

    private val skip: TextView?       get() = findViewById(R.id.hint_skip)
    private val next: TextView?       get() = findViewById(R.id.hint_next)
    private val title: TextView?      get() = findViewById(R.id.hint_title)
    private val subtitle: TextView?   get() = findViewById(R.id.hint_subtitle)
    private val glyph: LottieAnimationView? get() = findViewById(R.id.hint_glyph)
    private val glyphWrap: View?      get() = findViewById(R.id.hint_glyph_wrap)
    private val content: View?        get() = findViewById(R.id.hint_content)
    private val dots = listOf<() -> View?>(
        { findViewById(R.id.hint_dot_0) },
        { findViewById(R.id.hint_dot_1) },
        { findViewById(R.id.hint_dot_2) },
    )

    override fun onFinishInflate() {
        super.onFinishInflate()
        skip?.setOnClickListener { callbacks?.onSkipClicked() }
        next?.setOnClickListener { callbacks?.onNextClicked() }
    }

    // Only the two control buttons consume touches; everything else falls through.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (!isVisible) return false
        if (isTouchOnControl(ev, skip) || isTouchOnControl(ev, next)) {
            return super.dispatchTouchEvent(ev)
        }
        return false
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = false
    override fun onTouchEvent(event: MotionEvent): Boolean = false

    private fun isTouchOnControl(ev: MotionEvent, view: View?): Boolean {
        if (view == null || !view.isVisible) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val x = ev.rawX.toInt(); val y = ev.rawY.toInt()
        return x in (loc[0] - pad)..(loc[0] + view.width + pad) &&
               y in (loc[1] - pad)..(loc[1] + view.height + pad)
    }

    // ── Public display API ─────────────────────────────────────────────────────

    fun showStep(step: HomeGestureHintStep, animateIn: Boolean) {
        bindStep(step)
        skip?.isVisible = true
        next?.isVisible = true
        isVisible = true
        bringToFront()
        elevation = 32f * resources.displayMetrics.density
        HomeGestureHintsRegistry.isActive = true
        if (animateIn) {
            alpha = 0f
            content?.alpha = 0f
            content?.translationY = 12f * resources.displayMetrics.density
            animate().alpha(1f).setDuration(220L).start()
            content?.animate()
                ?.alpha(1f)?.translationY(0f)
                ?.setDuration(280L)?.setInterpolator(DecelerateInterpolator())
                ?.start()
        } else {
            alpha = 1f
            content?.alpha = 1f
            content?.translationY = 0f
        }
        playGlyphLottie(step)
    }

    fun hide(animate: Boolean, onEnd: (() -> Unit)? = null) {
        stopGlyphLottie()
        if (!isVisible) { onEnd?.invoke(); return }
        if (!animate) {
            isVisible = false
            alpha = 1f; content?.alpha = 1f; content?.translationY = 0f
            onEnd?.invoke(); return
        }
        animate().alpha(0f).setDuration(180L).withEndAction {
            isVisible = false
            alpha = 1f; content?.alpha = 1f; content?.translationY = 0f
            onEnd?.invoke()
        }.start()
    }

    // ── Private helpers ────────────────────────────────────────────────────────

    private fun bindStep(step: HomeGestureHintStep) {
        when (step) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER -> {
                title?.setText(R.string.home_gesture_hint_right_title)
                subtitle?.setText(R.string.home_gesture_hint_right_subtitle)
                next?.setText(R.string.home_gesture_hint_next)
            }
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY -> {
                title?.setText(R.string.home_gesture_hint_left_title)
                subtitle?.setText(R.string.home_gesture_hint_left_subtitle)
                next?.setText(R.string.home_gesture_hint_next)
            }
            HomeGestureHintStep.SWIPE_UP_DRAWER -> {
                title?.setText(R.string.home_gesture_hint_up_title)
                subtitle?.setText(R.string.home_gesture_hint_up_subtitle)
                next?.setText(R.string.home_gesture_hint_done)
            }
        }
        updateDots(step.index)
    }

    private fun updateDots(activeIndex: Int) {
        dots.forEachIndexed { index, finder ->
            val dot = finder() ?: return@forEachIndexed
            dot.setBackgroundResource(
                if (index == activeIndex) R.drawable.bg_hint_dot_active_light
                else R.drawable.bg_hint_dot_inactive_light
            )
        }
    }

    private fun playGlyphLottie(step: HomeGestureHintStep) {
        val lottie = glyph ?: return
        val rawRes = when (step) {
            HomeGestureHintStep.SWIPE_RIGHT_WEATHER -> R.raw.swipe_right
            HomeGestureHintStep.SWIPE_LEFT_LIBRARY  -> R.raw.swipe_left
            HomeGestureHintStep.SWIPE_UP_DRAWER     -> R.raw.swipe_up
        }
        glyphWrap?.apply { translationX=0f; translationY=0f; alpha=1f; scaleX=1f; scaleY=1f }
        lottie.setIgnoreDisabledSystemAnimations(true)
        lottie.repeatCount = LottieDrawable.INFINITE
        lottie.repeatMode  = LottieDrawable.RESTART
        lottie.setAnimation(rawRes)
        lottie.progress = 0f
        lottie.playAnimation()
    }

    private fun stopGlyphLottie() {
        glyph?.cancelAnimation()
        glyphWrap?.apply { translationX=0f; translationY=0f; alpha=1f; scaleX=1f; scaleY=1f }
    }

    override fun onDetachedFromWindow() {
        stopGlyphLottie()
        super.onDetachedFromWindow()
    }
}
