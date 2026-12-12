package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

// Error Envelope
@JsonClass(generateAdapter = true)
data class ErrorEnvelope(
    val error: ApiErrorBody? = null
)

@JsonClass(generateAdapter = true)
data class ApiErrorBody(
    val code: Int? = null,
    val message: String? = null
)

// Health
@JsonClass(generateAdapter = true)
data class PingResponse(
    val ok: Boolean,
    val app: String
)

// Auth & User
@JsonClass(generateAdapter = true)
data class UserDto(
    val id: Long,
    val name: String,
    val email: String,
    val role: String,
    @Json(name = "is_active") val isActive: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AuthResponse(
    val user: UserDto,
    val token: String
)

@JsonClass(generateAdapter = true)
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    val role: String
)

@JsonClass(generateAdapter = true)
data class LoginRequest(
    val email: String,
    val password: String
)

@JsonClass(generateAdapter = true)
data class UpdateMeRequest(
    val name: String
)

@JsonClass(generateAdapter = true)
data class UpdatePasswordRequest(
    @Json(name = "current_password") val currentPassword: String,
    @Json(name = "new_password") val newPassword: String
)

@JsonClass(generateAdapter = true)
data class OkResponse(
    val ok: Boolean
)

// Courses
@JsonClass(generateAdapter = true)
data class CourseDto(
    val id: Long,
    val title: String,
    val description: String? = null,
    @Json(name = "join_code") val joinCode: String,
    @Json(name = "instructor_name") val instructorName: String,
    @Json(name = "instructor_id") val instructorId: Long,
    @Json(name = "quiz_count") val quizCount: Int = 0
)

@JsonClass(generateAdapter = true)
data class CreateCourseRequest(
    val title: String,
    val description: String? = null
)

@JsonClass(generateAdapter = true)
data class JoinCourseRequest(
    @Json(name = "join_code") val joinCode: String
)

@JsonClass(generateAdapter = true)
data class JoinCourseResponse(
    val course: CourseDto
)

// Quizzes
@JsonClass(generateAdapter = true)
data class QuizDto(
    val id: Long,
    @Json(name = "course_id") val courseId: Long,
    @Json(name = "course_title") val courseTitle: String? = null,
    val title: String,
    @Json(name = "time_limit_min") val timeLimitMin: Int,
    @Json(name = "starts_at") val startsAt: Long,
    @Json(name = "ends_at") val endsAt: Long,
    @Json(name = "max_attempts") val maxAttempts: Int,
    val shuffle: Boolean = false,
    @Json(name = "is_published") val isPublished: Boolean = false,
    @Json(name = "question_count") val questionCount: Int = 0,
    @Json(name = "attempts_used") val attemptsUsed: Int = 0,
    val status: String = "draft"
)

@JsonClass(generateAdapter = true)
data class CreateQuizRequest(
    val title: String,
    @Json(name = "time_limit_min") val timeLimitMin: Int,
    @Json(name = "starts_at") val startsAt: Long,
    @Json(name = "ends_at") val endsAt: Long,
    @Json(name = "max_attempts") val maxAttempts: Int,
    val shuffle: Boolean
)

@JsonClass(generateAdapter = true)
data class PublishQuizRequest(
    @Json(name = "is_published") val isPublished: Boolean
)

// Questions & Options
@JsonClass(generateAdapter = true)
data class OptionDto(
    val id: Long,
    val text: String,
    @Json(name = "is_correct") val isCorrect: Boolean = false
)

