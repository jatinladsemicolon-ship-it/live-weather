package com.jaydippatel.liveweather.contactModule.presentation.quickcall

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.contactModule.domain.usecase.AddQuickResponseUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.DeleteQuickResponseUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveQuickResponsesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class QuickCallViewModel @Inject constructor(
    observeQuickResponsesUseCase: ObserveQuickResponsesUseCase,
    private val addQuickResponseUseCase: AddQuickResponseUseCase,
    private val deleteQuickResponseUseCase: DeleteQuickResponseUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuickCallUiState())
    val uiState: StateFlow<QuickCallUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            observeQuickResponsesUseCase().collect { responses ->
                _uiState.value = QuickCallUiState(responses)
            }
        }
    }

    fun add(text: String) {
        viewModelScope.launch {
            addQuickResponseUseCase(text)
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            deleteQuickResponseUseCase(id)
        }
    }
}
