package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AttemptResultDto
import com.example.data.model.CourseDto
import com.example.data.model.CreateOptionRequest
import com.example.data.model.LeaderboardResponse
import com.example.data.model.QuestionDto
import com.example.data.model.QuizAnalyticsResponse
import com.example.data.model.QuizDto
import com.example.data.model.StartQuizResponse
import com.example.data.model.SubmitQuizResponse
import com.example.data.remote.ApiResult
import com.example.data.repository.QuizMasterRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

// Course Detail ViewModel
data class CourseDetailUiState(
    val course: CourseDto? = null,
    val quizzes: List<QuizDto> = emptyList(),
    val isLoading: Boolean = false,
    val isCreatingQuiz: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class CourseDetailViewModel(
    private val repository: QuizMasterRepository,
    private val courseId: Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(CourseDetailUiState())
    val uiState: StateFlow<CourseDetailUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val coursesRes = repository.getMyCourses()
            val matchedCourse = (coursesRes as? ApiResult.Success)?.data?.firstOrNull { it.id == courseId }
            when (val quizzesRes = repository.getCourseQuizzes(courseId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        course = matchedCourse ?: it.course,
                        quizzes = quizzesRes.data,
                        isLoading = false
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(
                        course = matchedCourse ?: it.course,
                        isLoading = false,
                        errorMessage = quizzesRes.message
                    )
                }
            }
        }
    }

    fun createQuiz(
        title: String,
        timeLimitMin: Int,
        startsAt: Long,
        endsAt: Long,
        maxAttempts: Int,
        shuffle: Boolean,
        onCreated: (QuizDto) -> Unit
    ) {
        if (title.trim().length < 2) {
            _uiState.update { it.copy(errorMessage = "Quiz title is required.") }
            return
        }
        if (timeLimitMin <= 0 || maxAttempts <= 0) {
            _uiState.update { it.copy(errorMessage = "Time limit and max attempts must be > 0.") }
            return
        }
        if (endsAt <= startsAt) {
            _uiState.update { it.copy(errorMessage = "End time must be after start time.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isCreatingQuiz = true, errorMessage = null) }
            when (
                val res = repository.createQuiz(
                    courseId = courseId,
                    title = title,
                    timeLimitMin = timeLimitMin,
                    startsAt = startsAt,
                    endsAt = endsAt,
                    maxAttempts = maxAttempts,
                    shuffle = shuffle
                )
            ) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isCreatingQuiz = false,
                            quizzes = listOf(res.data) + it.quizzes,
                            successMessage = "Quiz created as draft. Add questions to publish."
                        )
                    }
                    onCreated(res.data)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isCreatingQuiz = false, errorMessage = res.message)
                }
            }
        }
    }

    fun togglePublish(quiz: QuizDto) {
        viewModelScope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            when (val res = repository.publishQuiz(quiz.id, !quiz.isPublished)) {
                is ApiResult.Success -> _uiState.update { state ->
                    state.copy(
                        quizzes = state.quizzes.map { if (it.id == quiz.id) res.data else it },
                        successMessage = if (res.data.isPublished) "Quiz published!" else "Quiz moved to draft."
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(errorMessage = res.message)
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    class Factory(
        private val repository: QuizMasterRepository,
        private val courseId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CourseDetailViewModel(repository, courseId) as T
    }
}

// Instructor Quiz Builder ViewModel
data class QuizBuilderUiState(
    val questions: List<QuestionDto> = emptyList(),
    val isPublished: Boolean = false,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null
)

class QuizBuilderViewModel(
    private val repository: QuizMasterRepository,
    private val quizId: Long,
    initialPublished: Boolean
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizBuilderUiState(isPublished = initialPublished))
    val uiState: StateFlow<QuizBuilderUiState> = _uiState.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getQuizQuestions(quizId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(questions = res.data, isLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun addQuestion(
        text: String,
        type: String,
        points: Int,
        options: List<CreateOptionRequest>,
        onSuccess: () -> Unit
    ) {
        if (text.trim().isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Question text cannot be empty.") }
            return
        }
        if (points <= 0) {
            _uiState.update { it.copy(errorMessage = "Points must be greater than 0.") }
            return
        }
        val cleanOptions = options.map { it.copy(text = it.text.trim()) }
        if (cleanOptions.any { it.text.isEmpty() }) {
            _uiState.update { it.copy(errorMessage = "All answer options must have text.") }
            return
        }
        if (type == "mcq" && cleanOptions.size !in 2..6) {
            _uiState.update { it.copy(errorMessage = "MCQ requires between 2 and 6 options.") }
            return
        }
        if (type == "tf" && cleanOptions.size != 2) {
            _uiState.update { it.copy(errorMessage = "True/False requires exactly 2 options.") }
            return
        }
        if (cleanOptions.count { it.isCorrect } != 1) {
            _uiState.update { it.copy(errorMessage = "Select exactly one correct answer.") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val res = repository.createQuestion(quizId, text, type, points, cleanOptions)) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            questions = it.questions + res.data,
                            successMessage = "Question added."
                        )
                    }
                    onSuccess()
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = res.message)
                }
            }
        }
    }

    fun deleteQuestion(questionId: Long) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val res = repository.deleteQuestion(questionId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        questions = it.questions.filterNot { q -> q.id == questionId },
                        successMessage = "Question deleted."
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = res.message)
                }
            }
        }
    }

    fun togglePublish() {
        val target = !_uiState.value.isPublished
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val res = repository.publishQuiz(quizId, target)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(
                        isSaving = false,
                        isPublished = res.data.isPublished,
                        successMessage = if (res.data.isPublished) "Quiz is now published!" else "Quiz unpublished (draft)."
                    )
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isSaving = false, errorMessage = res.message)
                }
            }
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, successMessage = null) }
    }

    class Factory(
        private val repository: QuizMasterRepository,
        private val quizId: Long,
        private val initialPublished: Boolean
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            QuizBuilderViewModel(repository, quizId, initialPublished) as T
    }
}

