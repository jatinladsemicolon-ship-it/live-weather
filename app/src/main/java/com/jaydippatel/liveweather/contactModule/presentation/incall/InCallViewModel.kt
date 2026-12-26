package com.jaydippatel.liveweather.contactModule.presentation.incall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.domain.model.InCallSnapshot
import com.jaydippatel.liveweather.contactModule.domain.usecase.AnswerCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DisconnectCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DisconnectSpecificCallUseCase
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
import kotlinx.coroutines.flow.update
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
    private val disconnectSpecificCallUseCase: DisconnectSpecificCallUseCase,
    private val setCallMutedUseCase: SetCallMutedUseCase,
    private val setCallHeldUseCase: SetCallHeldUseCase,
    private val swapCallsUseCase: SwapCallsUseCase,
    private val mergeCallsUseCase: MergeCallsUseCase,
    private val setCallAudioRouteUseCase: SetCallAudioRouteUseCase,
    private val searchContactsUseCase: SearchContactsUseCase
) : ViewModel() {

    val snapshots: StateFlow<List<InCallSnapshot>> = observeInCallUseCase()

    private val _resolvedCallers = MutableStateFlow<Map<String, InCallCallerInfo>>(emptyMap())
    val resolvedCallers: StateFlow<Map<String, InCallCallerInfo>> = _resolvedCallers.asStateFlow()

    private val _messages = MutableSharedFlow<Int>()
    val messages: SharedFlow<Int> = _messages.asSharedFlow()

    private val requestedNumbers = mutableSetOf<String>()

    fun resolveCallers(numbers: Collection<String>) {
        numbers.forEach { number ->
            if (number.isBlank() || !requestedNumbers.add(number)) return@forEach
            lookupCaller(number)
        }
    }

    private fun lookupCaller(number: String) {
        val digits = number.filter { it.isDigit() }
        if (digits.isEmpty()) return
        val searchQuery = PhoneNumberNormalizer.normalize(number).ifBlank { digits }
        viewModelScope.launch {
            val contacts = (searchContactsUseCase(searchQuery) as? ContactResult.Success)?.data.orEmpty()
            val match = contacts.firstOrNull { contact ->
                PhoneNumberNormalizer.areEqual(contact.phoneNumber, number) ||
                    contact.phoneNumber2?.let { PhoneNumberNormalizer.areEqual(it, number) } == true
            }
            if (match != null) {
                val info = InCallCallerInfo(
                    number = number,
                    name = match.name.takeIf { it.isNotBlank() },
                    photoUri = match.photoUri
                )
                _resolvedCallers.update { current -> current + (number to info) }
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

    fun disconnectCall(callId: String) {
        disconnectSpecificCallUseCase(callId)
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
        if (!ok) {
            emitMessage(R.string.contact_incall_merge_failed)
        }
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
