package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionState
import com.example.data.model.AdminStatsResponse
import com.example.data.model.CourseDto
import com.example.data.model.MyAttemptDto
import com.example.data.model.PaginationMetaDto
import com.example.data.model.QuizDto
import com.example.data.model.UserDto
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

// 1. Courses ViewModel
data class CoursesUiState(
    val courses: List<CourseDto> = emptyList(),
    val availableCourses: List<CourseDto> = emptyList(),
    val isLoading: Boolean = false,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val actionSuccessMessage: String? = null
)

class CoursesViewModel(private val repository: QuizMasterRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(CoursesUiState())
    val uiState: StateFlow<CoursesUiState> = _uiState.asStateFlow()

    fun loadAvailableCourses() {
        viewModelScope.launch {
            when (val res = repository.getAvailableCourses()) {
                is ApiResult.Success -> _uiState.update { it.copy(availableCourses = res.data) }
                is ApiResult.Error -> Unit
            }
        }
    }

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getMyCourses()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(courses = res.data, isLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun createCourse(title: String, description: String?, onSuccess: () -> Unit) {
        if (title.trim().length < 2) {
            _uiState.update { it.copy(errorMessage = "Course title is required.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.createCourse(title, description)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            courses = listOf(res.data) + it.courses,
                            actionSuccessMessage = "Created course • Code: ${res.data.joinCode}"
                        )
                    }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.message)
                }
            }
        }
    }

    fun joinCourse(joinCode: String, onSuccess: () -> Unit) {
        if (joinCode.trim().isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Enter a join code.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.joinCourse(joinCode)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            courses = listOf(res.data) + it.courses.filterNot { c -> c.id == res.data.id },
                            actionSuccessMessage = "Joined ${res.data.title}"
                        )
                    }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = res.message)
                }
            }
        }
    }

    fun consumeMessages() {
        _uiState.update { it.copy(errorMessage = null, actionSuccessMessage = null) }
    }

    class Factory(private val repository: QuizMasterRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CoursesViewModel(repository) as T
    }
}

// 2. Quizzes Home & History ViewModel
data class QuizzesHomeUiState(
    val quizzes: List<QuizDto> = emptyList(),
    val attempts: List<MyAttemptDto> = emptyList(),
    val selectedStatusFilter: String = "all",
    val isLoadingQuizzes: Boolean = false,
    val isLoadingAttempts: Boolean = false,
    val errorMessage: String? = null
)

class QuizzesHomeViewModel(private val repository: QuizMasterRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(QuizzesHomeUiState())
    val uiState: StateFlow<QuizzesHomeUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        loadAvailableQuizzes()
        loadMyAttempts()
    }

    fun loadAvailableQuizzes() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingQuizzes = true, errorMessage = null) }
            when (val res = repository.getAvailableQuizzes()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(quizzes = res.data, isLoadingQuizzes = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingQuizzes = false, errorMessage = res.message)
                }
            }
        }
    }

    fun loadMyAttempts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAttempts = true) }
            when (val res = repository.getMyAttempts()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(attempts = res.data, isLoadingAttempts = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoadingAttempts = false, errorMessage = res.message)
                }
            }
        }
    }

    fun selectFilter(filter: String) {
        _uiState.update { it.copy(selectedStatusFilter = filter) }
    }

    class Factory(private val repository: QuizMasterRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            QuizzesHomeViewModel(repository) as T
    }
}

// 3. Profile ViewModel
data class ProfileUiState(
    val isUpdating: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false,
    val pingState: PingUiState = PingUiState.Idle
)

class ProfileViewModel(private val repository: QuizMasterRepository) : ViewModel() {
    val sessionState: StateFlow<SessionState> = repository.sessionFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionState())

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun updateName(name: String) {
        if (name.trim().length < 3) {
            _uiState.update { it.copy(message = "Name must be at least 3 characters.", isError = true) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, message = null) }
            when (val res = repository.updateMe(name)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isUpdating = false, message = "Profile updated.", isError = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isUpdating = false, message = res.message, isError = true)
                }
            }
        }
    }

    fun updatePassword(current: String, next: String, onSuccess: () -> Unit) {
        if (current.isEmpty() || next.length < 8) {
            _uiState.update {
                it.copy(message = "New password must be at least 8 characters.", isError = true)
            }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdating = true, message = null) }
            when (val res = repository.updatePassword(current, next)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(isUpdating = false, message = "Password updated.", isError = false)
                    }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isUpdating = false, message = res.message, isError = true)
                }
            }
        }
    }

    fun pingServer(newUrl: String? = null) {
        viewModelScope.launch {
            if (newUrl != null) repository.saveBaseUrl(newUrl)
            _uiState.update { it.copy(pingState = PingUiState.Checking) }
            when (val res = repository.ping()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(pingState = PingUiState.Online(res.data.app))
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(pingState = PingUiState.Offline(res.message))
                }
            }
        }
    }

    fun setDarkTheme(isDark: Boolean) {
        viewModelScope.launch {
            repository.setDarkTheme(isDark)
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    class Factory(private val repository: QuizMasterRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProfileViewModel(repository) as T
    }
}

// 4. Admin ViewModel
data class AdminUiState(
    val stats: AdminStatsResponse? = null,
    val users: List<UserDto> = emptyList(),
    val meta: PaginationMetaDto? = null,
    val activeOnly: Boolean = false,
    val currentPage: Int = 1,
    val isLoading: Boolean = false,
    val updatingUserId: Long? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AdminViewModel(private val repository: QuizMasterRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(AdminUiState())
    val uiState: StateFlow<AdminUiState> = _uiState.asStateFlow()

    init {
        refreshAll()
    }

    fun refreshAll() {
        loadStats()
        loadUsers(page = 1)
    }

    private fun loadStats() {
        viewModelScope.launch {
            when (val res = repository.getAdminStats()) {
                is ApiResult.Success -> _uiState.update { it.copy(stats = res.data) }
                is ApiResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun toggleActiveOnly(activeOnly: Boolean) {
        _uiState.update { it.copy(activeOnly = activeOnly) }
        loadUsers(page = 1)
    }

    fun loadUsers(page: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val activeFilter = _uiState.value.activeOnly
            when (val res = repository.getAdminUsers(activeFilter, page, perPage = 20)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        users = res.data.data,
                        meta = res.data.meta,
                        currentPage = res.data.meta.currentPage,
                        isLoading = false
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun setUserActive(userId: Long, isActive: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(updatingUserId = userId, errorMessage = null) }
            when (val res = repository.setUserActive(userId, isActive)) {
                is ApiResult.Success -> _uiState.update { state ->
                    state.copy(
                        updatingUserId = null,
                        users = state.users.map { if (it.id == userId) res.data else it },
                        infoMessage = "${res.data.name} is now ${if (res.data.isActive) "active" else "inactive"}."
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(updatingUserId = null, errorMessage = res.message)
                }
            }
        }
    }

    fun setUserRole(userId: Long, role: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(updatingUserId = userId, errorMessage = null) }
            when (val res = repository.setUserRole(userId, role)) {
                is ApiResult.Success -> _uiState.update { state ->
                    state.copy(
                        updatingUserId = null,
                        users = state.users.map { if (it.id == userId) res.data else it },
                        infoMessage = "Updated ${res.data.name} role to ${res.data.role}."
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(updatingUserId = null, errorMessage = res.message)
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }

    class Factory(private val repository: QuizMasterRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AdminViewModel(repository) as T
    }
}
