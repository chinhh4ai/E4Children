package com.example.data

import kotlinx.coroutines.flow.Flow

data class EpisodeWatchRecordResult(
    val updatedEpisode: LessonVideoEpisode?,
    val updatedLesson: VideoLesson?,
    val cakesEarned: Int,
    val unlockedNextEpisodeInLesson: LessonVideoEpisode?,
    val completedEntireLesson: Boolean
)

class VideoLessonRepository(
    private val dao: VideoLessonDao,
    private val scraper: TiengAnhWebScraper = TiengAnhWebScraper()
) {
    val allLessonsFlow: Flow<List<VideoLesson>> = dao.getAllLessonsFlow()
    val allEpisodesFlow: Flow<List<LessonVideoEpisode>> = dao.getAllEpisodesFlow()
    val petProfileFlow: Flow<PetProfile?> = dao.getPetProfileFlow()

    suspend fun ensureSeeded() {
        val existingLessons = dao.getAllLessonsOnce()
        val defaults = TiengAnhWebScraper.defaultCuratedLessons()
        val lessons = if (existingLessons.isEmpty()) {
            dao.insertLessonsIgnore(defaults)
            defaults
        } else {
            val existingById = existingLessons.associateBy { it.id }
            val validIds = defaults.map { it.id }.toSet()
            for (oldLesson in existingLessons) {
                if (oldLesson.id !in validIds) {
                    dao.deleteLessonById(oldLesson.id)
                }
            }
            for (defaultLesson in defaults) {
                val prev = existingById[defaultLesson.id]
                if (prev == null) {
                    dao.upsertLesson(defaultLesson)
                } else if (
                    prev.lessonOrder != defaultLesson.lessonOrder ||
                    prev.title != defaultLesson.title ||
                    prev.vietnameseTitle != defaultLesson.vietnameseTitle ||
                    prev.levelName != defaultLesson.levelName ||
                    prev.pageUrl != defaultLesson.pageUrl ||
                    prev.badgeEmoji != defaultLesson.badgeEmoji
                ) {
                    dao.upsertLesson(
                        defaultLesson.copy(
                            totalVideosCount = prev.totalVideosCount,
                            completedVideosCount = prev.completedVideosCount,
                            watchCount = prev.watchCount,
                            requiredWatches = prev.requiredWatches,
                            lastWatchedTimestamp = prev.lastWatchedTimestamp
                        )
                    )
                }
            }
            dao.getAllLessonsOnce()
        }

        // Seed initial episode rows and clean up any legacy fake 12-episode placeholders ("1. Episode 1 - ...")
        val fakeTwelvePattern = Regex("""^\d+\.\s*Episode\s+\d+\s+-\s+.*""")
        for (lesson in lessons) {
            val existingEpisodes = dao.getEpisodesForLessonOnce(lesson.id)
            val defaultTitles = TiengAnhWebScraper.defaultEpisodeTitlesForLesson(lesson)
            val isLegacyFourPlaceholders = existingEpisodes.size == 4 &&
                existingEpisodes.all { it.videoTitle.startsWith("Video ") }
            val isLegacyFakeTwelvePlaceholders = lesson.id != 101 &&
                existingEpisodes.size == 12 &&
                existingEpisodes.all { fakeTwelvePattern.matches(it.videoTitle) }
            val needsHelloCupcakeInit = lesson.id == 101 &&
                existingEpisodes.size <= 12 &&
                existingEpisodes.any { it.videoTitle.startsWith("1. A New Friend") || it.videoTitle.contains("Jump Mastery") }

            if (existingEpisodes.isEmpty() || isLegacyFourPlaceholders || isLegacyFakeTwelvePlaceholders || needsHelloCupcakeInit) {
                val existingByOrder = existingEpisodes.associateBy { it.videoOrder }
                val episodesToSave = defaultTitles.mapIndexed { idx, title ->
                    val order = idx + 1
                    val prev = existingByOrder[order]
                    LessonVideoEpisode(
                        lessonId = lesson.id,
                        videoOrder = order,
                        videoTitle = title,
                        watchCount = prev?.watchCount ?: 0,
                        requiredWatches = prev?.requiredWatches ?: 2,
                        lastWatchedTimestamp = prev?.lastWatchedTimestamp ?: 0L
                    )
                }
                for (ep in episodesToSave) {
                    dao.upsertEpisode(ep)
                }
                dao.deleteEpisodesBeyondCount(lesson.id, episodesToSave.size)
                refreshLessonSummaryFromEpisodes(lesson.id)
            } else if (lesson.totalVideosCount != existingEpisodes.size) {
                refreshLessonSummaryFromEpisodes(lesson.id)
            }
        }
    }

    suspend fun syncEpisodesForLessonFromNetwork(lessonId: Int) {
        val lesson = dao.getLessonById(lessonId) ?: return
        val liveTitles = scraper.fetchEpisodesFromUrl(lesson.pageUrl)
        if (liveTitles.isNotEmpty()) {
            syncDiscoveredEpisodes(lesson.id, liveTitles)
        }
    }

    suspend fun syncEpisodesForLevelFromNetwork(levelName: String) {
        val levelLessons = dao.getAllLessonsOnce().filter { it.levelName == levelName }
        for (lesson in levelLessons) {
            val liveTitles = scraper.fetchEpisodesFromUrl(lesson.pageUrl)
            if (liveTitles.isNotEmpty()) {
                syncDiscoveredEpisodes(lesson.id, liveTitles)
            }
        }
    }

    suspend fun adoptOrUpdatePet(petName: String, petEmoji: String, petSpeciesName: String) {
        val existing = dao.getPetProfileOnce()
        if (existing == null) {
            dao.savePetProfile(
                PetProfile(
                    id = 1,
                    petName = petName.trim().ifBlank { "Milo" },
                    petEmoji = petEmoji,
                    petSpeciesName = petSpeciesName,
                    availableCakes = 2,
                    fedCakesTotal = 0
                )
            )
        } else {
            dao.savePetProfile(
                existing.copy(
                    petName = petName.trim().ifBlank { existing.petName },
                    petEmoji = petEmoji,
                    petSpeciesName = petSpeciesName
                )
            )
        }
    }

    suspend fun feedCakeToPet(): Boolean {
        val rowsUpdated = dao.feedOneCakeToPet()
        return rowsUpdated > 0
    }

    /**
     * Synchronizes the exact list of individual videos discovered on the live tienganhchotreem.com
     * lesson page (e.g. "1. Trouble in the Empire", "2. ...", "3. ...") while preserving watchCount
     * for each videoOrder.
     */
    suspend fun syncDiscoveredEpisodes(lessonId: Int, discoveredTitles: List<String>) {
        val cleanTitles = discoveredTitles.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanTitles.isEmpty()) return

        val existing = dao.getEpisodesForLessonOnce(lessonId).associateBy { it.videoOrder }
        val newTotal = cleanTitles.size

        cleanTitles.forEachIndexed { idx, title ->
            val order = idx + 1
            val prev = existing[order]
            dao.upsertEpisode(
                LessonVideoEpisode(
                    lessonId = lessonId,
                    videoOrder = order,
                    videoTitle = title,
                    watchCount = prev?.watchCount ?: 0,
                    requiredWatches = prev?.requiredWatches ?: 2,
                    lastWatchedTimestamp = prev?.lastWatchedTimestamp ?: 0L
                )
            )
        }
        dao.deleteEpisodesBeyondCount(lessonId, newTotal)
        refreshLessonSummaryFromEpisodes(lessonId)
    }

    /**
     * Records 1 full watch completion for a specific video ([videoOrder]) inside [lessonId].
     * - Each individual video must be watched at least 2 times to unlock the next video in that lesson.
     * - All videos in [lessonId] must be watched at least 2 times to mark [lessonId] as completed
     *   and unlock the next lesson (#2, #3...) or next Level.
     */
    suspend fun recordEpisodeWatchedOnce(
        lessonId: Int,
        videoOrder: Int
    ): EpisodeWatchRecordResult {
        val episodesBefore = dao.getEpisodesForLessonOnce(lessonId)
        if (episodesBefore.isEmpty()) {
            ensureSeeded()
        }

        val now = System.currentTimeMillis()
        dao.incrementEpisodeWatchCount(lessonId, videoOrder, now)

        val updatedLesson = refreshLessonSummaryFromEpisodes(lessonId)
        val episodesAfter = dao.getEpisodesForLessonOnce(lessonId)
        val updatedEpisode = episodesAfter.firstOrNull { it.videoOrder == videoOrder }
        val nextEpisode = episodesAfter.firstOrNull { it.videoOrder == videoOrder + 1 }

        val justCompletedThisVideoTwoWatches = updatedEpisode?.watchCount == 2
        val completedEntireLesson = updatedLesson?.isCompletedTwoWatches == true &&
            justCompletedThisVideoTwoWatches &&
            nextEpisode == null

        val cakesEarned = when {
            completedEntireLesson -> 5
            justCompletedThisVideoTwoWatches -> 3
            else -> 2
        }
        dao.addCakes(cakesEarned)

        return EpisodeWatchRecordResult(
            updatedEpisode = updatedEpisode,
            updatedLesson = updatedLesson,
            cakesEarned = cakesEarned,
            unlockedNextEpisodeInLesson = if (justCompletedThisVideoTwoWatches) nextEpisode else null,
            completedEntireLesson = completedEntireLesson
        )
    }

    /**
     * Helper that records 1 watch on the current active (first incomplete) video of [lessonId].
     */
    suspend fun recordVideoCompletedOnce(lessonId: Int): Pair<VideoLesson?, Int> {
        val episodes = dao.getEpisodesForLessonOnce(lessonId)
        val targetVideoOrder = episodes
            .firstOrNull { !it.isCompletedTwoWatches }
            ?.videoOrder
            ?: episodes.lastOrNull()?.videoOrder
            ?: 1
        val result = recordEpisodeWatchedOnce(lessonId, targetVideoOrder)
        return Pair(result.updatedLesson, result.cakesEarned)
    }

    private suspend fun refreshLessonSummaryFromEpisodes(lessonId: Int): VideoLesson? {
        val episodes = dao.getEpisodesForLessonOnce(lessonId)
        val totalVideos = episodes.size.coerceAtLeast(1)
        val completedVideos = episodes.count { it.isCompletedTwoWatches }
        val aggregateWatches = episodes.sumOf { it.watchCount }
        dao.updateLessonVideoSummary(
            lessonId = lessonId,
            totalVideosCount = totalVideos,
            completedVideosCount = completedVideos,
            aggregateWatchCount = aggregateWatches,
            timestamp = System.currentTimeMillis()
        )
        return dao.getLessonById(lessonId)
    }

    suspend fun resetAllWatchCounts() {
        dao.resetAllEpisodesProgress()
        dao.resetAllLessonSummaries()
    }

    /**
     * Tier 1 Rule (Per-Video Sequential Unlock inside a Lesson #number):
     * - Video 1 (index 0) is unlocked once the Lesson is unlocked.
     * - Video K (index > 0) is unlocked ONLY IF all previous videos 1..(K-1) in that lesson
     *   have watchCount >= 2.
     */
    fun isVideoEpisodeUnlocked(
        orderedEpisodesInLesson: List<LessonVideoEpisode>,
        episodeIndex: Int
    ): Boolean {
        if (episodeIndex <= 0) return true
        for (i in 0 until episodeIndex) {
            if (!orderedEpisodesInLesson[i].isCompletedTwoWatches) {
                return false
            }
        }
        return true
    }

    /**
     * Tier 2 Rule (Per-Lesson Sequential Unlock inside a Level):
     * - Lesson #1 (index 0) is unlocked if the Level is unlocked.
     * - Lesson #K (index > 0) is unlocked ONLY IF all previous lessons #1..#(K-1) in that Level
     *   have completed ALL of their individual videos (every video watched at least 2 times).
     */
    fun isLessonUnlocked(orderedLessonsInLevel: List<VideoLesson>, indexInLevel: Int): Boolean {
        if (indexInLevel <= 0) return true
        for (i in 0 until indexInLevel) {
            if (!orderedLessonsInLevel[i].isCompletedTwoWatches) {
                return false
            }
        }
        return true
    }

    /**
     * Tier 3 Rule (Per-Level Sequential Unlock):
     * - Level 1 is ALWAYS unlocked.
     * - Level M (M > 1) is unlocked ONLY IF all #number lessons in Level 1..Level (M-1)
     *   have completed ALL of their individual videos (every video watched at least 2 times).
     */
    fun isLevelUnlocked(
        allLessons: List<VideoLesson>,
        levelName: String,
        orderedLevelNames: List<String> = TiengAnhWebScraper.AVAILABLE_LEVELS
    ): Boolean {
        val levelIndex = orderedLevelNames.indexOf(levelName)
        if (levelIndex <= 0) return true
        for (prevIdx in 0 until levelIndex) {
            val prevLevelName = orderedLevelNames[prevIdx]
            val prevLevelLessons = allLessons.filter { it.levelName == prevLevelName }
            if (prevLevelLessons.isEmpty() || prevLevelLessons.any { !it.isCompletedTwoWatches }) {
                return false
            }
        }
        return true
    }
}
