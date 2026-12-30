package dev.community.dionative.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.community.dionative.domain.model.DataSourceMode
import dev.community.dionative.domain.model.PlaybackSpeedOption
import dev.community.dionative.domain.model.PlayerQualityPreference
import dev.community.dionative.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "dio_native_preferences"
)

class PreferencesStorage(private val context: Context) {

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            dataSourceMode = prefs[KEY_DATA_SOURCE_MODE]
                ?.let { runCatching { DataSourceMode.valueOf(it) }.getOrNull() }
                ?: DataSourceMode.DEMO,
            playerQuality = prefs[KEY_PLAYER_QUALITY]
                ?.let { runCatching { PlayerQualityPreference.valueOf(it) }.getOrNull() }
                ?: PlayerQualityPreference.AUTO,
            defaultPlaybackSpeed = prefs[KEY_PLAYBACK_SPEED]
                ?.let { runCatching { PlaybackSpeedOption.valueOf(it) }.getOrNull() }
                ?: PlaybackSpeedOption.X1,
            preferExternalYouTube = prefs[KEY_PREFER_EXTERNAL_YT] ?: false,
            customApiBaseUrl = prefs[KEY_API_BASE_URL] ?: "https://web.dio.me/api/",
            customTracksEndpoint = prefs[KEY_TRACKS_ENDPOINT] ?: "",
            customCompleteMethod = prefs[KEY_COMPLETE_METHOD] ?: "POST",
            customCompleteEndpointTemplate = prefs[KEY_COMPLETE_TEMPLATE] ?: ""
        )
    }

    suspend fun setDataSourceMode(mode: DataSourceMode) {
        context.userPreferencesDataStore.edit { it[KEY_DATA_SOURCE_MODE] = mode.name }
    }

    suspend fun setPlayerQuality(quality: PlayerQualityPreference) {
        context.userPreferencesDataStore.edit { it[KEY_PLAYER_QUALITY] = quality.name }
    }

    suspend fun setDefaultPlaybackSpeed(speed: PlaybackSpeedOption) {
        context.userPreferencesDataStore.edit { it[KEY_PLAYBACK_SPEED] = speed.name }
    }

    suspend fun setPreferExternalYouTube(prefer: Boolean) {
        context.userPreferencesDataStore.edit { it[KEY_PREFER_EXTERNAL_YT] = prefer }
    }

    suspend fun setCustomEndpointConfig(baseUrl: String, tracksEndpoint: String) {
        context.userPreferencesDataStore.edit {
            it[KEY_API_BASE_URL] = baseUrl.trim().ifBlank { "https://web.dio.me/api/" }
            it[KEY_TRACKS_ENDPOINT] = tracksEndpoint.trim()
        }
    }

    suspend fun setCustomCompleteEndpointConfig(method: String, endpointTemplate: String) {
        context.userPreferencesDataStore.edit {
            it[KEY_COMPLETE_METHOD] = method.trim().uppercase().ifBlank { "POST" }
            it[KEY_COMPLETE_TEMPLATE] = endpointTemplate.trim()
        }
    }

    companion object {
        private val KEY_DATA_SOURCE_MODE = stringPreferencesKey("data_source_mode")
        private val KEY_PLAYER_QUALITY = stringPreferencesKey("player_quality")
        private val KEY_PLAYBACK_SPEED = stringPreferencesKey("playback_speed")
        private val KEY_PREFER_EXTERNAL_YT = booleanPreferencesKey("prefer_external_yt")
        private val KEY_API_BASE_URL = stringPreferencesKey("custom_api_base_url")
        private val KEY_TRACKS_ENDPOINT = stringPreferencesKey("custom_tracks_endpoint")
        private val KEY_COMPLETE_METHOD = stringPreferencesKey("custom_complete_method")
        private val KEY_COMPLETE_TEMPLATE = stringPreferencesKey("custom_complete_template")
    }
}
