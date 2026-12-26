package com.jaydippatel.liveweather.contactModule.service

import android.telecom.Call
import com.jaydippatel.liveweather.contactModule.core.ContactDispatcherProvider
import com.jaydippatel.liveweather.contactModule.domain.model.ConferenceParticipant
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.domain.repository.InCallStateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InCallStateRepositoryAdapter @Inject constructor(
    private val callStateController: CallStateController,
    dispatchers: ContactDispatcherProvider
) : InCallStateRepository {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    override val snapshots: StateFlow<List<InCallSnapshot>> =
        callStateController.activeCalls
            .map { calls -> calls.map { it.toDomain() } }
            .stateIn(
                scope,
                SharingStarted.Eagerly,
                callStateController.activeCalls.value.map { it.toDomain() }
            )

    override fun answer() {
        callStateController.answerPrimaryCall()
    }

    override fun reject() {
        callStateController.rejectPrimaryCall()
    }

    override fun disconnect() {
        callStateController.disconnectPrimaryCall()
    }

    override fun disconnectCall(callId: String) {
        callStateController.disconnectCall(callId)
    }

    override fun setMuted(muted: Boolean) {
        callStateController.setMuted(muted)
    }

    override fun setHeld(callId: String, held: Boolean) {
        if (held) {
            callStateController.holdCall(callId)
        } else {
            callStateController.unholdCall(callId)
        }
    }

    override fun swapCalls(): Boolean = callStateController.swapCalls()

    override fun mergeCalls(): Boolean = callStateController.mergeCalls()

    override fun setAudioRoute(routeName: String) {
        val normalized = routeName.trim().substringAfterLast('.').uppercase()
        val route = CallAudioRoute.entries.firstOrNull { it.name == normalized } ?: return
        callStateController.setAudioRoute(route)
    }

    private fun ActiveCallSnapshot.toDomain(): InCallSnapshot = InCallSnapshot(
        callId = callId,
        number = number,
        state = stateName(state),
        muted = isMuted,
        audioRoute = audioRoute.name,
        startedAtMillis = startedAtMillis,
        isConference = isConference,
        participantCount = participantCount,
        canHold = canHold,
        canSwap = canSwap,
        canMerge = canMerge,
        isSwapping = isSwapping,
        isMerging = isMerging,
        participants = children.map { ConferenceParticipant(callId = it.callId, number = it.number) }
    )

    private fun stateName(state: Int): String = when (state) {
        Call.STATE_NEW -> "NEW"
        Call.STATE_DIALING -> "DIALING"
        Call.STATE_RINGING -> "RINGING"
        Call.STATE_HOLDING -> "HOLDING"
        Call.STATE_ACTIVE -> "ACTIVE"
        Call.STATE_DISCONNECTED -> "DISCONNECTED"
        Call.STATE_SELECT_PHONE_ACCOUNT -> "SELECT_PHONE_ACCOUNT"
        Call.STATE_CONNECTING -> "CONNECTING"
        Call.STATE_DISCONNECTING -> "DISCONNECTING"
        Call.STATE_PULLING_CALL -> "PULLING_CALL"
        Call.STATE_AUDIO_PROCESSING -> "AUDIO_PROCESSING"
        Call.STATE_SIMULATED_RINGING -> "SIMULATED_RINGING"
        else -> "UNKNOWN"
    }
}
