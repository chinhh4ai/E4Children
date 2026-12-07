package com.example

import com.example.data.LessonVideoEpisode
import com.example.data.PetProfile
import com.example.data.TiengAnhWebScraper
import com.example.data.VideoLesson
import com.example.data.VideoLessonDao
import com.example.data.VideoLessonRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    private class FakeVideoLessonDao : VideoLessonDao {
        private val lessons = mutableListOf<VideoLesson>()
        private val episodes = mutableListOf<LessonVideoEpisode>()
        private var pet: PetProfile? = null

        private val lessonsFlow = MutableStateFlow<List<VideoLesson>>(emptyList())
        private val episodesFlow = MutableStateFlow<List<LessonVideoEpisode>>(emptyList())
        private val petFlow = MutableStateFlow<PetProfile?>(null)

        override fun getAllLessonsFlow(): Flow<List<VideoLesson>> = lessonsFlow
        override suspend fun getAllLessonsOnce(): List<VideoLesson> = lessons.toList()
        override suspend fun getLessonById(lessonId: Int): VideoLesson? =
            lessons.firstOrNull { it.id == lessonId }

        override suspend fun insertLessonsIgnore(lessons: List<VideoLesson>) {
            for (l in lessons) {
                if (this.lessons.none { it.id == l.id }) {
                    this.lessons.add(l)
                }
            }
            lessonsFlow.value = this.lessons.toList()
        }

        override suspend fun upsertLesson(lesson: VideoLesson) {
            this.lessons.removeAll { it.id == lesson.id }
            this.lessons.add(lesson)
            lessonsFlow.value = this.lessons.toList()
        }

        override suspend fun deleteLessonById(lessonId: Int) {
            this.lessons.removeAll { it.id == lessonId }
            lessonsFlow.value = this.lessons.toList()
        }

        override fun getAllEpisodesFlow(): Flow<List<LessonVideoEpisode>> = episodesFlow

        override suspend fun getEpisodesForLessonOnce(lessonId: Int): List<LessonVideoEpisode> =
            episodes.filter { it.lessonId == lessonId }.sortedBy { it.videoOrder }

        override suspend fun getEpisodeOnce(lessonId: Int, videoOrder: Int): LessonVideoEpisode? =
            episodes.firstOrNull { it.lessonId == lessonId && it.videoOrder == videoOrder }

        override suspend fun insertEpisodesIgnore(episodes: List<LessonVideoEpisode>) {
            for (ep in episodes) {
                if (this.episodes.none { it.lessonId == ep.lessonId && it.videoOrder == ep.videoOrder }) {
                    this.episodes.add(ep)
                }
            }
            episodesFlow.value = this.episodes.toList()
        }

        override suspend fun upsertEpisode(episode: LessonVideoEpisode) {
            this.episodes.removeAll {
                it.lessonId == episode.lessonId && it.videoOrder == episode.videoOrder
            }
            this.episodes.add(episode)
            episodesFlow.value = this.episodes.toList()
        }

        override suspend fun deleteEpisodesBeyondCount(lessonId: Int, maxVideoOrder: Int) {
            this.episodes.removeAll { it.lessonId == lessonId && it.videoOrder > maxVideoOrder }
            episodesFlow.value = this.episodes.toList()
        }

        override suspend fun incrementEpisodeWatchCount(
            lessonId: Int,
            videoOrder: Int,
            timestamp: Long
        ) {
            val idx = episodes.indexOfFirst { it.lessonId == lessonId && it.videoOrder == videoOrder }
            if (idx >= 0) {
                val old = episodes[idx]
                episodes[idx] = old.copy(
                    watchCount = old.watchCount + 1,
                    lastWatchedTimestamp = timestamp
                )
                episodesFlow.value = episodes.toList()
            }
        }

        override suspend fun updateLessonVideoSummary(
            lessonId: Int,
            totalVideosCount: Int,
            completedVideosCount: Int,
            aggregateWatchCount: Int,
            timestamp: Long
        ) {
            val idx = lessons.indexOfFirst { it.id == lessonId }
            if (idx >= 0) {
                val old = lessons[idx]
                lessons[idx] = old.copy(
                    totalVideosCount = totalVideosCount,
                    completedVideosCount = completedVideosCount,
                    watchCount = aggregateWatchCount,
                    lastWatchedTimestamp = timestamp
                )
                lessonsFlow.value = lessons.toList()
            }
        }

        override suspend fun resetAllLessonSummaries() {
            for (i in lessons.indices) {
                lessons[i] = lessons[i].copy(
                    completedVideosCount = 0,
                    watchCount = 0,
                    lastWatchedTimestamp = 0L
                )
            }
            lessonsFlow.value = lessons.toList()
        }

        override suspend fun resetAllEpisodesProgress() {
            for (i in episodes.indices) {
                episodes[i] = episodes[i].copy(watchCount = 0, lastWatchedTimestamp = 0L)
            }
            episodesFlow.value = episodes.toList()
        }

        override fun getPetProfileFlow(): Flow<PetProfile?> = petFlow
        override suspend fun getPetProfileOnce(): PetProfile? = pet

        override suspend fun savePetProfile(pet: PetProfile) {
            this.pet = pet
            petFlow.value = pet
        }

        override suspend fun addCakes(cakesToAdd: Int) {
            val current = pet ?: return
            pet = current.copy(availableCakes = current.availableCakes + cakesToAdd)
            petFlow.value = pet
        }

        override suspend fun feedOneCakeToPet(): Int {
            val current = pet ?: return 0
            if (current.availableCakes <= 0) return 0
            pet = current.copy(
                availableCakes = current.availableCakes - 1,
                fedCakesTotal = current.fedCakesTotal + 1
            )
            petFlow.value = pet
            return 1
        }
    }

    @Test
    fun `complete 9-level 142-lesson catalog matches tienganhchotreem and upgrades legacy partial DB`() = runBlocking {
        val dao = FakeVideoLessonDao()
        val repository = VideoLessonRepository(dao)

        // Simulate a legacy installation that only had 8 lessons in Level 1 with saved progress on Lesson 101
        val base101 = TiengAnhWebScraper.defaultCuratedLessons().first { it.id == 101 }
        dao.upsertLesson(
            base101.copy(
                totalVideosCount = 12,
                completedVideosCount = 2,
                watchCount = 4
            )
        )

        repository.ensureSeeded()
        val allLessons = dao.getAllLessonsOnce()
        assertEquals(9, TiengAnhWebScraper.AVAILABLE_LEVELS.size)
        assertEquals(142, allLessons.size)

        val expectedCountsByLevel = mapOf(
            "Level 1" to 12,
            "Level 2" to 14,
            "Level 3" to 18,
            "Level 4" to 17,
            "Level 5" to 21,
            "Level 6" to 22,
            "Level 7" to 13,
            "Level 8" to 15,
            "Level 9" to 10
        )
        for ((levelName, expectedCount) in expectedCountsByLevel) {
            val levelLessons = allLessons.filter { it.levelName == levelName }.sortedBy { it.lessonOrder }
            assertEquals("Count mismatch for $levelName", expectedCount, levelLessons.size)
            assertEquals((1..expectedCount).toList(), levelLessons.map { it.lessonOrder })
        }

        // Verify Level 1 contains all 12 official series in order
        val level1Titles = allLessons
            .filter { it.levelName == "Level 1" }
            .sortedBy { it.lessonOrder }
            .map { it.title }
        assertEquals(
            listOf(
                "Hello, Cupcake!",
                "My First Readers 1",
                "The Blobs",
                "Dino Buddies",
                "Tire Town School",
                "Who Am I?",
                "Where Am I?",
                "The Big Green Forest",
                "Word Families",
                "ABC Book",
                "Bat and Friends",
                "Mrs. Kelly's Class"
            ),
            level1Titles
        )
    }

    @Test
    fun `three-tier 2-watch sequential unlock per video, per lesson, and per level`() = runBlocking {
        val dao = FakeVideoLessonDao()
        val repository = VideoLessonRepository(dao)

        repository.ensureSeeded()
        var allLessons = dao.getAllLessonsOnce()
        assertEquals(142, allLessons.size)

        // 1. Verify Lesson #1 (Hello, Cupcake!) has its known 12 episodes, while un-synced lessons do NOT default to 12 fake episodes
        val level1Lessons = allLessons.filter { it.levelName == "Level 1" }.sortedBy { it.lessonOrder }
        assertEquals(12, level1Lessons.size)
        val lesson1Id = level1Lessons[0].id
        val lesson2Id = level1Lessons[1].id
        val defaultLesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(12, defaultLesson1Episodes.size)
        assertEquals("1. The First Story 1: A New Friend", defaultLesson1Episodes[0].videoTitle)
        assertEquals("12. Paper Airplanes 4: Still Friends", defaultLesson1Episodes[11].videoTitle)

        // Lesson #2 does not hardcode 12 fake episodes before discovery (starts with Episode 1 until synced)
        assertEquals(1, dao.getEpisodesForLessonOnce(lesson2Id).size)

        // Level 1 is unlocked initially; Level 2 is locked until all lessons in Level 1 finish
        assertTrue(repository.isLevelUnlocked(allLessons, "Level 1"))
        assertFalse(repository.isLevelUnlocked(allLessons, "Level 2"))

        // 2. Test dynamic episode sync on Lesson #2 with 16 episodes (> 12 episodes!)
        val sixteenEpisodes = (1..16).map { "$it. Jump Mastery Episode $it" }
        repository.syncDiscoveredEpisodes(
            lessonId = lesson2Id,
            discoveredTitles = sixteenEpisodes
        )
        val lesson2Episodes = dao.getEpisodesForLessonOnce(lesson2Id)
        assertEquals(16, lesson2Episodes.size)
        assertEquals(16, dao.getLessonById(lesson2Id)?.totalVideosCount)

        // 3. Test dynamic episode sync on Lesson #1 with 3 episodes for sequential step testing
        repository.syncDiscoveredEpisodes(
            lessonId = lesson1Id,
            discoveredTitles = listOf("1. Hello Cupcake", "2. Cupcake Party", "3. Yummy Cake")
        )

        var lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(3, lesson1Episodes.size)
        assertTrue(repository.isVideoEpisodeUnlocked(lesson1Episodes, 0))
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 1))
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 2))
        assertEquals(0, lesson1Episodes.sumOf { it.starsEarned })

        // 4. Watch Episode 1 of Lesson #1 ONCE (1/2) -> +1 Star, Episode 2 is STILL LOCKED
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 1)
        lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(1, lesson1Episodes[0].watchCount)
        assertEquals(1, lesson1Episodes[0].starsEarned)
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 1))

        // 5. Watch Episode 1 of Lesson #1 TWICE (2/2) -> 2 Stars (max per episode), Episode 2 UNLOCKS, Lesson #2 STILL LOCKED
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 1)
        lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(2, lesson1Episodes[0].watchCount)
        assertEquals(2, lesson1Episodes[0].starsEarned)
        assertTrue(repository.isVideoEpisodeUnlocked(lesson1Episodes, 1))
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 2))

        var updatedLevel1 = dao.getAllLessonsOnce()
            .filter { it.levelName == "Level 1" }
            .sortedBy { it.lessonOrder }
        assertFalse(updatedLevel1[0].isCompletedTwoWatches)
        assertFalse(repository.isLessonUnlocked(updatedLevel1, 1))

        // 6. Complete Episode 2 and Episode 3 of Lesson #1 (2 watches each) -> 6/6 Stars, Lesson #2 NOW UNLOCKS!
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 2)
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 2)
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 3)
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 3)

        lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(6, lesson1Episodes.sumOf { it.starsEarned })

        updatedLevel1 = dao.getAllLessonsOnce()
            .filter { it.levelName == "Level 1" }
            .sortedBy { it.lessonOrder }
        assertTrue(updatedLevel1[0].isCompletedTwoWatches)
        assertTrue(repository.isLessonUnlocked(updatedLevel1, 1))
        assertFalse(repository.isLessonUnlocked(updatedLevel1, 2))

        // 7. Sync and complete all remaining lessons in Level 1 (including the 16-episode Lesson #2) -> Level 2 NOW UNLOCKS!
        for (lesson in updatedLevel1.drop(1)) {
            var eps = dao.getEpisodesForLessonOnce(lesson.id)
            if (eps.isEmpty()) {
                repository.syncDiscoveredEpisodes(
                    lessonId = lesson.id,
                    discoveredTitles = listOf("1. Part One", "2. Part Two")
                )
                eps = dao.getEpisodesForLessonOnce(lesson.id)
            }
            for (ep in eps) {
                repository.recordEpisodeWatchedOnce(lesson.id, ep.videoOrder)
                repository.recordEpisodeWatchedOnce(lesson.id, ep.videoOrder)
            }
        }

        allLessons = dao.getAllLessonsOnce()
        assertTrue(repository.isLevelUnlocked(allLessons, "Level 2"))
        assertFalse(repository.isLevelUnlocked(allLessons, "Level 3"))

        // 8. Verify Pet adoption & cake feeding
        repository.adoptOrUpdatePet("Milo", "🐶", "Cún Con")
        assertTrue(repository.feedCakeToPet())
        val pet = dao.getPetProfileOnce()
        assertNotNull(pet)
        assertTrue((pet?.fedCakesTotal ?: 0) >= 1)
    }

    @Test
    fun `scraper parses lessons with more than 12 episodes (e g 16 episodes) from multi-span and adjacent div html`() {
        val scraper = TiengAnhWebScraper()
        val sampleHtml = """
            <html>
                <body>
                    <div class="section">
                        <div class="ep"><span>1.</span><span>The First Story 1: A New Friend</span></div>
                        <div class="ep"><span>2.</span><span>The First Story 2: Best Friends</span></div>
                        <div class="ep"><span>3.</span><span>The First Story 3: Let&#8217;s Dance!</span></div>
                        <div class="ep"><span>4.</span><span>The First Story 4: A Big Mess</span></div>
                    </div>
                    <div class="section" style="display:none">
                        <div class="ep">5. Jump Mastery 1: Good Jumpers</div>
                        <div class="ep">6. Jump Mastery 2: Too Much Bragging</div>
                        <div class="ep">7. Jump Mastery 3: Getting Ready</div>
                        <div class="ep">8. Jump Mastery 4: Let's Start!</div>
                        <div class="ep"><span>9.</span><span>Paper Airplanes 1: Paper Boats</span></div>
                        <div class="ep"><span>10.</span><span>Paper Airplanes 2: A New Plan</span></div>
                        <div class="ep"><span>11.</span><span>Paper Airplanes 3: One More Throw</span></div>
                        <div class="ep"><span>12.</span><span>Paper Airplanes 4: Still Friends</span></div>
                        <div class="ep"><div class="num">13.</div><div class="title">Bonus Adventure 1: Into the Woods</div></div>
                        <div class="ep"><div class="num">14.</div><div class="title">Bonus Adventure 2: Magic River</div></div>
                        <div class="ep"><div class="num">15.</div><div class="title">Bonus Adventure 3: Secret Cave</div></div>
                        <div class="ep"><div class="num">16.</div><div class="title">Bonus Adventure 4: Home Again</div></div>
                    </div>
                </body>
            </html>
        """.trimIndent()
        val episodes = scraper.parseEpisodesFromHtml(sampleHtml)
        assertEquals(16, episodes.size)
        assertEquals("1. The First Story 1: A New Friend", episodes[0])
        assertEquals("3. The First Story 3: Let's Dance!", episodes[2])
        assertEquals("12. Paper Airplanes 4: Still Friends", episodes[11])
        assertEquals("13. Bonus Adventure 1: Into the Woods", episodes[12])
        assertEquals("16. Bonus Adventure 4: Home Again", episodes[15])
    }

    @Test
    fun `scraper parses video and iframe urls from tienganhchotreem html`() {
        val scraper = TiengAnhWebScraper()
        val sampleHtml = """
            <html>
                <body>
                    <div class="video-player">
                        <video src="https://www.tienganhchotreem.com/media/hello-cupcake-ep1.mp4"></video>
                        <iframe src="https://www.youtube.com/embed/abc123xyz"></iframe>
                    </div>
                </body>
            </html>
        """.trimIndent()
        val extracted = scraper.parseVideoMediaFromHtml(
            sampleHtml,
            "https://www.tienganhchotreem.com/hello-cupcake/"
        )
        assertEquals(
            "https://www.tienganhchotreem.com/media/hello-cupcake-ep1.mp4",
            extracted.directVideoUrl
        )
        assertEquals(
            "https://www.youtube.com/embed/abc123xyz",
            extracted.embedIframeUrl
        )
    }
}
