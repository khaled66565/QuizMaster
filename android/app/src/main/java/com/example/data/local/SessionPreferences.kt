package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.UserDto
import com.squareup.moshi.Moshi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "quiz_master_prefs")

data class SessionState(
    val token: String? = null,
    val user: UserDto? = null,
    val baseUrl: String = DEFAULT_BASE_URL,
    val isDemoMode: Boolean = false,
    val isDarkTheme: Boolean = false
) {
    val isLoggedIn: Boolean get() = !token.isNullOrBlank() && user != null

    companion object {
        const val DEFAULT_BASE_URL = "http://127.0.0.1:8000/api"
    }
}

class SessionPreferences(
    private val context: Context,
    moshi: Moshi
) {
    private val userAdapter = moshi.adapter(UserDto::class.java)

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USER_JSON = stringPreferencesKey("user_json")
        val BASE_URL = stringPreferencesKey("api_base_url")
        val IS_DEMO_MODE = booleanPreferencesKey("is_demo_mode")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
    }

    val sessionFlow: Flow<SessionState> = context.dataStore.data.map { prefs ->
        val token = prefs[Keys.TOKEN]
        val userJson = prefs[Keys.USER_JSON]
        val user = if (!userJson.isNullOrBlank()) {
            runCatching { userAdapter.fromJson(userJson) }.getOrNull()
        } else {
            null
        }
        val baseUrl = normalizeBaseUrl(prefs[Keys.BASE_URL] ?: SessionState.DEFAULT_BASE_URL)
        val isDemo = prefs[Keys.IS_DEMO_MODE] ?: false
        val isDark = prefs[Keys.IS_DARK_THEME] ?: false
        SessionState(
            token = token,
            user = user,
            baseUrl = baseUrl,
            isDemoMode = isDemo,
            isDarkTheme = isDark
        )
    }

    suspend fun saveSession(token: String, user: UserDto, isDemoMode: Boolean = false) {
        val json = userAdapter.toJson(user)
        context.dataStore.edit { prefs ->
            prefs[Keys.TOKEN] = token
            prefs[Keys.USER_JSON] = json
            prefs[Keys.IS_DEMO_MODE] = isDemoMode
        }
    }

    suspend fun updateUser(user: UserDto) {
        val json = userAdapter.toJson(user)
        context.dataStore.edit { prefs ->
            prefs[Keys.USER_JSON] = json
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.TOKEN)
            prefs.remove(Keys.USER_JSON)
            prefs[Keys.IS_DEMO_MODE] = false
        }
    }

    suspend fun saveBaseUrl(url: String) {
        val normalized = normalizeBaseUrl(url)
        context.dataStore.edit { prefs ->
            prefs[Keys.BASE_URL] = normalized
        }
    }

    suspend fun saveDarkTheme(isDark: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_DARK_THEME] = isDark
        }
    }

    companion object {
        fun normalizeBaseUrl(raw: String): String {
            var cleaned = raw.trim().trimEnd('/')
            if (cleaned.isEmpty()) return SessionState.DEFAULT_BASE_URL
            if (!cleaned.startsWith("http://") && !cleaned.startsWith("https://")) {
                cleaned = "http://$cleaned"
            }
            val afterScheme = cleaned.substringAfter("://")
            if (!afterScheme.contains("/")) {
                cleaned = "$cleaned/api"
            }
            return cleaned
        }
    }
}
