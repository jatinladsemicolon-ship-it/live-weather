package com.jaydippatel.liveweather.contactModule.presentation.dialer

data class KeypadMatchItem(
    val id: String,
    val title: String,
    val number: String,
    val photoUri: String?,
    val isSaved: Boolean
)

data class KeypadUiState(
    val number: String = "",
    val matches: List<KeypadMatchItem> = emptyList()
)

sealed interface KeypadEvent {
    data class PlaceCall(val number: String) : KeypadEvent
    data object PlaceFailed : KeypadEvent
}
