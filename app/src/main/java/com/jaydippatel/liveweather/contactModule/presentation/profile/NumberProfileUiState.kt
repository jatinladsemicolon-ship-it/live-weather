package com.jaydippatel.liveweather.contactModule.presentation.profile

import androidx.annotation.StringRes

data class NumberProfileUiState(
    val number: String = "",
    val title: String = "",
    val isSaved: Boolean = false,
    val savedContactId: Long? = null,
    val isFavorite: Boolean = false,
    val isBlocked: Boolean = false,
    val photoUri: String? = null
)

sealed interface NumberProfileEvent {
    data class ShowMessage(@param:StringRes val messageRes: Int) : NumberProfileEvent
    data object Close : NumberProfileEvent
}
