package com.shieldnotify.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shieldnotify.app.data.PinManager
import com.shieldnotify.app.data.PinVerification
import com.shieldnotify.app.data.SettingsManager
import com.shieldnotify.app.domain.AppInfo
import com.shieldnotify.app.domain.AppRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

@HiltViewModel
class AppListViewModel @Inject constructor(
    private val appRepository: AppRepository,
    private val settingsManager: SettingsManager,
    private val pinManager: PinManager
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val apps: StateFlow<List<AppInfo>> = appRepository.getInstalledApps()
        .combine(_searchQuery) { appList, query ->
            if (query.isBlank()) {
                appList
            } else {
                appList.filter { it.appName.contains(query, ignoreCase = true) }
            }
        }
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

    val lockOnEveryOpen: StateFlow<Boolean> = settingsManager.lockOnEveryOpen
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun toggleAppProtection(packageName: String, isProtected: Boolean) {
        viewModelScope.launch {
            appRepository.toggleAppProtection(packageName, isProtected)
        }
    }

    fun toggleAppLock(packageName: String, isLocked: Boolean) {
        viewModelScope.launch {
            appRepository.toggleAppLock(packageName, isLocked)
        }
    }

    fun toggleGlobalService(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setGloballyEnabled(enabled)
        }
    }

    fun setLockOnEveryOpen(enabled: Boolean) {
        viewModelScope.launch {
            settingsManager.setLockOnEveryOpen(enabled)
        }
    }

    // --- App PIN -------------------------------------------------------------

    val isPinSet: StateFlow<Boolean> = pinManager.isPinSet
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    suspend fun verifyPin(pin: String): PinVerification = pinManager.verifyPin(pin)

    suspend fun savePin(pin: String): Boolean = pinManager.setPin(pin)

    suspend fun clearPin() = pinManager.clearPin()
}
