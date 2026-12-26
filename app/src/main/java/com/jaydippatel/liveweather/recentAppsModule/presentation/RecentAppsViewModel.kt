package com.jaydippatel.liveweather.recentAppsModule.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsConstants
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsError
import com.jaydippatel.liveweather.recentAppsModule.core.RecentAppsResult
import com.jaydippatel.liveweather.recentAppsModule.domain.usecase.ClearRecentAppsUseCase
import com.jaydippatel.liveweather.recentAppsModule.domain.usecase.LaunchRecentAppUseCase
import com.jaydippatel.liveweather.recentAppsModule.domain.usecase.LoadRecentAppsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class RecentAppsViewModel @Inject constructor(
    private val loadRecentAppsUseCase: LoadRecentAppsUseCase,
    private val launchRecentAppUseCase: LaunchRecentAppUseCase,
    private val clearRecentAppsUseCase: ClearRecentAppsUseCase,
    private val mapper: RecentAppsUiMapper
) : ViewModel() {

    private val _uiState = MutableStateFlow(RecentAppsUiState())
    val uiState: StateFlow<RecentAppsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<RecentAppsEvent>()
    val events: SharedFlow<RecentAppsEvent> = _events.asSharedFlow()

    fun reload() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.apps.isEmpty()) }
            when (val result = loadRecentAppsUseCase(RecentAppsConstants.OVERVIEW_LIMIT)) {
                is RecentAppsResult.Success -> {
                    _uiState.value = RecentAppsUiState(
                        isLoading = false,
                        apps = mapper.map(result.data.apps),
                        usageAccessGranted = result.data.usageAccessGranted
                    )
                }
                is RecentAppsResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun launchApp(packageName: String, launch: (String) -> Unit) {
        viewModelScope.launch {
            when (val result = launchRecentAppUseCase(packageName)) {
                is RecentAppsResult.Success -> launch(result.data)
                is RecentAppsResult.Error -> {
                    if (result.error is RecentAppsError.AppUnavailable) {
                        reload()
                    }
                    _events.emit(RecentAppsEvent.LaunchFailed)
                }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            clearRecentAppsUseCase()
            reload()
        }
    }

    fun onClose() {
        viewModelScope.launch { _events.emit(RecentAppsEvent.CloseScreen) }
    }

    fun onAllApps() {
        viewModelScope.launch { _events.emit(RecentAppsEvent.OpenAllApps) }
    }

    fun onHome() {
        viewModelScope.launch { _events.emit(RecentAppsEvent.OpenHome) }
    }

    fun onGrantUsageAccess() {
        viewModelScope.launch { _events.emit(RecentAppsEvent.OpenUsageAccessSettings) }
    }
}
