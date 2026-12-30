package dev.community.dionative.ui.coursedetail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.repository.DioRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CourseDetailViewModel(
    private val trackId: String,
    private val dioRepository: DioRepository,
    private val onEnsureModulesLoaded: (suspend (String) -> Result<Unit>)? = null
) : ViewModel() {

    val track: StateFlow<CourseTrack?> = dioRepository.observeTrackById(trackId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null
        )

    private val _isLoadingModules = MutableStateFlow(false)
    val isLoadingModules: StateFlow<Boolean> = _isLoadingModules.asStateFlow()

    init {
        refreshModules()
    }

    fun refreshModules() {
        val loader = onEnsureModulesLoaded ?: return
        viewModelScope.launch {
            _isLoadingModules.value = true
            loader(trackId)
            _isLoadingModules.value = false
        }
    }

    fun toggleFavorite() {
        viewModelScope.launch {
            dioRepository.toggleFavorite(trackId)
        }
    }

    class Factory(
        private val trackId: String,
        private val dioRepository: DioRepository,
        private val onEnsureModulesLoaded: (suspend (String) -> Result<Unit>)? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            CourseDetailViewModel(trackId, dioRepository, onEnsureModulesLoaded) as T
    }
}
