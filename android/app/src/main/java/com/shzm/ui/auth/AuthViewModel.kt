package com.shzm.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shzm.domain.model.User
import com.shzm.domain.model.UserProfile
import com.shzm.domain.usecase.GetTokensUseCase
import com.shzm.domain.usecase.GetUserFlowUseCase
import com.shzm.domain.usecase.GetUserProfileUseCase
import com.shzm.domain.usecase.LoginUseCase
import com.shzm.domain.usecase.LogoutUseCase
import com.shzm.domain.usecase.RegisterUseCase
import com.shzm.domain.usecase.SyncHistoryUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class AuthViewModel(
    private val loginUseCase: LoginUseCase,
    private val registerUseCase: RegisterUseCase,
    private val logoutUseCase: LogoutUseCase,
    getTokensUseCase: GetTokensUseCase,
    private val getUserProfileUseCase: GetUserProfileUseCase,
    getUserFlowUseCase: GetUserFlowUseCase,
    private val syncHistoryUseCase: SyncHistoryUseCase
) : ViewModel() {

    val isAuthenticated: StateFlow<Boolean> = getTokensUseCase()
        .map { it != null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val currentUser: StateFlow<User?> = getUserFlowUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _isRefreshingProfile = MutableStateFlow(false)
    val isRefreshingProfile: StateFlow<Boolean> = _isRefreshingProfile.asStateFlow()

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            isAuthenticated.collect { authed ->
                if (authed) {
                    loadProfile()
                } else {
                    _userProfile.value = null
                }
            }
        }
    }

    fun loadProfile() {
        viewModelScope.launch {
            _isRefreshingProfile.value = true
            // Auto-sync any local guest discoveries to cloud account
            try {
                syncHistoryUseCase()
            } catch (_: Exception) {}

            val result = getUserProfileUseCase()
            if (result.isSuccess) {
                _userProfile.value = result.getOrNull()
            }
            _isRefreshingProfile.value = false
        }
    }

    fun login(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _uiState.value = AuthUiState(errorMessage = "Please fill in all fields")
            return
        }

        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = loginUseCase(email.trim(), pass)
            if (result.isSuccess) {
                try {
                    syncHistoryUseCase()
                } catch (_: Exception) {}
                _uiState.value = AuthUiState(successMessage = "Logged in successfully")
            } else {
                _uiState.value = AuthUiState(errorMessage = result.exceptionOrNull()?.message ?: "Login failed")
            }
        }
    }

    fun register(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _uiState.value = AuthUiState(errorMessage = "Please fill in all fields")
            return
        }

        viewModelScope.launch {
            _uiState.value = AuthUiState(isLoading = true)
            val result = registerUseCase(email.trim(), pass)
            if (result.isSuccess) {
                try {
                    syncHistoryUseCase()
                } catch (_: Exception) {}
                _uiState.value = AuthUiState(successMessage = "Account registered successfully")
            } else {
                _uiState.value = AuthUiState(errorMessage = result.exceptionOrNull()?.message ?: "Registration failed")
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
            _uiState.value = AuthUiState()
        }
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }
}