@JsonClass(generateAdapter = true)
data class QuestionDto(
    val id: Long,
    val text: String,
    val type: String,
    val points: Int,
    val options: List<OptionDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateOptionRequest(
    val text: String,
    @Json(name = "is_correct") val isCorrect: Boolean
)

@JsonClass(generateAdapter = true)
data class CreateQuestionRequest(
    val text: String,
    val type: String,
    val points: Int,
    val options: List<CreateOptionRequest>
)

// Taking a Quiz
@JsonClass(generateAdapter = true)
data class SavedAnswerDto(
    @Json(name = "question_id") val questionId: Long,
    @Json(name = "option_id") val optionId: Long
)

@JsonClass(generateAdapter = true)
data class StartQuizResponse(
    @Json(name = "attempt_id") val attemptId: Long,
    @Json(name = "quiz_id") val quizId: Long,
    @Json(name = "started_at") val startedAt: Long,
    @Json(name = "ends_at") val endsAt: Long,
    @Json(name = "server_time") val serverTime: Long,
    val questions: List<QuestionDto> = emptyList(),
    @Json(name = "saved_answers") val savedAnswers: List<SavedAnswerDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class SaveAnswerRequest(
    @Json(name = "question_id") val questionId: Long,
    @Json(name = "option_id") val optionId: Long
)

@JsonClass(generateAdapter = true)
data class SaveAnswerResponse(
    val saved: Boolean
)

@JsonClass(generateAdapter = true)
data class SubmitQuizRequest(
    @Json(name = "timed_out") val timedOut: Boolean = false
)

@JsonClass(generateAdapter = true)
data class SubmitQuizResponse(
    @Json(name = "attempt_id") val attemptId: Long,
    val score: Double,
    val total: Double,
    val status: String
)

@JsonClass(generateAdapter = true)
data class AttemptAnswerResultDto(
    @Json(name = "question_id") val questionId: Long,
    val text: String,
    val points: Int,
    @Json(name = "selected_option_id") val selectedOptionId: Long? = null,
    @Json(name = "selected_option_text") val selectedOptionText: String? = null,
    @Json(name = "correct_option_id") val correctOptionId: Long? = null,
    @Json(name = "correct_option_text") val correctOptionText: String? = null,
    @Json(name = "is_correct") val isCorrect: Boolean
)

@JsonClass(generateAdapter = true)
data class AttemptResultDto(
    @Json(name = "attempt_id") val attemptId: Long,
    @Json(name = "quiz_id") val quizId: Long,
    @Json(name = "quiz_title") val quizTitle: String,
    val score: Double,
    val total: Double,
    val percent: Int,
    val correct: Int,
    val wrong: Int,
    @Json(name = "duration_sec") val durationSec: Int,
    val rank: Int? = null,
    val answers: List<AttemptAnswerResultDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class MyAttemptDto(
    @Json(name = "attempt_id") val attemptId: Long,
    @Json(name = "quiz_id") val quizId: Long,
    @Json(name = "quiz_title") val quizTitle: String,
    @Json(name = "course_title") val courseTitle: String,
    val score: Double,
    val total: Double,
    @Json(name = "submitted_at") val submittedAt: Long
)

// Leaderboard & Analytics
@JsonClass(generateAdapter = true)
data class LeaderboardEntryDto(
    val rank: Int,
    @Json(name = "user_name") val userName: String,
    val score: Double,
    @Json(name = "duration_sec") val durationSec: Int,
    @Json(name = "is_me") val isMe: Boolean = false
)

@JsonClass(generateAdapter = true)
data class LeaderboardResponse(
    val items: List<LeaderboardEntryDto> = emptyList(),
    val me: LeaderboardEntryDto? = null
)

@JsonClass(generateAdapter = true)
data class ScoreBucketDto(
    val range: String,
    val count: Int
)

@JsonClass(generateAdapter = true)
data class QuestionAnalyticsDto(
    @Json(name = "question_id") val questionId: Long,
    val text: String,
    @Json(name = "correct_rate") val correctRate: Double
)

@JsonClass(generateAdapter = true)
data class QuizAnalyticsResponse(
    @Json(name = "quiz_title") val quizTitle: String,
    val attempts: Int,
    val avg: Double,
    val max: Double,
    val min: Double,
    val distribution: List<ScoreBucketDto> = emptyList(),
    val questions: List<QuestionAnalyticsDto> = emptyList()
)

// Admin
@JsonClass(generateAdapter = true)
data class AdminStatsResponse(
    val users: Int,
    val courses: Int,
    val quizzes: Int
)

@JsonClass(generateAdapter = true)
data class PaginationMetaDto(
    @Json(name = "current_page") val currentPage: Int,
    @Json(name = "per_page") val perPage: Int,
    val total: Int,
    @Json(name = "last_page") val lastPage: Int
)

@JsonClass(generateAdapter = true)
data class PaginatedUsersResponse(
    val data: List<UserDto> = emptyList(),
    val meta: PaginationMetaDto
)

@JsonClass(generateAdapter = true)
data class UpdateUserActiveRequest(
    @Json(name = "is_active") val isActive: Boolean
)

@JsonClass(generateAdapter = true)
data class UpdateUserRoleRequest(
    val role: String
)
