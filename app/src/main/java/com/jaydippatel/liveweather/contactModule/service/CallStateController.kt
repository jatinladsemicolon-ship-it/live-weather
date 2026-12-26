package com.jaydippatel.liveweather.contactModule.service

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.VideoProfile
import com.jaydippatel.common.AppLogger
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class CallAudioRoute {
    EARPIECE,
    SPEAKER,
    BLUETOOTH,
    WIRED_HEADSET
}

data class ActiveConferenceChild(
    val callId: String,
    val number: String
)

data class ActiveCallSnapshot(
    val callId: String,
    val number: String,
    val state: Int,
    val isConference: Boolean,
    val participantCount: Int,
    val canHold: Boolean,
    val canSwap: Boolean,
    val canMerge: Boolean,
    val isSwapping: Boolean,
    val isMerging: Boolean,
    val isMuted: Boolean,
    val audioRoute: CallAudioRoute,
    val startedAtMillis: Long?,
    val children: List<ActiveConferenceChild> = emptyList()
)

/**
 * Single source of truth for active Android Telecom calls.
 * Follows official AOSP InCallService capability contracts:
 * - Swap: swapConference() when CAPABILITY_SWAP_CONFERENCE is set; otherwise single atomic
 *   held.unhold() (RIL SWITCH_WAITING_OR_HOLDING_AND_ACTIVE) — never chains hold() + unhold().
 * - Merge: mergeConference() when CAPABILITY_MERGE_CONFERENCE is set; otherwise
 *   conference(target) preferring call.conferenceableCalls.
 * - Hold/Unhold: operates on (call.parent ?: call) and validates CAPABILITY_HOLD / state first.
 * - Auto-resume: callback-driven with settle delay so IMS never receives premature commands.
 */
@Singleton
class CallStateController @Inject constructor() {

    private val callsById = ConcurrentHashMap<String, Call>()
    private val startTimes = ConcurrentHashMap<String, Long>()
    private val incomingCalls = ConcurrentHashMap<String, Boolean>()
    private val autoDisconnectedIds = ConcurrentHashMap.newKeySet<String>()
    private val autoResumedCallIds = ConcurrentHashMap.newKeySet<String>()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var audioController: ((CallAudioRoute) -> Unit)? = null
    private var muteController: ((Boolean) -> Unit)? = null

    @Volatile
    private var swapInProgress: Boolean = false

    @Volatile
    private var swapTargetWasHeldId: String? = null

    @Volatile
    private var mergeInProgress: Boolean = false

    @Volatile
    private var pendingAutoResumeUntilMillis: Long = 0L

    private val swapTimeoutRunnable = Runnable {
        if (swapInProgress) {
            AppLogger.d(TAG, "Swap transition timed out; clearing swapInProgress")
            swapInProgress = false
            swapTargetWasHeldId = null
            publishSnapshot()
        }
    }

    private val mergeTimeoutRunnable = Runnable {
        if (mergeInProgress) {
            AppLogger.d(TAG, "Merge transition timed out; clearing mergeInProgress")
            clearMergeAndAutoResume()
            publishSnapshot()
        }
    }

