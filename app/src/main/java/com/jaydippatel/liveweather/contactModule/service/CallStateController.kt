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

    private fun primaryCall(): Call? =
        callsById.values.firstOrNull { callState(it) == Call.STATE_RINGING }
            ?: callsById.values.firstOrNull { callState(it) == Call.STATE_ACTIVE }
            ?: callsById.values.firstOrNull()

    private fun publishSnapshot() {
        val muted = _isMuted.value
        val route = _audioRoute.value
        _activeCalls.value = callsById.entries.map { (id, call) ->
            ActiveCallSnapshot(
                callId = id,
                number = call.details?.handle?.schemeSpecificPart.orEmpty(),
                state = callState(call),
                isConference = call.children.isNotEmpty() || call.parent != null,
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
