package com.jaydippatel.liveweather.contactModule.presentation.incall

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.LayoutInflater
import android.widget.ImageView
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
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
import com.jaydippatel.liveweather.contactModule.presentation.dialer.KeypadActivity
import com.jaydippatel.liveweather.databinding.ActivityInCallBinding
import com.jaydippatel.liveweather.smsModule.presentation.chat.ComposeActivity
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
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
    private var timerJob: Job? = null

    override fun shouldHideNavigationBar(): Boolean = true

    override fun onBackPress(): Boolean {
        viewModel.disconnect()
        finish()
        return true
    }

    override fun onCreated(savedInstanceState: Bundle?) {
        with(binding) {
            btnAnswer.setOnClickListener { viewModel.answer() }
            btnDecline.setOnClickListener { viewModel.reject() }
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
            btnAddCall.setOnClickListener { launchActivity<KeypadActivity>() }
            btnKeypad.setOnClickListener { launchActivity<KeypadActivity>() }
            btnHold.setOnClickListener {
                showSnackbar(getString(R.string.contact_call_unavailable))
            }
        }
        observeCalls()
    }

    private fun observeCalls() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.snapshots.collect { snapshots ->
                        val snapshot = snapshots.firstOrNull()
                        if (snapshot == null) {
                            finish()
                        } else {
                            currentSnapshot = snapshot
                            viewModel.resolveCaller(snapshot.number)
                            render(snapshot, viewModel.callerInfo.value)
                        }
                    }
                }
                launch {
                    viewModel.callerInfo.collect { info ->
                        currentSnapshot?.let { render(it, info) }
                    }
                }
            }
        }
    }

    private fun render(snapshot: InCallSnapshot, caller: InCallCallerInfo) {
        val ringing = snapshot.state.equals(STATE_RINGING, ignoreCase = true)
        val rawNumber = snapshot.number.ifBlank { getString(R.string.contact_incall_unknown) }
        val displayName = caller.name?.takeIf { caller.number == snapshot.number }

        with(binding) {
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

            layoutIncomingActions.isVisible = ringing
            layoutActiveControls.isVisible = !ringing

            val speakerActive = snapshot.audioRoute.equals(InCallViewModel.ROUTE_SPEAKER, ignoreCase = true)
            val bluetoothActive = snapshot.audioRoute.equals(InCallViewModel.ROUTE_BLUETOOTH, ignoreCase = true)
            renderControlToggle(ivMute, snapshot.muted)
            renderControlToggle(ivSpeaker, speakerActive)
            renderControlToggle(ivBluetooth, bluetoothActive)

            updateCallStateText(snapshot, ringing)
        }
    }

    private fun renderControlToggle(iconView: ImageView, active: Boolean) {
        val bgColor = ContextCompat.getColor(
            this,
            if (active) R.color.sms_primary else R.color.white
        )
        val iconColor = ContextCompat.getColor(
            this,
            if (active) R.color.white else R.color.dark
        )
        iconView.backgroundTintList = ColorStateList.valueOf(bgColor)
        iconView.imageTintList = ColorStateList.valueOf(iconColor)
    }

    private fun updateCallStateText(snapshot: InCallSnapshot, ringing: Boolean) {
        val startedAt = snapshot.startedAtMillis
        if (!ringing && startedAt != null && startedAt > 0L) {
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
        } else {
            timerJob?.cancel()
            timerJob = null
            binding.tvState.text = when {
                ringing -> getString(R.string.contact_incall_calling)
                snapshot.state.equals(STATE_DIALING, ignoreCase = true) ||
                    snapshot.state.equals(STATE_CONNECTING, ignoreCase = true) ->
                    getString(R.string.contact_incall_dialing)
                else -> snapshot.state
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
        const val STATE_RINGING = "RINGING"
        const val STATE_DIALING = "DIALING"
        const val STATE_CONNECTING = "CONNECTING"
    }
}
