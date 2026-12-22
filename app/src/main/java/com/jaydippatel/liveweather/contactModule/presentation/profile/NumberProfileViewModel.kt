package com.jaydippatel.liveweather.contactModule.presentation.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.core.PhoneNumberNormalizer
import com.jaydippatel.liveweather.contactModule.domain.model.Contact
import com.jaydippatel.liveweather.contactModule.domain.usecase.BlockCallNumberUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DeleteCallLogUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.GetContactCallHistoryUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.MoveContactToBinUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveBlockedCallNumbersUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SearchContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ToggleFavoriteContactUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.UnblockCallNumberUseCase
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

@HiltViewModel
class NumberProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeBlockedCallNumbersUseCase: ObserveBlockedCallNumbersUseCase,
    private val searchContactsUseCase: SearchContactsUseCase,
    private val blockCallNumberUseCase: BlockCallNumberUseCase,
    private val unblockCallNumberUseCase: UnblockCallNumberUseCase,
    private val toggleFavoriteContactUseCase: ToggleFavoriteContactUseCase,
    private val moveContactToBinUseCase: MoveContactToBinUseCase,
    private val getContactCallHistoryUseCase: GetContactCallHistoryUseCase,
    private val deleteCallLogUseCase: DeleteCallLogUseCase
) : ViewModel() {

    val number: String = savedStateHandle.get<String>(NumberProfileActivity.EXTRA_NUMBER).orEmpty()
    val title: String = savedStateHandle.get<String>(NumberProfileActivity.EXTRA_TITLE)
        .orEmpty()
        .ifBlank { number }

    private val _uiState = MutableStateFlow(
        NumberProfileUiState(number = number, title = title)
    )
    val uiState: StateFlow<NumberProfileUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<NumberProfileEvent>()
    val events: SharedFlow<NumberProfileEvent> = _events.asSharedFlow()

    private var matchedContact: Contact? = null

    init {
        viewModelScope.launch {
            observeBlockedCallNumbersUseCase().collect { blocked ->
                val isBlocked = blocked.any { PhoneNumberNormalizer.areEqual(it.displayNumber, number) ||
                    PhoneNumberNormalizer.areEqual(it.normalizedNumber, number) }
                _uiState.update { it.copy(isBlocked = isBlocked) }
            }
        }
        refreshSavedState()
    }

    fun refreshSavedState() {
        if (number.isBlank()) return
        viewModelScope.launch {
            val match = when (val result = searchContactsUseCase(number)) {
                is ContactResult.Success -> result.data.firstOrNull { contact ->
                    PhoneNumberNormalizer.areEqual(contact.phoneNumber, number) ||
                        contact.phoneNumber2?.let { PhoneNumberNormalizer.areEqual(it, number) } == true ||
                        contact.extraNumbers.any { PhoneNumberNormalizer.areEqual(it, number) }
                }
                is ContactResult.Error -> null
            }
            matchedContact = match
            _uiState.update {
                it.copy(
                    isSaved = match != null,
                    savedContactId = match?.id,
                    isFavorite = match?.isFavorite == true,
                    photoUri = match?.photoUri?.takeIf { it.isNotBlank() }
                )
            }
        }
    }

    fun toggleFavorite() {
        val contactId = _uiState.value.savedContactId
        if (contactId == null) {
            emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_favorite_unsaved))
            return
        }
        val next = !_uiState.value.isFavorite
        viewModelScope.launch {
            when (toggleFavoriteContactUseCase(contactId, next)) {
                is ContactResult.Success -> {
                    _uiState.update { it.copy(isFavorite = next) }
                    emit(
                        NumberProfileEvent.ShowMessage(
                            if (next) {
                                R.string.contact_profile_favorite_saved
                            } else {
                                R.string.contact_profile_favorite_removed
                            }
                        )
                    )
                }
                is ContactResult.Error ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_block_failed))
            }
        }
    }

    fun deleteContact() {
        val contact = matchedContact
        if (contact?.id == null) {
            emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_favorite_unsaved))
            return
        }
        viewModelScope.launch {
            when (moveContactToBinUseCase(contact)) {
                is ContactResult.Success -> {
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_deleted))
                    emit(NumberProfileEvent.Close)
                }
                is ContactResult.Error ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_delete_failed))
            }
        }
    }

    fun blockNumber() {
        viewModelScope.launch {
            when (blockCallNumberUseCase(number, title.takeIf { it != number })) {
                is ContactResult.Success ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_blocked))
                is ContactResult.Error ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_block_failed))
            }
        }
    }

    fun unblockNumber() {
        viewModelScope.launch {
            when (unblockCallNumberUseCase(number)) {
                is ContactResult.Success ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_unblocked))
                is ContactResult.Error ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_profile_block_failed))
            }
        }
    }

    fun deleteCallHistory() {
        viewModelScope.launch {
            when (val history = getContactCallHistoryUseCase(number)) {
                is ContactResult.Error ->
                    emit(NumberProfileEvent.ShowMessage(R.string.contact_history_delete_failed))
                is ContactResult.Success -> {
                    val failed = history.data.any { log ->
                        deleteCallLogUseCase(log.id) is ContactResult.Error
                    }
                    emit(
                        NumberProfileEvent.ShowMessage(
                            if (failed) {
                                R.string.contact_history_delete_failed
                            } else {
                                R.string.contact_profile_history_deleted
                            }
                        )
                    )
                }
            }
        }
    }

    private fun emit(event: NumberProfileEvent) {
        viewModelScope.launch { _events.emit(event) }
    }
}
