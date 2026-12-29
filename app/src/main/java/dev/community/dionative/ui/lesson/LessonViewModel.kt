package dev.community.dionative.ui.lesson

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.community.dionative.data.local.PreferencesStorage
import dev.community.dionative.domain.model.CourseModule
import dev.community.dionative.domain.model.CourseTrack
import dev.community.dionative.domain.model.Lesson
import dev.community.dionative.domain.model.LessonStatus
import dev.community.dionative.domain.model.PlaybackSpeedOption
import dev.community.dionative.domain.repository.DioRepository
import dev.community.dionative.domain.repository.NoteRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LessonUiState(
    val track: CourseTrack? = null,
    val module: CourseModule? = null,
    val lesson: Lesson? = null,
    val previousLessonId: String? = null,
    val nextLessonId: String? = null,
    val playbackSpeed: PlaybackSpeedOption = PlaybackSpeedOption.X1,
    val noteSavedIndicator: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class LessonViewModel(
    private val trackId: String,
    initialLessonId: String,
    private val dioRepository: DioRepository,
    private val noteRepository: NoteRepository,
    private val preferencesStorage: PreferencesStorage
) : ViewModel() {

    private val currentLessonId = MutableStateFlow(initialLessonId)
    private val selectedSpeed = MutableStateFlow(PlaybackSpeedOption.X1)
    private val noteSavedIndicator = MutableStateFlow(false)

    private val _noteDraft = MutableStateFlow("")
    val noteDraft: StateFlow<String> = _noteDraft.asStateFlow()

    private var saveJob: Job? = null

    val uiState: StateFlow<LessonUiState> = combine(
        dioRepository.observeTrackById(trackId),
        currentLessonId,
        selectedSpeed,
        noteSavedIndicator
    ) { track, lessonId, speed, saved ->
        val allLessons = track?.allLessons.orEmpty()
        val currentIdx = allLessons.indexOfFirst { it.id == lessonId }
            .takeIf { it >= 0 } ?: 0
        val activeLesson = allLessons.getOrNull(currentIdx)
        val activeModule = track?.modules?.firstOrNull { mod ->
            mod.lessons.any { it.id == activeLesson?.id }
        }

        LessonUiState(
            track = track,
            module = activeModule,
            lesson = activeLesson,
            previousLessonId = allLessons.getOrNull(currentIdx - 1)?.id,
            nextLessonId = allLessons.getOrNull(currentIdx + 1)?.id,
            playbackSpeed = speed,
            noteSavedIndicator = saved
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = LessonUiState()
    )

    init {
        viewModelScope.launch {
            selectedSpeed.value = preferencesStorage.preferencesFlow.first().defaultPlaybackSpeed
        }
        viewModelScope.launch {
            currentLessonId.flatMapLatest { lessonId ->
                noteRepository.observeNoteForLesson(lessonId)
            }.collect { savedNote ->
                val text = savedNote?.content.orEmpty()
                if (saveJob?.isActive != true && _noteDraft.value != text) {
                    _noteDraft.value = text
                }
            }
        }
    }

    fun selectLesson(lessonId: String) {
        if (lessonId == currentLessonId.value) return
        noteSavedIndicator.value = false
        currentLessonId.value = lessonId
    }

    fun goToPreviousLesson() {
        uiState.value.previousLessonId?.let { selectLesson(it) }
    }

    fun goToNextLesson() {
        uiState.value.nextLessonId?.let { selectLesson(it) }
    }

    fun toggleLessonCompleted() {
        val lesson = uiState.value.lesson ?: return
        val newStatus = if (lesson.status == LessonStatus.COMPLETED) {
            LessonStatus.IN_PROGRESS
        } else {
            LessonStatus.COMPLETED
        }
        viewModelScope.launch {
            dioRepository.updateLessonStatus(trackId, lesson.id, newStatus)
        }
    }

    fun setPlaybackSpeed(speed: PlaybackSpeedOption) {
        selectedSpeed.value = speed
    }

    fun onNoteChanged(newContent: String) {
        _noteDraft.value = newContent
        noteSavedIndicator.value = false
        val currentTrack = uiState.value.track ?: return
        val currentLesson = uiState.value.lesson ?: return

        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(550L)
            noteRepository.saveNote(
                lessonId = currentLesson.id,
                lessonTitle = currentLesson.title,
                trackId = currentTrack.id,
                trackTitle = currentTrack.title,
                content = newContent
            )
            noteSavedIndicator.value = true
        }
    }

    class Factory(
        private val trackId: String,
        private val lessonId: String,
        private val dioRepository: DioRepository,
        private val noteRepository: NoteRepository,
        private val preferencesStorage: PreferencesStorage
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            LessonViewModel(trackId, lessonId, dioRepository, noteRepository, preferencesStorage) as T
    }
}
