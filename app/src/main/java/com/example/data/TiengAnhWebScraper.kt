package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class ExtractedVideoMedia(
    val directVideoUrl: String?,
    val embedIframeUrl: String?,
    val resolvedPageUrl: String
)

class TiengAnhWebScraper(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    companion object {
        const val BASE_URL = "https://www.tienganhchotreem.com"
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"

        val AVAILABLE_LEVELS = listOf(
            "Level 1",
            "Level 2",
            "Level 3",
            "Level 4",
            "Level 5",
            "Level 6",
            "Level 7",
            "Level 8",
            "Level 9"
        )

        private data class LessonSeedSpec(
            val id: Int,
            val title: String,
            val slug: String,
            val badgeEmoji: String,
            val durationLabel: String
        )

        private fun buildLevelLessons(
            levelName: String,
            specs: List<LessonSeedSpec>
        ): List<VideoLesson> = specs.mapIndexed { idx, spec ->
            val order = idx + 1
            VideoLesson(
                id = spec.id,
                lessonOrder = order,
                title = spec.title,
                vietnameseTitle = "Bài $order",
                seriesName = levelName,
                levelName = levelName,
                pageUrl = "$BASE_URL/${spec.slug.trim('/')}/",
                durationLabel = spec.durationLabel,
                vocabularyWords = "",
                badgeEmoji = spec.badgeEmoji
            )
        }

        fun defaultCuratedLessons(): List<VideoLesson> =
            // ================= LEVEL 1 (12 Lessons) =================
            buildLevelLessons(
                levelName = "Level 1",
                specs = listOf(
                    LessonSeedSpec(101, "Hello, Cupcake!", "hello-cupcake", "🧁", "01:35"),
                    LessonSeedSpec(104, "My First Readers 1", "my-first-readers-1", "🌈", "01:35"),
                    LessonSeedSpec(107, "The Blobs", "the-blobs", "🎨", "01:42"),
                    LessonSeedSpec(103, "Dino Buddies", "dino-buddies", "🦖", "01:50"),
                    LessonSeedSpec(109, "Tire Town School", "tire-town-school", "🚌", "01:45"),
                    LessonSeedSpec(102, "Who Am I?", "who-am-i", "🦁", "01:40"),
                    LessonSeedSpec(106, "Where Am I?", "where-am-i", "🍎", "01:28"),
                    LessonSeedSpec(110, "The Big Green Forest", "the-big-green-forest", "🌳", "01:38"),
                    LessonSeedSpec(105, "Word Families", "word-families", "🐱", "01:30"),
                    LessonSeedSpec(111, "ABC Book", "abc-book", "🔤", "01:32"),
                    LessonSeedSpec(108, "Bat and Friends", "bat-and-friends", "🦇", "01:50"),
                    LessonSeedSpec(112, "Mrs. Kelly's Class", "mrs-kellys-class", "🏫", "01:45")
                )
            ) +
            // ================= LEVEL 2 (14 Lessons) =================
            buildLevelLessons(
                levelName = "Level 2",
                specs = listOf(
                    LessonSeedSpec(203, "Jane and Pip's Sweet Quest", "jane-and-pips-sweet-quest", "🍬", "02:15"),
                    LessonSeedSpec(207, "Meet the Dinosaurs", "meet-the-dinosaurs", "🦕", "02:05"),
                    LessonSeedSpec(208, "My First Readers 2", "my-first-readers-2", "📖", "01:55"),
                    LessonSeedSpec(209, "Cora's Compass", "coras-compass", "🧭", "02:10"),
                    LessonSeedSpec(210, "Fairy Tale Barn", "fairy-tale-barn", "🦉", "02:12"),
                    LessonSeedSpec(204, "Letter Teams", "letter-teams", "🔤", "01:55"),
                    LessonSeedSpec(205, "Phonics I", "phonics-i", "🎵", "02:00"),
                    LessonSeedSpec(206, "Space Patrol", "space-patrol", "🚀", "02:20"),
                    LessonSeedSpec(201, "The World of Peter Rabbit and Friends", "the-world-of-peter-rabbit-and-friends", "🐰", "02:10"),
                    LessonSeedSpec(202, "Meet the Animals", "meet-the-animals", "🐘", "02:05"),
                    LessonSeedSpec(211, "Bird and Kip", "bird-and-kip", "🐦", "02:00"),
                    LessonSeedSpec(212, "Wacky Ricky", "wacky-ricky", "🤪", "02:08"),
                    LessonSeedSpec(213, "Sam and Lucky", "sam-and-lucky", "🐶", "02:05"),
                    LessonSeedSpec(214, "Magic Marker", "magic-marker", "🖍️", "02:10")
                )
            ) +
            // ================= LEVEL 3 (18 Lessons) =================
            buildLevelLessons(
                levelName = "Level 3",
                specs = listOf(
                    LessonSeedSpec(307, "Wild Adventures", "wild-adventures", "🏕️", "02:30"),
                    LessonSeedSpec(303, "Beauty and the Beast", "beauty-and-the-beast", "🌹", "02:40"),
                    LessonSeedSpec(308, "The Superhero Robot", "the-superhero-robot", "🤖", "02:35"),
                    LessonSeedSpec(309, "My First Readers 3", "my-first-readers-3", "📚", "02:25"),
                    LessonSeedSpec(310, "The Velveteen Rabbit", "the-velveteen-rabbit", "🐇", "02:40"),
                    LessonSeedSpec(302, "Rapunzel", "rapunzel", "👸", "02:35"),
                    LessonSeedSpec(301, "Birthday Fairies", "birthday-fairies", "🧚", "02:30"),
                    LessonSeedSpec(311, "Phonics II", "phonics-ii", "🎶", "02:20"),
                    LessonSeedSpec(312, "Jack and the Beanstalk (Level 3)", "jack-and-the-beanstalk", "🌱", "02:45"),
                    LessonSeedSpec(313, "Puss in Boots", "puss-in-boots", "👢", "02:40"),
                    LessonSeedSpec(314, "Snow White and the Seven Dwarfs", "snow-white-and-the-seven-dwarfs", "🍎", "02:50"),
                    LessonSeedSpec(306, "Cinderella", "cinderella", "👠", "02:50"),
                    LessonSeedSpec(305, "Wizard and Cat", "wizard-and-cat", "🧙", "02:30"),
                    LessonSeedSpec(315, "The Carter Family", "the-carter-family", "🏡", "02:35"),
                    LessonSeedSpec(316, "The Pet Lovers Club", "the-pet-lovers-club", "🐾", "02:30"),
                    LessonSeedSpec(317, "South Street School", "south-street-school", "🎒", "02:35"),
                    LessonSeedSpec(304, "The Wind in the Willows", "the-wind-in-the-willows", "🐸", "02:45"),
                    LessonSeedSpec(318, "Hana's Album", "hanas-album", "📷", "02:30")
                )
            ) +
            // ================= LEVEL 4 (17 Lessons) =================
            buildLevelLessons(
                levelName = "Level 4",
                specs = listOf(
                    LessonSeedSpec(406, "Way Out West", "way-out-west", "🤠", "02:55"),
                    LessonSeedSpec(407, "Cooking with Kids Central Friends", "cooking-with-kids-central-friends", "🍳", "02:50"),
                    LessonSeedSpec(408, "The Story of Hong Gildong", "the-story-of-hong-gildong", "🥷", "03:00"),
                    LessonSeedSpec(409, "Animals 1", "animals-1", "🦒", "02:50"),
                    LessonSeedSpec(410, "Science & Nature 1", "science-nature-1", "🔬", "02:55"),
                    LessonSeedSpec(411, "Family & Friends 1", "family-friends-1", "👨‍👩‍👧‍👦", "02:50"),
                    LessonSeedSpec(412, "Folktales & Fairy Tales 1", "folktales-fairy-tales-1", "🏰", "03:00"),
                    LessonSeedSpec(403, "Dr. Dolittle", "dr-dolittle", "🦜", "03:05"),
                    LessonSeedSpec(404, "Aesop's Fables", "aesops-fables", "🦊", "02:55"),
                    LessonSeedSpec(413, "The Light Princess", "the-light-princess", "✨", "03:05"),
                    LessonSeedSpec(402, "The Happy Prince", "the-happy-prince", "👑", "03:10"),
                    LessonSeedSpec(401, "Rocket Girl", "rocket-girl", "🦸", "03:00"),
                    LessonSeedSpec(414, "Fun at Kids Central", "fun-at-kids-central", "🎡", "02:55"),
                    LessonSeedSpec(405, "Thumbelina", "thumbelina", "🌸", "03:00"),
                    LessonSeedSpec(415, "Photo Travels", "photo-travels", "🗺️", "02:55"),
                    LessonSeedSpec(416, "The Wishing Well", "the-wishing-well", "⛲", "03:00"),
                    LessonSeedSpec(417, "Danny's Adventures", "dannys-adventures", "🛹", "03:00")
                )
            ) +
            // ================= LEVEL 5 (21 Lessons) =================
            buildLevelLessons(
                levelName = "Level 5",
                specs = listOf(
                    LessonSeedSpec(505, "Romance of the Three Kingdoms", "romance-of-the-three-kingdoms", "⚔️", "03:30"),
                    LessonSeedSpec(506, "Camp Evergreen", "camp-evergreen", "⛺", "03:15"),
                    LessonSeedSpec(507, "Daisy Dolittle", "daisy-dolittle", "🩺", "03:15"),
                    LessonSeedSpec(508, "Cultures & Landmarks 1", "cultures-landmarks-1", "🗽", "03:10"),
                    LessonSeedSpec(509, "Animals 2", "animals-2", "🐬", "03:10"),
                    LessonSeedSpec(510, "Family & Friends 2", "family-friends-2", "🤝", "03:10"),
                    LessonSeedSpec(511, "Rocket Girl's Galaxy Squad Adventures", "rocket-girls-galaxy-squad-adventure", "🌌", "03:20"),
                    LessonSeedSpec(512, "Rocket Girl's Journey to the West", "rocket-girls-journey-to-the-west", "🐒", "03:25"),
                    LessonSeedSpec(513, "Alice's Adventures in Wonderland", "alices-adventures-in-wonderland", "🎩", "03:25"),
                    LessonSeedSpec(514, "The Jungle Book", "the-jungle-book", "🐅", "03:25"),
                    LessonSeedSpec(515, "Journey to the West", "journey-to-the-west", "☁️", "03:30"),
                    LessonSeedSpec(516, "The Enchanted Castle", "the-enchanted-castle", "🪄", "03:20"),
                    LessonSeedSpec(517, "Iggy the Incredible Inventor", "iggy-the-incredible-inventor", "💡", "03:15"),
                    LessonSeedSpec(502, "The Willow Creek Twins", "the-willow-creek-twins", "🕵️", "03:15"),
                    LessonSeedSpec(503, "Aladdin and His Wonderful Lamp", "aladdin-and-his-wonderful-lamp", "🧞", "03:25"),
                    LessonSeedSpec(501, "Gulliver's Travels", "gullivers-travels", "⛵", "03:20"),
                    LessonSeedSpec(518, "A Dog of Flanders", "a-dog-of-flanders", "🐕", "03:25"),
                    LessonSeedSpec(519, "Heidi", "heidi", "⛰️", "03:25"),
                    LessonSeedSpec(520, "The Railway Children", "the-railway-children", "🚂", "03:25"),
                    LessonSeedSpec(521, "The Adventures of Pinocchio", "the-adventures-of-pinocchio", "🤥", "03:20"),
                    LessonSeedSpec(522, "The Little Mermaid", "the-little-mermaid", "🧜‍♀️", "03:25")
                )
            ) +
            // ================= LEVEL 6 (22 Lessons) =================
            buildLevelLessons(
                levelName = "Level 6",
                specs = listOf(
                    LessonSeedSpec(603, "A Christmas Carol", "a-christmas-carol", "🎄", "03:45"),
                    LessonSeedSpec(606, "The Prince and the Pauper (Level 6)", "the-prince-and-the-pauper-level-6", "🤴", "03:40"),
                    LessonSeedSpec(607, "People & History 1", "people-history-1", "🏛️", "03:30"),
                    LessonSeedSpec(608, "Science & Nature 2", "science-nature-2", "🌍", "03:30"),
                    LessonSeedSpec(609, "Family & Friends 3", "family-friends-3", "🏠", "03:30"),
                    LessonSeedSpec(610, "Folktales & Fairy Tales 2", "folktales-fairy-tales-2", "🐉", "03:35"),
                    LessonSeedSpec(611, "Andersen & More", "andersen-more", "🦢", "03:35"),
                    LessonSeedSpec(612, "Little Lord Fauntleroy", "little-lord-fauntleroy", "🎩", "03:40"),
                    LessonSeedSpec(613, "Ally on Earth", "ally-on-earth", "👽", "03:35"),
                    LessonSeedSpec(614, "Pollyanna", "pollyanna", "🌻", "03:40"),
                    LessonSeedSpec(615, "Daddy Longlegs", "daddy-longlegs", "✉️", "03:40"),
                    LessonSeedSpec(616, "The Adventures of Robin Hood", "the-adventures-of-robin-hood", "🏹", "03:45"),
                    LessonSeedSpec(605, "Monster Academy", "monster-academy", "👾", "03:30"),
                    LessonSeedSpec(617, "A Little Princess", "a-little-princess", "👸", "03:45"),
                    LessonSeedSpec(618, "The Swiss Family Robinson", "the-swiss-family-robinson", "🏝️", "03:45"),
                    LessonSeedSpec(602, "The Lemonade Detectives", "the-lemonade-detectives", "🍋", "03:35"),
                    LessonSeedSpec(619, "The Secret Garden", "the-secret-garden", "🗝️", "03:45"),
                    LessonSeedSpec(604, "Black Beauty", "black-beauty", "🐎", "03:50"),
                    LessonSeedSpec(620, "Around the World in 80 Days", "around-the-world-in-80-days", "🎈", "03:50"),
                    LessonSeedSpec(621, "The Adventures of Tom Sawyer", "the-adventures-of-tom-sawyer", "🚣", "03:45"),
                    LessonSeedSpec(622, "The Wonderful Wizard of Oz", "the-wonderful-wizard-of-oz", "🌪️", "03:45"),
                    LessonSeedSpec(601, "Peter Pan", "peter-pan", "🧚‍♂️", "03:40")
                )
            ) +
            // ================= LEVEL 7 (13 Lessons) =================
            buildLevelLessons(
                levelName = "Level 7",
                specs = listOf(
                    LessonSeedSpec(701, "Cultures & Landmarks 2", "cultures-landmarks-2", "🗼", "03:50"),
                    LessonSeedSpec(702, "People & History 2", "people-history-2", "📜", "03:50"),
                    LessonSeedSpec(703, "Animals 3", "animals-3", "🦅", "03:45"),
                    LessonSeedSpec(704, "Little Men", "little-men", "🎓", "03:55"),
                    LessonSeedSpec(705, "Olympic Champion", "olympic-champion", "🏅", "03:50"),
                    LessonSeedSpec(706, "Red Magic", "red-magic", "🔮", "03:50"),
                    LessonSeedSpec(707, "Grandpa's World History", "grandpas-world-history", "⏳", "03:55"),
                    LessonSeedSpec(708, "QT's Science Adventures", "qts-science-adventures", "🧪", "03:50"),
                    LessonSeedSpec(709, "Treasure Island", "treasure-island", "🏴‍☠️", "04:00"),
                    LessonSeedSpec(710, "Little Women", "little-women", "🕯️", "04:00"),
                    LessonSeedSpec(711, "Anne", "anne", "👒", "04:00"),
                    LessonSeedSpec(712, "The Adventures of Huckleberry Finn", "the-adventures-of-huckleberry-finn", "🛶", "04:00"),
                    LessonSeedSpec(713, "My Life", "my-life", "📔", "03:50")
                )
            ) +
            // ================= LEVEL 8 (15 Lessons) =================
            buildLevelLessons(
                levelName = "Level 8",
                specs = listOf(
                    LessonSeedSpec(801, "Cultures & Landmarks 3", "cultures-landmarks-3", "🗺️", "04:05"),
                    LessonSeedSpec(802, "People & History 3", "people-history-3", "🏺", "04:05"),
                    LessonSeedSpec(803, "Superstars in History", "superstars-in-history", "🌟", "04:05"),
                    LessonSeedSpec(804, "Spotlight", "spotlight", "🔦", "04:00"),
                    LessonSeedSpec(805, "Sports Stories", "sports-stories", "⚽", "04:00"),
                    LessonSeedSpec(806, "White Fang", "white-fang", "🐺", "04:10"),
                    LessonSeedSpec(807, "People in the News", "people-in-the-news", "📰", "04:00"),
                    LessonSeedSpec(808, "Jane Eyre", "jane-eyre", "🏰", "04:15"),
                    LessonSeedSpec(809, "Oliver Twist", "oliver-twist", "🥣", "04:15"),
                    LessonSeedSpec(810, "Our World Landmarks", "our-world-landmarks", "🌉", "04:05"),
                    LessonSeedSpec(811, "Sherlock Holmes", "sherlock-holmes", "🔍", "04:15"),
                    LessonSeedSpec(812, "Oscar Wilde", "oscar-wilde", "🎭", "04:10"),
                    LessonSeedSpec(813, "Arsène Lupin", "arsene-lupin", "🎩", "04:15"),
                    LessonSeedSpec(814, "Shakespeare", "shakespeare", "✒️", "04:15"),
                    LessonSeedSpec(815, "The Prince and the Pauper (Level 8)", "the-prince-and-the-pauper", "👑", "04:15")
                )
            ) +
            // ================= LEVEL 9 (10 Lessons) =================
            buildLevelLessons(
                levelName = "Level 9",
                specs = listOf(
                    LessonSeedSpec(901, "People & History 4", "people-history-4", "🏛️", "04:20"),
                    LessonSeedSpec(902, "Science & Nature 3", "science-nature-3", "🧬", "04:20"),
                    LessonSeedSpec(903, "The Phantom of the Opera", "the-phantom-of-the-opera", "🎭", "04:30"),
                    LessonSeedSpec(904, "Les Misérables", "les-miserables", "🥖", "04:30"),
                    LessonSeedSpec(905, "20,000 Leagues Under the Sea", "20000-leagues-under-the-sea", "🐙", "04:25"),
                    LessonSeedSpec(906, "Great Expectations", "great-expectations", "🕰️", "04:30"),
                    LessonSeedSpec(907, "Famous Disasters", "famous-disasters", "🌋", "04:20"),
                    LessonSeedSpec(908, "O. Henry", "o-henry", "🎁", "04:20"),
                    LessonSeedSpec(909, "Greek Myths", "greek-myths", "⚡", "04:25"),
                    LessonSeedSpec(910, "Dracula", "dracula", "🧛", "04:30")
                )
            )
        private val HELLO_CUPCAKE_12_EPISODES = listOf(
            "1. The First Story 1: A New Friend",
            "2. The First Story 2: Best Friends",
            "3. The First Story 3: Let's Dance!",
            "4. The First Story 4: A Big Mess",
            "5. The Big Contest 1: Good Jumpers",
            "6. The Big Contest 2: Too Much Bragging",
            "7. The Big Contest 3: Getting Ready",
            "8. The Big Contest 4: Let's Start!",
            "9. Paper Airplanes 1: Paper Boats",
            "10. Paper Airplanes 2: A New Plan",
            "11. Paper Airplanes 3: One More Throw",
            "12. Paper Airplanes 4: Still Friends"
        )

        fun defaultEpisodeTitlesForLesson(lesson: VideoLesson): List<String> {
            if (lesson.id == 101 || lesson.pageUrl.contains("hello-cupcake")) {
                return HELLO_CUPCAKE_12_EPISODES
            }
            // Do NOT hardcode 12 episodes! Lessons dynamically load their real episode count (8, 12, 16, 24, 40+...)
            // from tienganhchotreem.com; start with Episode 1 until live sync completes.
            return listOf("1. ${lesson.title} - Episode 1")
        }
    }

    suspend fun fetchEpisodesFromUrl(pageUrl: String): List<String> =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(pageUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext emptyList()
                    val html = response.body?.string().orEmpty()
                    parseEpisodesFromHtml(html)
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

    /**
     * Dynamically parses all numbered video episodes (1..N, supporting lessons with >12 episodes,
     * e.g. 16, 20, 24, 40+ episodes) from a tienganhchotreem.com lesson HTML page.
     * Supports single-tag, multi-span, multi-div, and JSON script playlist formats.
     */
    fun parseEpisodesFromHtml(html: String): List<String> {
        if (html.isBlank()) return emptyList()

        val episodeMap = sortedMapOf<Int, String>()

        // 1. First check any JSON/JS string literals inside <script> blocks that contain numbered episode titles
        val scriptNumberedRegex = Regex(
            """["']\s*(\d{1,3})\.\s*([A-Za-z0-9][^"'\\<>]{2,110}?)\s*["']"""
        )
        for (match in scriptNumberedRegex.findAll(html)) {
            val num = match.groupValues[1].toIntOrNull() ?: continue
            val rawTitle = decodeHtmlEntities(match.groupValues[2]).replace(Regex("""\s+"""), " ").trim()
            if (num in 1..500 && rawTitle.length >= 2 && !rawTitle.contains("://") && !episodeMap.containsKey(num)) {
                episodeMap[num] = "$num. $rawTitle"
            }
        }

        // 2. Strip <script>, <style>, <svg>, and inline formatting tags, and merge adjacent number + title block divs
        val cleanedHtml = html
            .replace(Regex("""<script[\s\S]*?</script>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<style[\s\S]*?</style>""", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("""<svg[\s\S]*?</svg>""", RegexOption.IGNORE_CASE), " ")
            .replace(
                Regex("""</?(?:span|strong|b|i|em|font|small|label|a)[^>]*>""", RegexOption.IGNORE_CASE),
                " "
            )
            .replace(
                Regex("""(>\s*\d{1,3}\.\s*)</(?:div|p|td|li)>\s*<(?:div|p|td|li)[^>]*>""", RegexOption.IGNORE_CASE),
                "$1 "
            )

        // Pattern A: Number and title inside the same block element (or after inline/adjacent tags are merged)
        val singleTagRegex = Regex(
            """>\s*(\d{1,3})\.\s*([^<>]{2,120}?)\s*<"""
        )
        for (match in singleTagRegex.findAll(cleanedHtml)) {
            val num = match.groupValues[1].toIntOrNull() ?: continue
            val rawTitle = decodeHtmlEntities(match.groupValues[2]).replace(Regex("""\s+"""), " ").trim()
            if (num in 1..500 && rawTitle.isNotEmpty() && !episodeMap.containsKey(num)) {
                episodeMap[num] = "$num. $rawTitle"
            }
        }

        // Pattern B: Number in one block tag and title in a subsequent block tag separated by up to 6 tags
        val multiTagRegex = Regex(
            """>\s*(\d{1,3})\.\s*<(?:\s*<[^>]+>\s*){1,6}([^<>]{2,120}?)\s*<"""
        )
        for (match in multiTagRegex.findAll(cleanedHtml)) {
            val num = match.groupValues[1].toIntOrNull() ?: continue
            val rawTitle = decodeHtmlEntities(match.groupValues[2]).replace(Regex("""\s+"""), " ").trim()
            if (num in 1..500 && rawTitle.isNotEmpty() && !rawTitle.startsWith("$num.") && !episodeMap.containsKey(num)) {
                episodeMap[num] = "$num. $rawTitle"
            }
        }

        return episodeMap.values.toList()
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&#8217;", "'")
            .replace("&#8216;", "'")
            .replace("&#039;", "'")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&nbsp;", " ")
    }

    suspend fun extractVideoMediaFromUrl(pageUrl: String): ExtractedVideoMedia =
        withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder()
                    .url(pageUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    val finalUrl = response.request.url.toString()
                    if (!response.isSuccessful) {
                        return@withContext ExtractedVideoMedia(null, null, BASE_URL)
                    }
                    val html = response.body?.string().orEmpty()
                    parseVideoMediaFromHtml(html, finalUrl)
                }
            } catch (_: Exception) {
                ExtractedVideoMedia(null, null, pageUrl)
            }
        }

    fun parseVideoMediaFromHtml(html: String, baseUrl: String): ExtractedVideoMedia {
        val directMp4Regex = Regex(
            """(https?://[^\s"'<>\\]+\.(?:mp4|m3u8|webm)(?:\?[^\s"'<>\\]*)?)""",
            RegexOption.IGNORE_CASE
        )
        val directMatch = directMp4Regex.find(html)?.groupValues?.getOrNull(1)
            ?.replace("\\/", "/")

        val sourceSrcRegex = Regex(
            """<(?:video|source)[^>]+src=["']([^"']+\.(?:mp4|m3u8|webm)[^"']*)["']""",
            RegexOption.IGNORE_CASE
        )
        val relativeSource = sourceSrcRegex.find(html)?.groupValues?.getOrNull(1)
        val resolvedDirect = when {
            !directMatch.isNullOrBlank() -> directMatch
            !relativeSource.isNullOrBlank() -> resolveUrl(baseUrl, relativeSource)
            else -> null
        }

        val iframeRegex = Regex(
            """<iframe[^>]+src=["']((?:https?:)?//[^"'\s<>]+)["']""",
            RegexOption.IGNORE_CASE
        )
        val iframeUrl = iframeRegex.findAll(html)
            .mapNotNull { it.groupValues.getOrNull(1) }
            .firstOrNull { src ->
                src.contains("youtube", ignoreCase = true) ||
                    src.contains("vimeo", ignoreCase = true) ||
                    src.contains("player", ignoreCase = true) ||
                    src.contains("embed", ignoreCase = true)
            }
            ?.let { resolveUrl(baseUrl, it) }

        return ExtractedVideoMedia(
            directVideoUrl = resolvedDirect,
            embedIframeUrl = iframeUrl,
            resolvedPageUrl = baseUrl
        )
    }

    private fun resolveUrl(baseUrl: String, href: String): String {
        return when {
            href.startsWith("http://") || href.startsWith("https://") -> href
            href.startsWith("//") -> "https:$href"
            href.startsWith("/") -> "$BASE_URL$href"
            else -> "${baseUrl.trimEnd('/')}/$href"
        }
    }
}
