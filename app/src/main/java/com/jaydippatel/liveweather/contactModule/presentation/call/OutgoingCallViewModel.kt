package com.jaydippatel.liveweather.contactModule.presentation.call

import androidx.lifecycle.ViewModel
import com.jaydippatel.liveweather.contactModule.core.ContactResult
import com.jaydippatel.liveweather.contactModule.domain.usecase.ObserveDialerSettingsUseCase
import com.jaydippatel.liveweather.contactModule.domain.usecase.PlaceCallUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.first

@HiltViewModel
class OutgoingCallViewModel @Inject constructor(
    private val placeCallUseCase: PlaceCallUseCase,
    private val observeDialerSettingsUseCase: ObserveDialerSettingsUseCase
) : ViewModel() {

    suspend fun defaultSimSubId(): Int {
        return observeDialerSettingsUseCase().first().defaultSimSubId
    }

    suspend fun placeCall(number: String, subscriptionId: Int?): ContactResult<Unit> {
        return placeCallUseCase(number, subscriptionId)
    }
}
