package com.shieldnotify.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shieldnotify.app.data.SettingsManager
import com.shieldnotify.app.domain.AppInfo
import com.shieldnotify.app.domain.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AppListViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val settingsManager: SettingsManager
) : ViewModel() {

    val apps: StateFlow<List<AppInfo>> = appRepository.getInstalledApps()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val isGloballyEnabled: StateFlow<Boolean> = settingsManager.isGloballyEnabled
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = true
        )

    fun toggleAppProtection(packageName: String, isProtected: Boolean) {
        viewModelScope.launch {
            appRepository.toggleAppProtection(packageName, isProtected)
        }
    }

    fun toggleGlobalService(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setGloballyEnabled(enabled)
        }
    }
}
