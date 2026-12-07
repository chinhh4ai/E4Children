package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.LessonVideoEpisode
import com.example.data.PetProfile
import com.example.data.TiengAnhWebScraper
import com.example.data.VideoLesson
import com.example.data.VideoLessonRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class EpisodeWithUnlockStatus(
    val episode: LessonVideoEpisode,
    val isUnlocked: Boolean
)

data class LevelWithUnlockStatus(
    val levelName: String,
    val isUnlocked: Boolean,
    val isCompleted: Boolean,
    val completedLessonsCount: Int,
    val totalLessonsCount: Int,
    val earnedStars: Int = 0,
    val maxStars: Int = 0
)

data class LessonWithUnlockStatus(
    val lesson: VideoLesson,
    val indexInLevel: Int,
    val isUnlocked: Boolean,
    val previousLessonTitle: String?,
    val previousLessonOrder: Int?,
    val episodes: List<EpisodeWithUnlockStatus>
) {
    /**
     * Exact number of Episodes inside this Lesson (dynamically discovered from the lesson page:
     * could be 8, 12, 16, 20, 24, 40+ episodes — never clamped to 12!).
     */
    val totalVideosCount: Int
        get() = episodes.size.coerceAtLeast(1)

    val completedVideosCount: Int
        get() = episodes.count { it.episode.isCompletedTwoWatches }

    /**
     * Stars accumulated in this Lesson: each Episode awards 1 star on 1st watch and 2nd star
     * on 2nd watch (max 2 stars per Episode).
     */
    val earnedStars: Int
        get() = episodes.sumOf { it.episode.starsEarned }

    val maxStars: Int
        get() = totalVideosCount * 2

    val maxUnlockedVideoOrder: Int
        get() = episodes.lastOrNull { it.isUnlocked }?.episode?.videoOrder ?: 1

    /**
     * The first unlocked Episode inside this Lesson that has not yet been watched 2 times,
     * or Episode 1 if all are completed.
     */
    val recommendedVideoOrder: Int
        get() = episodes
            .firstOrNull { it.isUnlocked && !it.episode.isCompletedTwoWatches }
            ?.episode
            ?.videoOrder
            ?: episodes.firstOrNull()?.episode?.videoOrder
            ?: 1

    val currentActiveEpisode: LessonVideoEpisode?
        get() = episodes.firstOrNull { it.episode.videoOrder == recommendedVideoOrder }?.episode
            ?: episodes.firstOrNull()?.episode
}

data class CelebrationEvent(
    val levelName: String,
    val lessonOrder: Int,
    val lessonTitle: String,
    val videoOrder: Int,
    val totalVideosInLesson: Int,
    val newVideoWatchCount: Int,
    val starsEarnedForEpisode: Int,
    val cakesEarned: Int,
    val unlockedNextVideoOrderInLesson: Int?,
    val completedEntireLesson: Boolean,
    val unlockedNextLessonTitle: String?,
    val unlockedNextLevelName: String?
)

data class KidVideoUiState(
    val isInitialized: Boolean = false,
    val petProfile: PetProfile? = null,
    val showPetSelectionScreen: Boolean = false,
    val petReactionMessage: String? = null,
    val availableLevels: List<String> = TiengAnhWebScraper.AVAILABLE_LEVELS,
    val levelStatuses: List<LevelWithUnlockStatus> = emptyList(),
    val selectedLevel: String = "Level 1",
    val lessonsInSelectedLevel: List<LessonWithUnlockStatus> = emptyList(),
    val activeLessonId: Int? = null,
    val activeVideoOrder: Int = 1,
    val lockedPromptMessage: String? = null,
    val celebrationEvent: CelebrationEvent? = null,
    val totalStarsEarned: Int = 0
) {
    val activeLessonStatus: LessonWithUnlockStatus?
        get() = lessonsInSelectedLevel.firstOrNull { it.lesson.id == activeLessonId }

    val activeEpisodeStatus: EpisodeWithUnlockStatus?
        get() {
            val lessonStatus = activeLessonStatus ?: return null
            return lessonStatus.episodes.firstOrNull { it.episode.videoOrder == activeVideoOrder }
                ?: lessonStatus.episodes.firstOrNull { it.episode.videoOrder == lessonStatus.recommendedVideoOrder }
                ?: lessonStatus.episodes.firstOrNull()
        }

    val nextEpisodeInActiveLesson: EpisodeWithUnlockStatus?
        get() {
            val lessonStatus = activeLessonStatus ?: return null
            val currentOrder = activeEpisodeStatus?.episode?.videoOrder ?: activeVideoOrder
            return lessonStatus.episodes.firstOrNull { it.episode.videoOrder == currentOrder + 1 }
        }

    val nextLessonStatus: LessonWithUnlockStatus?
        get() {
            val current = activeLessonStatus ?: return null
            return lessonsInSelectedLevel.getOrNull(current.indexInLevel + 1)
        }

    val recommendedContinueLesson: LessonWithUnlockStatus?
        get() = lessonsInSelectedLevel.firstOrNull { it.isUnlocked && !it.lesson.isCompletedTwoWatches }
            ?: lessonsInSelectedLevel.lastOrNull { it.isUnlocked }
}

