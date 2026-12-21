package com.jaydippatel.liveweather.launcher.util

import android.app.Activity
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.core.content.ContextCompat

/**
 * Applies the device wallpaper to the launcher window and keeps it in sync
 * when the user changes the wallpaper while the launcher is running.
 *
 * Uses [WallpaperManager.FLAG_SHOW_WALLPAPER] on the window so the system
 * wallpaper shows through transparent areas of the launcher UI.
 *
 * Memory note: [loadStaticWallpaper] uses peekDrawable/fastDrawable instead of
 * getDrawable to avoid decoding a full-resolution bitmap that could cause OOM.
 */
class LauncherWallpaperHelper(private val activity: Activity) {

    private val wallpaperManager = WallpaperManager.getInstance(activity)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var wallpaperChangedReceiver: BroadcastReceiver? = null
    private var colorsListener: WallpaperManager.OnColorsChangedListener? = null
    private var lastWallpaperId: Int = Int.MIN_VALUE

    fun apply(force: Boolean = false) {
        if (activity.isFinishing || activity.isDestroyed) return
        ensureShowWallpaperFlag()
        val wallpaperId = currentWallpaperId()
        val windowCovered = isWindowCoveredBySolidColor()
        if (!force && !windowCovered && wallpaperId == lastWallpaperId && lastWallpaperId != Int.MIN_VALUE) {
            return
        }
        lastWallpaperId = wallpaperId
        applyWallpaperToWindow()
    }

    fun start() {
        apply()
        registerListeners()
    }

    fun stop() {
        unregisterListeners()
    }

    private fun currentWallpaperId(): Int {
        return try {
            wallpaperManager.getWallpaperId(WallpaperManager.FLAG_SYSTEM)
        } catch (_: Exception) {
            -1
        }
    }

    private fun isWindowCoveredBySolidColor(): Boolean {
        val background = activity.window.decorView.background
        return background is ColorDrawable && background.color != Color.TRANSPARENT
    }

    private fun ensureShowWallpaperFlag() {
        activity.window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER)
    }

    private fun applyWallpaperToWindow() {
        val window = activity.window
        ensureShowWallpaperFlag()
        try {
            if (wallpaperManager.wallpaperInfo != null) {
                // Live wallpaper — let it draw through the transparent window
                window.setBackgroundDrawable(TRANSPARENT)
                return
            }
            val drawable = loadStaticWallpaper()
            window.setBackgroundDrawable(drawable ?: TRANSPARENT)
        } catch (_: OutOfMemoryError) {
            window.setBackgroundDrawable(TRANSPARENT)
        } catch (_: Exception) {
            window.setBackgroundDrawable(TRANSPARENT)
        }
    }

    private fun loadStaticWallpaper(): Drawable? {
        try {
            wallpaperManager.fastDrawable?.let { return it }
        } catch (_: SecurityException) {
        } catch (_: OutOfMemoryError) {
        } catch (_: Exception) {
        }
        try {
            wallpaperManager.peekDrawable()?.let { return it }
        } catch (_: SecurityException) {
        } catch (_: OutOfMemoryError) {
        } catch (_: Exception) {
        }
        return null
    }

    private fun registerListeners() {
        if (wallpaperChangedReceiver == null) {
            wallpaperChangedReceiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    if (intent?.action == Intent.ACTION_WALLPAPER_CHANGED) {
                        lastWallpaperId = Int.MIN_VALUE
                        apply(force = true)
                    }
                }
            }
            ContextCompat.registerReceiver(
                activity,
                wallpaperChangedReceiver,
                IntentFilter(Intent.ACTION_WALLPAPER_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && colorsListener == null) {
            colorsListener = WallpaperManager.OnColorsChangedListener { _, _ ->
                lastWallpaperId = Int.MIN_VALUE
                apply(force = true)
            }
            try {
                wallpaperManager.addOnColorsChangedListener(colorsListener!!, mainHandler)
            } catch (_: Exception) {
                colorsListener = null
            }
        }
    }

    private fun unregisterListeners() {
        wallpaperChangedReceiver?.let { receiver ->
            try { activity.unregisterReceiver(receiver) } catch (_: Exception) { }
        }
        wallpaperChangedReceiver = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            colorsListener?.let { listener ->
                try { wallpaperManager.removeOnColorsChangedListener(listener) } catch (_: Exception) { }
            }
        }
        colorsListener = null
    }

    companion object {
        private val TRANSPARENT = ColorDrawable(Color.TRANSPARENT)
    }
}
