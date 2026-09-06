package com.shzm.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.shzm.domain.model.AuthTokens
import com.shzm.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SecureTokenStorage(context: Context) {

    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "shzm_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Exception) {
        // Fallback for tests / environments where Keystore provider is not present
        context.getSharedPreferences("shzm_plain_prefs", Context.MODE_PRIVATE)
    }

    private val _tokensFlow = MutableStateFlow(getTokens())
    val tokensFlow: StateFlow<AuthTokens?> = _tokensFlow.asStateFlow()

    private val _userFlow = MutableStateFlow(getUser())
    val userFlow: StateFlow<User?> = _userFlow.asStateFlow()

    private val _serverUrlFlow = MutableStateFlow(getServerBaseUrl())
    val serverUrlFlow: StateFlow<String> = _serverUrlFlow.asStateFlow()

    fun saveTokens(tokens: AuthTokens) {
        prefs.edit()
            .putString(KEY_ACCESS_TOKEN, tokens.accessToken)
            .putString(KEY_REFRESH_TOKEN, tokens.refreshToken)
            .apply()
        _tokensFlow.value = tokens
    }

    fun getTokens(): AuthTokens? {
        val access = prefs.getString(KEY_ACCESS_TOKEN, null)
        val refresh = prefs.getString(KEY_REFRESH_TOKEN, null)
        return if (!access.isNullOrBlank() && !refresh.isNullOrBlank()) {
            AuthTokens(access, refresh)
        } else {
            null
        }
    }

    fun getAccessToken(): String? = prefs.getString(KEY_ACCESS_TOKEN, null)

    fun getRefreshToken(): String? = prefs.getString(KEY_REFRESH_TOKEN, null)

    fun saveUser(user: User) {
        prefs.edit()
            .putString(KEY_USER_ID, user.id)
            .putString(KEY_USER_EMAIL, user.email)
            .putString(KEY_USER_ROLE, user.role)
            .apply()
        _userFlow.value = user
    }

    fun getUser(): User? {
        val id = prefs.getString(KEY_USER_ID, null)
        val email = prefs.getString(KEY_USER_EMAIL, null)
        val role = prefs.getString(KEY_USER_ROLE, "USER") ?: "USER"
        return if (!id.isNullOrBlank() && !email.isNullOrBlank()) {
            User(id, email, role)
        } else {
            null
        }
    }

    fun clear() {
        prefs.edit()
            .remove(KEY_ACCESS_TOKEN)
            .remove(KEY_REFRESH_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_USER_ROLE)
            .apply()
        _tokensFlow.value = null
        _userFlow.value = null
    }

    fun getServerBaseUrl(): String {
        return prefs.getString(KEY_SERVER_URL, DEFAULT_BASE_URL) ?: DEFAULT_BASE_URL
    }

    fun saveServerBaseUrl(url: String) {
        val normalized = if (url.endsWith("/")) url else "$url/"
        prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
        _serverUrlFlow.value = normalized
    }

    companion object {
        const val DEFAULT_BASE_URL = "https://shzm-api.heybram.com/"
        private const val KEY_ACCESS_TOKEN = "access_token"
        private const val KEY_REFRESH_TOKEN = "refresh_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_ROLE = "user_role"
        private const val KEY_SERVER_URL = "server_url"
    }
}
