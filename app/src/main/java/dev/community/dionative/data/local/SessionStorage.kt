package dev.community.dionative.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dev.community.dionative.domain.model.AuthSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stores DIO session cookies and captured Bearer/JWT tokens securely using
 * Android Jetpack Security EncryptedSharedPreferences (AES256-GCM / AES256-SIV).
 */
class SessionStorage(context: Context) {

    private val prefs: SharedPreferences = createEncryptedPrefs(context.applicationContext)

    private val _session = MutableStateFlow(readSession())
    val session: StateFlow<AuthSession> = _session.asStateFlow()

    fun currentSession(): AuthSession = _session.value

    fun saveSession(
        cookies: String,
        bearerToken: String = _session.value.bearerToken,
        userDisplayName: String = _session.value.userDisplayName,
        userId: String = _session.value.userId
    ) {
        val now = System.currentTimeMillis()
        prefs.edit()
            .putString(KEY_COOKIES, cookies.trim())
            .putString(KEY_BEARER_TOKEN, bearerToken.trim())
            .putString(KEY_USER_NAME, userDisplayName.trim())
            .putString(KEY_USER_ID, userId.trim())
            .putLong(KEY_CAPTURED_AT, now)
            .apply()
        _session.value = AuthSession(
            cookies = cookies.trim(),
            bearerToken = bearerToken.trim(),
            userDisplayName = userDisplayName.trim(),
            userId = userId.trim(),
            capturedAtEpochMs = now
        )
    }

    fun updateBearerToken(token: String) {
        val cleaned = token.removePrefix("Bearer ").removePrefix("bearer ").trim()
        if (cleaned.isBlank() || cleaned == _session.value.bearerToken) return
        saveSession(
            cookies = _session.value.cookies,
            bearerToken = cleaned,
            userDisplayName = _session.value.userDisplayName,
            userId = _session.value.userId
        )
    }

    fun updateUserId(userId: String) {
        val cleaned = userId.trim()
        if (cleaned.isBlank() || cleaned == _session.value.userId) return
        saveSession(
            cookies = _session.value.cookies,
            bearerToken = _session.value.bearerToken,
            userDisplayName = _session.value.userDisplayName,
            userId = cleaned
        )
    }

    fun clearSession() {
        prefs.edit().clear().apply()
        _session.value = AuthSession()
    }

    private fun readSession(): AuthSession = AuthSession(
        cookies = prefs.getString(KEY_COOKIES, "").orEmpty(),
        bearerToken = prefs.getString(KEY_BEARER_TOKEN, "").orEmpty(),
        userDisplayName = prefs.getString(KEY_USER_NAME, "").orEmpty(),
        userId = prefs.getString(KEY_USER_ID, "").orEmpty(),
        capturedAtEpochMs = prefs.getLong(KEY_CAPTURED_AT, 0L)
    )

    private fun createEncryptedPrefs(context: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                PREFS_FILE_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Fallback only if Keystore is unavailable on a broken emulator/ROM
            context.getSharedPreferences(PREFS_FILE_NAME, Context.MODE_PRIVATE)
        }
    }

    companion object {
        private const val PREFS_FILE_NAME = "dio_secure_session_prefs"
        private const val KEY_COOKIES = "session_cookies"
        private const val KEY_BEARER_TOKEN = "session_bearer_token"
        private const val KEY_USER_NAME = "session_user_name"
        private const val KEY_USER_ID = "session_user_id"
        private const val KEY_CAPTURED_AT = "session_captured_at"
    }
}
