package dev.community.dionative.domain.model

enum class LessonStatus {
    COMPLETED,
    IN_PROGRESS,
    PENDING
}

enum class CourseFilter(val label: String) {
    ALL("Todas"),
    IN_PROGRESS("Em andamento"),
    COMPLETED("Concluídos"),
    FAVORITES("Favoritos")
}

data class LessonMaterial(
    val id: String,
    val title: String,
    val url: String,
    val type: String = "Link"
)

data class Lesson(
    val id: String,
    val moduleId: String,
    val trackId: String,
    val title: String,
    val description: String,
    val youtubeVideoId: String,
    val durationMinutes: Int,
    val status: LessonStatus = LessonStatus.PENDING,
    val materials: List<LessonMaterial> = emptyList(),
    val order: Int = 0,
    val lessonUrl: String = "",
    val videoUrl: String = ""
)

data class CourseModule(
    val id: String,
    val trackId: String,
    val title: String,
    val subtitle: String = "",
    val lessons: List<Lesson>,
    val reportedTotalCount: Int? = null,
    val reportedCompletedCount: Int? = null
) {
    val completedCount: Int
        get() = if (lessons.isNotEmpty()) {
            lessons.count { it.status == LessonStatus.COMPLETED }
        } else {
            reportedCompletedCount ?: 0
        }

    val totalCount: Int
        get() = if (lessons.isNotEmpty()) {
            lessons.size
        } else {
            reportedTotalCount ?: 0
        }

    val totalDurationMinutes: Int get() = lessons.sumOf { it.durationMinutes }
}

data class CourseTrack(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val level: String,
    val thumbnailUrl: String,
    val accentHex: Long = 0xFFE4105D,
    val isFavorite: Boolean = false,
    val modules: List<CourseModule> = emptyList(),
    val sourceUrl: String = "https://web.dio.me",
    val remoteSlug: String = ""
) {
    val allLessons: List<Lesson> get() = modules.flatMap { it.lessons }
    val totalLessons: Int get() = modules.sumOf { it.totalCount }
    val completedLessons: Int get() = modules.sumOf { it.completedCount }
    val totalDurationMinutes: Int get() = allLessons.sumOf { it.durationMinutes }

    val progressFraction: Float
        get() = if (totalLessons == 0) 0f else completedLessons.toFloat() / totalLessons.toFloat()

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)

    val isCompleted: Boolean
        get() = totalLessons > 0 && completedLessons == totalLessons

    val isInProgress: Boolean
        get() = !isCompleted && (completedLessons > 0 || allLessons.any { it.status == LessonStatus.IN_PROGRESS })

    /**
     * Picks the best next lesson to resume:
     * 1. First IN_PROGRESS lesson
     * 2. First PENDING lesson
     * 3. First lesson overall
     */
    fun nextLessonToResume(): Lesson? =
        allLessons.firstOrNull { it.status == LessonStatus.IN_PROGRESS }
            ?: allLessons.firstOrNull { it.status == LessonStatus.PENDING }
            ?: allLessons.firstOrNull()
}
