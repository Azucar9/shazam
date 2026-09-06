package com.shzm.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shzm.data.local.SecureTokenStorage
import com.shzm.domain.model.User
import com.shzm.domain.usecase.LogoutUseCase
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val tokenStorage: SecureTokenStorage,
    private val logoutUseCase: LogoutUseCase
) : ViewModel() {

    val user: StateFlow<User?> = tokenStorage.userFlow

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
        }
    }
}
