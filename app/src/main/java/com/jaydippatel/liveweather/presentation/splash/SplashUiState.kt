package com.jaydippatel.liveweather.presentation.splash

sealed interface SplashUiEvent {
    data object NavigateToObPermission : SplashUiEvent
    data object NavigateToLocationPermission : SplashUiEvent
    data object NavigateToMain : SplashUiEvent
}
