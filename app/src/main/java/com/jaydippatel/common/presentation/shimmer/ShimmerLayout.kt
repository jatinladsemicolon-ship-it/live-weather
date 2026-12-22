package com.jaydippatel.common.presentation.shimmer

import android.content.Context
import android.os.Build
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import androidx.core.content.withStyledAttributes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.findViewTreeLifecycleOwner
import com.facebook.shimmer.Shimmer
import com.facebook.shimmer.ShimmerFrameLayout
import com.jaydippatel.liveweather.R

open class ShimmerLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : ShimmerFrameLayout(context, attrs, defStyleAttr) {

    private var baseColor: Int = 0
    private var highlightColor: Int = 0
    private var durationMs: Long = 0L
    private var angleDegrees: Float = 0f
    private var autoStart: Boolean = true
    private var shimmerRequested: Boolean = false
    private var lifecycleObserver: LifecycleEventObserver? = null

    init {
        readAttributes(attrs, defStyleAttr)
        applyShimmerConfig()
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = context.getString(R.string.shimmer_loading)
    }

    override fun onFinishInflate() {
        super.onFinishInflate()
        hideSkeletonChildren(this)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        bindLifecycle()
        if (autoStart) {
            startShimmer()
        } else {
            updateRunning()
        }
    }

    override fun onDetachedFromWindow() {
        unbindLifecycle()
        super.stopShimmer()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        updateRunning()
    }

    override fun onRtlPropertiesChanged(layoutDirection: Int) {
        super.onRtlPropertiesChanged(layoutDirection)
        applyShimmerConfig()
        updateRunning()
    }

    override fun startShimmer() {
        shimmerRequested = true
        updateRunning()
    }

    override fun stopShimmer() {
        shimmerRequested = false
        super.stopShimmer()
    }

    private fun readAttributes(attrs: AttributeSet?, defStyleAttr: Int) {
        val defaultDuration = resources.getInteger(R.integer.shimmer_duration_ms)
        val defaultAngle = resources.getInteger(R.integer.shimmer_angle_degrees)
        baseColor = resolveThemeColor(R.attr.shimmerBaseColor, R.color.shimmer_base)
        highlightColor = resolveThemeColor(R.attr.shimmerHighlightColor, R.color.shimmer_highlight)
        durationMs = defaultDuration.toLong()
        angleDegrees = defaultAngle.toFloat()

        context.withStyledAttributes(attrs, R.styleable.ShimmerLayout, defStyleAttr, 0) {
            baseColor = getColor(R.styleable.ShimmerLayout_shimmerBaseColor, baseColor)
            highlightColor = getColor(R.styleable.ShimmerLayout_shimmerHighlightColor, highlightColor)
            durationMs = getInt(R.styleable.ShimmerLayout_shimmerDuration, defaultDuration).toLong()
            angleDegrees = getInt(R.styleable.ShimmerLayout_shimmerAngle, defaultAngle).toFloat()
            autoStart = getBoolean(R.styleable.ShimmerLayout_shimmerAutoStart, true)
        }
    }

    private fun applyShimmerConfig() {
        val direction = if (layoutDirection == LAYOUT_DIRECTION_RTL) {
            Shimmer.Direction.RIGHT_TO_LEFT
        } else {
            Shimmer.Direction.LEFT_TO_RIGHT
        }
        val shimmer = Shimmer.ColorHighlightBuilder()
            .setBaseColor(baseColor)
            .setHighlightColor(highlightColor)
            .setBaseAlpha(1f)
            .setHighlightAlpha(1f)
            .setDuration(durationMs)
            .setTilt(angleDegrees)
            .setDirection(direction)
            .setClipToChildren(true)
            .setAutoStart(false)
            .setIntensity(0.35f)
            .setDropoff(0.5f)
            .build()
        setShimmer(shimmer)
    }

    private fun resolveThemeColor(attr: Int, fallbackColor: Int): Int {
        val typedValue = TypedValue()
        return if (context.theme.resolveAttribute(attr, typedValue, true)) {
            if (typedValue.resourceId != 0) {
                context.getColor(typedValue.resourceId)
            } else {
                typedValue.data
            }
        } else {
            context.getColor(fallbackColor)
        }
    }

    private fun bindLifecycle() {
        val owner = findViewTreeLifecycleOwner() ?: return
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME ||
                event == Lifecycle.Event.ON_PAUSE ||
                event == Lifecycle.Event.ON_STOP
            ) {
                updateRunning()
            }
        }
        lifecycleObserver = observer
        owner.lifecycle.addObserver(observer)
    }

    private fun unbindLifecycle() {
        val observer = lifecycleObserver ?: return
        findViewTreeLifecycleOwner()?.lifecycle?.removeObserver(observer)
        lifecycleObserver = null
    }

    private fun updateRunning() {
        val shouldRun = shimmerRequested &&
            isAttachedToWindow &&
            isShown &&
            isResumed() &&
            ShimmerMotion.areAnimatorsEnabled(context) &&
            platformAnimatorsEnabled()
        if (shouldRun) {
            showShimmer(true)
            super.startShimmer()
        } else {
            super.stopShimmer()
            if (!ShimmerMotion.areAnimatorsEnabled(context) || !platformAnimatorsEnabled()) {
                hideShimmer()
            }
        }
    }

    private fun isResumed(): Boolean {
        val lifecycle = findViewTreeLifecycleOwner()?.lifecycle ?: return true
        return lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
    }

    protected fun hideSkeletonChildren(root: View) {
        if (root !== this) {
            root.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            root.isFocusable = false
            root.isClickable = false
        }
        if (root is ViewGroup) {
            for (index in 0 until root.childCount) {
                hideSkeletonChildren(root.getChildAt(index))
            }
        }
    }

    private fun platformAnimatorsEnabled(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            android.animation.ValueAnimator.areAnimatorsEnabled()
        } else {
            true
        }
    }
}
