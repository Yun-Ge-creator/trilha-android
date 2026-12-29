package dev.community.dionative.ui.courses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.community.dionative.domain.model.CourseFilter
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CoursesUiState(
    val query: String = "",
    val selectedFilter: CourseFilter = CourseFilter.ALL,
    val tracks: List<CourseTrack> = emptyList()
)

class CoursesViewModel(
    private val dioRepository: DioRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(CourseFilter.ALL)

    val uiState: StateFlow<CoursesUiState> = combine(
        dioRepository.observeTracks(),
        query,
        selectedFilter
    ) { allTracks, q, filter ->
        val trimmed = q.trim().lowercase()
        val filtered = allTracks.filter { track ->
            val matchesFilter = when (filter) {
                CourseFilter.ALL -> true
                CourseFilter.IN_PROGRESS -> track.isInProgress
                CourseFilter.COMPLETED -> track.isCompleted
                CourseFilter.FAVORITES -> track.isFavorite
            }
            val matchesQuery = trimmed.isEmpty() ||
                track.title.lowercase().contains(trimmed) ||
                track.subtitle.lowercase().contains(trimmed) ||
                track.category.lowercase().contains(trimmed)
            matchesFilter && matchesQuery
        }

        CoursesUiState(
            query = q,
            selectedFilter = filter,
            tracks = filtered
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CoursesUiState()
    )

    fun onQueryChanged(newQuery: String) {
        query.value = newQuery
    }

    fun onFilterSelected(filter: CourseFilter) {
        selectedFilter.value = filter
    }

    fun toggleFavorite(trackId: String) {
        viewModelScope.launch {
            dioRepository.toggleFavorite(trackId)
        }
    }

    class Factory(
        private val dioRepository: DioRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CoursesViewModel(dioRepository) as T
    }
}
