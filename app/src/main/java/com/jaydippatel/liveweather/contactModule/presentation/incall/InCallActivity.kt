package com.jaydippatel.liveweather.contactModule.presentation.incall

import android.animation.ValueAnimator
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import coil.transform.CircleCropTransformation
import com.jaydippatel.common.extension.launchActivity
import com.jaydippatel.common.presentation.base.BaseActivity
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.presentation.dialer.DialerActivity
import com.jaydippatel.liveweather.contactModule.presentation.dialer.KeypadActivity
import com.jaydippatel.liveweather.databinding.ActivityInCallBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import kotlin.math.hypot
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@AndroidEntryPoint
class InCallActivity : BaseActivity<ActivityInCallBinding>() {

    override val bindingInflater: (LayoutInflater) -> ActivityInCallBinding
        get() = ActivityInCallBinding::inflate

    private val viewModel: InCallViewModel by viewModels()

    private var currentSnapshot: InCallSnapshot? = null
    private var secondarySnapshot: InCallSnapshot? = null
    private var timerJob: Job? = null
    private var stateDotsJob: Job? = null
    private var animatedBaseText: String? = null
    private var incomingRippleAnimator: ValueAnimator? = null

    override fun shouldHideNavigationBar(): Boolean = true

    override fun isLightStatusBar(): Boolean = true

    override fun onBackPress(): Boolean {
        // Minimize instead of hanging up so active calls stay alive.
        moveTaskToBack(true)
        return true
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        extendBackgroundIntoStatusBar()
        with(binding) {
            setupIncomingButtonGesture(btnAnswer) { viewModel.answer() }
            setupIncomingButtonGesture(btnDecline) { viewModel.reject() }
            btnEnd.setOnClickListener {
                viewModel.disconnect()
                finish()
            }
            btnIncomingMessage.setOnClickListener { openMessageForCaller() }
            btnMute.setOnClickListener {
                currentSnapshot?.let { snapshot -> viewModel.toggleMute(snapshot.muted) }
            }
            btnSpeaker.setOnClickListener {
                currentSnapshot?.let { snapshot -> viewModel.setSpeaker(snapshot.audioRoute) }
            }
            btnBluetooth.setOnClickListener {
                currentSnapshot?.let { snapshot -> viewModel.setBluetooth(snapshot.audioRoute) }
            }
            btnAddCall.setOnClickListener { handleAddOrMerge() }
            btnKeypad.setOnClickListener { launchActivity<KeypadActivity>() }
            btnHold.setOnClickListener { handleHoldOrSwap() }
            cardHeldCall.setOnClickListener {
                if (!isPrimaryRinging()) {
                    viewModel.swapCalls()
                }
            }
        }
        observeCalls()
    }

    override fun onStop() {
        stopStateDots()
        stopIncomingRipples()
        binding.ambientGradientView.stopImmediate()
        timerJob?.cancel()
        timerJob = null
        super.onStop()
    }