// Take Quiz ViewModel (Student Live Attempt)
enum class AnswerSyncStatus {
    IDLE, SAVING, SAVED, FAILED
}

data class TakeQuizUiState(
    val attempt: StartQuizResponse? = null,
    val currentQuestionIndex: Int = 0,
    val selectedAnswers: Map<Long, Long> = emptyMap(),
    val remainingMillis: Long = 0L,
    val syncStatus: AnswerSyncStatus = AnswerSyncStatus.IDLE,
    val isLoading: Boolean = true,
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
    val submissionResult: SubmitQuizResponse? = null
)

class TakeQuizViewModel(
    private val repository: QuizMasterRepository,
    private val quizId: Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(TakeQuizUiState())
    val uiState: StateFlow<TakeQuizUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var clockOffsetMs: Long = 0L
    private var hasTriggeredSubmit: Boolean = false

    init {
        startOrResume()
    }

    fun startOrResume() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.startQuiz(quizId)) {
                is ApiResult.Success -> {
                    val data = res.data
                    clockOffsetMs = data.serverTime - System.currentTimeMillis()
                    val restored = data.savedAnswers.associate { it.questionId to it.optionId }
                    val initialRemaining = (data.endsAt - data.serverTime).coerceAtLeast(0L)
                    _uiState.update {
                        it.copy(
                            attempt = data,
                            selectedAnswers = restored,
                            remainingMillis = initialRemaining,
                            isLoading = false
                        )
                    }
                    startCountdown(data.endsAt)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    private fun startCountdown(endsAt: Long) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                val nowServer = System.currentTimeMillis() + clockOffsetMs
                val remaining = (endsAt - nowServer).coerceAtLeast(0L)
                _uiState.update { it.copy(remainingMillis = remaining) }
                if (remaining <= 0L) {
                    if (!hasTriggeredSubmit) {
                        submitQuiz(timedOut = true)
                    }
                    break
                }
                delay(250L)
            }
        }
    }

    fun goToQuestion(index: Int) {
        val count = _uiState.value.attempt?.questions?.size ?: 0
        if (index in 0 until count) {
            _uiState.update { it.copy(currentQuestionIndex = index) }
        }
    }

    fun selectOption(questionId: Long, optionId: Long) {
        val attemptId = _uiState.value.attempt?.attemptId ?: return
        if (hasTriggeredSubmit) return

        _uiState.update {
            it.copy(
                selectedAnswers = it.selectedAnswers + (questionId to optionId),
                syncStatus = AnswerSyncStatus.SAVING,
                errorMessage = null
            )
        }
        viewModelScope.launch {
            when (val res = repository.saveAnswer(attemptId, questionId, optionId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(syncStatus = if (res.data.saved) AnswerSyncStatus.SAVED else AnswerSyncStatus.FAILED)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(syncStatus = AnswerSyncStatus.FAILED, errorMessage = res.message)
                }
            }
        }
    }

    fun submitQuiz(timedOut: Boolean = false) {
        val attemptId = _uiState.value.attempt?.attemptId ?: return
        if (hasTriggeredSubmit) return
        hasTriggeredSubmit = true
        timerJob?.cancel()

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            when (val res = repository.submitQuiz(attemptId, timedOut)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isSubmitting = false, submissionResult = res.data)
                }
                is ApiResult.Error -> {
                    hasTriggeredSubmit = false
                    _uiState.update {
                        it.copy(isSubmitting = false, errorMessage = res.message)
                    }
                }
            }
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        super.onCleared()
    }

    class Factory(
        private val repository: QuizMasterRepository,
        private val quizId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            TakeQuizViewModel(repository, quizId) as T
    }
}

