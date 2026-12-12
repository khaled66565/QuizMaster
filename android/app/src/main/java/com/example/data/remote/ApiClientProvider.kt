package com.example.data.remote

import com.example.data.local.SessionState
import com.example.data.model.ErrorEnvelope
import com.squareup.moshi.Moshi
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(
        val code: Int,
        val message: String,
        val isUnauthorized: Boolean = code == 401
    ) : ApiResult<Nothing>()
}

class ApiClientProvider(
    private val moshi: Moshi
) {
    @Volatile
    var currentToken: String? = null

    @Volatile
    private var cachedBaseUrl: String = SessionState.DEFAULT_BASE_URL

    @Volatile
    private var cachedApi: QuizMasterApi? = null

    private val errorEnvelopeAdapter = moshi.adapter(ErrorEnvelope::class.java)

    private val authAndHeadersInterceptor = Interceptor { chain ->
        val original = chain.request()
        val builder = original.newBuilder()
        if (original.header("Accept") == null) {
            builder.header("Accept", "application/json")
        }
        if (original.body != null && original.header("Content-Type") == null) {
            builder.header("Content-Type", "application/json")
        }
        val token = currentToken
        if (!token.isNullOrBlank()) {
            builder.header("Authorization", "Bearer $token")
        }
        chain.proceed(builder.build())
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BASIC
    }

    private val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(authAndHeadersInterceptor)
        .addInterceptor(loggingInterceptor)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    fun getApi(baseUrl: String): QuizMasterApi {
        val normalizedWithSlash = baseUrl.trimEnd('/') + "/"
        val existing = cachedApi
        if (existing != null && cachedBaseUrl == normalizedWithSlash) {
            return existing
        }
        return synchronized(this) {
            val recheck = cachedApi
            if (recheck != null && cachedBaseUrl == normalizedWithSlash) {
                recheck
            } else {
                val retrofit = Retrofit.Builder()
                    .baseUrl(normalizedWithSlash)
                    .client(okHttpClient)
                    .addConverterFactory(MoshiConverterFactory.create(moshi))
                    .build()
                val created = retrofit.create(QuizMasterApi::class.java)
                cachedBaseUrl = normalizedWithSlash
                cachedApi = created
                created
            }
        }
    }

    fun extractErrorMessage(response: Response<*>): String {
        val rawBody = try {
            response.errorBody()?.string()
        } catch (_: Exception) {
            null
        }
        if (!rawBody.isNullOrBlank()) {
            val parsed = runCatching { errorEnvelopeAdapter.fromJson(rawBody) }.getOrNull()
            val msg = parsed?.error?.message
            if (!msg.isNullOrBlank()) return msg

            val laravelMsg = runCatching {
                val json = org.json.JSONObject(rawBody)
                json.optString("message").takeIf { it.isNotBlank() }
            }.getOrNull()
            if (!laravelMsg.isNullOrBlank()) return laravelMsg
        }
        return when (response.code()) {
            400 -> "Invalid request. Please check your input."
            401 -> "Unauthorized. Please check your credentials."
            403 -> "You do not have permission for this action."
            404 -> "Requested item was not found."
            409 -> "Conflict: this action cannot be completed."
            429 -> "Too many requests. Please wait a moment."
            in 500..599 -> "Server error (${response.code()}). Please try again."
            else -> "Request failed (HTTP ${response.code()})."
        }
    }
}
