package com.jaydippatel.liveweather.contactModule.presentation.recyclebin

import androidx.annotation.ColorRes

data class RecycleBinRow(
    val id: String,
    val name: String,
    val photoUri: String?,
    val avatarLetter: String,
    @param:ColorRes val avatarColorRes: Int,
    val daysLeft: Int?
)

data class RecycleBinUiState(
    val autoDeleteEnabled: Boolean = false,
    val rows: List<RecycleBinRow> = emptyList()
)

sealed interface RecycleBinEvent {
    data class ShowMessage(val message: String) : RecycleBinEvent
}
