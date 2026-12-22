package com.jaydippatel.liveweather.presentation.tabs

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.searchModule.core.SearchOutcome
import com.jaydippatel.liveweather.searchModule.domain.model.UnifiedSearchResult
import com.jaydippatel.liveweather.searchModule.domain.usecase.UnifiedSearchUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RightDrawerViewModel @Inject constructor(
    private val unifiedSearchUseCase: UnifiedSearchUseCase,
    private val mapper: UnifiedSearchMapper
) : ViewModel() {

    private val _uiState = MutableStateFlow(RightDrawerUiState())
    val uiState: StateFlow<RightDrawerUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null
    private var lastResult: UnifiedSearchResult? = null
    private val collapsedSections = mutableSetOf<UnifiedSearchSection>()

    fun onQueryChanged(rawQuery: String) {
        val query = rawQuery.trim()
        searchJob?.cancel()
        if (query.isEmpty()) {
            lastResult = null
            collapsedSections.clear()
            _uiState.update {
                it.copy(
                    query = "",
                    isSearching = false,
                    items = emptyList(),
                    isEmpty = false,
                    isError = false
                )
            }
            return
        }

        if (query != _uiState.value.query) {
            collapsedSections.clear()
        }

        _uiState.update {
            it.copy(
                query = query,
                isSearching = true,
                isEmpty = false,
                isError = false
            )
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            runSearch(query)
        }
    }

    fun onPermissionsChanged(
        hasContactsPermission: Boolean,
        contactsOpenSettings: Boolean,
        hasSmsPermission: Boolean,
        smsOpenSettings: Boolean
    ) {
        _uiState.update {
            it.copy(
                hasContactsPermission = hasContactsPermission,
                contactsOpenSettings = contactsOpenSettings,
                hasSmsPermission = hasSmsPermission,
                smsOpenSettings = smsOpenSettings
            )
        }
        val query = _uiState.value.query
        if (query.isNotBlank()) {
            searchJob?.cancel()
            searchJob = viewModelScope.launch { runSearch(query) }
        }
    }

    fun toggleSection(section: UnifiedSearchSection) {
        if (!collapsedSections.add(section)) {
            collapsedSections.remove(section)
        }
        publishMappedResults()
    }

    private suspend fun runSearch(query: String) {
        when (val outcome = unifiedSearchUseCase(query)) {
            is SearchOutcome.Success -> {
                lastResult = outcome.data
                publishMappedResults(isSearching = false, isError = false)
            }
            is SearchOutcome.Error -> {
                lastResult = null
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        items = emptyList(),
                        isEmpty = false,
                        isError = true
                    )
                }
            }
        }
    }

    private fun publishMappedResults(
        isSearching: Boolean = _uiState.value.isSearching,
        isError: Boolean = _uiState.value.isError
    ) {
        val result = lastResult ?: return
        val state = _uiState.value
        val items = mapper.map(
            result = result,
            includeContacts = state.hasContactsPermission,
            includeSms = state.hasSmsPermission,
            collapsedSections = collapsedSections
        )
        _uiState.update {
            it.copy(
                isSearching = isSearching,
                items = items,
                isEmpty = items.isEmpty() &&
                    it.hasContactsPermission &&
                    it.hasSmsPermission,
                isError = isError
            )
        }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}
