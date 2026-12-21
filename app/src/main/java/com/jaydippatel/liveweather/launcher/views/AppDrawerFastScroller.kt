package com.jaydippatel.liveweather.launcher.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.launcher.model.AppItem

/**
 * Right-edge A-Z fast-scroll rail with a floating letter bubble for the App Drawer.
 */
class AppDrawerFastScroller @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var letters: List<String> = emptyList()
    private var sectionPositions: Map<String, Int> = emptyMap()
    private var appLabels: List<String> = emptyList()

    var onScrubLetterChanged: ((String?) -> Unit)? = null

    private var recyclerView: RecyclerView? = null
    private var activeIndex: Int = -1
    private var isScrubbing: Boolean = false
    private var touchY: Float = 0f

    private val isRtl: Boolean
        get() = layoutDirection == View.LAYOUT_DIRECTION_RTL

    private val interTypeface =
        ResourcesCompat.getFont(context, R.font.inter)
    private val primaryBlue =
        ContextCompat.getColor(context, R.color.primaryBlue)

    private val railWidthPx = resources.getDimension(R.dimen._22sdp)
    private val railPaddingVertical = resources.getDimension(R.dimen._8sdp)
    private val maxSlotHeightPx = resources.getDimension(R.dimen._22sdp)
    private val bubbleSizePx = resources.getDimension(R.dimen._46sdp)
    private val bubbleGapPx = resources.getDimension(R.dimen._14sdp)

    private val railBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x441E2532
        style = Paint.Style.FILL
    }

    private val letterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF94A3B8.toInt()
        textAlign = Paint.Align.CENTER
        textSize = resources.getDimension(R.dimen._10ssp)
        typeface = interTypeface
    }

    private val activeLetterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = resources.getDimension(R.dimen._11ssp)
        typeface = interTypeface
        isFakeBoldText = true
    }

    private val activeDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryBlue
        style = Paint.Style.FILL
    }

    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryBlue
        style = Paint.Style.FILL
    }

    private val bubbleTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = resources.getDimension(R.dimen._20ssp)
        typeface = interTypeface
        isFakeBoldText = true
    }

    private val railRect = RectF()
    private val bubbleRect = RectF()

    private val scrollListener = object : RecyclerView.OnScrollListener() {
        override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
            if (isScrubbing || appLabels.isEmpty()) return

            val lm = rv.layoutManager as? GridLayoutManager ?: return
            val firstPos = lm.findFirstVisibleItemPosition()
            if (firstPos in appLabels.indices) {
                val key = keyForLabel(appLabels[firstPos])
                val idx = letters.indexOf(key)
                if (idx != activeIndex) {
                    activeIndex = idx
                    invalidate()
                }
            }
        }
    }

    fun attachTo(rv: RecyclerView) {
        recyclerView?.removeOnScrollListener(scrollListener)
        recyclerView = rv
        rv.addOnScrollListener(scrollListener)
    }

    fun submitApps(apps: List<AppItem>, visible: Boolean) {
        appLabels = apps.map { it.label }

        val unsortedMap = HashMap<String, Int>()
        apps.forEachIndexed { index, app ->
            val key = keyForLabel(app.label)
            if (!unsortedMap.containsKey(key)) {
                unsortedMap[key] = index
            }
        }

        val orderedMap = LinkedHashMap<String, Int>()
        unsortedMap["#"]?.let { orderedMap["#"] = it }
        ('A'..'Z').forEach { ch ->
            val key = ch.toString()
            unsortedMap[key]?.let { orderedMap[key] = it }
        }

        sectionPositions = orderedMap
        letters = orderedMap.keys.toList()

        isVisible = visible && apps.isNotEmpty() && letters.isNotEmpty()

        if (!isVisible) {
            if (isScrubbing) {
                isScrubbing = false
                onScrubLetterChanged?.invoke(null)
            }
            activeIndex = -1
        } else {
            activeIndex = if (activeIndex in letters.indices) {
                activeIndex
            } else {
                -1
            }
        }

        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredWidth = (
                railWidthPx + bubbleSizePx + bubbleGapPx +
                        resources.getDimension(R.dimen._8sdp)
                ).toInt()

        val width = resolveSize(desiredWidth, widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)

        setMeasuredDimension(width, height)
    }

    private fun railGeometry(): Triple<Float, Float, Float> {
        if (letters.isEmpty()) {
            return Triple(0f, 0f, 0f)
        }

        val availableTop = railPaddingVertical
        val availableBottom = (height - railPaddingVertical)
            .coerceAtLeast(availableTop + 1f)

        val availableHeight = availableBottom - availableTop
        val slotHeight = (availableHeight / letters.size)
            .coerceAtMost(maxSlotHeightPx)

        val totalHeight = slotHeight * letters.size
        val railTop = availableTop + (availableHeight - totalHeight) / 2f
        val railBottom = railTop + totalHeight

        return Triple(railTop, railBottom, slotHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (letters.isEmpty() || height <= 0) return

        val edgePadding = resources.getDimension(R.dimen._4sdp)

        val railLeft = if (isRtl) {
            edgePadding
        } else {
            width - railWidthPx - edgePadding
        }
        val railRight = railLeft + railWidthPx

        val (contentTop, contentBottom, slotHeight) = railGeometry()

        if (isScrubbing) {
            railRect.set(
                railLeft,
                contentTop - 4f,
                railRight,
                contentBottom + 4f
            )
            canvas.drawRoundRect(
                railRect,
                railWidthPx / 2f,
                railWidthPx / 2f,
                railBgPaint
            )
        }

        val centerX = (railLeft + railRight) / 2f
        val textMetrics = letterPaint.fontMetrics
        val baselineOffset = -(textMetrics.ascent + textMetrics.descent) / 2f

        letters.forEachIndexed { index, letter ->
            val centerY = contentTop + slotHeight * (index + 0.5f)
            val isActive = index == activeIndex

            if (isActive && isScrubbing) {
                val radius = (minOf(railWidthPx, slotHeight) * 0.45f)
                    .coerceAtLeast(10f)

                canvas.drawCircle(centerX, centerY, radius, activeDotPaint)
                canvas.drawText(
                    letter,
                    centerX,
                    centerY + baselineOffset,
                    activeLetterPaint
                )
            } else {
                letterPaint.color =
                    if (isActive) primaryBlue else 0xFFCBD5E1.toInt()
                letterPaint.alpha = if (isActive) 255 else 210

                canvas.drawText(
                    letter,
                    centerX,
                    centerY + baselineOffset,
                    letterPaint
                )
            }
        }

        if (isScrubbing && activeIndex in letters.indices) {
            val clampedCenterY = touchY.coerceIn(
                contentTop + bubbleSizePx / 2f,
                (contentBottom - bubbleSizePx / 2f)
                    .coerceAtLeast(contentTop + bubbleSizePx / 2f)
            )

            val bubbleCenterX = if (isRtl) {
                railRight + bubbleGapPx + bubbleSizePx / 2f
            } else {
                railLeft - bubbleGapPx - bubbleSizePx / 2f
            }

            bubbleRect.set(
                bubbleCenterX - bubbleSizePx / 2f,
                clampedCenterY - bubbleSizePx / 2f,
                bubbleCenterX + bubbleSizePx / 2f,
                clampedCenterY + bubbleSizePx / 2f
            )

            canvas.drawRoundRect(
                bubbleRect,
                bubbleSizePx / 2f,
                bubbleSizePx / 2f,
                bubblePaint
            )

            val bMetrics = bubbleTextPaint.fontMetrics
            val bOffset = -(bMetrics.ascent + bMetrics.descent) / 2f

            canvas.drawText(
                letters[activeIndex],
                bubbleRect.centerX(),
                bubbleRect.centerY() + bOffset,
                bubbleTextPaint
            )
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val touchPadding = resources.getDimension(R.dimen._14sdp)

        val railTouchStart = if (isRtl) {
            0f
        } else {
            width - railWidthPx - touchPadding
        }

        val railTouchEnd = if (isRtl) {
            railWidthPx + touchPadding
        } else {
            width.toFloat()
        }

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (event.x < railTouchStart || event.x > railTouchEnd) {
                    return false
                }

                parent?.requestDisallowInterceptTouchEvent(true)
                isScrubbing = true
                handleTouch(event.y)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isScrubbing) return false
                handleTouch(event.y)
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                if (!isScrubbing) return false

                isScrubbing = false
                onScrubLetterChanged?.invoke(null)
                parent?.requestDisallowInterceptTouchEvent(false)
                invalidate()
                return true
            }
        }

        return super.onTouchEvent(event)
    }

    private fun handleTouch(y: Float) {
        if (letters.isEmpty()) return

        touchY = y
        val (contentTop, contentBottom, _) = railGeometry()

        val fraction = ((y - contentTop) /
                (contentBottom - contentTop).coerceAtLeast(1f))
            .coerceIn(0f, 0.9999f)

        val touchedIndex = (fraction * letters.size)
            .toInt()
            .coerceIn(0, letters.lastIndex)

        val touchedLetter = letters[touchedIndex]
        val targetPos = sectionPositions[touchedLetter]

        if (touchedIndex != activeIndex) {
            activeIndex = touchedIndex
            runCatching {
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }

        if (isScrubbing) {
            onScrubLetterChanged?.invoke(touchedLetter)
        }

        if (targetPos != null) {
            val lm = recyclerView?.layoutManager as? GridLayoutManager
            lm?.scrollToPositionWithOffset(targetPos, 0)
        }

        invalidate()
    }

    private fun keyForLabel(label: String): String {
        val first = label.trimStart().firstOrNull()?.uppercaseChar() ?: return "#"
        return if (first in 'A'..'Z') first.toString() else "#"
    }

    override fun onDetachedFromWindow() {
        recyclerView?.removeOnScrollListener(scrollListener)
        recyclerView = null
        super.onDetachedFromWindow()
    }
}