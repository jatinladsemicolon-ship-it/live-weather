package com.jaydippatel.liveweather.contactModule.presentation.incall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.domain.usecase.AnswerCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DisconnectCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.MergeCallsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveInCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.RejectCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SearchContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SetCallAudioRouteUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SetCallHeldUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SetCallMutedUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SwapCallsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InCallCallerInfo(
    val number: String = "",
    val name: String? = null,
    val photoUri: String? = null
)

@HiltViewModel
class InCallViewModel @Inject constructor(
    observeInCallUseCase: ObserveInCallUseCase,
    private val answerCallUseCase: AnswerCallUseCase,
    private val rejectCallUseCase: RejectCallUseCase,
    private val disconnectCallUseCase: DisconnectCallUseCase,
    private val setCallMutedUseCase: SetCallMutedUseCase,
    private val setCallHeldUseCase: SetCallHeldUseCase,
    private val swapCallsUseCase: SwapCallsUseCase,
    private val mergeCallsUseCase: MergeCallsUseCase,
    private val setCallAudioRouteUseCase: SetCallAudioRouteUseCase,
    private val searchContactsUseCase: SearchContactsUseCase
) : ViewModel() {

    val snapshots: StateFlow<List<InCallSnapshot>> = observeInCallUseCase()

    private val _callerInfo = MutableStateFlow(InCallCallerInfo())
    val callerInfo: StateFlow<InCallCallerInfo> = _callerInfo.asStateFlow()

    private val _heldCallerInfo = MutableStateFlow(InCallCallerInfo())
    val heldCallerInfo: StateFlow<InCallCallerInfo> = _heldCallerInfo.asStateFlow()

    private val _messages = MutableSharedFlow<Int>()
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private var lastLookedUpNumber: String? = null
    private var lastLookedUpHeldNumber: String? = null

    fun resolveCaller(number: String) {
        if (number.isBlank() || number == lastLookedUpNumber) return
        lastLookedUpNumber = number
        lookupCaller(number) { info -> _callerInfo.value = info }
    }

    fun resolveHeldCaller(number: String) {
        if (number.isBlank()) {
            lastLookedUpHeldNumber = null
            _heldCallerInfo.value = InCallCallerInfo()
            return
        }
        if (number == lastLookedUpHeldNumber) return
        lastLookedUpHeldNumber = number
        lookupCaller(number) { info -> _heldCallerInfo.value = info }
    }

    private fun lookupCaller(number: String, onResolved: (InCallCallerInfo) -> Unit) {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return
        viewModelScope.launch {
            val contacts = (searchContactsUseCase(digits) as? ContactResult.Success)?.data.orEmpty()
            val match = contacts.firstOrNull { contact ->
                val contactDigits = contact.phoneNumber.filter { it.isDigit() }
                contactDigits == digits ||
                    (digits.length >= 7 && contactDigits.endsWith(digits.takeLast(7)))
            } ?: contacts.firstOrNull()
            if (match != null) {
                onResolved(
                    InCallCallerInfo(
                        number = number,
                        name = match.name.takeIf { it.isNotBlank() },
                        photoUri = match.photoUri
                    )
                )
            }
        }
    }

    fun answer() {
        answerCallUseCase()
    }

    fun reject() {
        rejectCallUseCase()
    }

    fun disconnect() {
        disconnectCallUseCase()
    }

    fun toggleMute(muted: Boolean) {
        setCallMutedUseCase(!muted)
    }

    fun toggleHold(snapshot: InCallSnapshot) {
        val isHeld = snapshot.state.equals(STATE_HOLDING, ignoreCase = true)
        setCallHeldUseCase(snapshot.callId, !isHeld)
    }

    fun swapCalls() {
        val ok = swapCallsUseCase()
        if (!ok) {
            emitMessage(R.string.contact_incall_swap_failed)
        }
    }

    fun mergeCalls() {
        val ok = mergeCallsUseCase()
        emitMessage(if (ok) R.string.contact_incall_merged else R.string.contact_incall_merge_failed)
    }

    fun setSpeaker(audioRoute: String) {
        val route = if (audioRoute.equals(ROUTE_SPEAKER, ignoreCase = true)) {
            ROUTE_EARPIECE
        } else {
            ROUTE_SPEAKER
        }
        setCallAudioRouteUseCase(route)
    }

    fun setBluetooth(audioRoute: String) {
        val route = if (audioRoute.equals(ROUTE_BLUETOOTH, ignoreCase = true)) {
            ROUTE_EARPIECE
        } else {
            ROUTE_BLUETOOTH
        }
        setCallAudioRouteUseCase(route)
    }

    private fun emitMessage(messageRes: Int) {
        viewModelScope.launch {
            _messages.emit(messageRes)
        }
    }

    companion object {
        const val STATE_HOLDING = "HOLDING"
        const val ROUTE_SPEAKER = "SPEAKER"
        const val ROUTE_BLUETOOTH = "BLUETOOTH"
        const val ROUTE_EARPIECE = "EARPIECE"
    }
}