    private fun handleAddOrMerge() {
        val snapshot = currentSnapshot
        if (snapshot?.canMerge == true) {
            viewModel.mergeCalls()
        } else {
            val intent = Intent(this, DialerActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
        }
    }

    private fun handleHoldOrSwap() {
        val primary = currentSnapshot ?: return
        if (secondarySnapshot != null && !isPrimaryRinging()) {
            viewModel.swapCalls()
        } else {
            viewModel.toggleHold(primary)
        }
    }

    private fun isPrimaryRinging(): Boolean =
        currentSnapshot?.state.equals(STATE_RINGING, ignoreCase = true)

    private fun extendBackgroundIntoStatusBar() {
        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT
        val baseAvatarTopMargin = (binding.layoutAvatar.layoutParams as? ViewGroup.MarginLayoutParams)
            ?.topMargin ?: 0
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.setPadding(bars.left, 0, bars.right, 0)
            (binding.layoutAvatar.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
                params.topMargin = baseAvatarTopMargin + bars.top
                binding.layoutAvatar.layoutParams = params
            }
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun observeCalls() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.snapshots.collect { snapshots ->
                        val primary = snapshots.firstOrNull()
                        if (primary == null) {
                            finish()
                        } else {
                            val secondary = snapshots.getOrNull(1)
                            currentSnapshot = primary
                            secondarySnapshot = secondary
                            if (!primary.isConference) {
                                viewModel.resolveCaller(primary.number)
                            }
                            viewModel.resolveHeldCaller(secondary?.takeUnless { it.isConference }?.number.orEmpty())
                            render(
                                snapshot = primary,
                                secondary = secondary,
                                caller = viewModel.callerInfo.value,
                                heldCaller = viewModel.heldCallerInfo.value
                            )
                        }
                    }
                }
                launch {
                    viewModel.callerInfo.collect { info ->
                        currentSnapshot?.let { primary ->
                            render(primary, secondarySnapshot, info, viewModel.heldCallerInfo.value)
                        }
                    }
                }
                launch {
                    viewModel.heldCallerInfo.collect { heldInfo ->
                        currentSnapshot?.let { primary ->
                            render(primary, secondarySnapshot, viewModel.callerInfo.value, heldInfo)
                        }
                    }
                }
                launch {
                    viewModel.messages.collect { messageRes ->
                        showToast(getString(messageRes))
                    }
                }
            }
        }
    }

    private fun render(
        snapshot: InCallSnapshot,
        secondary: InCallSnapshot?,
        caller: InCallCallerInfo,
        heldCaller: InCallCallerInfo
    ) {
        val ringing = snapshot.state.equals(STATE_RINGING, ignoreCase = true)
        val isConference = snapshot.isConference
        val rawNumber = snapshot.number.ifBlank { getString(R.string.contact_incall_unknown) }
        val displayName = if (isConference) {
            getString(R.string.contact_incall_conference)
        } else {
            caller.name?.takeIf { caller.number == snapshot.number }
        }

        with(binding) {
            if (isConference) {
                tvName.text = displayName
                tvNumber.text = getString(R.string.contact_incall_participants_fmt, snapshot.participantCount)
                tvNumber.isVisible = true
                ivAvatar.isVisible = false
                tvAvatarLetter.isVisible = true
                tvAvatarLetter.text = snapshot.participantCount.toString()
            } else {
                tvName.text = displayName ?: rawNumber
                tvNumber.text = rawNumber
                tvNumber.isVisible = displayName != null
                val photo = caller.photoUri?.takeIf { caller.number == snapshot.number }
                if (photo.isNullOrBlank()) {
                    ivAvatar.isVisible = false
                    tvAvatarLetter.isVisible = true
                    val seed = displayName ?: rawNumber
                    tvAvatarLetter.text = seed.firstOrNull { it.isLetter() }
                        ?.uppercaseChar()?.toString() ?: "#"
                } else {
                    ivAvatar.isVisible = true
                    ivAvatar.load(photo) {
                        transformations(CircleCropTransformation())
                        listener(
                            onError = { _, _ ->
                                ivAvatar.isVisible = false
                                tvAvatarLetter.isVisible = true
                            },
                            onSuccess = { _, _ ->
                                tvAvatarLetter.isVisible = false
                            }
                        )
                    }
                }
            }

            layoutIncomingActions.isVisible = ringing
            layoutActiveControls.isVisible = !ringing
            if (ringing) {
                startIncomingRipples()
            } else {
                stopIncomingRipples()
            }

            renderSecondaryCallBar(secondary, heldCaller, ringing)

            val speakerActive = snapshot.audioRoute.equals(InCallViewModel.ROUTE_SPEAKER, ignoreCase = true)
            val bluetoothActive = snapshot.audioRoute.equals(InCallViewModel.ROUTE_BLUETOOTH, ignoreCase = true)
            val isHeld = snapshot.state.equals(STATE_HOLDING, ignoreCase = true)
            val isDualCall = secondary != null && !ringing

            renderControlToggle(ivMute, snapshot.muted)
            renderControlToggle(ivSpeaker, speakerActive)
            renderControlToggle(ivBluetooth, bluetoothActive)

            val isActive = snapshot.state.equals(STATE_ACTIVE, ignoreCase = true)
            val isCallConnected = isActive || isHeld || secondary != null
            setControlEnabled(btnMute, isCallConnected)
            setControlEnabled(btnHold, isCallConnected)
            setControlEnabled(btnAddCall, isCallConnected)

            if (isDualCall) {
                renderControlToggle(ivHold, active = false)
                ivHold.setImageResource(R.drawable.ic_incall_swap)
                ivHold.contentDescription = getString(R.string.contact_incall_swap)
                tvHold.setText(R.string.contact_incall_swap)
            } else {
                renderControlToggle(ivHold, active = isHeld)
                ivHold.setImageResource(R.drawable.ic_radar_pause)
                ivHold.contentDescription = getString(
                    if (isHeld) R.string.contact_incall_resume else R.string.contact_incall_hold
                )
                tvHold.setText(if (isHeld) R.string.contact_incall_resume else R.string.contact_incall_hold)
            }

            if (snapshot.canMerge) {
                ivAddCall.setImageResource(R.drawable.ic_incall_merge)
                ivAddCall.contentDescription = getString(R.string.contact_incall_merge)
                tvAddCall.setText(R.string.contact_incall_merge)
            } else {
                ivAddCall.setImageResource(R.drawable.ic_incall_add_call)
                ivAddCall.contentDescription = getString(R.string.contact_incall_add_call)
                tvAddCall.setText(R.string.contact_incall_add_call)
            }

            updateCallStateText(snapshot, ringing, isHeld)
        }
    }

    private fun setControlEnabled(control: View, enabled: Boolean) {
        control.isEnabled = enabled
        control.isClickable = enabled
        control.alpha = if (enabled) 1f else DISABLED_CONTROL_ALPHA
    }

    private fun renderSecondaryCallBar(
        secondary: InCallSnapshot?,
        heldCaller: InCallCallerInfo,
        primaryRinging: Boolean
    ) {
        with(binding) {
            cardHeldCall.isVisible = secondary != null
            if (secondary == null) return

            val label = if (secondary.isConference) {
                getString(R.string.contact_incall_conference)
            } else {
                val resolvedName = heldCaller.name?.takeIf { heldCaller.number == secondary.number }
                resolvedName ?: secondary.number.ifBlank { getString(R.string.contact_incall_unknown) }
            }
            tvHeldName.text = label
            val secondaryHeld = secondary.state.equals(STATE_HOLDING, ignoreCase = true)
            tvHeldStatus.setText(
                if (secondaryHeld) R.string.contact_incall_on_hold else R.string.contact_incall_connected
            )
            tvHeldSwapChip.isVisible = !primaryRinging
            cardHeldCall.isClickable = !primaryRinging
            cardHeldCall.isFocusable = !primaryRinging
        }
    }

    private fun renderControlToggle(iconView: ImageView, active: Boolean) {
        iconView.setBackgroundResource(
            if (active) R.drawable.bg_incall_control_circle_active else R.drawable.bg_incall_control_circle
        )
        iconView.backgroundTintList = null
        val iconColor = ContextCompat.getColor(
            this,
            if (active) R.color.white else R.color.dark
        )
        iconView.imageTintList = ColorStateList.valueOf(iconColor)
    }

    private fun updateCallStateText(snapshot: InCallSnapshot, ringing: Boolean, isHeld: Boolean) {
        val startedAt = snapshot.startedAtMillis
        if (!ringing && !isHeld && startedAt != null && startedAt > 0L) {
            stopStateDots()
            binding.ambientGradientView.stopAndFadeOut()
            if (timerJob?.isActive != true) {
                timerJob = lifecycleScope.launch {
                    while (isActive) {
                        val elapsedSec = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(0L)
                        val mins = elapsedSec / 60L
                        val secs = elapsedSec % 60L
                        binding.tvState.text = String.format(Locale.US, "%02d:%02d", mins, secs)
                        delay(1000L)
                    }
                }
            }
            return
        }

        timerJob?.cancel()
        timerJob = null
        when {
            ringing || snapshot.state.equals(STATE_SIMULATED_RINGING, ignoreCase = true) -> {
                binding.ambientGradientView.startCycle()
                startStateDots(getString(R.string.contact_incall_calling))
            }
            isHeld -> {
                stopStateDots()
                binding.ambientGradientView.stopAndFadeOut()
                binding.tvState.setText(R.string.contact_incall_on_hold)
            }
            snapshot.state.equals(STATE_ACTIVE, ignoreCase = true) -> {
                stopStateDots()
                binding.ambientGradientView.stopAndFadeOut()
                binding.tvState.setText(R.string.contact_incall_connected)
            }
            snapshot.state.equals(STATE_DISCONNECTING, ignoreCase = true) ||
                snapshot.state.equals(STATE_DISCONNECTED, ignoreCase = true) -> {
                stopStateDots()
                binding.ambientGradientView.stopAndFadeOut()
                binding.tvState.setText(R.string.contact_incall_ended)
            }
            else -> {
                binding.ambientGradientView.startCycle()
                startStateDots(getString(R.string.contact_incall_dialing))
            }
        }
    }

    private fun startStateDots(rawText: String) {
        val base = rawText.trimEnd('.', '…')
        if (animatedBaseText == base && stateDotsJob?.isActive == true) return
        stopStateDots()
        animatedBaseText = base
        val fullText = "$base..."
        val baseColor = binding.tvState.currentTextColor
        stateDotsJob = lifecycleScope.launch {
            var visibleDots = 1
            while (isActive) {
                val spannable = SpannableString(fullText)
                if (visibleDots < 3) {
                    spannable.setSpan(
                        ForegroundColorSpan(Color.TRANSPARENT),
                        base.length + visibleDots,
                        fullText.length,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
                binding.tvState.setTextColor(baseColor)
                binding.tvState.text = spannable
                visibleDots = (visibleDots + 1) % 4
                delay(DOT_ANIM_INTERVAL_MS)
            }
        }
    }

    private fun stopStateDots() {
        stateDotsJob?.cancel()
        stateDotsJob = null
        animatedBaseText = null
    }

    private fun setupIncomingButtonGesture(button: View, onTrigger: () -> Unit) {
        val tapSlop = ViewConfiguration.get(this).scaledTouchSlop
        val swipeThreshold = resources.getDimension(R.dimen.contact_incall_incoming_button_size) * 0.55f
        var downRawX = 0f
        var downRawY = 0f
        button.setOnClickListener { onTrigger() }
        button.setOnTouchListener { view, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    view.isPressed = true
                    view.parent.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> true
                MotionEvent.ACTION_UP -> {
                    view.isPressed = false
                    val distance = hypot(event.rawX - downRawX, event.rawY - downRawY)
                    if (distance <= tapSlop || distance >= swipeThreshold) {
                        view.performClick()
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    view.isPressed = false
                    true
                }
                else -> false
            }
        }
    }

    private fun startIncomingRipples() {
        if (incomingRippleAnimator?.isRunning == true) return
        val declineRings = listOf(binding.vDeclineRipple1, binding.vDeclineRipple2)
        val answerRings = listOf(binding.vAnswerRipple1, binding.vAnswerRipple2)
        val easing = DecelerateInterpolator()
        incomingRippleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = RIPPLE_DURATION_MS
            interpolator = LinearInterpolator()
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                val updateRing: (Int, View) -> Unit = { index, ring ->
                    if (ring.width > 0) {
                        ring.pivotX = ring.width / 2f
                        ring.pivotY = ring.height / 2f
                    }
                    val local = (fraction - index * RIPPLE_STAGGER + 1f) % 1f
                    val eased = easing.getInterpolation(local)
                    val scale = 1f + (RIPPLE_MAX_SCALE - 1f) * eased
                    ring.scaleX = scale
                    ring.scaleY = scale
                    ring.alpha = RIPPLE_MAX_ALPHA * (1f - eased)
                }
                declineRings.forEachIndexed(updateRing)
                answerRings.forEachIndexed(updateRing)
            }
            start()
        }
    }

    private fun stopIncomingRipples() {
        incomingRippleAnimator?.cancel()
        incomingRippleAnimator = null
        with(binding) {
            listOf(
                vDeclineRipple1,
                vDeclineRipple2,
                vAnswerRipple1,
                vAnswerRipple2
            ).forEach { ring ->
                ring.alpha = 0f
                ring.scaleX = 1f
                ring.scaleY = 1f
            }
        }
    }

    private fun openMessageForCaller() {
        val number = currentSnapshot?.number?.takeIf { it.isNotBlank() } ?: return
        val title = viewModel.callerInfo.value.name ?: number
        viewModel.reject()
        startActivity(
            ComposeActivity.createIntent(
                context = this,
                conversationId = number.filter { it.isDigit() || it == '+' }.ifBlank { number },
                title = title,
                recipientAddress = number
            )
        )
        finish()
    }

    private companion object {
        const val DOT_ANIM_INTERVAL_MS = 450L
        const val RIPPLE_DURATION_MS = 3800L
        const val RIPPLE_STAGGER = 0.5f
        const val RIPPLE_MAX_SCALE = 1.75f
        const val RIPPLE_MAX_ALPHA = 0.22f
        const val DISABLED_CONTROL_ALPHA = 0.4f
        const val STATE_RINGING = "RINGING"
        const val STATE_SIMULATED_RINGING = "SIMULATED_RINGING"
        const val STATE_ACTIVE = "ACTIVE"
        const val STATE_HOLDING = "HOLDING"
        const val STATE_DISCONNECTING = "DISCONNECTING"
        const val STATE_DISCONNECTED = "DISCONNECTED"
    }
}
