package com.jaydippatel.liveweather.launcher.util

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.widget.PopupWindow
import android.widget.Toast
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.databinding.PopupAppIconMenuBinding
import com.jaydippatel.liveweather.launcher.model.AppItem
import com.jaydippatel.liveweather.launcher.ui.LauncherShellHost
import java.lang.ref.WeakReference

object AppIconPopupMenu {

    private var currentPopup: PopupWindow? = null
    private var anchorAnimator: ObjectAnimator? = null
    private var animatedAnchorRef: WeakReference<View>? = null
    private var lastDismissedAtMs: Long = 0L

    fun isShowing(): Boolean = currentPopup?.isShowing == true

    fun consumeTapIfShowingOrRecent(): Boolean {
        if (isShowing()) {
            dismissCurrent()
            lastDismissedAtMs = 0L
            return true
        }
        if (lastDismissedAtMs > 0L && (SystemClock.uptimeMillis() - lastDismissedAtMs) < 300L) {
            lastDismissedAtMs = 0L
            return true
        }
        return false
    }

    fun dismissCurrent() {
        if (currentPopup != null) {
            lastDismissedAtMs = SystemClock.uptimeMillis()
        }
        stopAnchorAnimation(immediate = true)
        try {
            currentPopup?.dismiss()
        } catch (_: Exception) {
        }
        currentPopup = null
    }

    fun show(
        anchor: View,
        app: AppItem,
        isHomeScreen: Boolean = false,
        isDocked: Boolean = false,
        onHomeStateChanged: (() -> Unit)? = null,
        onDismiss: (() -> Unit)? = null
    ) {
        dismissCurrent()
        val context = anchor.context
        if (app.packageName == context.packageName || GamesFolder.isGameApp(app)) return

        val binding = PopupAppIconMenuBinding.inflate(LayoutInflater.from(context))
        val density = context.resources.displayMetrics.density
        val popup = PopupWindow(
            binding.root,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            false
        ).apply {
            elevation = 16f
            isOutsideTouchable = true
            isFocusable = false
            isClippingEnabled = false
            overlapAnchor = false
            animationStyle = android.R.style.Animation_Dialog
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setOnDismissListener {
                currentPopup = null
                lastDismissedAtMs = SystemClock.uptimeMillis()
                stopAnchorAnimation(immediate = false)
                onDismiss?.invoke()
            }
        }
        currentPopup = popup
        startAnchorAnimation(anchor)

        val isHome = isHomeScreen || onHomeStateChanged != null
        if (isHome) {
            binding.rowAddToHome.visibility = if (isDocked) View.GONE else View.VISIBLE
            binding.tvRemove.setText(R.string.remove)
            binding.ivAddToHomeIcon.setImageResource(R.drawable.ic_remove)
            binding.rowUninstall.visibility = View.GONE
        } else {
            binding.rowAddToHome.visibility = View.VISIBLE
            binding.tvRemove.setText(R.string.add_to_home_screen)
            binding.ivAddToHomeIcon.setImageResource(R.drawable.ic_add)
            binding.rowUninstall.visibility =
                if (canUninstallApp(context, app.packageName)) View.VISIBLE else View.GONE
        }

        binding.rowAddToHome.setOnClickListener {
            popup.dismiss()
            val appContext = context.applicationContext
            if (isHome) {
                onHomeStateChanged?.invoke()
                Toast.makeText(appContext, R.string.removed_from_home_screen, Toast.LENGTH_SHORT).show()
            } else {
                val host = context.findActivity() as? LauncherShellHost
                val res = host?.addAppToHomeScreen(app.packageName)
                if (res == HOME_ADD_ADDED || res == HOME_ADD_ALREADY) {
                    Toast.makeText(appContext, R.string.added_to_home_screen, Toast.LENGTH_SHORT).show()
                }
            }
        }
        binding.rowAppInfo.setOnClickListener {
            popup.dismiss()
            openAppInfo(context, app.packageName)
        }
        binding.rowUninstall.setOnClickListener {
            popup.dismiss()
            launchSystemUninstall(context, app.packageName)
        }
        binding.rowShare.setOnClickListener {
            popup.dismiss()
            shareApp(context, app)
        }

        showFullyOnScreen(anchor, popup, binding.root, density)
    }

