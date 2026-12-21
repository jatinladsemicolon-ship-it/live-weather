package com.jaydippatel.liveweather.launcher.util

import android.content.Context
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.InsetDrawable
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import androidx.annotation.ColorInt
import androidx.annotation.DrawableRes
import androidx.core.content.ContextCompat

object DeviceIconShape {

    @Volatile
    private var cachedMask: Path? = null

    fun wrap(drawable: Drawable): Drawable {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return drawable
        if (drawable is AdaptiveIconDrawable) return drawable
        return AdaptiveIconDrawable(drawable.mutate(), ColorDrawable(Color.TRANSPARENT))
    }

    /**
     * Wraps a vector/bitmap [drawableRes] on a solid [backgroundColor] into an
     * [AdaptiveIconDrawable] with standard 18% adaptive safe-zone inset so it matches
     * system app icons in size and device mask shape.
     */
    fun createAdaptiveIcon(
        context: Context,
        @DrawableRes drawableRes: Int,
        @ColorInt backgroundColor: Int,
        insetFraction: Float = 0.18f
    ): Drawable {
        val artwork = ContextCompat.getDrawable(context, drawableRes)?.mutate()
            ?: return ColorDrawable(backgroundColor)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return artwork
        val inset = InsetDrawable(artwork, insetFraction)
        return AdaptiveIconDrawable(ColorDrawable(backgroundColor), inset)
    }

    fun clip(view: ImageView) {
        view.scaleType = ImageView.ScaleType.CENTER_CROP
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(view: View, outline: Outline) {
                if (view.width <= 0 || view.height <= 0) return
                val mask = scaledMask(view.width, view.height)
                if (mask != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        outline.setPath(mask)
                        return
                    }
                    try {
                        @Suppress("DEPRECATION")
                        outline.setConvexPath(mask)
                        return
                    } catch (_: Exception) {
                    }
                }
                val radius = if (isCircularMask()) {
                    view.width / 2f
                } else {
                    view.width * 0.22f
                }
                outline.setRoundRect(0, 0, view.width, view.height, radius)
            }
        }
        view.clipToOutline = true
        if (view.isLaidOut) {
            view.invalidateOutline()
        } else {
            view.post { view.invalidateOutline() }
        }
    }

    private fun systemMask(): Path? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        cachedMask?.let { return it }
        val source = AdaptiveIconDrawable(
            ColorDrawable(Color.WHITE),
            ColorDrawable(Color.WHITE)
        ).iconMask ?: return null
        cachedMask = Path(source)
        return cachedMask
    }

    private fun scaledMask(width: Int, height: Int): Path? {
        val source = systemMask() ?: return null
        val bounds = RectF()
        source.computeBounds(bounds, true)
        if (bounds.width() < 1f || bounds.height() < 1f) return null
        val scaled = Path(source)
        val matrix = Matrix()
        matrix.setRectToRect(
            bounds,
            RectF(0f, 0f, width.toFloat(), height.toFloat()),
            Matrix.ScaleToFit.FILL
        )
        scaled.transform(matrix)
        return scaled
    }

    private fun isCircularMask(): Boolean {
        val source = systemMask() ?: return false
        val bounds = RectF()
        source.computeBounds(bounds, true)
        if (bounds.width() < 1f || bounds.height() < 1f) return false
        val oval = Path()
        oval.addOval(bounds, Path.Direction.CW)
        val result = Path()
        return result.op(source, oval, Path.Op.XOR).let {
            val xorBounds = RectF()
            result.computeBounds(xorBounds, true)
            xorBounds.width() < bounds.width() * 0.04f && xorBounds.height() < bounds.height() * 0.04f
        }
    }
}
