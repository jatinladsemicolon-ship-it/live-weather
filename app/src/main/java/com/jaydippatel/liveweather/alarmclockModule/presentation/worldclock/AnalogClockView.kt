package com.jaydippatel.liveweather.alarmclockModule.presentation.worldclock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.jaydippatel.liveweather.R
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class AnalogClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.white)
    }
    private val hourTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.dark)
    }
    private val minuteTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.dark)
    }
    private val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.dark)
        strokeCap = Paint.Cap.SQUARE
    }
    private val minutePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.dark)
        strokeCap = Paint.Cap.SQUARE
    }
    private val secondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ContextCompat.getColor(context, R.color.alarm_primary)
        strokeCap = Paint.Cap.BUTT
    }
    private val secondDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.alarm_primary)
    }
    private val centerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ContextCompat.getColor(context, R.color.dark)
    }

    var timeMillis: Long = System.currentTimeMillis()
        set(value) {
            field = value
            invalidate()
        }

    var timezoneId: String = TimeZone.getDefault().id
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = min(width, height) / 2f * 0.97f

        val handWidth = radius * 0.055f
        hourPaint.strokeWidth = handWidth
        minutePaint.strokeWidth = handWidth
        secondPaint.strokeWidth = radius * 0.026f

        canvas.drawCircle(cx, cy, radius, facePaint)

        val tickOuter = radius * 0.93f
        val hourTickLength = radius * 0.125f
        val hourTickHalfWidth = radius * 0.022f
        val minuteTickLength = radius * 0.06f
        val minuteTickHalfWidth = radius * 0.008f

        for (i in 0 until 60) {
            canvas.save()
            canvas.rotate(i * 6f, cx, cy)
            val isHour = i % 5 == 0
            if (isHour) {
                canvas.drawRect(
                    cx - hourTickHalfWidth,
                    cy - tickOuter,
                    cx + hourTickHalfWidth,
                    cy - tickOuter + hourTickLength,
                    hourTickPaint
                )
            } else {
                canvas.drawRect(
                    cx - minuteTickHalfWidth,
                    cy - tickOuter,
                    cx + minuteTickHalfWidth,
                    cy - tickOuter + minuteTickLength,
                    minuteTickPaint
                )
            }
            canvas.restore()
        }

        val calendar = Calendar.getInstance(TimeZone.getTimeZone(timezoneId)).apply {
            timeInMillis = timeMillis
        }
        val hour = calendar.get(Calendar.HOUR)
        val minute = calendar.get(Calendar.MINUTE)
        val second = calendar.get(Calendar.SECOND)
        val millis = calendar.get(Calendar.MILLISECOND)

        val hourAngle = (hour + minute / 60f) * 30f
        val minuteAngle = (minute + second / 60f) * 6f
        val secondAngle = (second + millis / 1000f) * 6f

        drawHand(canvas, cx, cy, hourAngle, radius * 0.46f, hourPaint)
        drawHand(canvas, cx, cy, minuteAngle, radius * 0.72f, minutePaint)
        canvas.drawCircle(cx, cy, radius * 0.028f, centerPaint)
        drawSecondHand(canvas, cx, cy, secondAngle, radius)
    }

    private fun drawHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        degrees: Float,
        length: Float,
        paint: Paint
    ) {
        val angle = Math.toRadians((degrees - 90).toDouble())
        canvas.drawLine(
            cx,
            cy,
            cx + (length * cos(angle)).toFloat(),
            cy + (length * sin(angle)).toFloat(),
            paint
        )
    }

    private fun drawSecondHand(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        degrees: Float,
        radius: Float
    ) {
        val angle = Math.toRadians((degrees - 90).toDouble())
        val cosA = cos(angle).toFloat()
        val sinA = sin(angle).toFloat()
        val tip = radius * 0.74f
        val dotDistance = radius * 0.52f
        val dotRadius = radius * 0.058f

        canvas.drawLine(
            cx,
            cy,
            cx + tip * cosA,
            cy + tip * sinA,
            secondPaint
        )
        canvas.drawCircle(
            cx + dotDistance * cosA,
            cy + dotDistance * sinA,
            dotRadius,
            secondDotPaint
        )
    }
}
