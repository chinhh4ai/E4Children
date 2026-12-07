package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.TiengAnhWebScraper
import com.example.data.VideoLessonRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("plasilk", appName)
    }

    @Test
    fun `three-tier 2-watch sequential unlock per video, per lesson, and per level`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val dao = db.videoLessonDao()
        val repository = VideoLessonRepository(dao)

        repository.ensureSeeded()
        var allLessons = dao.getAllLessonsOnce()
        assertTrue(allLessons.size >= 30)

        // 1. Verify Level 1 is unlocked initially, while Level 2 is LOCKED until all #number in Level 1 finish
        assertTrue(repository.isLevelUnlocked(allLessons, "Level 1"))
        assertFalse(repository.isLevelUnlocked(allLessons, "Level 2"))

        // 2. Inside Level 1, Lesson #1 has multiple videos (sync 3 videos for Lesson #1 to test)
        val level1Lessons = allLessons.filter { it.levelName == "Level 1" }.sortedBy { it.lessonOrder }
        val lesson1Id = level1Lessons[0].id
        repository.syncDiscoveredEpisodes(
            lessonId = lesson1Id,
            discoveredTitles = listOf("1. Hello Cupcake", "2. Cupcake Party", "3. Yummy Cake")
        )

        var lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(3, lesson1Episodes.size)
        // Video 1 is unlocked, Video 2 and Video 3 are locked
        assertTrue(repository.isVideoEpisodeUnlocked(lesson1Episodes, 0))
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 1))
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 2))

        // 3. Watch Video 1 of Lesson #1 ONCE (1/2) -> Video 2 is STILL LOCKED, Lesson #2 is STILL LOCKED
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 1)
        lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(1, lesson1Episodes[0].watchCount)
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 1))

        // 4. Watch Video 1 of Lesson #1 TWICE (2/2) -> Video 2 UNLOCKS, but Lesson #2 is STILL LOCKED!
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 1)
        lesson1Episodes = dao.getEpisodesForLessonOnce(lesson1Id)
        assertEquals(2, lesson1Episodes[0].watchCount)
        assertTrue(repository.isVideoEpisodeUnlocked(lesson1Episodes, 1))
        assertFalse(repository.isVideoEpisodeUnlocked(lesson1Episodes, 2))

        var updatedLevel1 = dao.getAllLessonsOnce()
            .filter { it.levelName == "Level 1" }
            .sortedBy { it.lessonOrder }
        assertEquals(1, updatedLevel1[0].completedVideosCount)
        assertEquals(3, updatedLevel1[0].totalVideosCount)
        assertFalse(updatedLevel1[0].isCompletedTwoWatches)
        assertFalse(repository.isLessonUnlocked(updatedLevel1, 1)) // Lesson #2 still locked!

        // 5. Complete Video 2 (2 watches) and Video 3 (2 watches) of Lesson #1 -> Lesson #2 NOW UNLOCKS!
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 2)
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 2)
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 3)
        repository.recordEpisodeWatchedOnce(lessonId = lesson1Id, videoOrder = 3)

        updatedLevel1 = dao.getAllLessonsOnce()
            .filter { it.levelName == "Level 1" }
            .sortedBy { it.lessonOrder }
        assertTrue(updatedLevel1[0].isCompletedTwoWatches)
        assertTrue(repository.isLessonUnlocked(updatedLevel1, 1)) // Lesson #2 unlocked!
        assertFalse(repository.isLessonUnlocked(updatedLevel1, 2)) // Lesson #3 still locked!

        // 6. Complete all remaining #number lessons in Level 1 -> Level 2 NOW UNLOCKS!
        for (lesson in updatedLevel1.drop(1)) {
            val eps = dao.getEpisodesForLessonOnce(lesson.id)
            for (ep in eps) {
                repository.recordEpisodeWatchedOnce(lesson.id, ep.videoOrder)
                repository.recordEpisodeWatchedOnce(lesson.id, ep.videoOrder)
            }
        }

        allLessons = dao.getAllLessonsOnce()
        assertTrue(repository.isLevelUnlocked(allLessons, "Level 2"))
        assertFalse(repository.isLevelUnlocked(allLessons, "Level 3"))

        // 7. Verify Pet adoption & cake feeding still work
        repository.adoptOrUpdatePet("Milo", "🐶", "Cún Con")
        assertTrue(repository.feedCakeToPet())
        val pet = dao.getPetProfileOnce()
        assertNotNull(pet)
        assertTrue((pet?.fedCakesTotal ?: 0) >= 1)

        db.close()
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
