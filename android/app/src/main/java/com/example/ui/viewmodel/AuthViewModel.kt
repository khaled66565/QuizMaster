package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionState
import com.example.data.remote.ApiResult
import com.example.data.repository.QuizMasterRepository
import com.example.ui.components.PingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isRegisterMode: Boolean = false,
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val selectedRole: String = "student",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val pingState: PingUiState = PingUiState.Idle
)

class AuthViewModel(
    private val repository: QuizMasterRepository
) : ViewModel() {

    val sessionState: StateFlow<SessionState> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionState())

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        pingServer()
    }

    fun toggleMode(registerMode: Boolean) {
        _uiState.update { it.copy(isRegisterMode = registerMode, errorMessage = null) }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value, errorMessage = null) }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, errorMessage = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, errorMessage = null) }
    }

    fun onRoleChange(role: String) {
        _uiState.update { it.copy(selectedRole = role, errorMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun pingServer() {
        viewModelScope.launch {
            _uiState.update { it.copy(pingState = PingUiState.Checking) }
            when (val res = repository.ping()) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(pingState = PingUiState.Online(res.data.app))
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(pingState = PingUiState.Offline(res.message))
                    }
                }
            }
        }
    }

    fun saveServerUrlAndPing(url: String) {
        viewModelScope.launch {
            repository.saveBaseUrl(url)
            pingServer()
        }
    }

    fun loginAsDemoRole(role: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            repository.loginDemo(role)
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            repository.setDarkTheme(isDark)
        }
    }

    fun submit() {
        val state = _uiState.value
        val email = state.email.trim()
        val password = state.password
        val name = state.name.trim()

        if (state.isRegisterMode && name.length < 3) {
            _uiState.update { it.copy(errorMessage = "Name must be at least 3 characters.") }
            return
        }
        if (email.isBlank() || !email.contains("@")) {
            _uiState.update { it.copy(errorMessage = "Please enter a valid email address.") }
            return
        }
        if (password.length < 6) {
            _uiState.update {
                it.copy(
                    errorMessage = if (state.isRegisterMode) {
                        "Password must be at least 8 characters."
                    } else {
                        "Please enter your password."
                    }
                )
            }
            return
        }
        if (state.isRegisterMode && password.length < 8) {
            _uiState.update { it.copy(errorMessage = "Password must be at least 8 characters.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = if (state.isRegisterMode) {
                repository.register(name, email, password, state.selectedRole)
            } else {
                repository.login(email, password)
            }
            when (result) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isLoading = false, password = "", errorMessage = null)
                    }
                }
                is ApiResult.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    class Factory(private val repository: QuizMasterRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(repository) as T
        }
    }
}
