package com.jaydippatel.liveweather.contactModule.presentation.aftercall

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.common.AppLogger
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.model.AfterCallSummary
import com.jaydippatel.liveweather.contactModule.domain.model.CallLogEntry
import com.jaydippatel.liveweather.contactModule.domain.model.CallType
import com.jaydippatel.liveweather.contactModule.domain.usecase.BlockCallNumberUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetContactCallHistoryUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.LoadAfterCallUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveBlockedCallNumbersUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.UnblockCallNumberUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AfterCallViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val loadAfterCallUseCase: LoadAfterCallUseCase,
    private val getContactCallHistoryUseCase: GetContactCallHistoryUseCase,
    private val observeContactsUseCase: ObserveContactsUseCase,
    private val observeBlockedCallNumbersUseCase: ObserveBlockedCallNumbersUseCase,
    private val blockCallNumberUseCase: BlockCallNumberUseCase,
    private val unblockCallNumberUseCase: UnblockCallNumberUseCase
) : ViewModel() {

    private val requestedNumber: String? =
        savedStateHandle.get<String>(AfterCallActivity.EXTRA_NUMBER)
    private val requestedEndedAt: Long =
        savedStateHandle.get<Long>(AfterCallActivity.EXTRA_ENDED_AT) ?: 0L

    private val _uiState = MutableStateFlow<AfterCallUiState>(AfterCallUiState.Loading)
    val uiState: StateFlow<AfterCallUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AfterCallEvent>()
    val events: SharedFlow<AfterCallEvent> = _events.asSharedFlow()

    private var loadJob: Job? = null

    init {
        AppLogger.d(
            AFTER_CALL_TAG,
            "AfterCallViewModel init number=$requestedNumber endedAt=$requestedEndedAt"
        )
        load()
    }

    fun refresh() {
        load()
    }

    fun callAgain() {
        val number = (_uiState.value as? AfterCallUiState.Content)?.number ?: return
        if (number.isBlank()) return
        viewModelScope.launch {
            _events.emit(AfterCallEvent.PlaceCall(number))
        }
    }

    fun blockNumber() {
        val content = _uiState.value as? AfterCallUiState.Content ?: return
        if (content.number.isBlank()) return
        viewModelScope.launch {
            when (blockCallNumberUseCase(content.number, content.displayName.takeIf { it != content.number })) {
                is ContactResult.Success -> {
                    _uiState.update { state ->
                        if (state is AfterCallUiState.Content) state.copy(isBlocked = true) else state
                    }
                    _events.emit(AfterCallEvent.ShowMessage(R.string.contact_profile_blocked))
                }
                is ContactResult.Error ->
                    _events.emit(AfterCallEvent.ShowMessage(R.string.contact_profile_block_failed))
            }
        }
    }

    fun unblockNumber() {
        val content = _uiState.value as? AfterCallUiState.Content ?: return
        if (content.number.isBlank()) return
        viewModelScope.launch {
            when (unblockCallNumberUseCase(content.number)) {
                is ContactResult.Success -> {
                    _uiState.update { state ->
                        if (state is AfterCallUiState.Content) state.copy(isBlocked = false) else state
                    }
                    _events.emit(AfterCallEvent.ShowMessage(R.string.contact_profile_unblocked))
                }
                is ContactResult.Error ->
                    _events.emit(AfterCallEvent.ShowMessage(R.string.contact_profile_block_failed))
            }
        }
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            if (_uiState.value !is AfterCallUiState.Content) {
                _uiState.value = AfterCallUiState.Loading
            }
            val summary = loadSummaryWithRetry()
            if (summary == null) {
                if (_uiState.value is AfterCallUiState.Content) {
                    AppLogger.d(AFTER_CALL_TAG, "AfterCallViewModel no fresh summary, keeping existing content")
                    return@launch
                }
                AppLogger.d(AFTER_CALL_TAG, "AfterCallViewModel no fresh summary after retries, closing")
                _events.emit(AfterCallEvent.Close)
                return@launch
            }
            AppLogger.d(
                AFTER_CALL_TAG,
                "AfterCallViewModel fresh summary number=${summary.number} type=${summary.type} duration=${summary.durationSeconds} timestamp=${summary.timestampMillis}"
            )
            val normalizedKey = normalizeKey(summary.number)
            val savedContact = if (normalizedKey.isNotEmpty()) {
                observeContactsUseCase().firstOrNull()?.firstOrNull { contact ->
                    val allNumbers = buildList {
                        add(contact.phoneNumber)
                        contact.phoneNumber2?.let(this::add)
                        addAll(contact.extraNumbers)
                    }
                    allNumbers.any { phone -> normalizeKey(phone) == normalizedKey }
                }
            } else {
                null
            }
            val isBlocked = if (normalizedKey.isNotEmpty()) {
                observeBlockedCallNumbersUseCase().firstOrNull()?.any { blocked ->
                    normalizeKey(blocked.displayNumber) == normalizedKey ||
                        normalizeKey(blocked.normalizedNumber) == normalizedKey
                } == true
            } else {
                false
            }
            val recentLogs = if (summary.number.isNotBlank()) {
                loadFreshHistory(summary)
            } else {
                emptyList()
            }
            _uiState.value = summary.toContent(
                savedContactId = savedContact?.id,
                resolvedName = savedContact?.name,
                resolvedPhoto = savedContact?.photoUri,
                isBlocked = isBlocked,
                recentLogs = recentLogs
            )
        }
    }

    private suspend fun loadSummaryWithRetry(): AfterCallSummary? {
        repeat(CALL_LOG_RETRY_COUNT) { attempt ->
            val result = loadAfterCallUseCase(requestedNumber)
            val summary = when (result) {
                is ContactResult.Success -> result.data
                is ContactResult.Error -> {
                    AppLogger.d(AFTER_CALL_TAG, "AfterCallViewModel summary read error=${result.error}")
                    null
                }
            }
            val fresh = summary != null && isFreshCall(summary.timestampMillis, summary.durationSeconds)
            AppLogger.d(
                AFTER_CALL_TAG,
                "AfterCallViewModel summary attempt=${attempt + 1}/$CALL_LOG_RETRY_COUNT found=${summary != null} fresh=$fresh timestamp=${summary?.timestampMillis} duration=${summary?.durationSeconds}"
            )
            if (fresh) {
                return summary
            }
            if (attempt < CALL_LOG_RETRY_COUNT - 1) {
                delay(CALL_LOG_RETRY_DELAY_MS)
            }
        }
        return null
    }

    private suspend fun loadFreshHistory(summary: AfterCallSummary): List<AfterCallHistoryRow> {
        repeat(CALL_LOG_RETRY_COUNT) { attempt ->
            val logs = when (val history = getContactCallHistoryUseCase(summary.number, limit = MAX_RECENT_LOGS)) {
                is ContactResult.Success -> history.data
                is ContactResult.Error -> emptyList()
            }
            val newest = logs.firstOrNull()
            if (newest != null && isFreshCall(newest.timestampMillis, newest.durationSeconds)) {
                return logs.take(MAX_RECENT_LOGS).map { it.toHistoryRow() }
            }
            if (attempt < CALL_LOG_RETRY_COUNT - 1) {
                delay(CALL_LOG_RETRY_DELAY_MS)
            }
        }
        return emptyList()
    }

    private fun isFreshCall(timestampMillis: Long, durationSeconds: Long): Boolean {
        if (requestedEndedAt <= 0L) return true
        val callEndApprox = timestampMillis + durationSeconds.coerceAtLeast(0L) * 1000L
        return kotlin.math.abs(callEndApprox - requestedEndedAt) <= FRESH_CALL_WINDOW_MS ||
            kotlin.math.abs(timestampMillis - requestedEndedAt) <= FRESH_CALL_WINDOW_MS
    }

    private fun AfterCallSummary.toContent(
        savedContactId: Long?,
        resolvedName: String?,
        resolvedPhoto: String?,
        isBlocked: Boolean,
        recentLogs: List<AfterCallHistoryRow>
    ): AfterCallUiState.Content {
        val finalName = resolvedName?.takeIf { it.isNotBlank() }
            ?: name?.takeIf { it.isNotBlank() }
            ?: number
        val finalPhoto = resolvedPhoto?.takeIf { it.isNotBlank() }
            ?: photoUri?.takeIf { it.isNotBlank() }
        return AfterCallUiState.Content(
            number = number,
            displayName = finalName,
            callType = type,
            photoUri = finalPhoto,
            durationSeconds = durationSeconds,
            savedContactId = savedContactId,
            isBlocked = isBlocked,
            recentLogs = recentLogs
        )
    }

    private fun CallLogEntry.toHistoryRow(): AfterCallHistoryRow = AfterCallHistoryRow(
        id = id,
        type = type,
        iconRes = when (type) {
            CallType.OUTGOING, CallType.BLOCKED -> R.drawable.ic_contact_outgoing
            CallType.MISSED, CallType.REJECTED -> R.drawable.ic_contact_missed
            CallType.INCOMING -> R.drawable.ic_contact_incoming
        },
        typeLabelRes = when (type) {
            CallType.INCOMING -> R.string.contact_history_incoming
            CallType.OUTGOING -> R.string.contact_history_outgoing
            CallType.MISSED -> R.string.contact_history_missed
            CallType.BLOCKED -> R.string.contact_history_blocked
            CallType.REJECTED -> R.string.contact_history_rejected
        },
        timestampMillis = timestampMillis,
        durationSeconds = durationSeconds
    )

    private fun normalizeKey(number: String): String {
        val digits = number.filter { it.isDigit() }
        return if (digits.length > 10) digits.takeLast(10) else digits
    }

    private companion object {
        const val MAX_RECENT_LOGS = 2
        const val CALL_LOG_RETRY_COUNT = 16
        const val CALL_LOG_RETRY_DELAY_MS = 400L
        const val FRESH_CALL_WINDOW_MS = 120_000L
        const val AFTER_CALL_TAG = "AfterCall"
    }
}
