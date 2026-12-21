package com.jaydippatel.liveweather.smsModule.presentation.quickreply

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.QuickMessage
import com.jaydippatel.liveweather.smsModule.domain.usecase.AddQuickMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.DeleteQuickMessageUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObserveQuickMessagesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface QuickMessageEvent {
    data class ShowMessage(@param:StringRes val messageResId: Int) : QuickMessageEvent
}

@HiltViewModel
class QuickMessageViewModel @Inject constructor(
    observeQuickMessagesUseCase: ObserveQuickMessagesUseCase,
    private val addQuickMessageUseCase: AddQuickMessageUseCase,
    private val deleteQuickMessageUseCase: DeleteQuickMessageUseCase
) : ViewModel() {

    val quickMessages: StateFlow<List<QuickMessage>> = observeQuickMessagesUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList()
        )

    private val _events = MutableSharedFlow<QuickMessageEvent>()
    val events: SharedFlow<QuickMessageEvent> = _events.asSharedFlow()

    fun addQuickMessage(text: String) {
        if (text.isBlank()) {
            viewModelScope.launch {
                _events.emit(QuickMessageEvent.ShowMessage(R.string.sms_quick_empty_error))
            }
            return
        }
        viewModelScope.launch {
            when (addQuickMessageUseCase(text)) {
                is SmsResult.Success -> Unit
                is SmsResult.Error -> _events.emit(
                    QuickMessageEvent.ShowMessage(R.string.sms_quick_save_error)
                )
            }
        }
    }

    fun deleteQuickMessage(id: String) {
        viewModelScope.launch {
            deleteQuickMessageUseCase(id)
        }
    }
}
