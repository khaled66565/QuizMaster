package com.example.data.repository

import android.content.Context
import com.example.data.demo.DemoBackend
import com.example.data.local.SessionPreferences
import com.example.data.local.SessionState
import com.example.data.model.AdminStatsResponse
import com.example.data.model.AttemptResultDto
import com.example.data.model.AuthResponse
import com.example.data.model.CourseDto
import com.example.data.model.CreateCourseRequest
import com.example.data.model.CreateOptionRequest
import com.example.data.model.CreateQuestionRequest
import com.example.data.model.CreateQuizRequest
import com.example.data.model.JoinCourseRequest
import com.example.data.model.LeaderboardResponse
import com.example.data.model.LoginRequest
import com.example.data.model.MyAttemptDto
import com.example.data.model.PaginatedUsersResponse
import com.example.data.model.PingResponse
import com.example.data.model.PublishQuizRequest
import com.example.data.model.QuestionDto
import com.example.data.model.QuizAnalyticsResponse
import com.example.data.model.QuizDto
import com.example.data.model.RegisterRequest
import com.example.data.model.SaveAnswerRequest
import com.example.data.model.SaveAnswerResponse
import com.example.data.model.StartQuizResponse
import com.example.data.model.SubmitQuizRequest
import com.example.data.model.SubmitQuizResponse
import com.example.data.model.UpdateMeRequest
import com.example.data.model.UpdatePasswordRequest
import com.example.data.model.UpdateUserActiveRequest
import com.example.data.model.UpdateUserRoleRequest
import com.example.data.model.UserDto
import com.example.data.remote.ApiClientProvider
import com.example.data.remote.ApiResult
import com.example.data.remote.QuizMasterApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Response
import java.io.File
import java.io.IOException

