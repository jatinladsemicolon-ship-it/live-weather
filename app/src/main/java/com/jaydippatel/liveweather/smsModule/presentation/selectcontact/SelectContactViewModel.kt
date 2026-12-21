package com.jaydippatel.liveweather.smsModule.presentation.selectcontact

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.core.ContactError
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveContactsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.SyncContactsUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveSmsSettingsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SelectContactViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeContactsUseCase: ObserveContactsUseCase,
    observeSmsSettingsUseCase: ObserveSmsSettingsUseCase,
    private val syncContactsUseCase: SyncContactsUseCase
) : ViewModel() {

    private val returnResult: Boolean =
        savedStateHandle.get<Boolean>(SelectContactActivity.EXTRA_RETURN_RESULT) == true
    private val existingKeys: Set<String> =
        savedStateHandle.get<ArrayList<String>>(SelectContactActivity.EXTRA_EXISTING_NUMBERS)
            .orEmpty()
            .map { SelectContactMapper.numberKey(it) }
            .filter { it.isNotBlank() }
            .toSet()
    private val screenTitle: String =
        savedStateHandle.get<String>(SelectContactActivity.EXTRA_TITLE).orEmpty()

    private val _uiState = MutableStateFlow(
        SelectContactUiState(
            title = screenTitle,
            showDone = returnResult &&
                    savedStateHandle.get<Boolean>(SelectContactActivity.EXTRA_SELECTION_MODE) == true,
            showGroup = !returnResult
        )
    )
    val uiState: StateFlow<SelectContactUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<SelectContactEvent>()
    val events: SharedFlow<SelectContactEvent> = _events.asSharedFlow()

    private var contacts: List<SelectContactPerson> = emptyList()
    private var coloredAvatars: Boolean = true
    private var query: String = ""
    private var selectionMode: Boolean =
        savedStateHandle.get<Boolean>(SelectContactActivity.EXTRA_SELECTION_MODE) == true
    private val selected = linkedMapOf<String, SelectContactPerson>()
    private var publishJob: Job? = null
    private var syncing: Boolean = false

    init {
        viewModelScope.launch {
            combine(
                observeContactsUseCase(),
                observeSmsSettingsUseCase()
            ) { raw, settings ->
                raw to settings.coloredAvatarsEnabled
            }.collect { (raw, colored) ->
                contacts = raw.mapNotNull(SelectContactMapper::toPerson)
                coloredAvatars = colored
                publish()
            }
        }
    }

    fun syncContacts() {
        if (syncing) return
        syncing = true
        publish()
        viewModelScope.launch {
            val result = syncContactsUseCase(force = contacts.isEmpty())
            syncing = false
            if (result is ContactResult.Error && result.error is ContactError.PermissionDenied) {
                emit(SelectContactEvent.ShowPermissionDenied)
            }
            publish()
        }
    }

    fun onQueryChanged(value: String) {
        query = value
        publish()
    }

    fun onGroupClicked() {
        if (returnResult) return
        selectionMode = true
        publish()
    }

    fun onPersonClicked(person: SelectContactPerson) {
        val key = SelectContactMapper.numberKey(person.number)
        if (key.isNotBlank() && existingKeys.contains(key)) {
            emit(SelectContactEvent.ShowMessage(ALREADY_ADDED))
            return
        }
        if (returnResult && !selectionMode) {
            emit(SelectContactEvent.ReturnSingle(person.name, person.number))
            return
        }
        if (selectionMode) {
            toggle(person)
            return
        }
        emit(SelectContactEvent.OpenCompose(person.name, person.number))
    }

    fun onSendToClicked(number: String) {
        val clean = number.trim()
        if (clean.isEmpty()) return
        onPersonClicked(
            SelectContactPerson(
                id = 0L,
                name = clean,
                number = clean,
                photoUri = null,
                isFavorite = false
            )
        )
    }

    fun onChipClicked(key: String) {
        selected.remove(key)
        publish()
    }

    fun onNextClicked() {
        if (selected.size < 2) {
            emit(SelectContactEvent.ShowMessage(NEED_TWO))
            return
        }
        emit(SelectContactEvent.OpenCreateGroup(selected.values.toList()))
    }

    fun onDoneClicked() {
        if (selected.isEmpty()) return
        emit(
            SelectContactEvent.ReturnMany(
                names = selected.values.map { it.name },
                numbers = selected.values.map { it.number }
            )
        )
    }

    private fun toggle(person: SelectContactPerson) {
        val key = SelectContactMapper.numberKey(person.number)
        if (selected.containsKey(key)) {
            selected.remove(key)
        } else {
            selected[key] = person
        }
        publish()
    }

    private fun publish() {
        publishJob?.cancel()
        val snapshot = contacts
        val currentQuery = query
        val keys = selected.keys.toSet()
        val selecting = selectionMode
        val colored = coloredAvatars
        val loading = syncing && snapshot.isEmpty()
        val title = screenTitle
        val returning = returnResult
        val chosen = selected.values.toList()
        publishJob = viewModelScope.launch {
            val items = SelectContactMapper.buildItems(
                contacts = snapshot,
                query = currentQuery,
                selectedKeys = keys,
                selectionVisible = selecting,
                coloredAvatars = colored
            )
            val letters = SelectContactMapper.indexLetters(items)
            val chips = chosen.map { person ->
                SelectContactChip(
                    key = SelectContactMapper.numberKey(person.number),
                    name = person.name,
                    initial = SelectContactMapper.initial(person.name),
                    avatarColorRes = SelectContactMapper.avatarColor(
                        person.name.ifBlank { person.number },
                        colored
                    )
                )
            }
            _uiState.value = SelectContactUiState(
                isLoading = loading,
                hasContacts = snapshot.isNotEmpty(),
                query = currentQuery,
                items = items,
                indexLetters = letters,
                chips = chips,
                title = title,
                showGroup = !returning && !selecting && snapshot.isNotEmpty(),
                showNext = !returning && selecting,
                nextEnabled = chosen.size >= 2,
                showDone = returning && selecting,
                doneEnabled = chosen.isNotEmpty(),
                coloredAvatars = colored
            )
        }
    }

    private fun emit(event: SelectContactEvent) {
        viewModelScope.launch { _events.emit(event) }
    }

    companion object {
        const val ALREADY_ADDED = "already_added"
        const val NEED_TWO = "need_two"
    }
}
