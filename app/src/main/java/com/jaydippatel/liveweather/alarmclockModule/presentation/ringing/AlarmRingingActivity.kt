package com.jaydippatel.liveweather.alarmclockModule.presentation.ringing

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.hypot
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.alarmclockModule.domain.model.Alarm
import com.jaydippatel.liveweather.alarmclockModule.domain.scheduler.AlarmScheduleKeys
import com.jaydippatel.liveweather.alarmclockModule.presentation.service.AlarmRingingService
import com.jaydippatel.liveweather.alarmclockModule.presentation.viewmodel.AlarmRingingViewModel
import com.jaydippatel.liveweather.databinding.ActivityAlarmRingingBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AlarmRingingActivity : BaseActivity<ActivityAlarmRingingBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityAlarmRingingBinding
        get() = ActivityAlarmRingingBinding::inflate

    private val viewModel: AlarmRingingViewModel by viewModels()
    private var stopRippleAnimator: ValueAnimator? = null
    private var closing = false

    override fun shouldHideNavigationBar(): Boolean = true

    override fun isLightStatusBar(): Boolean = false

    override fun isLightNavigationBar(): Boolean = false

    override fun onBackPress(): Boolean = true

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val isVolume = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP ||
            event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (!isVolume) return super.dispatchKeyEvent(event)
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            viewModel.onVolumeKeyPressed()
        }
        return true
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        keepScreenOn()
        startRingingService()
        extendBackgroundIntoStatusBar()
        with(binding) {
            setupStopSwipe()
            btnSnooze.setOnClickListener { viewModel.onSnoozeClicked() }
            gradientView.onAccentChanged = { color -> btnStop.setTextColor(color) }
            gradientView.startCycle()
            startStopRipples()
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.STARTED) {
                    launch { viewModel.uiState.collect(::render) }
                    launch { viewModel.events.collect(::handleEvent) }
                }
            }
            Unit
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        repostFullScreenIfLeaving()
    }

    override fun onPause() {
        super.onPause()
        repostFullScreenIfLeaving()
    }

    override fun onDestroy() {
        stopStopRipples()
        super.onDestroy()
    }

    private fun render(state: AlarmRingingUiState) = with(binding) {
        tvDate.text = state.dateLabel
        tvTime.text = String.format("%02d:%02d", state.hour, state.minute)
        tvAmPm.text = getString(if (state.isAm) R.string.alarm_am else R.string.alarm_pm)
        tvTitle.text = state.title.ifBlank { getString(R.string.alarm_clock_title_alarm) }
    }

    private fun setupStopSwipe() {
        val button = binding.btnStop
        val tapSlop = ViewConfiguration.get(this).scaledTouchSlop
        val swipeThreshold = resources.getDimension(R.dimen.alarm_ring_stop_size) * 0.55f
        var downRawX = 0f
        var downRawY = 0f
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    view.parent.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> true
                MotionEvent.ACTION_UP -> {
                    val distance = hypot(event.rawX - downRawX, event.rawY - downRawY)
                    if (distance <= tapSlop || distance >= swipeThreshold) {
                        viewModel.onStopClicked()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun handleEvent(event: AlarmRingingViewModel.Event) {
        when (event) {
            AlarmRingingViewModel.Event.Close -> {
                closing = true
                stopRingingService()
                finish()
            }
        }
    }

    private fun startStopRipples() = with(binding) {
        val rings = listOf(vOuter, vRipple2, vRipple3)
        val startScale = resources.getDimension(R.dimen.alarm_ring_stop_size) /
            resources.getDimension(R.dimen.alarm_ring_ripple_size)
        val easing = AccelerateDecelerateInterpolator()
        rings.forEach { ring ->
            ring.pivotX = ring.width / 2f
            ring.pivotY = ring.height / 2f
            ring.scaleX = startScale
            ring.scaleY = startScale
            ring.alpha = 0f
        }
        stopRippleAnimator?.cancel()
        stopRippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = RIPPLE_DURATION_MS
            interpolator = android.view.animation.LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                rings.forEachIndexed { index, ring ->
                    if (ring.width > 0) {
                        ring.pivotX = ring.width / 2f
                        ring.pivotY = ring.height / 2f
                    }
                    val local = (fraction - index * RIPPLE_STAGGER + 1f) % 1f
                    val eased = easing.getInterpolation(local)
                    ring.scaleX = startScale + (1f - startScale) * eased
                    ring.scaleY = startScale + (1f - startScale) * eased
                    ring.alpha = 0.5f * (1f - eased)
                }
            }
            start()
        }
        Unit
    }

    private fun stopStopRipples() {
        stopRippleAnimator?.cancel()
        stopRippleAnimator = null
    }

    private fun extendBackgroundIntoStatusBar() {
        window.statusBarColor = Color.TRANSPARENT
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, 0, bars.right, 0)
            with(binding.content) {
                setPadding(paddingLeft, bars.top, paddingRight, paddingBottom)
            }
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun startRingingService() {
        val serviceIntent = AlarmRingingService.createIntent(
            this,
            intent.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, -1),
            intent.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE).orEmpty(),
            intent.getIntExtra(AlarmScheduleKeys.EXTRA_HOUR, 8),
            intent.getIntExtra(AlarmScheduleKeys.EXTRA_MINUTE, 0),
            intent.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_IS_AM, true),
            intent.getBooleanExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, true),
            intent.getStringExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI).orEmpty(),
            intent.getIntExtra(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION, 10)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
    }

    private fun repostFullScreenIfLeaving() {
        if (closing || isFinishing) return
        val repost = Intent(this, AlarmRingingService::class.java)
            .setAction(AlarmRingingService.ACTION_REPOST)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(repost)
        } else {
            startService(repost)
        }
    }

    private fun stopRingingService() {
        startService(
            Intent(this, AlarmRingingService::class.java).setAction(AlarmRingingService.ACTION_STOP)
        )
    }

    private fun keepScreenOn() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
    }

    companion object {
        private const val RIPPLE_DURATION_MS = 2100L
        private const val RIPPLE_STAGGER = 1f / 3f

        fun createIntent(
            context: Context,
            alarmId: Int = Alarm.NEW_ALARM_ID,
            title: String = "",
            hour: Int = 8,
            minute: Int = 0,
            isAm: Boolean = true,
            vibrationEnabled: Boolean = true,
            ringtoneUri: String = "",
            snoozeMinutes: Int = Alarm.DEFAULT_SNOOZE_MINUTES
        ): Intent {
            return Intent(context, AlarmRingingActivity::class.java)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_ID, alarmId)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_TITLE, title)
                .putExtra(AlarmScheduleKeys.EXTRA_HOUR, hour)
                .putExtra(AlarmScheduleKeys.EXTRA_MINUTE, minute)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_IS_AM, isAm)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_VIBRATION, vibrationEnabled)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_SOUND_URI, ringtoneUri)
                .putExtra(AlarmScheduleKeys.EXTRA_ALARM_SNOOZE_DURATION, snoozeMinutes)
        }
    }
}