class QuizMasterRepository(
    private val context: Context,
    private val sessionPreferences: SessionPreferences,
    private val apiClientProvider: ApiClientProvider,
    private val demoBackend: DemoBackend
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val sessionFlow: Flow<SessionState> = sessionPreferences.sessionFlow

    @Volatile
    private var latestBaseUrl: String = SessionState.DEFAULT_BASE_URL

    init {
        scope.launch {
            sessionPreferences.sessionFlow.collect { state ->
                apiClientProvider.currentToken = state.token
                latestBaseUrl = state.baseUrl
            }
        }
    }

    private suspend fun getSessionSnapshot(): SessionState {
        val snapshot = sessionPreferences.sessionFlow.first()
        apiClientProvider.currentToken = snapshot.token
        latestBaseUrl = snapshot.baseUrl
        return snapshot
    }

    private suspend fun api(): QuizMasterApi {
        val snapshot = getSessionSnapshot()
        return apiClientProvider.getApi(snapshot.baseUrl)
    }

    private suspend fun <T> safeCall(
        clearOnUnauthorized: Boolean = true,
        call: suspend (QuizMasterApi) -> Response<T>
    ): ApiResult<T> {
        return try {
            val response = call(api())
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    ApiResult.Success(body)
                } else {
                    ApiResult.Error(response.code(), "Empty response from server")
                }
            } else {
                val message = apiClientProvider.extractErrorMessage(response)
                if (response.code() == 401 && clearOnUnauthorized) {
                    sessionPreferences.clearSession()
                }
                ApiResult.Error(response.code(), message, isUnauthorized = response.code() == 401)
            }
        } catch (e: IOException) {
            ApiResult.Error(
                code = 0,
                message = "Cannot reach server at $latestBaseUrl. Check network or Server URL."
            )
        } catch (e: Exception) {
            ApiResult.Error(
                code = -1,
                message = e.localizedMessage ?: "Unexpected error occurred."
            )
        }
    }

    suspend fun saveBaseUrl(url: String) {
        sessionPreferences.saveBaseUrl(url)
    }

    suspend fun setDarkTheme(isDark: Boolean) {
        sessionPreferences.saveDarkTheme(isDark)
    }

    // Demo quick login
    suspend fun loginDemo(role: String): AuthResponse {
        val auth = demoBackend.loginAsDemoRole(role)
        apiClientProvider.currentToken = auth.token
        sessionPreferences.saveSession(auth.token, auth.user, isDemoMode = true)
        return auth
    }

    // 1. Health & Auth
    suspend fun ping(): ApiResult<PingResponse> = safeCall(clearOnUnauthorized = false) {
        it.ping()
    }

    suspend fun login(email: String, password: String): ApiResult<AuthResponse> {
        val result = safeCall(clearOnUnauthorized = false) {
            it.login(LoginRequest(email.trim(), password))
        }
        if (result is ApiResult.Success) {
            apiClientProvider.currentToken = result.data.token
            sessionPreferences.saveSession(result.data.token, result.data.user, isDemoMode = false)
        }
        return result
    }

    suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String
    ): ApiResult<AuthResponse> {
        val result = safeCall(clearOnUnauthorized = false) {
            it.register(RegisterRequest(name.trim(), email.trim(), password, role))
        }
        if (result is ApiResult.Success) {
            apiClientProvider.currentToken = result.data.token
            sessionPreferences.saveSession(result.data.token, result.data.user, isDemoMode = false)
        }
        return result
    }

    suspend fun logout() {
        val snapshot = getSessionSnapshot()
        if (!snapshot.isDemoMode) {
            runCatching { api().logout() }
        }
        apiClientProvider.currentToken = null
        sessionPreferences.clearSession()
    }

    suspend fun updateMe(name: String): ApiResult<UserDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            val res = demoBackend.updateMe(snapshot.user.id, name)
            if (res is ApiResult.Success) sessionPreferences.updateUser(res.data)
            return res
        }
        val result = safeCall { it.updateMe(UpdateMeRequest(name.trim())) }
        if (result is ApiResult.Success) {
            sessionPreferences.updateUser(result.data)
        }
        return result
    }

    suspend fun updatePassword(currentPassword: String, newPassword: String): ApiResult<Boolean> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return ApiResult.Success(true)
        }
        val result = safeCall(clearOnUnauthorized = false) {
            it.updatePassword(UpdatePasswordRequest(currentPassword, newPassword))
        }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.ok)
            is ApiResult.Error -> result
        }
    }

    // 2. Courses
    suspend fun getMyCourses(): ApiResult<List<CourseDto>> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.getMyCourses(snapshot.user)
        }
        return safeCall { it.getMyCourses() }
    }

    suspend fun getAvailableCourses(): ApiResult<List<CourseDto>> {
        return safeCall { it.getAvailableCourses() }
    }

    suspend fun createCourse(title: String, description: String?): ApiResult<CourseDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.createCourse(snapshot.user, title, description)
        }
        return safeCall {
            val desc = description?.trim()?.takeIf { it.isNotEmpty() }
            it.createCourse(CreateCourseRequest(title.trim(), desc))
        }
    }

    suspend fun joinCourse(joinCode: String): ApiResult<CourseDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.joinCourse(snapshot.user, joinCode)
        }
        val result = safeCall { it.joinCourse(JoinCourseRequest(joinCode.trim())) }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.course)
            is ApiResult.Error -> result
        }
    }

    suspend fun getCourseQuizzes(courseId: Long): ApiResult<List<QuizDto>> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.getCourseQuizzes(snapshot.user, courseId)
        }
        return safeCall { it.getCourseQuizzes(courseId) }
    }

    suspend fun createQuiz(
        courseId: Long,
        title: String,
        timeLimitMin: Int,
        startsAt: Long,
        endsAt: Long,
        maxAttempts: Int,
        shuffle: Boolean
    ): ApiResult<QuizDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.createQuiz(
                snapshot.user, courseId, title, timeLimitMin, startsAt, endsAt, maxAttempts, shuffle
            )
        }
        return safeCall {
            it.createQuiz(
                courseId,
                CreateQuizRequest(
                    title = title.trim(),
                    timeLimitMin = timeLimitMin,
                    startsAt = startsAt,
                    endsAt = endsAt,
                    maxAttempts = maxAttempts,
                    shuffle = shuffle
                )
            )
        }
    }

    // 3. Quizzes & Questions
    suspend fun getAvailableQuizzes(): ApiResult<List<QuizDto>> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.getAvailableQuizzes(snapshot.user)
        }
        return safeCall { it.getAvailableQuizzes() }
    }

    suspend fun publishQuiz(quizId: Long, isPublished: Boolean): ApiResult<QuizDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.publishQuiz(quizId, isPublished, snapshot.user)
        }
        return safeCall { it.publishQuiz(quizId, PublishQuizRequest(isPublished)) }
    }

    suspend fun getQuizQuestions(quizId: Long): ApiResult<List<QuestionDto>> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.getQuizQuestions(quizId)
        }
        return safeCall { it.getQuizQuestions(quizId) }
    }

    suspend fun createQuestion(
        quizId: Long,
        text: String,
        type: String,
        points: Int,
        options: List<CreateOptionRequest>
    ): ApiResult<QuestionDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.createQuestion(quizId, text, type, points, options)
        }
        return safeCall {
            it.createQuestion(
                quizId,
                CreateQuestionRequest(
                    text = text.trim(),
                    type = type,
                    points = points,
                    options = options
                )
            )
        }
    }

    suspend fun deleteQuestion(questionId: Long): ApiResult<Boolean> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.deleteQuestion(questionId)
        }
        val result = safeCall { it.deleteQuestion(questionId) }
        return when (result) {
            is ApiResult.Success -> ApiResult.Success(result.data.ok)
            is ApiResult.Error -> result
        }
    }

    // 4. Taking a Quiz
    suspend fun startQuiz(quizId: Long): ApiResult<StartQuizResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.startQuiz(snapshot.user, quizId)
        }
        return safeCall { it.startQuiz(quizId) }
    }

    suspend fun saveAnswer(
        attemptId: Long,
        questionId: Long,
        optionId: Long
    ): ApiResult<SaveAnswerResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return when (val r = demoBackend.saveAnswer(attemptId, questionId, optionId)) {
                is ApiResult.Success -> ApiResult.Success(SaveAnswerResponse(r.data))
                is ApiResult.Error -> r
            }
        }
        return safeCall { it.saveAnswer(attemptId, SaveAnswerRequest(questionId, optionId)) }
    }

    suspend fun submitQuiz(attemptId: Long, timedOut: Boolean): ApiResult<SubmitQuizResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.submitQuiz(attemptId, timedOut)
        }
        return safeCall { it.submitQuiz(attemptId, SubmitQuizRequest(timedOut)) }
    }

    suspend fun getAttemptResult(attemptId: Long): ApiResult<AttemptResultDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.getAttemptResult(attemptId)
        }
        return safeCall { it.getAttemptResult(attemptId) }
    }

    suspend fun getMyAttempts(): ApiResult<List<MyAttemptDto>> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.getMyAttempts(snapshot.user)
        }
        return safeCall { it.getMyAttempts() }
    }

    // 5. Reports & Leaderboard
    suspend fun getQuizLeaderboard(quizId: Long): ApiResult<LeaderboardResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.getQuizLeaderboard(quizId, snapshot.user.id)
        }
        return safeCall { it.getQuizLeaderboard(quizId) }
    }

    suspend fun getQuizAnalytics(quizId: Long): ApiResult<QuizAnalyticsResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.getQuizAnalytics(quizId)
        }
        return safeCall { it.getQuizAnalytics(quizId) }
    }

    suspend fun exportQuizCsvFile(quizId: Long): ApiResult<File> = withContext(Dispatchers.IO) {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return@withContext demoBackend.exportCsvFile(quizId)
        }
        try {
            val response = api().exportQuizCsv(quizId)
            if (response.isSuccessful) {
                val body = response.body()
                    ?: return@withContext ApiResult.Error(response.code(), "Empty CSV response.")
                val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val outFile = File(exportDir, "quiz_${quizId}_results.csv")
                body.byteStream().use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                ApiResult.Success(outFile)
            } else {
                val message = apiClientProvider.extractErrorMessage(response)
                if (response.code() == 401) sessionPreferences.clearSession()
                ApiResult.Error(response.code(), message, response.code() == 401)
            }
        } catch (e: IOException) {
            ApiResult.Error(0, "Network error while exporting CSV.")
        } catch (e: Exception) {
            ApiResult.Error(-1, e.localizedMessage ?: "Failed to export CSV.")
        }
    }

    // 6. Admin
    suspend fun getAdminStats(): ApiResult<AdminStatsResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.getAdminStats()
        }
        return safeCall { it.getAdminStats() }
    }

    suspend fun getAdminUsers(
        activeOnly: Boolean,
        page: Int,
        perPage: Int = 20
    ): ApiResult<PaginatedUsersResponse> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode) {
            return demoBackend.getAdminUsers(activeOnly, page, perPage)
        }
        return safeCall {
            it.getAdminUsers(
                activeOnly = if (activeOnly) 1 else null,
                page = page,
                perPage = perPage
            )
        }
    }

    suspend fun setUserActive(userId: Long, isActive: Boolean): ApiResult<UserDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.setUserActive(snapshot.user.id, userId, isActive)
        }
        return safeCall { it.setUserActive(userId, UpdateUserActiveRequest(isActive)) }
    }

    suspend fun setUserRole(userId: Long, role: String): ApiResult<UserDto> {
        val snapshot = getSessionSnapshot()
        if (snapshot.isDemoMode && snapshot.user != null) {
            return demoBackend.setUserRole(snapshot.user.id, userId, role)
        }
        return safeCall { it.setUserRole(userId, UpdateUserRoleRequest(role)) }
    }
}