    private fun startAnchorAnimation(anchor: View) {
        stopAnchorAnimation(immediate = true)
        anchor.animate().cancel()
        animatedAnchorRef = WeakReference(anchor)
        val floatDistance = anchor.resources.getDimension(R.dimen._4sdp)
        anchorAnimator = ObjectAnimator.ofPropertyValuesHolder(
            anchor,
            PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, -floatDistance),
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f)
        ).apply {
            duration = 750L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = PathInterpolator(0.42f, 0f, 0.58f, 1f)
            start()
        }
    }

    private fun stopAnchorAnimation(immediate: Boolean) {
        anchorAnimator?.cancel()
        anchorAnimator = null
        val anchor = animatedAnchorRef?.get()
        animatedAnchorRef = null
        if (anchor != null) {
            if (immediate || !anchor.isAttachedToWindow) {
                anchor.animate().cancel()
                anchor.translationY = 0f
                anchor.scaleX = 1f
                anchor.scaleY = 1f
            } else {
                anchor.animate()
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120L)
                    .start()
            }
        }
    }

    private fun showFullyOnScreen(
        anchor: View,
        popup: PopupWindow,
        content: View,
        density: Float
    ) {
        val maxWidth = (240 * density).toInt()
        content.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val popupWidth = content.measuredWidth.coerceAtLeast((200 * density).toInt())
        val popupHeight = content.measuredHeight
        popup.width = popupWidth
        popup.height = popupHeight

        val location = IntArray(2)
        anchor.getLocationOnScreen(location)
        val anchorInWindow = IntArray(2)
        anchor.getLocationInWindow(anchorInWindow)
        val windowOffsetX = location[0] - anchorInWindow[0]
        val windowOffsetY = location[1] - anchorInWindow[1]

        val screen = Rect()
        val displayRoot = anchor.context.findActivity()?.window?.decorView ?: anchor.rootView
        displayRoot.getWindowVisibleDisplayFrame(screen)
        val margin = (10 * density).toInt()

        var targetScreenX = location[0] + (anchor.width - popupWidth) / 2
        targetScreenX = targetScreenX.coerceIn(
            screen.left + margin,
            (screen.right - popupWidth - margin).coerceAtLeast(screen.left + margin)
        )

        val spaceAbove = location[1] - screen.top
        val spaceBelow = screen.bottom - (location[1] + anchor.height)
        val targetScreenY = if (spaceAbove >= popupHeight + margin) {
            location[1] - popupHeight - margin
        } else if (spaceBelow >= popupHeight + margin) {
            location[1] + anchor.height + margin
        } else {
            (location[1] - popupHeight - margin).coerceAtLeast(screen.top + margin)
        }

        val x = targetScreenX - windowOffsetX
        val y = targetScreenY - windowOffsetY

        try {
            popup.showAtLocation(anchor.rootView, Gravity.NO_GRAVITY, x, y)
        } catch (_: Exception) {
            popup.showAsDropDown(anchor)
        }
    }

    private fun canUninstallApp(context: Context, packageName: String): Boolean {
        if (packageName == context.packageName) return false
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            val isSystem = info.flags and ApplicationInfo.FLAG_SYSTEM != 0
            val isUpdatedSystem = info.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP != 0
            !isSystem || isUpdatedSystem
        } catch (_: Exception) {
            false
        }
    }

    private fun openAppInfo(context: Context, packageName: String) {
        try {
            startFromBestContext(
                context,
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                }
            )
        } catch (_: Exception) {
            Toast.makeText(context, R.string.unable_to_open_app_info, Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchSystemUninstall(context: Context, packageName: String) {
        val uri = Uri.parse("package:$packageName")
        val candidates = listOf(
            Intent(Intent.ACTION_DELETE, uri),
            Intent("android.intent.action.UNINSTALL_PACKAGE", uri)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                startFromBestContext(context, intent)
                return
            } catch (_: Exception) {
            }
        }
        Toast.makeText(context, R.string.unable_to_uninstall, Toast.LENGTH_SHORT).show()
    }

    private fun shareApp(context: Context, app: AppItem) {
        try {
            val playUrl = "https://play.google.com/store/apps/details?id=${app.packageName}"
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, app.label)
                putExtra(Intent.EXTRA_TEXT, "${app.label}\n$playUrl")
            }
            startFromBestContext(
                context,
                Intent.createChooser(share, context.getString(R.string.settings_share))
            )
        } catch (_: Exception) {
            Toast.makeText(context, R.string.unable_to_share, Toast.LENGTH_SHORT).show()
        }
    }

    private fun startFromBestContext(context: Context, intent: Intent) {
        val activity = context.findActivity()
        if (activity != null) {
            activity.startActivity(intent)
        } else {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    private fun Context.findActivity(): Activity? {
        var current: Context? = this
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }
}
