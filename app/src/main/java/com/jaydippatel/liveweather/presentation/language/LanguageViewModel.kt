package com.jaydippatel.liveweather.presentation.language

import android.content.res.Resources
import androidx.annotation.DrawableRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.R
import com.jaydippatel.liveweather.domain.model.AppLanguage
import com.jaydippatel.liveweather.domain.usecase.language.GetLanguagesUseCase
import com.jaydippatel.liveweather.domain.usecase.language.SaveLanguageUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class LanguageViewModel @Inject constructor(
    private val getLanguagesUseCase: GetLanguagesUseCase,
    private val saveLanguageUseCase: SaveLanguageUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(LanguageUiState())
    val uiState: StateFlow<LanguageUiState> = _uiState.asStateFlow()

    private val _uiEvent = MutableSharedFlow<LanguageUiEvent>()
    val uiEvent: SharedFlow<LanguageUiEvent> = _uiEvent.asSharedFlow()

    private val supportedLanguages: List<AppLanguage> = getLanguagesUseCase.getSupportedLanguages()
    private val deviceLanguageDisplayName: String = resolveDeviceLanguageName()

    init {
        loadInitialSelection()
    }

    private fun loadInitialSelection() {
        viewModelScope.launch {
            val savedCode = runCatching {
                getLanguagesUseCase.getSelectedLanguageCode().first()
            }.getOrDefault(AppLanguage.CODE_DEFAULT)

            updateSelection(savedCode)
        }
    }

    fun onLanguageSelected(code: String) {
        if (_uiState.value.selectedCode == code) return
        updateSelection(code)
    }

    fun onConfirmClicked() {
        val currentState = _uiState.value
        if (currentState.isSaving || currentState.selectedCode.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }

            saveLanguageUseCase(currentState.selectedCode)
                .onSuccess {
                    _uiEvent.emit(LanguageUiEvent.ApplyLocaleAndFinish(currentState.selectedCode))
                }
                .onFailure {
                    _uiState.update { it.copy(isSaving = false) }
                    _uiEvent.emit(LanguageUiEvent.ShowSaveError)
                }
        }
    }

    fun onBackPressDuringOnboarding() {
        viewModelScope.launch {
            val defaultCode = AppLanguage.CODE_DEFAULT
            saveLanguageUseCase(defaultCode)
            _uiEvent.emit(LanguageUiEvent.ApplyLocaleAndFinish(defaultCode))
        }
    }

    private fun updateSelection(selectedCode: String) {
        val items = supportedLanguages.map { language ->
            LanguageUiItem(
                code = language.code,
                nativeName = language.nativeName,
                secondaryName = if (language.isDefault) {
                    deviceLanguageDisplayName
                } else {
                    language.englishName
                },
                isDefault = language.isDefault,
                iconRes = mapFlagDrawable(language.code),
                isSelected = language.code == selectedCode
            )
        }
        _uiState.update {
            it.copy(
                languages = items,
                selectedCode = selectedCode
            )
        }
    }

    @DrawableRes
    private fun mapFlagDrawable(code: String): Int = when (code) {
        AppLanguage.CODE_DEFAULT -> R.drawable.ic_language_default
        "en" -> R.drawable.ic_flag_en
        "hi" -> R.drawable.ic_flag_hi
        "es" -> R.drawable.ic_flag_es
        "fr" -> R.drawable.ic_flag_fr
        "pt" -> R.drawable.ic_flag_pt
        "ko" -> R.drawable.ic_flag_ko
        "zh" -> R.drawable.ic_flag_zh
        "ar" -> R.drawable.ic_flag_ar
        "ru" -> R.drawable.ic_flag_ru
        "ur" -> R.drawable.ic_flag_ur
        "id" -> R.drawable.ic_flag_id
        "de" -> R.drawable.ic_flag_de
        "ja" -> R.drawable.ic_flag_ja
        "pcm" -> R.drawable.ic_flag_pcm
        "tr" -> R.drawable.ic_flag_tr
        "uz" -> R.drawable.ic_flag_uz
        "fil" -> R.drawable.ic_flag_fil
        "th" -> R.drawable.ic_flag_th
        else -> R.drawable.ic_language_default
    }

    private fun resolveDeviceLanguageName(): String {
        val systemLocale = Resources.getSystem().configuration.locales.let { locales ->
            if (locales.isEmpty) Locale.getDefault() else locales[0]
        }
        return systemLocale.getDisplayLanguage(Locale.ENGLISH)
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString() }
    }
}

