package com.jaydippatel.liveweather.contactModule.service

import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.DisconnectCause
import android.telecom.InCallService
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.core.ContactTimeProvider
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveDialerSettingsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.RecordCompletedCallUseCase
import com.jaydippatel.liveweather.contactModule.notification.CallNotificationHelper
import com.jaydippatel.liveweather.contactModule.presentation.aftercall.AfterCallActivity
import com.jaydippatel.liveweather.contactModule.presentation.incall.InCallActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@AndroidEntryPoint
class CallService : InCallService() {

    @Inject lateinit var callStateController: CallStateController
    @Inject lateinit var callNotificationHelper: CallNotificationHelper
    @Inject lateinit var observeDialerSettingsUseCase: ObserveDialerSettingsUseCase
    @Inject lateinit var recordCompletedCallUseCase: RecordCompletedCallUseCase
    @Inject lateinit var timeProvider: ContactTimeProvider
    @Inject lateinit var dispatchers: ContactDispatcherProvider

    private val serviceScope by lazy { CoroutineScope(SupervisorJob() + dispatchers.io) }
    private val availableEndpoints = mutableListOf<CallEndpoint>()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            callStateController.onCallStateChanged(call, state)
            updateForegroundNotification(call, state)
        }
    }

    override fun onCreate() {
        super.onCreate()
        callStateController.attachControllers(
            onSetAudioRoute = { route -> applyAudioRoute(route) },
            onSetMuted = { muted -> setMuted(muted) }
        )
    }

    override fun onDestroy() {
        callStateController.detachControllers()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        call.registerCallback(callCallback)
        callStateController.onCallAdded(call)
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
        updateForegroundNotification(call, state)
        launchInCallScreen()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        call.unregisterCallback(callCallback)
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        recordCompletedCall(call, number)
        callStateController.onCallRemoved(call)
        if (callStateController.activeCalls.value.isEmpty()) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            callNotificationHelper.cancelCallNotification()
            launchAfterCallIfEnabled(number)
        }
    }

    private fun recordCompletedCall(call: Call, number: String) {
        if (number.isBlank()) return
        val details = call.details
        val now = timeProvider.nowMillis()
        val connectTime = details?.connectTimeMillis ?: 0L
        val connectedAt = callStateController.connectedAtMillis(call) ?: connectTime.takeIf { it > 0L }
        val durationSeconds = if (connectedAt != null && connectedAt > 0L) {
            ((now - connectedAt) / 1000L).coerceAtLeast(0L)
        } else {
            0L
        }
        val incoming = callStateController.wasIncoming(call) ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                details?.callDirection == Call.Details.DIRECTION_INCOMING)
        val cause = details?.disconnectCause?.code
        val type = when {
            incoming && cause == DisconnectCause.REJECTED -> CallType.REJECTED
            incoming && durationSeconds == 0L && (connectedAt == null || connectedAt <= 0L) -> CallType.MISSED
            incoming -> CallType.INCOMING
            else -> CallType.OUTGOING
        }
        serviceScope.launch {
            withContext(NonCancellable) {
                delay(CALL_LOG_WRITE_DELAY_MS)
                recordCompletedCallUseCase(
                    number = number,
                    type = type,
                    timestampMillis = now,
                    durationSeconds = durationSeconds
                )
            }
        }
    }

    private fun launchInCallScreen() {
        runCatching {
            val intent = Intent(this, InCallActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
            startActivity(intent)
        }
    }

    private fun launchAfterCallIfEnabled(number: String) {
        serviceScope.launch {
            val settings = runCatching { observeDialerSettingsUseCase().first() }.getOrNull()
            if (settings?.afterCallEnabled != true) return@launch
            withContext(dispatchers.main) {
                runCatching {
                    val intent = AfterCallActivity.createIntent(this@CallService, number).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    startActivity(intent)
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        if (audioState == null) return
        callStateController.onAudioStateChanged(
            muted = audioState.isMuted,
            route = callStateController.mapRouteFromAudioState(audioState.route)
        )
    }

    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            callStateController.onAudioStateChanged(
                muted = callStateController.isMuted.value,
                route = callStateController.mapRouteFromEndpoint(callEndpoint.endpointType)
            )
        }
    }

    override fun onAvailableCallEndpointsChanged(availableEndpoints: MutableList<CallEndpoint>) {
        this.availableEndpoints.clear()
        this.availableEndpoints.addAll(availableEndpoints)
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        callStateController.onAudioStateChanged(
            muted = isMuted,
            route = callStateController.audioRoute.value
        )
    }

    private fun applyAudioRoute(route: CallAudioRoute) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val targetType = when (route) {
                CallAudioRoute.SPEAKER -> CallEndpoint.TYPE_SPEAKER
                CallAudioRoute.BLUETOOTH -> CallEndpoint.TYPE_BLUETOOTH
                CallAudioRoute.WIRED_HEADSET -> CallEndpoint.TYPE_WIRED_HEADSET
                CallAudioRoute.EARPIECE -> CallEndpoint.TYPE_EARPIECE
            }
            val target = availableEndpoints.firstOrNull { it.endpointType == targetType } ?: return
            requestCallEndpointChange(target, mainExecutor) {}
        } else {
            val mask = when (route) {
                CallAudioRoute.SPEAKER -> CallAudioState.ROUTE_SPEAKER
                CallAudioRoute.BLUETOOTH -> CallAudioState.ROUTE_BLUETOOTH
                CallAudioRoute.WIRED_HEADSET -> CallAudioState.ROUTE_WIRED_HEADSET
                CallAudioRoute.EARPIECE -> CallAudioState.ROUTE_EARPIECE
            }
            @Suppress("DEPRECATION")
            setAudioRoute(mask)
        }
    }

    private fun updateForegroundNotification(call: Call, state: Int) {
        val label = call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: call.details?.handle?.schemeSpecificPart.orEmpty()
        val notification = if (state == Call.STATE_RINGING) {
            callNotificationHelper.buildIncomingCallNotification(label)
        } else {
            callNotificationHelper.buildOngoingCallNotification(label)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                CallNotificationHelper.ONGOING_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
            )
        } else {
            startForeground(CallNotificationHelper.ONGOING_NOTIFICATION_ID, notification)
        }
    }

    private companion object {
        const val CALL_LOG_WRITE_DELAY_MS = 1_200L
    }
}
