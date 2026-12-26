package com.jaydippatel.liveweather.contactModule.service

import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.DisconnectCause
import android.telecom.InCallService
import com.jaydippatel.common.AppLogger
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
import java.util.concurrent.ConcurrentHashMap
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
    private val recordedCallKeys = ConcurrentHashMap.newKeySet<String>()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            callStateController.onCallStateChanged(call, state)
            updateForegroundNotification(call, state)
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            callStateController.onCallDetailsChanged(call)
        }

        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
            callStateController.onConferenceableCallsChanged(call)
        }

        override fun onChildrenChanged(call: Call, children: MutableList<Call>) {
            callStateController.onCallHierarchyChanged()
        }

        override fun onParentChanged(call: Call, parent: Call?) {
            callStateController.onCallHierarchyChanged()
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
        runCatching { call.unregisterCallback(callCallback) }
        val number = call.details?.handle?.schemeSpecificPart.orEmpty()
        val remainingCalls = callStateController.activeCalls.value.size
        AppLogger.d(
            AFTER_CALL_TAG,
            "CallService.onCallRemoved number=$number remainingCallsBeforeRemove=$remainingCalls"
        )
        recordCompletedCall(call, number)
        callStateController.onCallRemoved(call)
        if (callStateController.activeCalls.value.isEmpty()) {
            AppLogger.d(AFTER_CALL_TAG, "CallService last call ended, launching after-call")
            stopForeground(STOP_FOREGROUND_REMOVE)
            callNotificationHelper.cancelCallNotification()
            launchAfterCallIfEnabled(number)
        } else {
            AppLogger.d(
                AFTER_CALL_TAG,
                "CallService skip after-call, other calls still active=${callStateController.activeCalls.value.size}"
            )
        }
    }

    private fun recordCompletedCall(call: Call, number: String) {
        if (number.isBlank()) return
        val recordKey = "${System.identityHashCode(call)}:$number:${call.details?.creationTimeMillis ?: 0L}"
        if (!recordedCallKeys.add(recordKey)) return
        val details = call.details
        val now = timeProvider.nowMillis()
        val connectTime = details?.connectTimeMillis ?: 0L
        val createdAt = details?.creationTimeMillis ?: 0L
        val connectedAt = callStateController.connectedAtMillis(call) ?: connectTime.takeIf { it > 0L }
        val startedAt = createdAt.takeIf { it > 0L }
            ?: connectedAt
            ?: now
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
                    timestampMillis = startedAt,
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
            val settingsResult = runCatching { observeDialerSettingsUseCase().first() }
            val settings = settingsResult.getOrNull()
            AppLogger.d(
                AFTER_CALL_TAG,
                "CallService after-call settings loaded=${settings != null} enabled=${settings?.afterCallEnabled} number=$number error=${settingsResult.exceptionOrNull()?.message}"
            )
            if (settings?.afterCallEnabled != true) {
                AppLogger.d(AFTER_CALL_TAG, "CallService after-call skipped, setting disabled or missing")
                return@launch
            }
            withContext(dispatchers.main) {
                val launchResult = runCatching {
                    val endedAt = timeProvider.nowMillis()
                    val intent = AfterCallActivity.createIntent(
                        context = this@CallService,
                        number = number,
                        endedAtMillis = endedAt
                    ).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        )
                    }
                    AppLogger.d(
                        AFTER_CALL_TAG,
                        "CallService startActivity AfterCallActivity number=$number endedAt=$endedAt"
                    )
                    startActivity(intent)
                }
                launchResult.exceptionOrNull()?.let { error ->
                    AppLogger.e(AFTER_CALL_TAG, "CallService failed to start AfterCallActivity", error)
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
        const val AFTER_CALL_TAG = "AfterCall"
    }
}
