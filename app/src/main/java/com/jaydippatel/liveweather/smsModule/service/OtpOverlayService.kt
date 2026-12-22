package com.jaydippatel.liveweather.smsModule.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.jaydippatel.common.extension.hideTopBanner
import com.jaydippatel.common.extension.showTopBanner
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.LayoutSmsOtpOverlayBinding

class OtpOverlayService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var latestStartId: Int = 0
    private var isDismissing = false

    private val dismissRunnable = Runnable { dismissOverlay() }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        latestStartId = startId
        val code = intent?.getStringExtra(EXTRA_OTP_CODE).orEmpty()
        startAsForeground(code)
        if (code.isBlank()) {
            stopSelf(startId)
            return START_NOT_STICKY
        }
        isDismissing = false
        showOverlay(code)
        handler.removeCallbacks(dismissRunnable)
        handler.postDelayed(dismissRunnable, DISMISS_AFTER_MS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(dismissRunnable)
        overlayView?.animate()?.cancel()
        removeOverlay()
        super.onDestroy()
    }

    private fun showOverlay(code: String) {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf(latestStartId)
            return
        }
        overlayView?.animate()?.cancel()
        removeOverlay()
        val wm = getSystemService(WINDOW_SERVICE) as? WindowManager ?: run {
            stopSelf(latestStartId)
            return
        }
        windowManager = wm
        val view = buildOverlay(code)
        try {
            view.alpha = 0f
            wm.addView(view, overlayLayoutParams())
            overlayView = view
            view.post { view.showTopBanner() }
        } catch (security: SecurityException) {
            overlayView = null
            stopSelf(latestStartId)
        }
    }

    private fun buildOverlay(code: String): View {
        val binding = LayoutSmsOtpOverlayBinding.inflate(LayoutInflater.from(this))
        val formattedOtp = code.toCharArray().joinToString(" ")
        val copyAndDismiss = View.OnClickListener {
            copyCode(code)
            dismissOverlay()
        }
        with(binding) {
            tvOverlayOtp.text = formattedOtp
            btnOverlayClose.setOnClickListener { dismissOverlay() }
            btnOverlayCopyIcon.setOnClickListener(copyAndDismiss)
            btnOverlayCopy.setOnClickListener(copyAndDismiss)
        }
        return binding.root
    }

    private fun dismissOverlay() {
        if (isDismissing) return
        isDismissing = true
        handler.removeCallbacks(dismissRunnable)
        val view = overlayView
        if (view == null) {
            stopSelf(latestStartId)
            return
        }
        view.hideTopBanner {
            if (overlayView === view) {
                removeOverlay()
                stopSelf(latestStartId)
            }
        }
    }

    private fun overlayLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(48)
        }
    }

    private fun copyCode(code: String) {
        val clipboard = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("OTP Code", code))
        Toast.makeText(
            this,
            getString(R.string.sms_otp_copied_fmt, code),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun removeOverlay() {
        val view = overlayView ?: return
        runCatching { windowManager?.removeView(view) }
        overlayView = null
    }

    private fun startAsForeground(code: String) {
        val notification = buildNotification(code)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun buildNotification(code: String): Notification {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.sms_otp_overlay_channel),
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }
        val text = code.ifBlank { getString(R.string.sms_otp_overlay_notification) }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tool_msg)
            .setContentTitle(getString(R.string.sms_otp_overlay_title))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_OTP_CODE = "extra_otp_code"
        private const val CHANNEL_ID = "sms_otp_overlay_channel"
        private const val NOTIFICATION_ID = 42_001
        private const val DISMISS_AFTER_MS = 30_000L

        fun start(context: Context, otpCode: String) {
            val intent = Intent(context, OtpOverlayService::class.java).apply {
                putExtra(EXTRA_OTP_CODE, otpCode)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
