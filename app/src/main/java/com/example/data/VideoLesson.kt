package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "video_lessons")
data class VideoLesson(
    @PrimaryKey val id: Int,
    val lessonOrder: Int,
    val title: String,
    val vietnameseTitle: String,
    val seriesName: String,
    val levelName: String,
    val pageUrl: String,
    val directVideoUrl: String = "",
    val durationLabel: String,
    val vocabularyWords: String,
    val totalVideosCount: Int = 0,
    val completedVideosCount: Int = 0,
    val watchCount: Int = 0,
    val requiredWatches: Int = 2,
    val lastWatchedTimestamp: Long = 0L,
    val badgeEmoji: String = "🌟"
) {
    /**
     * A Lesson (Lesson 1, Lesson 2, ...) inside a Level is completed ONLY when
     * ALL discovered Episodes inside it have been watched at least 2 times each.
     */
    val isCompletedTwoWatches: Boolean
        get() = totalVideosCount > 0 && completedVideosCount >= totalVideosCount
}

/**
 * Represents an individual Episode (Episode 1, Episode 2, ..., Episode N) inside a Lesson.
 * - Hierarchy: Level (Level 1..6) => Lesson (Lesson 1..M) => Episode (Episode 1..N).
 * - Every Episode must be watched 2 times (watchCount >= 2) to earn its 2 stars (⭐⭐)
 *   and unlock the next Episode in that Lesson.
 */
@Entity(
    tableName = "lesson_video_episodes",
    primaryKeys = ["lessonId", "videoOrder"]
)
data class LessonVideoEpisode(
    val lessonId: Int,
    val videoOrder: Int, // 1-based Episode order inside the Lesson: 1, 2, 3, ..., N
    val videoTitle: String,
    val watchCount: Int = 0,
    val requiredWatches: Int = 2,
    val lastWatchedTimestamp: Long = 0L
) {
    val isCompletedTwoWatches: Boolean
        get() = watchCount >= requiredWatches

    /**
     * Stars earned from this Episode: 1 star per completed watch, up to 2 stars (⭐⭐)
     * when the Episode has been watched 2 times.
     */
    val starsEarned: Int
        get() = watchCount.coerceIn(0, requiredWatches)
}