// Attempt Result ViewModel
data class AttemptResultUiState(
    val result: AttemptResultDto? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class AttemptResultViewModel(
    private val repository: QuizMasterRepository,
    private val attemptId: Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(AttemptResultUiState())
    val uiState: StateFlow<AttemptResultUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getAttemptResult(attemptId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(result = res.data, isLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    class Factory(
        private val repository: QuizMasterRepository,
        private val attemptId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AttemptResultViewModel(repository, attemptId) as T
    }
}

// Leaderboard ViewModel
data class LeaderboardUiState(
    val data: LeaderboardResponse? = null,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

class LeaderboardViewModel(
    private val repository: QuizMasterRepository,
    private val quizId: Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(LeaderboardUiState())
    val uiState: StateFlow<LeaderboardUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getQuizLeaderboard(quizId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(data = res.data, isLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    class Factory(
        private val repository: QuizMasterRepository,
        private val quizId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LeaderboardViewModel(repository, quizId) as T
    }
}

// Analytics & CSV Export ViewModel
data class AnalyticsUiState(
    val analytics: QuizAnalyticsResponse? = null,
    val isLoading: Boolean = true,
    val isExporting: Boolean = false,
    val exportedCsvFile: File? = null,
    val errorMessage: String? = null
)

class AnalyticsViewModel(
    private val repository: QuizMasterRepository,
    private val quizId: Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(AnalyticsUiState())
    val uiState: StateFlow<AnalyticsUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = repository.getQuizAnalytics(quizId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(analytics = res.data, isLoading = false)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun exportCsv() {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, errorMessage = null) }
            when (val res = repository.exportQuizCsvFile(quizId)) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(isExporting = false, exportedCsvFile = res.data)
                }
                is ApiResult.Error -> _uiState.update {
                    it.copy(isExporting = false, errorMessage = res.message)
                }
            }
        }
    }

    fun consumeExportedFile() {
        _uiState.update { it.copy(exportedCsvFile = null) }
    }

    class Factory(
        private val repository: QuizMasterRepository,
        private val quizId: Long
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AnalyticsViewModel(repository, quizId) as T
    }
}
