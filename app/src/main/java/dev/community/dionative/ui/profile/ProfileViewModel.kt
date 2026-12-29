package dev.community.dionative.ui.profile

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import coil.Coil
import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.domain.model.AuthSession
import dev.community.dionative.domain.model.DataSourceMode
import dev.community.dionative.domain.model.PlaybackSpeedOption
import dev.community.dionative.domain.model.PlayerQualityPreference
import dev.community.dionative.domain.model.UserPreferences
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ProfileUiState(
    val session: AuthSession = AuthSession(),
    val preferences: UserPreferences = UserPreferences()
)

class ProfileViewModel(
    private val sessionStorage: SessionStorage,
    private val preferencesStorage: PreferencesStorage
) : ViewModel() {

    val uiState: StateFlow<ProfileUiState> = combine(
        sessionStorage.session,
        preferencesStorage.preferencesFlow
    ) { session, prefs ->
        ProfileUiState(session = session, preferences = prefs)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProfileUiState()
    )

    fun setDataSourceMode(mode: DataSourceMode) {
        viewModelScope.launch {
            preferencesStorage.setDataSourceMode(mode)
        }
    }

    fun setPlayerQuality(quality: PlayerQualityPreference) {
        viewModelScope.launch {
            preferencesStorage.setPlayerQuality(quality)
        }
    }

    fun setDefaultSpeed(speed: PlaybackSpeedOption) {
        viewModelScope.launch {
            preferencesStorage.setDefaultPlaybackSpeed(speed)
        }
    }

    fun setPreferExternalYouTube(prefer: Boolean) {
        viewModelScope.launch {
            preferencesStorage.setPreferExternalYouTube(prefer)
        }
    }

    fun logout() {
        sessionStorage.clearSession()
        runCatching {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        }
    }

    fun clearCache(context: Context) {
        runCatching {
            context.cacheDir.deleteRecursively()
            WebStorage.getInstance().deleteAllData()
            Coil.imageLoader(context).memoryCache?.clear()
        }
    }

    class Factory(
        private val sessionStorage: SessionStorage,
        private val preferencesStorage: PreferencesStorage
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProfileViewModel(sessionStorage, preferencesStorage) as T
    }
}
