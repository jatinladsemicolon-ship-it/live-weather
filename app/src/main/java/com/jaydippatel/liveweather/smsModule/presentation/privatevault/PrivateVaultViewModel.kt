package com.jaydippatel.liveweather.smsModule.presentation.privatevault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.smsModule.core.SmsResult
import com.jaydippatel.liveweather.smsModule.domain.model.PrivateVaultStatus
import com.jaydippatel.liveweather.smsModule.domain.usecase.ClearVaultPinUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.ObservePrivateVaultStatusUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetPrivateBiometricUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetPrivatePinUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetRecoveryEmailUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.SetSecurityQuestionUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.VerifyPrivatePinUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.VerifyRecoveryEmailUseCase
import com.jaydippatel.liveweather.smsModule.domain.usecase.VerifySecurityAnswerUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class PrivateVaultViewModel @Inject constructor(
    observePrivateVaultStatusUseCase: ObservePrivateVaultStatusUseCase,
    private val setPrivatePinUseCase: SetPrivatePinUseCase,
    private val verifyPrivatePinUseCase: VerifyPrivatePinUseCase,
    private val setPrivateBiometricUseCase: SetPrivateBiometricUseCase,
    private val setSecurityQuestionUseCase: SetSecurityQuestionUseCase,
    private val verifySecurityAnswerUseCase: VerifySecurityAnswerUseCase,
    private val setRecoveryEmailUseCase: SetRecoveryEmailUseCase,
    private val verifyRecoveryEmailUseCase: VerifyRecoveryEmailUseCase,
    private val clearVaultPinUseCase: ClearVaultPinUseCase
) : ViewModel() {

    val vaultStatus: StateFlow<PrivateVaultStatus?> = observePrivateVaultStatusUseCase()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    private val _pinState = MutableStateFlow(PinUiState())
    val pinState: StateFlow<PinUiState> = _pinState.asStateFlow()

    private val _events = MutableSharedFlow<PrivateVaultEvent>(extraBufferCapacity = 1)
    val events: SharedFlow<PrivateVaultEvent> = _events.asSharedFlow()

    private val currentDigits = StringBuilder()
    private var pendingNewPin: String? = null

    init {
        viewModelScope.launch {
            vaultStatus.collect { status ->
                _pinState.update { it.copy(vaultStatus = status) }
            }
        }
    }

    fun initPinMode(mode: PinMode) {
        currentDigits.clear()
        pendingNewPin = null
        _pinState.update {
            it.copy(
                mode = mode,
                enteredLength = 0,
                isConfirmStep = false,
                errorResId = null
            )
        }
    }

    fun onDigitPressed(digit: Char) {
        if (currentDigits.length >= PIN_LENGTH) return
        currentDigits.append(digit)
        _pinState.update {
            it.copy(enteredLength = currentDigits.length, errorResId = null)
        }
        if (currentDigits.length == PIN_LENGTH) {
            handleCompletePin(currentDigits.toString())
        }
    }

    fun onBackspacePressed() {
        if (currentDigits.isEmpty()) return
        currentDigits.deleteCharAt(currentDigits.length - 1)
        _pinState.update {
            it.copy(enteredLength = currentDigits.length, errorResId = null)
        }
    }

    fun onBiometricSucceeded() {
        emitEvent(PrivateVaultEvent.OpenPrivateConversations)
    }

    fun saveSecurityQuestion(question: String, answer: String, openVaultAfter: Boolean) {
        viewModelScope.launch {
            when (setSecurityQuestionUseCase(question, answer)) {
                is SmsResult.Success -> {
                    if (openVaultAfter) {
                        emitEvent(PrivateVaultEvent.OpenPrivateConversations)
                    } else {
                        emitEvent(PrivateVaultEvent.FinishWithSuccess)
                    }
                }
                is SmsResult.Error -> emitEvent(PrivateVaultEvent.ShowMessage(R.string.sms_security_save_failed))
            }
        }
    }

    fun verifySecurityAnswer(answer: String) {
        viewModelScope.launch {
            when (val result = verifySecurityAnswerUseCase(answer)) {
                is SmsResult.Success -> {
                    if (result.data) {
                        emitEvent(PrivateVaultEvent.OpenResetPin)
                    } else {
                        emitEvent(PrivateVaultEvent.ShowMessage(R.string.sms_security_wrong_answer))
                    }
                }
                is SmsResult.Error -> emitEvent(PrivateVaultEvent.ShowMessage(R.string.sms_security_wrong_answer))
            }
        }
    }

    fun saveRecoveryEmail(email: String, continueToQuestion: Boolean) {
        viewModelScope.launch {
            when (setRecoveryEmailUseCase(email)) {
                is SmsResult.Success -> {
                    if (continueToQuestion) {
                        emitEvent(PrivateVaultEvent.OpenSecurityQuestionSetup)
                    } else {
                        emitEvent(PrivateVaultEvent.FinishWithSuccess)
                    }
                }
                is SmsResult.Error -> emitEvent(PrivateVaultEvent.ShowMessage(R.string.sms_recovery_email_invalid))
            }
        }
    }

    fun verifyRecoveryEmail(email: String) {
        viewModelScope.launch {
            when (val result = verifyRecoveryEmailUseCase(email)) {
                is SmsResult.Success -> {
                    if (result.data) {
                        emitEvent(PrivateVaultEvent.OpenResetPin)
                    } else {
                        emitEvent(PrivateVaultEvent.ShowMessage(R.string.sms_recovery_email_mismatch))
                    }
                }
                is SmsResult.Error -> emitEvent(PrivateVaultEvent.ShowMessage(R.string.sms_recovery_email_mismatch))
            }
        }
    }

    fun setBiometricEnabled(enabled: Boolean) {
        viewModelScope.launch {
            setPrivateBiometricUseCase(enabled)
        }
    }

    fun clearVault() {
        viewModelScope.launch {
            when (clearVaultPinUseCase()) {
                is SmsResult.Success -> emitEvent(PrivateVaultEvent.VaultCleared)
                is SmsResult.Error -> Unit
            }
        }
    }

    private fun handleCompletePin(pin: String) {
        val state = _pinState.value
        when (state.mode) {
            PinMode.UNLOCK -> verifyPin(pin)
            PinMode.SETUP,
            PinMode.CHANGE -> {
                if (!state.isConfirmStep) {
                    pendingNewPin = pin
                    currentDigits.clear()
                    _pinState.update {
                        it.copy(
                            isConfirmStep = true,
                            enteredLength = 0,
                            errorResId = null
                        )
                    }
                } else if (pin == pendingNewPin) {
                    savePin(pin, state.mode)
                } else {
                    pendingNewPin = null
                    currentDigits.clear()
                    _pinState.update {
                        it.copy(
                            isConfirmStep = false,
                            enteredLength = 0,
                            errorResId = R.string.sms_pin_mismatch_error
                        )
                    }
                }
            }
        }
    }

    private fun verifyPin(pin: String) {
        viewModelScope.launch {
            when (val result = verifyPrivatePinUseCase(pin)) {
                is SmsResult.Success -> {
                    if (result.data) {
                        emitEvent(PrivateVaultEvent.OpenPrivateConversations)
                    } else {
                        currentDigits.clear()
                        _pinState.update {
                            it.copy(
                                enteredLength = 0,
                                errorResId = R.string.sms_pin_incorrect_error
                            )
                        }
                    }
                }
                is SmsResult.Error -> {
                    currentDigits.clear()
                    _pinState.update {
                        it.copy(
                            enteredLength = 0,
                            errorResId = R.string.sms_pin_incorrect_error
                        )
                    }
                }
            }
        }
    }

    private fun savePin(pin: String, mode: PinMode) {
        viewModelScope.launch {
            when (setPrivatePinUseCase(pin)) {
                is SmsResult.Success -> {
                    if (mode == PinMode.SETUP) {
                        val status = vaultStatus.value
                        when {
                            status?.recoveryEmail.isNullOrBlank() ->
                                emitEvent(PrivateVaultEvent.OpenRecoveryEmailSetup)
                            status?.securityQuestion.isNullOrBlank() || status?.hasSecurityAnswer != true ->
                                emitEvent(PrivateVaultEvent.OpenSecurityQuestionSetup)
                            else -> emitEvent(PrivateVaultEvent.FinishWithSuccess)
                        }
                    } else {
                        emitEvent(PrivateVaultEvent.FinishWithSuccess)
                    }
                }
                is SmsResult.Error -> {
                    currentDigits.clear()
                    _pinState.update {
                        it.copy(
                            enteredLength = 0,
                            errorResId = R.string.sms_pin_incorrect_error
                        )
                    }
                }
            }
        }
    }

    private fun emitEvent(event: PrivateVaultEvent) {
        _events.tryEmit(event)
    }

    private companion object {
        const val PIN_LENGTH = 4
    }
}
