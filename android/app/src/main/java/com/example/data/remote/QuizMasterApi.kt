package com.example.data.remote

import com.example.data.model.AdminStatsResponse
import com.example.data.model.AttemptResultDto
import com.example.data.model.AuthResponse
import com.example.data.model.CourseDto
import com.example.data.model.CreateCourseRequest
import com.example.data.model.CreateQuestionRequest
import com.example.data.model.CreateQuizRequest
import com.example.data.model.JoinCourseRequest
import com.example.data.model.JoinCourseResponse
import com.example.data.model.LeaderboardResponse
import com.example.data.model.LoginRequest
import com.example.data.model.MyAttemptDto
import com.example.data.model.OkResponse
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
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface QuizMasterApi {

    // 1. Health & Authentication
    @GET("ping")
    suspend fun ping(): Response<PingResponse>

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<AuthResponse>

    @POST("auth/logout")
    suspend fun logout(): Response<OkResponse>

    @PUT("me")
    suspend fun updateMe(@Body request: UpdateMeRequest): Response<UserDto>

    @PUT("me/password")
    suspend fun updatePassword(@Body request: UpdatePasswordRequest): Response<OkResponse>

    // 2. Courses
    @GET("courses/mine")
    suspend fun getMyCourses(): Response<List<CourseDto>>

    @GET("courses/available")
    suspend fun getAvailableCourses(): Response<List<CourseDto>>

    @POST("courses")
    suspend fun createCourse(@Body request: CreateCourseRequest): Response<CourseDto>

    @POST("courses/join")
    suspend fun joinCourse(@Body request: JoinCourseRequest): Response<JoinCourseResponse>

    @GET("courses/{id}/quizzes")
    suspend fun getCourseQuizzes(@Path("id") courseId: Long): Response<List<QuizDto>>

    @POST("courses/{id}/quizzes")
    suspend fun createQuiz(
        @Path("id") courseId: Long,
        @Body request: CreateQuizRequest
    ): Response<QuizDto>

    // 3. Quizzes & Questions
    @GET("quizzes/available")
    suspend fun getAvailableQuizzes(): Response<List<QuizDto>>

    @PUT("quizzes/{id}/publish")
    suspend fun publishQuiz(
        @Path("id") quizId: Long,
        @Body request: PublishQuizRequest
    ): Response<QuizDto>

    @GET("quizzes/{id}/questions")
    suspend fun getQuizQuestions(@Path("id") quizId: Long): Response<List<QuestionDto>>

    @POST("quizzes/{id}/questions")
    suspend fun createQuestion(
        @Path("id") quizId: Long,
        @Body request: CreateQuestionRequest
    ): Response<QuestionDto>

    @DELETE("questions/{id}")
    suspend fun deleteQuestion(@Path("id") questionId: Long): Response<OkResponse>

    // 4. Taking a Quiz (Student)
    @POST("quizzes/{id}/start")
    suspend fun startQuiz(@Path("id") quizId: Long): Response<StartQuizResponse>

    @POST("attempts/{id}/answers")
    suspend fun saveAnswer(
        @Path("id") attemptId: Long,
        @Body request: SaveAnswerRequest
    ): Response<SaveAnswerResponse>

    @POST("attempts/{id}/submit")
    suspend fun submitQuiz(
        @Path("id") attemptId: Long,
        @Body request: SubmitQuizRequest
    ): Response<SubmitQuizResponse>

    @GET("attempts/{id}/result")
    suspend fun getAttemptResult(@Path("id") attemptId: Long): Response<AttemptResultDto>

    @GET("attempts/mine")
    suspend fun getMyAttempts(): Response<List<MyAttemptDto>>

    // 5. Reports & Leaderboard
    @GET("quizzes/{id}/leaderboard")
    suspend fun getQuizLeaderboard(@Path("id") quizId: Long): Response<LeaderboardResponse>

    @GET("quizzes/{id}/analytics")
    suspend fun getQuizAnalytics(@Path("id") quizId: Long): Response<QuizAnalyticsResponse>

    @Headers("Accept: text/csv, application/json")
    @GET("quizzes/{id}/export")
    suspend fun exportQuizCsv(@Path("id") quizId: Long): Response<ResponseBody>

    // 6. Admin
    @GET("admin/stats")
    suspend fun getAdminStats(): Response<AdminStatsResponse>

    @GET("admin/users")
    suspend fun getAdminUsers(
        @Query("active_only") activeOnly: Int? = null,
        @Query("page") page: Int = 1,
        @Query("per_page") perPage: Int = 20
    ): Response<PaginatedUsersResponse>

    @PUT("admin/users/{id}/active")
    suspend fun setUserActive(
        @Path("id") userId: Long,
        @Body request: UpdateUserActiveRequest
    ): Response<UserDto>

    @PUT("admin/users/{id}/role")
    suspend fun setUserRole(
        @Path("id") userId: Long,
        @Body request: UpdateUserRoleRequest
    ): Response<UserDto>
}
