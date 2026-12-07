package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoLessonDao {
    @Query("SELECT * FROM video_lessons ORDER BY levelName ASC, lessonOrder ASC")
    fun getAllLessonsFlow(): Flow<List<VideoLesson>>

    @Query("SELECT * FROM video_lessons ORDER BY levelName ASC, lessonOrder ASC")
    suspend fun getAllLessonsOnce(): List<VideoLesson>

    @Query("SELECT * FROM video_lessons WHERE id = :lessonId LIMIT 1")
    suspend fun getLessonById(lessonId: Int): VideoLesson?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLessonsIgnore(lessons: List<VideoLesson>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLesson(lesson: VideoLesson)

    @Query("DELETE FROM video_lessons WHERE id = :lessonId")
    suspend fun deleteLessonById(lessonId: Int)

    // Individual Video Episodes inside each Lesson (#1, #2, ...)
    @Query("SELECT * FROM lesson_video_episodes ORDER BY lessonId ASC, videoOrder ASC")
    fun getAllEpisodesFlow(): Flow<List<LessonVideoEpisode>>

    @Query("SELECT * FROM lesson_video_episodes WHERE lessonId = :lessonId ORDER BY videoOrder ASC")
    suspend fun getEpisodesForLessonOnce(lessonId: Int): List<LessonVideoEpisode>

    @Query("SELECT * FROM lesson_video_episodes WHERE lessonId = :lessonId AND videoOrder = :videoOrder LIMIT 1")
    suspend fun getEpisodeOnce(lessonId: Int, videoOrder: Int): LessonVideoEpisode?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEpisodesIgnore(episodes: List<LessonVideoEpisode>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEpisode(episode: LessonVideoEpisode)

    @Query("DELETE FROM lesson_video_episodes WHERE lessonId = :lessonId AND videoOrder > :maxVideoOrder")
    suspend fun deleteEpisodesBeyondCount(lessonId: Int, maxVideoOrder: Int)

    @Query(
        "UPDATE lesson_video_episodes " +
            "SET watchCount = watchCount + 1, lastWatchedTimestamp = :timestamp " +
            "WHERE lessonId = :lessonId AND videoOrder = :videoOrder"
    )
    suspend fun incrementEpisodeWatchCount(
        lessonId: Int,
        videoOrder: Int,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query(
        "UPDATE video_lessons " +
            "SET totalVideosCount = :totalVideosCount, " +
            "completedVideosCount = :completedVideosCount, " +
            "watchCount = :aggregateWatchCount, " +
            "lastWatchedTimestamp = :timestamp " +
            "WHERE id = :lessonId"
    )
    suspend fun updateLessonVideoSummary(
        lessonId: Int,
        totalVideosCount: Int,
        completedVideosCount: Int,
        aggregateWatchCount: Int,
        timestamp: Long = System.currentTimeMillis()
    )

    @Query("UPDATE video_lessons SET completedVideosCount = 0, watchCount = 0, lastWatchedTimestamp = 0")
    suspend fun resetAllLessonSummaries()

    @Query("UPDATE lesson_video_episodes SET watchCount = 0, lastWatchedTimestamp = 0")
    suspend fun resetAllEpisodesProgress()

    // Pet Profile queries
    @Query("SELECT * FROM pet_profile WHERE id = 1 LIMIT 1")
    fun getPetProfileFlow(): Flow<PetProfile?>

    @Query("SELECT * FROM pet_profile WHERE id = 1 LIMIT 1")
    suspend fun getPetProfileOnce(): PetProfile?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePetProfile(pet: PetProfile)

    @Query("UPDATE pet_profile SET availableCakes = availableCakes + :cakesToAdd WHERE id = 1")
    suspend fun addCakes(cakesToAdd: Int)

    @Query("UPDATE pet_profile SET availableCakes = availableCakes - 1, fedCakesTotal = fedCakesTotal + 1 WHERE id = 1 AND availableCakes > 0")
    suspend fun feedOneCakeToPet(): Int
}