class KidVideoViewModel(
    private val repository: VideoLessonRepository
) : ViewModel() {

    private val isInitializedFlow = MutableStateFlow(false)
    private val manualShowPetSelectionFlow = MutableStateFlow(false)
    private val petReactionFlow = MutableStateFlow<String?>(null)
    private val selectedLevelFlow = MutableStateFlow("Level 1")
    private val activeLessonIdFlow = MutableStateFlow<Int?>(null)
    private val activeVideoOrderFlow = MutableStateFlow(1)
    private val lockedPromptFlow = MutableStateFlow<String?>(null)
    private val celebrationFlow = MutableStateFlow<CelebrationEvent?>(null)

    private data class OverlayState(
        val isInit: Boolean,
        val manualShowPetSelection: Boolean,
        val petReaction: String?,
        val selectedLevel: String,
        val activeLessonId: Int?,
        val activeVideoOrder: Int,
        val lockedPrompt: String?,
        val celebration: CelebrationEvent?
    )

    private val overlayFlow = combine(
        combine(isInitializedFlow, manualShowPetSelectionFlow, petReactionFlow) { init, showPet, react ->
            Triple(init, showPet, react)
        },
        combine(selectedLevelFlow, activeLessonIdFlow, activeVideoOrderFlow) { lvl, activeId, videoOrder ->
            Triple(lvl, activeId, videoOrder)
        },
        combine(lockedPromptFlow, celebrationFlow) { lockMsg, celeb ->
            Pair(lockMsg, celeb)
        }
    ) { first, second, third ->
        OverlayState(
            isInit = first.first,
            manualShowPetSelection = first.second,
            petReaction = first.third,
            selectedLevel = second.first,
            activeLessonId = second.second,
            activeVideoOrder = second.third,
            lockedPrompt = third.first,
            celebration = third.second
        )
    }

    val uiState: StateFlow<KidVideoUiState> = combine(
        repository.allLessonsFlow,
        repository.allEpisodesFlow,
        repository.petProfileFlow,
        overlayFlow
    ) { allLessons, allEpisodes, petProfile, overlay ->
        val episodesByLesson = allEpisodes.groupBy { it.lessonId }

        // Build Level unlock statuses: Level 1 -> Level 2 -> ... -> Level 6
        val levelStatuses = TiengAnhWebScraper.AVAILABLE_LEVELS.map { levelName ->
            val lessonsForLevel = allLessons
                .filter { it.levelName == levelName }
                .sortedBy { it.lessonOrder }
            val unlocked = repository.isLevelUnlocked(allLessons, levelName)
            val completedCount = lessonsForLevel.count { it.isCompletedTwoWatches }
            val totalCount = lessonsForLevel.size
            val levelEpisodes = lessonsForLevel.flatMap { l -> episodesByLesson[l.id] ?: emptyList() }
            val earnedLevelStars = levelEpisodes.sumOf { it.starsEarned }
            val maxLevelStars = levelEpisodes.size.coerceAtLeast(totalCount) * 2
            LevelWithUnlockStatus(
                levelName = levelName,
                isUnlocked = unlocked,
                isCompleted = totalCount > 0 && completedCount >= totalCount,
                completedLessonsCount = completedCount,
                totalLessonsCount = totalCount,
                earnedStars = earnedLevelStars,
                maxStars = maxLevelStars
            )
        }

        val isSelectedLevelUnlocked = repository.isLevelUnlocked(allLessons, overlay.selectedLevel)

        // Strictly sort Lessons inside the selected Level starting from Lesson 1, Lesson 2, Lesson 3...
        val levelLessonsRaw = allLessons
            .filter { it.levelName == overlay.selectedLevel }
            .sortedBy { it.lessonOrder }

        val levelLessonsWithUnlock = levelLessonsRaw.mapIndexed { idx, lesson ->
            val lessonUnlocked = isSelectedLevelUnlocked &&
                repository.isLessonUnlocked(levelLessonsRaw, idx)
            val prevLesson = if (idx > 0) levelLessonsRaw[idx - 1] else null

            // Strictly sort Episodes inside each Lesson starting from Episode 1, Episode 2, ..., Episode N
            val rawEpisodes = (episodesByLesson[lesson.id] ?: emptyList())
                .sortedBy { it.videoOrder }
                .ifEmpty {
                    listOf(
                        LessonVideoEpisode(
                            lessonId = lesson.id,
                            videoOrder = 1,
                            videoTitle = "1. ${lesson.title} - Episode 1"
                        )
                    )
                }

            val episodesWithUnlock = rawEpisodes.mapIndexed { epIdx, ep ->
                EpisodeWithUnlockStatus(
                    episode = ep,
                    isUnlocked = lessonUnlocked && repository.isVideoEpisodeUnlocked(rawEpisodes, epIdx)
                )
            }

            LessonWithUnlockStatus(
                lesson = lesson,
                indexInLevel = idx,
                isUnlocked = lessonUnlocked,
                previousLessonTitle = prevLesson?.title,
                previousLessonOrder = prevLesson?.lessonOrder,
                episodes = episodesWithUnlock
            )
        }

        // Total stars earned across all Episodes (each Episode awards 1 star per watch up to 2 stars ⭐⭐)
        val totalStars = allEpisodes.sumOf { it.starsEarned }
        val shouldShowPetOnboarding = overlay.isInit && (petProfile == null || overlay.manualShowPetSelection)

        KidVideoUiState(
            isInitialized = overlay.isInit,
            petProfile = petProfile,
            showPetSelectionScreen = shouldShowPetOnboarding,
            petReactionMessage = overlay.petReaction,
            availableLevels = TiengAnhWebScraper.AVAILABLE_LEVELS,
            levelStatuses = levelStatuses,
            selectedLevel = overlay.selectedLevel,
            lessonsInSelectedLevel = levelLessonsWithUnlock,
            activeLessonId = overlay.activeLessonId,
            activeVideoOrder = overlay.activeVideoOrder,
            lockedPromptMessage = overlay.lockedPrompt,
            celebrationEvent = overlay.celebration,
            totalStarsEarned = totalStars
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = KidVideoUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            isInitializedFlow.value = true
            repository.syncEpisodesForLevelFromNetwork(selectedLevelFlow.value)
        }
    }

    fun openPetSelectionScreen() {
        manualShowPetSelectionFlow.value = true
    }

    fun savePetSelection(petName: String, petEmoji: String, petSpeciesName: String) {
        viewModelScope.launch {
            repository.adoptOrUpdatePet(
                petName = petName,
                petEmoji = petEmoji,
                petSpeciesName = petSpeciesName
            )
            manualShowPetSelectionFlow.value = false
            petReactionFlow.value = "Xin chào! Tớ là ${petName.ifBlank { petSpeciesName }} $petEmoji!"
        }
    }

    fun feedPetOneCake() {
        val currentPet = uiState.value.petProfile ?: return
        if (currentPet.availableCakes <= 0) {
            petReactionFlow.value = "Hết bánh rồi! Bé hãy học các Episode để nhận thêm bánh 🧁 nhé!"
            return
        }
        val oldLevel = currentPet.growthLevel
        viewModelScope.launch {
            val fed = repository.feedCakeToPet()
            if (fed) {
                val newTotal = currentPet.fedCakesTotal + 1
                val leveledUp = when (newTotal) {
                    2, 6, 12, 20 -> true
                    else -> false
                }
                petReactionFlow.value = if (leveledUp) {
                    "🎉 Tuyệt vời! ${currentPet.petName} đã lớn lên Cấp ${oldLevel + 1}!"
                } else {
                    "😋 Măm măm! ${currentPet.petName} thích bánh lắm! (+1 Độ lớn)"
                }
            }
        }
    }

    fun selectLevel(level: String) {
        val levelStatus = uiState.value.levelStatuses.firstOrNull { it.levelName == level }
        if (levelStatus != null && !levelStatus.isUnlocked) {
            val levelIndex = uiState.value.availableLevels.indexOf(level)
            val prevLevel = if (levelIndex > 0) uiState.value.availableLevels[levelIndex - 1] else "Level 1"
            lockedPromptFlow.value =
                "🔒 $level đang khóa! Bé cần học xong toàn bộ các Lesson (từ Lesson 1) trong $prevLevel (mỗi Episode học đủ 2 lần đạt 2 sao ⭐⭐) mới được mở tiếp sang $level nhé!"
            return
        }
        selectedLevelFlow.value = level
        lockedPromptFlow.value = null
        viewModelScope.launch {
            repository.syncEpisodesForLevelFromNetwork(level)
        }
    }

    fun openLessonIfUnlocked(item: LessonWithUnlockStatus) {
        if (!item.isUnlocked) {
            val prevOrder = item.previousLessonOrder ?: 1
            val prevName = item.previousLessonTitle ?: "Lesson trước"
            lockedPromptFlow.value =
                "🔒 Lesson ${item.lesson.lessonOrder} đang khóa! Bé cần hoàn thành toàn bộ các Episode trong Lesson $prevOrder \"$prevName\" (mỗi Episode xem đủ 2 lần ⭐⭐) mới mở được Lesson ${item.lesson.lessonOrder} nhé!"
            return
        }
        lockedPromptFlow.value = null
        activeLessonIdFlow.value = item.lesson.id
        activeVideoOrderFlow.value = item.recommendedVideoOrder
        viewModelScope.launch {
            repository.syncEpisodesForLessonFromNetwork(item.lesson.id)
        }
    }

    fun selectVideoEpisodeInActiveLesson(videoOrder: Int) {
        val currentLesson = uiState.value.activeLessonStatus ?: return
        val targetEpisode = currentLesson.episodes.firstOrNull { it.episode.videoOrder == videoOrder } ?: return
        if (!targetEpisode.isUnlocked) {
            val prevVideoOrder = (videoOrder - 1).coerceAtLeast(1)
            lockedPromptFlow.value =
                "🔒 Episode $videoOrder đang khóa! Bé hãy học xong Episode $prevVideoOrder đủ 2 lần (đạt 2 sao ⭐⭐) để mở khóa Episode $videoOrder nhé!"
            return
        }
        lockedPromptFlow.value = null
        activeVideoOrderFlow.value = videoOrder
    }

    fun onWebEpisodesDiscovered(lessonId: Int, discoveredTitles: List<String>) {
        if (discoveredTitles.isEmpty()) return
        viewModelScope.launch {
            repository.syncDiscoveredEpisodes(lessonId, discoveredTitles)
        }
    }

    fun closeVideoPlayer() {
        activeLessonIdFlow.value = null
        celebrationFlow.value = null
    }

    fun markCurrentVideoWatchedOnce() {
        val currentLessonStatus = uiState.value.activeLessonStatus ?: return
        val currentEpisodeStatus = uiState.value.activeEpisodeStatus ?: return
        val lesson = currentLessonStatus.lesson
        val videoOrder = currentEpisodeStatus.episode.videoOrder
        val totalVideos = currentLessonStatus.totalVideosCount
        val nextLessonStatus = uiState.value.nextLessonStatus

        val currentLevelIndex = uiState.value.availableLevels.indexOf(uiState.value.selectedLevel)
        val nextLevelName = if (nextLessonStatus == null && currentLevelIndex in 0 until uiState.value.availableLevels.lastIndex) {
            uiState.value.availableLevels[currentLevelIndex + 1]
        } else null

        viewModelScope.launch {
            val result = repository.recordEpisodeWatchedOnce(
                lessonId = lesson.id,
                videoOrder = videoOrder
            )
            val updatedEp = result.updatedEpisode ?: return@launch
            celebrationFlow.value = CelebrationEvent(
                levelName = lesson.levelName,
                lessonOrder = lesson.lessonOrder,
                lessonTitle = lesson.title,
                videoOrder = videoOrder,
                totalVideosInLesson = totalVideos,
                newVideoWatchCount = updatedEp.watchCount,
                starsEarnedForEpisode = updatedEp.starsEarned,
                cakesEarned = result.cakesEarned,
                unlockedNextVideoOrderInLesson = result.unlockedNextEpisodeInLesson?.videoOrder,
                completedEntireLesson = result.completedEntireLesson,
                unlockedNextLessonTitle = if (result.completedEntireLesson) nextLessonStatus?.lesson?.title else null,
                unlockedNextLevelName = if (result.completedEntireLesson && nextLessonStatus == null) nextLevelName else null
            )
        }
    }

    fun goToNextVideoIfUnlocked() {
        val currentLessonStatus = uiState.value.activeLessonStatus ?: return
        val currentEpisodeStatus = uiState.value.activeEpisodeStatus ?: return
        val currentEp = currentEpisodeStatus.episode

        if (!currentEp.isCompletedTwoWatches) {
            val remaining = (currentEp.requiredWatches - currentEp.watchCount).coerceAtLeast(1)
            lockedPromptFlow.value =
                "Episode ${currentEp.videoOrder} mới học ${currentEp.watchCount}/2 lần (${currentEp.starsEarned}/2 ⭐). Bé cần học thêm $remaining lần nữa (đủ 2 lần ⭐⭐) mới mở được Episode tiếp theo!"
            return
        }

        // 1. If there is a next Episode inside the current Lesson, advance to it!
        val nextEpisodeInSameLesson = uiState.value.nextEpisodeInActiveLesson
        if (nextEpisodeInSameLesson != null) {
            celebrationFlow.value = null
            lockedPromptFlow.value = null
            activeVideoOrderFlow.value = nextEpisodeInSameLesson.episode.videoOrder
            return
        }

        // 2. If all Episodes in the current Lesson are done, advance to the next Lesson in this Level!
        if (!currentLessonStatus.lesson.isCompletedTwoWatches) {
            val firstIncomplete = currentLessonStatus.episodes.firstOrNull { !it.episode.isCompletedTwoWatches }
            if (firstIncomplete != null) {
                celebrationFlow.value = null
                lockedPromptFlow.value = null
                activeVideoOrderFlow.value = firstIncomplete.episode.videoOrder
                return
            }
        }

        val nextLesson = uiState.value.nextLessonStatus
        if (nextLesson != null) {
            celebrationFlow.value = null
            lockedPromptFlow.value = null
            activeLessonIdFlow.value = nextLesson.lesson.id
            activeVideoOrderFlow.value = 1
            return
        }

        // 3. If all Lessons in the current Level are finished, advance to Lesson 1 of the next Level!
        val currentLevelIndex = uiState.value.availableLevels.indexOf(uiState.value.selectedLevel)
        if (currentLevelIndex in 0 until uiState.value.availableLevels.lastIndex) {
            val nextLevel = uiState.value.availableLevels[currentLevelIndex + 1]
            celebrationFlow.value = null
            lockedPromptFlow.value = null
            selectedLevelFlow.value = nextLevel
            activeLessonIdFlow.value = null
        }
    }

    fun dismissLockedPrompt() {
        lockedPromptFlow.value = null
    }

    fun dismissCelebration() {
        celebrationFlow.value = null
    }

    class Factory(private val repository: VideoLessonRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KidVideoViewModel(repository) as T
        }
    }
}
