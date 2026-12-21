package com.jaydippatel.liveweather.presentation.language

import androidx.annotation.DrawableRes

data class LanguageUiItem(
    val code: String,
    val nativeName: String,
    val secondaryName: String,
    val isDefault: Boolean,
    @DrawableRes val iconRes: Int,
    val isSelected: Boolean
)

data class LanguageUiState(
    val languages: List<LanguageUiItem> = emptyList(),
    val selectedCode: String = "",
    val isSaving: Boolean = false
)

sealed interface LanguageUiEvent {
    data class ApplyLocaleAndFinish(val languageCode: String) : LanguageUiEvent
    data object ShowSaveError : LanguageUiEvent
}

