package com.jaydippatel.liveweather.contactModule.service

import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.VideoProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

enum class CallAudioRoute {
    EARPIECE,
    SPEAKER,
    BLUETOOTH,
    WIRED_HEADSET
}

data class ActiveCallSnapshot(
    val callId: String,
    val number: String,
    val state: Int,
    val isConference: Boolean,
    val participantCount: Int,
    val canMerge: Boolean,
    val isMuted: Boolean,
    val audioRoute: CallAudioRoute,
    val startedAtMillis: Long?
)

@Singleton
class CallStateController @Inject constructor() {

    private val callsById = ConcurrentHashMap<String, Call>()
    private val startTimes = ConcurrentHashMap<String, Long>()
    private val incomingCalls = ConcurrentHashMap<String, Boolean>()
    private var audioController: ((CallAudioRoute) -> Unit)? = null
    private var muteController: ((Boolean) -> Unit)? = null

    private val _activeCalls = MutableStateFlow<List<ActiveCallSnapshot>>(emptyList())
    val activeCalls: StateFlow<List<ActiveCallSnapshot>> = _activeCalls.asStateFlow()

    private val _audioRoute = MutableStateFlow(CallAudioRoute.EARPIECE)
    val audioRoute: StateFlow<CallAudioRoute> = _audioRoute.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    fun attachControllers(
        onSetAudioRoute: (CallAudioRoute) -> Unit,
        onSetMuted: (Boolean) -> Unit
    ) {
        audioController = onSetAudioRoute
        muteController = onSetMuted
    }

    fun detachControllers() {
        audioController = null
        muteController = null
    }

    fun onCallAdded(call: Call) {
        val id = callIdFor(call)
        callsById[id] = call
        incomingCalls[id] = callState(call) == Call.STATE_RINGING
        if (callState(call) == Call.STATE_ACTIVE) {
            startTimes.putIfAbsent(id, System.currentTimeMillis())
        }
        publishSnapshot()
    }

    fun onCallStateChanged(call: Call, state: Int) {
        val id = callIdFor(call)
        if (state == Call.STATE_RINGING) {
            incomingCalls[id] = true
        }
        if (state == Call.STATE_ACTIVE) {
            startTimes.putIfAbsent(id, System.currentTimeMillis())
        } else if (state == Call.STATE_DISCONNECTED) {
            callsById.remove(id)
        }
        publishSnapshot()
    }

    fun onCallRemoved(call: Call) {
        val id = callIdFor(call)
        callsById.remove(id)
        startTimes.remove(id)
        incomingCalls.remove(id)
        publishSnapshot()
    }

    fun onCallHierarchyChanged() {
        publishSnapshot()
    }

    fun wasIncoming(call: Call): Boolean = incomingCalls[callIdFor(call)] == true

    fun connectedAtMillis(call: Call): Long? = startTimes[callIdFor(call)]

    fun onAudioStateChanged(muted: Boolean, route: CallAudioRoute) {
        _isMuted.value = muted
        _audioRoute.value = route
        publishSnapshot()
    }

    fun answerPrimaryCall() {
        primaryCall()?.answer(VideoProfile.STATE_AUDIO_ONLY)
    }

    fun rejectPrimaryCall() {
        primaryCall()?.reject(false, null)
    }

    fun disconnectPrimaryCall() {
        primaryCall()?.disconnect()
    }

    fun holdCall(callId: String) {
        callsById[callId]?.hold()
    }

    fun unholdCall(callId: String) {
        callsById[callId]?.unhold()
    }

    fun swapCalls(): Boolean {
        val topCalls = topLevelCalls()
        val active = topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
        val held = topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
        return try {
            when {
                active != null && held != null -> {
                    active.hold()
                    held.unhold()
                    true
                }
                held != null -> {
                    held.unhold()
                    true
                }
                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun mergeCalls(): Boolean {
        val topCalls = topLevelCalls()
        val active = topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
        val held = topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
        if (active == null || held == null) return false
        return try {
            val conference = when {
                isConferenceCall(active) -> active
                isConferenceCall(held) -> held
                else -> null
            }
            if (conference != null) {
                val other = if (conference === active) held else active
                conference.conference(other)
                conference.unhold()
            } else {
                active.conference(held)
                active.unhold()
            }
            publishSnapshot()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun playDtmf(digit: Char) {
        primaryCall()?.let { call ->
            call.playDtmfTone(digit)
            call.stopDtmfTone()
        }
    }

    fun setMuted(muted: Boolean) {
        muteController?.invoke(muted)
    }

    fun setAudioRoute(route: CallAudioRoute) {
        audioController?.invoke(route)
    }

    fun mapRouteFromAudioState(routeMask: Int): CallAudioRoute = when (routeMask) {
        CallAudioState.ROUTE_SPEAKER -> CallAudioRoute.SPEAKER
        CallAudioState.ROUTE_BLUETOOTH -> CallAudioRoute.BLUETOOTH
        CallAudioState.ROUTE_WIRED_HEADSET -> CallAudioRoute.WIRED_HEADSET
        else -> CallAudioRoute.EARPIECE
    }

    fun mapRouteFromEndpoint(endpointType: Int): CallAudioRoute = when (endpointType) {
        CallEndpoint.TYPE_SPEAKER -> CallAudioRoute.SPEAKER
        CallEndpoint.TYPE_BLUETOOTH -> CallAudioRoute.BLUETOOTH
        CallEndpoint.TYPE_WIRED_HEADSET -> CallAudioRoute.WIRED_HEADSET
        else -> CallAudioRoute.EARPIECE
    }

    private fun primaryCall(): Call? {
        val topCalls = topLevelCalls()
        return topCalls.firstOrNull { callState(it) == Call.STATE_RINGING }
            ?: topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
            ?: topCalls.firstOrNull {
                val state = callState(it)
                state == Call.STATE_DIALING || state == Call.STATE_CONNECTING
            }
            ?: topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
            ?: topCalls.firstOrNull()
    }

    private fun topLevelCalls(): List<Call> =
        callsById.values.filter { it.parent == null }

    private fun isConferenceCall(call: Call): Boolean =
        call.children.isNotEmpty() ||
            call.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true

    private fun statePriority(state: Int): Int = when (state) {
        Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING -> 0
        Call.STATE_ACTIVE -> 1
        Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW, Call.STATE_SELECT_PHONE_ACCOUNT -> 2
        Call.STATE_HOLDING -> 3
        else -> 4
    }

    private fun publishSnapshot() {
        val muted = _isMuted.value
        val route = _audioRoute.value
        val topCalls = topLevelCalls()
        val hasActive = topCalls.any { callState(it) == Call.STATE_ACTIVE }
        val hasHeld = topCalls.any { callState(it) == Call.STATE_HOLDING }
        val canMerge = hasActive && hasHeld

        _activeCalls.value = topCalls
            .sortedBy { statePriority(callState(it)) }
            .map { call ->
                val id = callIdFor(call)
                val isConf = isConferenceCall(call)
                ActiveCallSnapshot(
                    callId = id,
                    number = call.details?.handle?.schemeSpecificPart.orEmpty(),
                    state = callState(call),
                    isConference = isConf,
                    participantCount = if (isConf) call.children.size.coerceAtLeast(2) else 1,
                    canMerge = canMerge,
                    isMuted = muted,
                    audioRoute = route,
                    startedAtMillis = startTimes[id]
                )
            }
    }

    private fun callIdFor(call: Call): String =
        System.identityHashCode(call).toString()

    private fun callState(call: Call): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
}
