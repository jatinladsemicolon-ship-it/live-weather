package com.jaydippatel.liveweather.contactModule.presentation.incall

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import kotlin.math.max
import kotlin.random.Random

class InCallGradientView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val baseColor: Int = ContextCompat.getColor(context, R.color.sms_screen_bg)
    private val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val evaluator = ArgbEvaluator()
    private val palettes: Array<Palette> = arrayOf(
        Palette(
            primary = ContextCompat.getColor(context, R.color.contact_incall_ring_1_top),
            secondary = ContextCompat.getColor(context, R.color.contact_incall_ring_1_mid)
        ),
        Palette(
            primary = ContextCompat.getColor(context, R.color.contact_incall_ring_2_top),
            secondary = ContextCompat.getColor(context, R.color.contact_incall_ring_2_mid)
        ),
        Palette(
            primary = ContextCompat.getColor(context, R.color.contact_incall_ring_3_top),
            secondary = ContextCompat.getColor(context, R.color.contact_incall_ring_3_mid)
        )
    )

    private var colorAnimator: ValueAnimator? = null
    private var isCycling = false
    private var paletteIndex = 0
    private var primaryColor: Int = palettes[0].primary
    private var secondaryColor: Int = palettes[0].secondary

    // Normalized radial glow centers (0..1) that drift smoothly to new random spots
    private var fromCenterX = 0.25f
    private var fromCenterY = 0.18f
    private var toCenterX = 0.8f
    private var toCenterY = 0.35f
    private var currentCenterX = fromCenterX
    private var currentCenterY = fromCenterY

    init {
        alpha = 0f
    }

    fun startCycle() {
        if (isCycling) return
        isCycling = true
        animate().cancel()
        if (alpha < 1f) {
            animate()
                .alpha(1f)
                .setDuration(FADE_IN_MS)
                .setInterpolator(AccelerateDecelerateInterpolator())
                .start()
        }
        animateToNext()
    }

    fun stopAndFadeOut() {
        if (!isCycling && alpha == 0f) return
        isCycling = false
        animate().cancel()
        if (alpha == 0f) {
            cancelColorAnimator()
            return
        }
        animate()
            .alpha(0f)
            .setDuration(FADE_OUT_MS)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .withEndAction {
                if (!isCycling) {
                    cancelColorAnimator()
                }
            }
            .start()
    }

    fun stopImmediate() {
        isCycling = false
        animate().cancel()
        cancelColorAnimator()
        alpha = 0f
    }

    override fun onDetachedFromWindow() {
        stopImmediate()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateShaders()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        canvas.drawColor(baseColor)
        canvas.drawRect(0f, 0f, w, h, primaryPaint)
        canvas.drawRect(0f, 0f, w, h, secondaryPaint)
    }

    private fun animateToNext() {
        if (!isCycling) return
        val fromPalette = palettes[paletteIndex]
        val nextPaletteIndex = (paletteIndex + 1) % palettes.size
        val toPalette = palettes[nextPaletteIndex]
        val startX = currentCenterX
        val startY = currentCenterY
        val target = pickNextCenter(startX, startY)
        fromCenterX = startX
        fromCenterY = startY
        toCenterX = target.first
        toCenterY = target.second

        colorAnimator?.cancel()
        colorAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = TRANSITION_MS
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { animation ->
                val fraction = animation.animatedValue as Float
                primaryColor = evaluator.evaluate(fraction, fromPalette.primary, toPalette.primary) as Int
                secondaryColor = evaluator.evaluate(fraction, fromPalette.secondary, toPalette.secondary) as Int
                currentCenterX = fromCenterX + (toCenterX - fromCenterX) * fraction
                currentCenterY = fromCenterY + (toCenterY - fromCenterY) * fraction
                updateShaders()
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!isCycling) return
                    paletteIndex = nextPaletteIndex
                    animateToNext()
                }
            })
            start()
        }
    }

    private fun pickNextCenter(currentX: Float, currentY: Float): Pair<Float, Float> {
        var nextX = currentX
        var nextY = currentY
        repeat(6) {
            val candidateX = Random.nextFloat() * 0.88f + 0.06f
            val candidateY = Random.nextFloat() * 0.72f + 0.04f
            val dx = candidateX - currentX
            val dy = candidateY - currentY
            if (dx * dx + dy * dy >= 0.14f) {
                return candidateX to candidateY
            }
            nextX = candidateX
            nextY = candidateY
        }
        return nextX to nextY
    }

    private fun cancelColorAnimator() {
        val current = colorAnimator
        colorAnimator = null
        current?.cancel()
    }

    private fun updateShaders() {
        if (width == 0 || height == 0) return
        val w = width.toFloat()
        val h = height.toFloat()
        val primaryRadius = max(w, h) * 0.9f
        val secondaryRadius = max(w, h) * 0.78f

        primaryPaint.shader = RadialGradient(
            currentCenterX * w,
            currentCenterY * h,
            primaryRadius,
            intArrayOf(primaryColor, secondaryColor, Color.TRANSPARENT),
            floatArrayOf(0f, 0.48f, 1f),
            Shader.TileMode.CLAMP
        )
        secondaryPaint.shader = RadialGradient(
            (1f - currentCenterX) * w,
            (0.9f - currentCenterY * 0.65f) * h,
            secondaryRadius,
            intArrayOf(secondaryColor, Color.TRANSPARENT),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP
        )
    }

    private data class Palette(
        val primary: Int,
        val secondary: Int
    )

    private companion object {
        const val TRANSITION_MS = 2200L
        const val FADE_IN_MS = 400L
        const val FADE_OUT_MS = 600L
    }
}
