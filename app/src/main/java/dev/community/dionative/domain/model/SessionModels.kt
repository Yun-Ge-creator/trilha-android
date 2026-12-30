package dev.community.dionative.domain.model

enum class DataSourceMode(val title: String, val subtitle: String) {
    DEMO(
        title = "Modo Demo (Dados Locais)",
        subtitle = "Trilhas realistas com vídeos reais do YouTube para explorar 100% da interface."
    ),
    REAL(
        title = "Modo Real (Conta DIO.me)",
        subtitle = "Usa sua sessão autenticada + endpoints mapeados / fallback Headless WebView Scraper."
    )
}

enum class PlayerQualityPreference(val label: String) {
    AUTO("Automática (Recomendado)"),
    HIGH("Alta (720p / 1080p)"),
    DATA_SAVER("Economia de dados (360p / 480p)")
}

enum class PlaybackSpeedOption(val label: String, val rateValue: Float) {
    X1("1x", 1.0f),
    X1_25("1.25x", 1.25f),
    X1_5("1.5x", 1.5f),
    X2("2x", 2.0f)
}

data class AuthSession(
    val cookies: String = "",
    val bearerToken: String = "",
    val userDisplayName: String = "",
    val userId: String = "",
    val capturedAtEpochMs: Long = 0L
) {
    val isAuthenticated: Boolean
        get() = cookies.isNotBlank() || bearerToken.isNotBlank()
}

data class UserPreferences(
    val dataSourceMode: DataSourceMode = DataSourceMode.DEMO,
    val playerQuality: PlayerQualityPreference = PlayerQualityPreference.AUTO,
    val defaultPlaybackSpeed: PlaybackSpeedOption = PlaybackSpeedOption.X1,
    val preferExternalYouTube: Boolean = false,
    val customApiBaseUrl: String = "https://web.dio.me/api/",
    val customTracksEndpoint: String = "",
    val customCompleteMethod: String = "POST",
    val customCompleteEndpointTemplate: String = ""
)
