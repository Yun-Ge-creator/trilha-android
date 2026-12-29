package dev.community.dionative.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.data.local.SessionStorage
import dev.community.dionative.domain.model.AuthSession
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.DataSourceMode
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val userName: String = "Estudante",
    val dataSourceMode: DataSourceMode = DataSourceMode.DEMO,
    val isAuthenticated: Boolean = false,
    val continueTrack: CourseTrack? = null,
    val continueLesson: Lesson? = null,
    val recentTracks: List<CourseTrack> = emptyList(),
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null
)

class HomeViewModel(
    private val dioRepository: DioRepository,
    preferencesStorage: PreferencesStorage,
    sessionStorage: SessionStorage
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<HomeUiState> = combine(
        dioRepository.observeTracks(),
        preferencesStorage.preferencesFlow,
        sessionStorage.session,
        isRefreshing,
        statusMessage
    ) { tracks, prefs, session: AuthSession, refreshing, message ->
        val featuredTrack = tracks.firstOrNull { it.isInProgress }
            ?: tracks.firstOrNull { !it.isCompleted }
            ?: tracks.firstOrNull()
        val featuredLesson = featuredTrack?.nextLessonToResume()

        HomeUiState(
            userName = session.userDisplayName.ifBlank {
                if (prefs.dataSourceMode == DataSourceMode.DEMO) "Dev" else "Estudante DIO"
            },
            dataSourceMode = prefs.dataSourceMode,
            isAuthenticated = session.isAuthenticated,
            continueTrack = featuredTrack,
            continueLesson = featuredLesson,
            recentTracks = tracks,
            isRefreshing = refreshing,
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    fun refresh() {
        viewModelScope.launch {
            isRefreshing.value = true
            statusMessage.value = null
            val result = dioRepository.refreshTracks()
            result.onFailure { err ->
                statusMessage.value = err.message
            }
            isRefreshing.value = false
        }
    }

    fun dismissMessage() {
        statusMessage.value = null
    }

    class Factory(
        private val dioRepository: DioRepository,
        private val preferencesStorage: PreferencesStorage,
        private val sessionStorage: SessionStorage
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            HomeViewModel(dioRepository, preferencesStorage, sessionStorage) as T
    }
}
