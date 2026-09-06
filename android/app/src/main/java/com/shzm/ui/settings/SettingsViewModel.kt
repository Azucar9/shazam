package com.shzm.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shzm.data.local.SecureTokenStorage
import com.shzm.domain.usecase.LogoutUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val tokenStorage: SecureTokenStorage,
    private val logoutUseCase: LogoutUseCase
) : ViewModel() {

    val serverUrl: StateFlow<String> = tokenStorage.serverUrlFlow

    val userEmail: String?
        get() = tokenStorage.getUser()?.email

    fun updateServerUrl(url: String) {
        tokenStorage.saveServerBaseUrl(url.trim())
    }

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
        }
    }
}