    private val autoResumeRunnable = Runnable {
        tryAutoResume()
    }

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
        val state = callState(call)
        incomingCalls[id] = state == Call.STATE_RINGING
        if (state == Call.STATE_ACTIVE) {
            startTimes.putIfAbsent(id, System.currentTimeMillis())
        }
        AppLogger.d(TAG, "onCallAdded id=$id state=$state isConf=${isConferenceCall(call)} caps=${call.details?.callCapabilities}")
        publishSnapshot()
        if (isAutoResumeArmed()) {
            scheduleAutoResumeCheck(AUTO_RESUME_SETTLE_DELAY_MS)
        }
    }

    fun onCallStateChanged(call: Call, state: Int) {
        val id = callIdFor(call)
        AppLogger.d(TAG, "onCallStateChanged id=$id state=$state isConf=${isConferenceCall(call)}")
        if (state == Call.STATE_RINGING) {
            incomingCalls[id] = true
        }
        if (state == Call.STATE_ACTIVE) {
            startTimes.putIfAbsent(id, System.currentTimeMillis())
            autoResumedCallIds.remove(id)
            if (swapInProgress && (swapTargetWasHeldId == null || swapTargetWasHeldId == id)) {
                finishSwapTransition()
            }
        } else if (state == Call.STATE_DISCONNECTED) {
            callsById.remove(id)
            if (swapInProgress && swapTargetWasHeldId == id) {
                finishSwapTransition()
            }
            if (!mergeInProgress) {
                disconnectParentIfEmpty(call.parent, excludingCallId = id)
            }
        }
        publishSnapshot()
        if (isAutoResumeArmed()) {
            scheduleAutoResumeCheck(AUTO_RESUME_SETTLE_DELAY_MS)
        }
    }

    fun onCallDetailsChanged(call: Call) {
        val id = callIdFor(call)
        if (callState(call) != Call.STATE_DISCONNECTED) {
            callsById[id] = call
        }
        publishSnapshot()
    }

    fun onConferenceableCallsChanged(call: Call) {
        val id = callIdFor(call)
        if (callState(call) != Call.STATE_DISCONNECTED) {
            callsById[id] = call
        }
        publishSnapshot()
    }

    fun onCallRemoved(call: Call) {
        val id = callIdFor(call)
        val parent = call.parent
        AppLogger.d(TAG, "onCallRemoved id=$id parent=${parent?.let { callIdFor(it) }}")
        callsById.remove(id)
        startTimes.remove(id)
        incomingCalls.remove(id)
        autoDisconnectedIds.remove(id)
        autoResumedCallIds.remove(id)
        if (swapInProgress && swapTargetWasHeldId == id) {
            finishSwapTransition()
        }
        if (!mergeInProgress) {
            disconnectParentIfEmpty(parent, excludingCallId = id)
        }
        if (liveTopLevelCalls().isEmpty()) {
            clearMergeAndAutoResume()
            finishSwapTransition()
        }
        publishSnapshot()
        if (isAutoResumeArmed()) {
            scheduleAutoResumeCheck(AUTO_RESUME_SETTLE_DELAY_MS)
        }
    }

    fun onCallHierarchyChanged() {
        publishSnapshot()
        if (isAutoResumeArmed()) {
            scheduleAutoResumeCheck(AUTO_RESUME_SETTLE_DELAY_MS)
        }
    }

    fun wasIncoming(call: Call): Boolean = incomingCalls[callIdFor(call)] == true

    fun connectedAtMillis(call: Call): Long? = startTimes[callIdFor(call)]

    fun onAudioStateChanged(muted: Boolean, route: CallAudioRoute) {
        _isMuted.value = muted
        _audioRoute.value = route
        publishSnapshot()
    }

    fun answerPrimaryCall() {
        runCatching { primaryCall()?.answer(VideoProfile.STATE_AUDIO_ONLY) }
            .onFailure { AppLogger.e(TAG, "answerPrimaryCall failed", it) }
    }

    fun rejectPrimaryCall() {
        runCatching { primaryCall()?.reject(false, null) }
            .onFailure { AppLogger.e(TAG, "rejectPrimaryCall failed", it) }
    }

    fun disconnectPrimaryCall() {
        val primary = primaryCall() ?: return
        val liveTop = liveTopLevelCalls()
        if (callState(primary) == Call.STATE_ACTIVE && liveTop.size >= 2 &&
            liveTop.any { it !== primary && callState(it) == Call.STATE_HOLDING }
        ) {
            armAutoResume(DROP_RESUME_TIMEOUT_MS)
        }
        disconnectCallInternal(primary)
    }

    fun disconnectCall(callId: String) {
        val target = callsById[callId] ?: return
        val liveTop = liveTopLevelCalls()
        if (target.parent == null && callState(target) == Call.STATE_ACTIVE && liveTop.size >= 2 &&
            liveTop.any { it !== target && callState(it) == Call.STATE_HOLDING }
        ) {
            armAutoResume(DROP_RESUME_TIMEOUT_MS)
        }
        disconnectCallInternal(target)
    }

    private fun disconnectCallInternal(target: Call) {
        val targetId = callIdFor(target)
        val parent = target.parent
        runCatching { target.disconnect() }
            .onFailure { AppLogger.e(TAG, "disconnect failed id=$targetId", it) }
        if (!mergeInProgress) {
            disconnectParentIfEmpty(parent, excludingCallId = targetId)
        }
        publishSnapshot()
    }

    private fun disconnectParentIfEmpty(parent: Call?, excludingCallId: String) {
        if (parent == null) return
        val parentId = callIdFor(parent)
        val parentState = callState(parent)
        if (parentState == Call.STATE_DISCONNECTED || parentState == Call.STATE_DISCONNECTING) {
            return
        }
        val remainingLiveChildren = parent.children.filter { child ->
            callIdFor(child) != excludingCallId && isCallLive(child)
        }
        if (remainingLiveChildren.isEmpty() && autoDisconnectedIds.add(parentId)) {
            AppLogger.d(TAG, "Disconnecting empty parent conference id=$parentId")
            runCatching { parent.disconnect() }
                .onFailure { AppLogger.e(TAG, "disconnect empty conference failed id=$parentId", it) }
        }
    }

    fun holdCall(callId: String) {
        val call = callsById[callId] ?: return
        val target = call.parent ?: call
        val state = callState(target)
        if (state != Call.STATE_ACTIVE) {
            AppLogger.d(TAG, "holdCall ignored: id=$callId state=$state")
            return
        }
        if (!canHoldCall(target)) {
            AppLogger.d(TAG, "holdCall ignored: CAPABILITY_HOLD missing on id=$callId")
            return
        }
        clearMergeAndAutoResume()
        runCatching { target.hold() }
            .onFailure { AppLogger.e(TAG, "holdCall failed id=$callId", it) }
    }

    fun unholdCall(callId: String) {
        val call = callsById[callId] ?: return
        val target = call.parent ?: call
        val state = callState(target)
        if (state != Call.STATE_HOLDING) {
            AppLogger.d(TAG, "unholdCall ignored: id=$callId state=$state")
            return
        }
        runCatching { target.unhold() }
            .onFailure { AppLogger.e(TAG, "unholdCall failed id=$callId", it) }
    }

    /**
     * Standardized AOSP swap:
     * 1. If a conference advertises CAPABILITY_SWAP_CONFERENCE, call swapConference().
     * 2. If there is an active and a held top-level call, call ONLY held.unhold().
     *    Telecom/IMS atomically holds the active call and resumes the held call in one
     *    transaction (RIL SWITCH_WAITING_OR_HOLDING_AND_ACTIVE). Chaining hold() + unhold()
     *    causes IMS COMMAND_EXCEPTION ("Error occurred") on VoLTE/MediaTek devices.
     */
    fun swapCalls(): Boolean {
        if (swapInProgress || mergeInProgress) {
            AppLogger.d(TAG, "swapCalls ignored: swapInProgress=$swapInProgress mergeInProgress=$mergeInProgress")
            return true
        }
        val topCalls = liveTopLevelCalls()
        val hasDialing = topCalls.any { isDialingOrConnecting(callState(it)) }
        if (hasDialing) {
            AppLogger.d(TAG, "swapCalls ignored while another call is dialing/connecting")
            return false
        }

        val swapConf = topCalls.firstOrNull {
            isConferenceCall(it) && hasCapability(it, Call.Details.CAPABILITY_SWAP_CONFERENCE)
        }
        if (swapConf != null) {
            startSwapTransition(targetHeldId = null)
            return runCatching {
                AppLogger.d(TAG, "swapCalls via swapConference id=${callIdFor(swapConf)}")
                swapConf.swapConference()
                true
            }.getOrElse {
                AppLogger.e(TAG, "swapConference failed", it)
                finishSwapTransition()
                false
            }
        }

        val active = topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
        val held = topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
        val targetToResume = held ?: return false
        val targetId = callIdFor(targetToResume)

        clearMergeAndAutoResume()
        startSwapTransition(targetHeldId = targetId)
        return runCatching {
            AppLogger.d(
                TAG,
                "swapCalls atomic unhold heldId=$targetId activeId=${active?.let { callIdFor(it) }}"
            )
            targetToResume.unhold()
            true
        }.getOrElse {
            AppLogger.e(TAG, "swapCalls unhold failed", it)
            finishSwapTransition()
            false
        }
    }

    /**
     * Standardized AOSP merge:
     * 1. If a call advertises CAPABILITY_MERGE_CONFERENCE, call mergeConference().
     * 2. Else if Telecom reports a conferenceable pair via conferenceableCalls, call conference().
     * 3. Else fall back to active.conference(held) (or existingConf.conference(other)).
     * Never calls unhold() synchronously right after conference(); waits safely via callback.
     */
    fun mergeCalls(): Boolean {
        if (mergeInProgress || swapInProgress) {
            AppLogger.d(TAG, "mergeCalls ignored: mergeInProgress=$mergeInProgress swapInProgress=$swapInProgress")
            return true
        }
        val topCalls = liveTopLevelCalls()
        if (topCalls.any { isDialingOrConnecting(callState(it)) }) {
            AppLogger.d(TAG, "mergeCalls ignored while another call is dialing/connecting")
            return false
        }

        val mergeCapableCall = topCalls.firstOrNull {
            hasCapability(it, Call.Details.CAPABILITY_MERGE_CONFERENCE)
        }
        if (mergeCapableCall != null) {
            startMergeTransition()
            return runCatching {
                AppLogger.d(TAG, "mergeCalls via mergeConference id=${callIdFor(mergeCapableCall)}")
                mergeCapableCall.mergeConference()
                true
            }.getOrElse {
                AppLogger.e(TAG, "mergeConference failed", it)
                clearMergeAndAutoResume()
                publishSnapshot()
                false
            }
        }

        val conferenceablePair = findConferenceablePair(topCalls)
        if (conferenceablePair != null) {
            val (first, second) = conferenceablePair
            startMergeTransition()
            return runCatching {
                AppLogger.d(
                    TAG,
                    "mergeCalls via conferenceableCalls first=${callIdFor(first)} second=${callIdFor(second)}"
                )
                first.conference(second)
                true
            }.getOrElse {
                AppLogger.e(TAG, "conference(conferenceable) failed", it)
                clearMergeAndAutoResume()
                publishSnapshot()
                false
            }
        }

        val active = topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
        val held = topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
        if (active == null || held == null) return false

        val conference = when {
            isConferenceCall(active) -> active
            isConferenceCall(held) -> held
            else -> null
        }
        startMergeTransition()
        return runCatching {
            if (conference != null) {
                val other = if (conference === active) held else active
                AppLogger.d(TAG, "mergeCalls fallback conf=${callIdFor(conference)} other=${callIdFor(other)}")
                conference.conference(other)
            } else {
                AppLogger.d(TAG, "mergeCalls fallback active=${callIdFor(active)} held=${callIdFor(held)}")
                active.conference(held)
            }
            true
        }.getOrElse {
            AppLogger.e(TAG, "mergeCalls fallback failed", it)
            clearMergeAndAutoResume()
            publishSnapshot()
            false
        }
    }

    private fun startSwapTransition(targetHeldId: String?) {
        swapInProgress = true
        swapTargetWasHeldId = targetHeldId
        mainHandler.removeCallbacks(swapTimeoutRunnable)
        mainHandler.postDelayed(swapTimeoutRunnable, SWAP_TRANSITION_TIMEOUT_MS)
        publishSnapshot()
    }

    private fun finishSwapTransition() {
        mainHandler.removeCallbacks(swapTimeoutRunnable)
        swapInProgress = false
        swapTargetWasHeldId = null
        publishSnapshot()
    }

    private fun startMergeTransition() {
        mergeInProgress = true
        armAutoResume(MERGE_RESUME_TIMEOUT_MS)
        mainHandler.removeCallbacks(mergeTimeoutRunnable)
        mainHandler.postDelayed(mergeTimeoutRunnable, MERGE_RESUME_TIMEOUT_MS)
        publishSnapshot()
    }

    private fun armAutoResume(timeoutMs: Long) {
        autoResumedCallIds.clear()
        pendingAutoResumeUntilMillis = System.currentTimeMillis() + timeoutMs
    }

    private fun isAutoResumeArmed(): Boolean =
        System.currentTimeMillis() < pendingAutoResumeUntilMillis

    private fun clearMergeAndAutoResume() {
        mainHandler.removeCallbacks(mergeTimeoutRunnable)
        mainHandler.removeCallbacks(autoResumeRunnable)
        mergeInProgress = false
        pendingAutoResumeUntilMillis = 0L
        autoResumedCallIds.clear()
    }

    private fun scheduleAutoResumeCheck(delayMs: Long) {
        mainHandler.removeCallbacks(autoResumeRunnable)
        mainHandler.postDelayed(autoResumeRunnable, delayMs)
    }

    private fun tryAutoResume() {
        if (!isAutoResumeArmed()) {
            clearMergeAndAutoResume()
            publishSnapshot()
            return
        }
        val liveTop = liveTopLevelCalls()
        if (liveTop.isEmpty()) {
            clearMergeAndAutoResume()
            publishSnapshot()
            return
        }
        val hasActive = liveTop.any { callState(it) == Call.STATE_ACTIVE }
        val hasHeld = liveTop.any { callState(it) == Call.STATE_HOLDING }
        val hasDialing = liveTop.any { isDialingOrConnecting(callState(it)) }
        if (hasDialing) return

        // If merge/drop settled cleanly with an active call and no held call, we're done.
        if (hasActive && !hasHeld) {
            clearMergeAndAutoResume()
            publishSnapshot()
            return
        }

        // Only resume a conference/single call if NOTHING is active (avoids racing with IMS mid-merge).
        val heldConference = liveTop.firstOrNull {
            isConferenceCall(it) && callState(it) == Call.STATE_HOLDING
        }
        if (heldConference != null && !hasActive) {
            val id = callIdFor(heldConference)
            if (autoResumedCallIds.add(id)) {
                AppLogger.d(TAG, "Auto-resuming held conference id=$id")
                runCatching { heldConference.unhold() }
                    .onFailure { AppLogger.e(TAG, "Auto-resume conference failed", it) }
            }
            return
        }

        if (liveTop.size == 1) {
            val only = liveTop.first()
            if (callState(only) == Call.STATE_HOLDING) {
                val id = callIdFor(only)
                if (autoResumedCallIds.add(id)) {
                    AppLogger.d(TAG, "Auto-resuming sole held call id=$id")
                    runCatching { only.unhold() }
                        .onFailure { AppLogger.e(TAG, "Auto-resume sole call failed", it) }
                }
            }
        }
    }

    fun playDtmf(digit: Char) {
        primaryCall()?.let { call ->
            runCatching {
                call.playDtmfTone(digit)
                call.stopDtmfTone()
            }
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

    private fun findConferenceablePair(topCalls: List<Call>): Pair<Call, Call>? {
        for (call in topCalls) {
            if (!isCallLive(call)) continue
            val match = call.conferenceableCalls.firstOrNull { candidate ->
                candidate !== call && candidate.parent == null && isCallLive(candidate)
            }
            if (match != null) return call to match
        }
        return null
    }

    private fun primaryCall(): Call? {
        val topCalls = liveTopLevelCalls()
        return topCalls.firstOrNull { callState(it) == Call.STATE_RINGING }
            ?: topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
            ?: topCalls.firstOrNull { isDialingOrConnecting(callState(it)) }
            ?: topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
            ?: topCalls.firstOrNull()
    }

    private fun liveTopLevelCalls(): List<Call> =
        callsById.values.filter { it.parent == null && callState(it) != Call.STATE_DISCONNECTED }

    private fun isCallLive(call: Call): Boolean {
        val state = callState(call)
        return state != Call.STATE_DISCONNECTED && state != Call.STATE_DISCONNECTING
    }

    private fun isDialingOrConnecting(state: Int): Boolean =
        state == Call.STATE_DIALING ||
            state == Call.STATE_CONNECTING ||
            state == Call.STATE_NEW ||
            state == Call.STATE_SELECT_PHONE_ACCOUNT

    private fun isConferenceCall(call: Call): Boolean =
        call.children.isNotEmpty() ||
            call.details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true

    private fun hasCapability(call: Call, capability: Int): Boolean =
        call.details?.can(capability) == true

    private fun canHoldCall(call: Call): Boolean {
        val details = call.details ?: return false
        return details.can(Call.Details.CAPABILITY_HOLD) ||
            details.can(Call.Details.CAPABILITY_SUPPORT_HOLD)
    }

    private fun statePriority(state: Int): Int = when (state) {
        Call.STATE_RINGING, Call.STATE_SIMULATED_RINGING -> 0
        Call.STATE_ACTIVE -> 1
        Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_NEW, Call.STATE_SELECT_PHONE_ACCOUNT -> 2
        Call.STATE_HOLDING -> 3
        else -> 4
    }

    private fun publishSnapshot() {
        val iterator = callsById.entries.iterator()
        while (iterator.hasNext()) {
            val (_, call) = iterator.next()
            if (callState(call) == Call.STATE_DISCONNECTED) {
                iterator.remove()
            }
        }

        val muted = _isMuted.value
        val route = _audioRoute.value
        val topCalls = liveTopLevelCalls()
        val active = topCalls.firstOrNull { callState(it) == Call.STATE_ACTIVE }
        val held = topCalls.firstOrNull { callState(it) == Call.STATE_HOLDING }
        val hasDialing = topCalls.any { isDialingOrConnecting(callState(it)) }

        val canMergeNow = !hasDialing && (
            topCalls.any { hasCapability(it, Call.Details.CAPABILITY_MERGE_CONFERENCE) } ||
                findConferenceablePair(topCalls) != null ||
                (active != null && held != null)
            )
        val canSwapNow = !hasDialing && (
            topCalls.any { isConferenceCall(it) && hasCapability(it, Call.Details.CAPABILITY_SWAP_CONFERENCE) } ||
                (active != null && held != null)
            )

        _activeCalls.value = topCalls
            .sortedBy { statePriority(callState(it)) }
            .map { call ->
                val id = callIdFor(call)
                val state = callState(call)
                val isConf = isConferenceCall(call)
                val confChildren = if (isConf) {
                    call.children
                        .filter { isCallLive(it) }
                        .map { child ->
                            val childId = callIdFor(child)
                            callsById.putIfAbsent(childId, child)
                            ActiveConferenceChild(
                                callId = childId,
                                number = child.details?.handle?.schemeSpecificPart.orEmpty()
                            )
                        }
                } else {
                    emptyList()
                }
                val participantCount = when {
                    !isConf -> 1
                    confChildren.isNotEmpty() -> confChildren.size
                    else -> 2
                }
                ActiveCallSnapshot(
                    callId = id,
                    number = call.details?.handle?.schemeSpecificPart.orEmpty(),
                    state = state,
                    isConference = isConf,
                    participantCount = participantCount,
                    canHold = state == Call.STATE_HOLDING || canHoldCall(call),
                    canSwap = canSwapNow,
                    canMerge = canMergeNow,
                    isSwapping = swapInProgress,
                    isMerging = mergeInProgress,
                    isMuted = muted,
                    audioRoute = route,
                    startedAtMillis = startTimes[id],
                    children = confChildren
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

    private companion object {
        const val TAG = "CallStateController"
        const val SWAP_TRANSITION_TIMEOUT_MS = 2_500L
        const val MERGE_RESUME_TIMEOUT_MS = 5_000L
        const val DROP_RESUME_TIMEOUT_MS = 3_000L
        const val AUTO_RESUME_SETTLE_DELAY_MS = 650L
    }
}
