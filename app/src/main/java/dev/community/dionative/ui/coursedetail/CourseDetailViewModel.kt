package dev.community.dionative.ui.coursedetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CourseDetailViewModel(
    private val trackId: String,
    private val dioRepository: DioRepository
) : ViewModel() {

    val track: StateFlow<CourseTrack?> = dioRepository.observeTrackById(trackId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    fun toggleFavorite() {
        viewModelScope.launch {
            dioRepository.toggleFavorite(trackId)
        }
    }

    class Factory(
        private val trackId: String,
        private val dioRepository: DioRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CourseDetailViewModel(trackId, dioRepository) as T
    }
}
