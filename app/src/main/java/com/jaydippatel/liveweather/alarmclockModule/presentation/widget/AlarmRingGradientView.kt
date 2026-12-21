package com.jaydippatel.liveweather.alarmclockModule.presentation.widget

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R

class AlarmRingGradientView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val evaluator = ArgbEvaluator()
    private val palettes: Array<Palette>
    private var animator: ValueAnimator? = null
    private var paletteIndex = 0
    private var topColor: Int
    private var bottomColor: Int
    private var accentColor: Int

    var onAccentChanged: ((Int) -> Unit)? = null

    init {
        palettes = arrayOf(
            Palette(
                ContextCompat.getColor(context, R.color.alarm_ring_1_top),
                ContextCompat.getColor(context, R.color.alarm_ring_1_bottom),
                ContextCompat.getColor(context, R.color.alarm_ring_1_accent)
            ),
            Palette(
                ContextCompat.getColor(context, R.color.alarm_ring_2_top),
                ContextCompat.getColor(context, R.color.alarm_ring_2_bottom),
                ContextCompat.getColor(context, R.color.alarm_ring_2_accent)
            ),
            Palette(
                ContextCompat.getColor(context, R.color.alarm_ring_3_top),
                ContextCompat.getColor(context, R.color.alarm_ring_3_bottom),
                ContextCompat.getColor(context, R.color.alarm_ring_3_accent)
            )
        )
        val first = palettes[0]
        topColor = first.top
        bottomColor = first.bottom
        accentColor = first.accent
    }

    fun startCycle() {
        if (animator?.isRunning == true) return
        animateToNext()
    }

    fun stopCycle() {
        animator?.cancel()
        animator = null
    }

    override fun onDetachedFromWindow() {
        stopCycle()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateShader()
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }

    private fun animateToNext() {
        val from = palettes[paletteIndex]
        val to = palettes[(paletteIndex + 1) % palettes.size]
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TRANSITION_MS
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedValue as Float
                topColor = evaluator.evaluate(fraction, from.top, to.top) as Int
                bottomColor = evaluator.evaluate(fraction, from.bottom, to.bottom) as Int
                accentColor = evaluator.evaluate(fraction, from.accent, to.accent) as Int
                updateShader()
                onAccentChanged?.invoke(accentColor)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (animator == null) return
                    paletteIndex = (paletteIndex + 1) % palettes.size
                    animateToNext()
                }
            })
            start()
        }
    }

    private fun updateShader() {
        if (width == 0 || height == 0) return
        paint.shader = LinearGradient(
            0f,
            0f,
            0f,
            height.toFloat(),
            topColor,
            bottomColor,
            Shader.TileMode.CLAMP
        )
    }

    private data class Palette(
        val top: Int,
        val bottom: Int,
        val accent: Int
    )

    private companion object {
        const val TRANSITION_MS = 4500L
    }
}
