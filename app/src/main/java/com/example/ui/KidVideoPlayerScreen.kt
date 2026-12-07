package com.example.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.ClosedCaptionOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.GrassGreenLight
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SunnyYellow
import com.example.ui.theme.SunnyYellowLight
import com.example.ui.theme.SunshineOrange
import java.io.ByteArrayInputStream

private val BLOCKED_AD_DOMAINS = listOf(
    "googlesyndication.com",
    "doubleclick.net",
    "googleads.g.doubleclick.net",
    "adservice.google",
    "googletagservices.com",
    "pagead2.googlesyndication.com",
    "adsbygoogle",
    "adnxs.com",
    "criteo.com",
    "taboola.com",
    "outbrain.com",
    "mgid.com"
)

private fun isAdUrl(url: String): Boolean {
    val lower = url.lowercase()
    return BLOCKED_AD_DOMAINS.any { lower.contains(it) }
}

private class KidVideoJsBridge(
    private val onVideoStartedFromJs: () -> Unit,
    private val onVideoPausedFromJs: () -> Unit,
    private val onVideoCompletedFromJs: () -> Unit,
    private val onEpisodesDiscoveredFromJs: (List<String>) -> Unit,
    private val onEpisodeClickedFromJs: (Int) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun onVideoStarted() {
        mainHandler.post {
            onVideoStartedFromJs()
        }
    }

    @JavascriptInterface
    fun onVideoReady() {
        mainHandler.post {
            onVideoStartedFromJs()
        }
    }

    @JavascriptInterface
    fun onVideoPaused() {
        mainHandler.post {
            onVideoPausedFromJs()
        }
    }

    @JavascriptInterface
    fun onVideoEnded() {
        mainHandler.post {
            onVideoCompletedFromJs()
        }
    }

    @JavascriptInterface
    fun onEpisodesDiscovered(pipeSeparatedTitles: String) {
        val titles = pipeSeparatedTitles
            .split("|||")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (titles.isNotEmpty()) {
            mainHandler.post {
                onEpisodesDiscoveredFromJs(titles)
            }
        }
    }

    @JavascriptInterface
    fun onEpisodeClickedFromWeb(episodeOrder: Int) {
        mainHandler.post {
            onEpisodeClickedFromJs(episodeOrder)
        }
    }
}

@Composable
fun KidVideoPlayerScreen(
    lessonStatus: LessonWithUnlockStatus,
    activeEpisodeStatus: EpisodeWithUnlockStatus?,
    nextEpisodeInActiveLesson: EpisodeWithUnlockStatus?,
    nextLessonStatus: LessonWithUnlockStatus?,
    celebrationEvent: CelebrationEvent?,
    lockedPromptMessage: String?,
    onBack: () -> Unit,
    onPowerOffAndLock: () -> Unit,
    onSelectVideoEpisode: (Int) -> Unit,
    onWebEpisodesDiscovered: (Int, List<String>) -> Unit,
    onMarkWatchedOnce: () -> Unit,
    onGoToNextVideo: () -> Unit,
    onDismissCelebration: () -> Unit,
    onDismissLockedPrompt: () -> Unit
) {
    BackHandler {
        onBack()
    }

    val lesson = lessonStatus.lesson
    val currentEpisode = activeEpisodeStatus?.episode
        ?: lessonStatus.currentActiveEpisode
    val activeVideoOrder = currentEpisode?.videoOrder ?: 1
    val activeVideoTitle = currentEpisode?.videoTitle ?: "1. The First Story 1: A New Friend"
    val activeVideoWatchCount = currentEpisode?.watchCount ?: 0
    val isCurrentVideoDoneTwoWatches = currentEpisode?.isCompletedTwoWatches == true
    val maxUnlockedVideoOrder = lessonStatus.maxUnlockedVideoOrder
    val episodeWatchCountsJson = remember(lessonStatus.episodes) {
        lessonStatus.episodes.joinToString(prefix = "{", postfix = "}") {
            "\"${it.episode.videoOrder}\":${it.episode.watchCount}"
        }
    }

    var isVideoFullScreenRotated by remember(lesson.id, activeVideoOrder) { mutableStateOf(false) }
    var isEnglishSubtitlesEnabled by remember { mutableStateOf(true) }
    var reloadTrigger by remember { mutableIntStateOf(0) }
    var replayVideoTrigger by remember { mutableIntStateOf(0) }
    var isWebLoading by remember(lesson.id) { mutableStateOf(true) }

    // Safety ceiling: never let the loading overlay stay stuck on screen longer than 2.2 seconds
    androidx.compose.runtime.LaunchedEffect(lesson.id, reloadTrigger) {
        kotlinx.coroutines.delay(2200)
        isWebLoading = false
    }

    val context = LocalContext.current
    val view = LocalView.current
    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val controller = if (window != null) {
            WindowCompat.getInsetsController(window, view)
        } else null
        controller?.apply {
            hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            controller?.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0D1321))
            .testTag("video_player_container")
    ) {
        val isTablet = maxWidth >= 600.dp && !isVideoFullScreenRotated
        val hudButtonSize = if (isTablet) 46.dp else 40.dp
        val hudIconSize = if (isTablet) 24.dp else 20.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // 1. Top Navigation & Watch Progress HUD Bar
            PlayerTopHudBar(
                levelName = lesson.levelName,
                lessonOrder = lesson.lessonOrder,
                activeVideoOrder = activeVideoOrder,
                totalVideosCount = lessonStatus.totalVideosCount,
                activeVideoWatchCount = activeVideoWatchCount,
                isCurrentVideoDoneTwoWatches = isCurrentVideoDoneTwoWatches,
                hasNextStep = nextEpisodeInActiveLesson != null || nextLessonStatus != null,
                nextLabel = when {
                    !isCurrentVideoDoneTwoWatches -> "$activeVideoWatchCount/2"
                    nextEpisodeInActiveLesson != null -> "Episode ${activeVideoOrder + 1}"
                    else -> "Lesson ${nextLessonStatus?.lesson?.lessonOrder ?: (lesson.lessonOrder + 1)}"
                },
                isVideoFullScreenRotated = isVideoFullScreenRotated,
                isEnglishSubtitlesEnabled = isEnglishSubtitlesEnabled,
                isTablet = isTablet,
                hudButtonSize = hudButtonSize,
                hudIconSize = hudIconSize,
                onBack = onBack,
                onReplay = {
                    isVideoFullScreenRotated = false
                    replayVideoTrigger++
                },
                onMarkWatchedOnce = onMarkWatchedOnce,
                onGoToNextVideo = onGoToNextVideo,
                onToggleSubtitles = {
                    isEnglishSubtitlesEnabled = !isEnglishSubtitlesEnabled
                },
                onToggleFullScreen = {
                    isVideoFullScreenRotated = !isVideoFullScreenRotated
                },
                onPowerOffAndLock = onPowerOffAndLock
            )

            // 2. Main Content:
            //    - When FullScreen Rotated: WebView takes 100% of screen (`fillMaxSize()`).
            //    - When Tablet Normal Mode: Side-by-side 2-pane (Left = 16:9 Video Player, Right = Native Sequential Episode List).
            //    - When Phone Normal Mode: Top = 16:9 Video Player frame (hiding webpage's raw white boxes),
            //                              Bottom = Native Jetpack Compose Sequential Episode List (strictly locked 2..N!).
            if (isTablet) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Left Pane: Video Player + Active Episode Quick Action
                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black)
                        ) {
                            TiengAnhLiveVideoWebView(
                                lessonId = lesson.id,
                                pageUrl = lesson.pageUrl,
                                activeVideoOrder = activeVideoOrder,
                                activeVideoTitle = activeVideoTitle,
                                maxUnlockedVideoOrder = maxUnlockedVideoOrder,
                                episodeWatchCountsJson = episodeWatchCountsJson,
                                isVideoFullScreenRotated = false,
                                isEnglishSubtitlesEnabled = isEnglishSubtitlesEnabled,
                                reloadTrigger = reloadTrigger,
                                replayVideoTrigger = replayVideoTrigger,
                                onLoadingChanged = { isWebLoading = it },
                                onAutoVideoStarted = { isWebLoading = false },
                                onAutoVideoEnded = {
                                    isVideoFullScreenRotated = false
                                    onMarkWatchedOnce()
                                },
                                onEpisodesDiscovered = { titles ->
                                    onWebEpisodesDiscovered(lesson.id, titles)
                                },
                                onEpisodeClickedFromWeb = { clickedOrder ->
                                    onSelectVideoEpisode(clickedOrder)
                                }
                            )

                            if (isWebLoading) {
                                VideoLoadingOverlay(
                                    levelName = lesson.levelName,
                                    lessonOrder = lesson.lessonOrder,
                                    lessonTitle = lesson.title,
                                    activeVideoOrder = activeVideoOrder,
                                    isTablet = true
                                )
                            }
                        }

                        ActiveVideoProgressCard(
                            levelName = lesson.levelName,
                            lessonOrder = lesson.lessonOrder,
                            activeVideoOrder = activeVideoOrder,
                            activeVideoTitle = activeVideoTitle,
                            activeVideoWatchCount = activeVideoWatchCount,
                            isDoneTwoWatches = isCurrentVideoDoneTwoWatches,
                            onMarkWatchedOnce = onMarkWatchedOnce
                        )
                    }

                    // Right Pane: Native Sequential Episode Playlist
                    NativeSequentialVideoEpisodeList(
                        levelName = lesson.levelName,
                        lessonOrder = lesson.lessonOrder,
                        completedVideosCount = lessonStatus.completedVideosCount,
                        totalVideosCount = lessonStatus.totalVideosCount,
                        earnedLessonStars = lessonStatus.earnedStars,
                        maxLessonStars = lessonStatus.maxStars,
                        episodes = lessonStatus.episodes,
                        activeVideoOrder = activeVideoOrder,
                        onSelectVideoEpisode = onSelectVideoEpisode,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // Video Player Frame: 16:9 box in normal mode, or full screen when rotated
                    val videoBoxModifier = if (isVideoFullScreenRotated) {
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                    } else {
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.Black)
                    }

                    Box(modifier = videoBoxModifier) {
                        TiengAnhLiveVideoWebView(
                            lessonId = lesson.id,
                            pageUrl = lesson.pageUrl,
                            activeVideoOrder = activeVideoOrder,
                            activeVideoTitle = activeVideoTitle,
                            maxUnlockedVideoOrder = maxUnlockedVideoOrder,
                            episodeWatchCountsJson = episodeWatchCountsJson,
                            isVideoFullScreenRotated = isVideoFullScreenRotated,
                            isEnglishSubtitlesEnabled = isEnglishSubtitlesEnabled,
                            reloadTrigger = reloadTrigger,
                            replayVideoTrigger = replayVideoTrigger,
                            onLoadingChanged = { isWebLoading = it },
                            onAutoVideoStarted = { isWebLoading = false },
                            onAutoVideoEnded = {
                                isVideoFullScreenRotated = false
                                onMarkWatchedOnce()
                            },
                            onEpisodesDiscovered = { titles ->
                                onWebEpisodesDiscovered(lesson.id, titles)
                            },
                            onEpisodeClickedFromWeb = { clickedOrder ->
                                onSelectVideoEpisode(clickedOrder)
                            }
                        )

                        if (isWebLoading) {
                            VideoLoadingOverlay(
                                levelName = lesson.levelName,
                                lessonOrder = lesson.lessonOrder,
                                lessonTitle = lesson.title,
                                activeVideoOrder = activeVideoOrder,
                                isTablet = false
                            )
                        }
                    }

                    // Below the 16:9 Video Player: Native Sequential Episode Playlist (Strictly locks Episodes 2..N!)
                    if (!isVideoFullScreenRotated) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActiveVideoProgressCard(
                                levelName = lesson.levelName,
                                lessonOrder = lesson.lessonOrder,
                                activeVideoOrder = activeVideoOrder,
                                activeVideoTitle = activeVideoTitle,
                                activeVideoWatchCount = activeVideoWatchCount,
                                isDoneTwoWatches = isCurrentVideoDoneTwoWatches,
                                onMarkWatchedOnce = onMarkWatchedOnce
                            )

                            NativeSequentialVideoEpisodeList(
                                levelName = lesson.levelName,
                                lessonOrder = lesson.lessonOrder,
                                completedVideosCount = lessonStatus.completedVideosCount,
                                totalVideosCount = lessonStatus.totalVideosCount,
                                earnedLessonStars = lessonStatus.earnedStars,
                                maxLessonStars = lessonStatus.maxStars,
                                episodes = lessonStatus.episodes,
                                activeVideoOrder = activeVideoOrder,
                                onSelectVideoEpisode = onSelectVideoEpisode,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Celebration Popup when child finishes 1 watch of the current individual Episode
    if (celebrationEvent != null) {
        val isSecondWatchComplete = celebrationEvent.newVideoWatchCount >= 2
        val hasNextVideoInSameLesson = celebrationEvent.unlockedNextVideoOrderInLesson != null
        val completedWholeLesson = celebrationEvent.completedEntireLesson

        AlertDialog(
            onDismissRequest = onDismissCelebration,
            icon = {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .background(if (isSecondWatchComplete) GrassGreenLight else SunnyYellowLight),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isSecondWatchComplete) "⭐⭐" else "⭐",
                        fontSize = 34.sp
                    )
                }
            },
            title = {
                Text(
                    text = when {
                        completedWholeLesson && celebrationEvent.unlockedNextLevelName != null -> {
                            "Hoàn Thành Toàn Bộ Lesson ${celebrationEvent.lessonOrder}!\nĐã Mở Khóa ${celebrationEvent.unlockedNextLevelName}! (+2 ⭐ & +${celebrationEvent.cakesEarned} 🧁)"
                        }
                        completedWholeLesson -> {
                            "Hoàn Thành Tất Cả Episode Trong Lesson ${celebrationEvent.lessonOrder}!\nĐã Mở Khóa Lesson ${celebrationEvent.lessonOrder + 1}! (+2 ⭐ & +${celebrationEvent.cakesEarned} 🧁)"
                        }
                        isSecondWatchComplete && hasNextVideoInSameLesson -> {
                            "Episode ${celebrationEvent.videoOrder} Đã Học Đủ 2 Lần (Đạt 2 Sao ⭐⭐)!\nĐã Mở Khóa Episode ${celebrationEvent.unlockedNextVideoOrderInLesson} Trong Lesson ${celebrationEvent.lessonOrder}! (+${celebrationEvent.cakesEarned} 🧁)"
                        }
                        isSecondWatchComplete -> {
                            "Episode ${celebrationEvent.videoOrder} Đã Xem Đủ 2 Lần (Đạt 2 Sao ⭐⭐)!\n+${celebrationEvent.cakesEarned} Bánh 🧁 Cho Thú Cưng!"
                        }
                        else -> {
                            "Episode ${celebrationEvent.videoOrder}: Hoàn Thành Lần 1/2 (Đạt 1 Sao ⭐☆, +${celebrationEvent.cakesEarned} 🧁)!\nHọc thêm 1 lần nữa để đạt đủ 2 sao (⭐⭐) và mở Episode tiếp theo!"
                        }
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = DeepNavyText
                )
            },
            confirmButton = {
                if (isSecondWatchComplete && (hasNextVideoInSameLesson || completedWholeLesson)) {
                    Button(
                        onClick = {
                            onDismissCelebration()
                            onGoToNextVideo()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GrassGreen),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("celebration_next_video_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = when {
                                hasNextVideoInSameLesson -> "Sang Episode ${celebrationEvent.unlockedNextVideoOrderInLesson}"
                                celebrationEvent.unlockedNextLevelName != null -> "Sang ${celebrationEvent.unlockedNextLevelName}"
                                else -> "Sang Lesson ${celebrationEvent.lessonOrder + 1}"
                            }
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            onDismissCelebration()
                            replayVideoTrigger++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SunshineOrange),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("celebration_replay_button")
                    ) {
                        Icon(imageVector = Icons.Default.Replay, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Học Lần 2 Episode ${celebrationEvent.videoOrder} Ngay")
                    }
                }
            }
        )
    }

    if (lockedPromptMessage != null) {
        AlertDialog(
            onDismissRequest = onDismissLockedPrompt,
            icon = {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = null,
                    tint = SunshineOrange,
                    modifier = Modifier.size(44.dp)
                )
            },
            title = {
                Text(
                    text = "⭐⭐ Cần Học Đủ 2 Lần Mới Mở Episode Tiếp",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    color = DeepNavyText
                )
            },
            text = {
                Text(
                    text = lockedPromptMessage,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = DeepNavyText
                )
            },
            confirmButton = {
                Button(
                    onClick = onDismissLockedPrompt,
                    colors = ButtonDefaults.buttonColors(containerColor = SunshineOrange),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Học tiếp Episode đang mở")
                }
            }
        )
    }
}

@Composable
private fun PlayerTopHudBar(
    levelName: String,
    lessonOrder: Int,
    activeVideoOrder: Int,
    totalVideosCount: Int,
    activeVideoWatchCount: Int,
    isCurrentVideoDoneTwoWatches: Boolean,
    hasNextStep: Boolean,
    nextLabel: String,
    isVideoFullScreenRotated: Boolean,
    isEnglishSubtitlesEnabled: Boolean,
    isTablet: Boolean,
    hudButtonSize: androidx.compose.ui.unit.Dp,
    hudIconSize: androidx.compose.ui.unit.Dp,
    onBack: () -> Unit,
    onReplay: () -> Unit,
    onMarkWatchedOnce: () -> Unit,
    onGoToNextVideo: () -> Unit,
    onToggleSubtitles: () -> Unit,
    onToggleFullScreen: () -> Unit,
    onPowerOffAndLock: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = if (isTablet) 16.dp else 10.dp,
                vertical = if (isTablet) 8.dp else 6.dp
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Top-Left: Back Button + Replay Button
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 10.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(hudButtonSize)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .testTag("back_to_list_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White,
                    modifier = Modifier.size(hudIconSize)
                )
            }

            IconButton(
                onClick = onReplay,
                modifier = Modifier
                    .size(hudButtonSize)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .testTag("replay_video_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Replay,
                    contentDescription = "Tải lại",
                    tint = Color.White,
                    modifier = Modifier.size(hudIconSize)
                )
            }
        }

        // Top-Center: Level => Lesson => Episode Status + 2-Star Status + Next Button
        Row(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = if (isTablet) 10.dp else 6.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 10.dp else 6.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFF1E293B),
                border = BorderStroke(
                    1.5.dp,
                    if (isCurrentVideoDoneTwoWatches) GrassGreen else SunnyYellow
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onMarkWatchedOnce() }
                    .testTag("complete_watch_button")
            ) {
                Row(
                    modifier = Modifier
                        .padding(
                            horizontal = if (isTablet) 14.dp else 9.dp,
                            vertical = if (isTablet) 7.dp else 5.dp
                        )
                        .testTag("player_watch_count_badge"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (isTablet) {
                            "$levelName • Lesson $lessonOrder • Ep $activeVideoOrder/$totalVideosCount"
                        } else {
                            "L$lessonOrder • Ep $activeVideoOrder/$totalVideosCount"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = if (isTablet) 13.sp else 11.sp,
                        color = Color.White
                    )
                    repeat(2) { idx ->
                        val earned = activeVideoWatchCount >= (idx + 1)
                        Icon(
                            imageVector = if (earned) Icons.Default.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (earned) SunnyYellow else Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.size(if (isTablet) 20.dp else 16.dp)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = SunshineOrange,
                        modifier = Modifier.size(if (isTablet) 24.dp else 20.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Hoàn thành 1 lần học Episode này",
                                tint = Color.White,
                                modifier = Modifier.size(if (isTablet) 15.dp else 13.dp)
                            )
                        }
                    }
                }
            }

            if (hasNextStep) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isCurrentVideoDoneTwoWatches) GrassGreen else Color(0xFF1E293B),
                    border = BorderStroke(
                        1.dp,
                        if (isCurrentVideoDoneTwoWatches) GrassGreen else Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onGoToNextVideo() }
                        .testTag("next_video_button")
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = if (isTablet) 12.dp else 9.dp,
                            vertical = if (isTablet) 7.dp else 5.dp
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isCurrentVideoDoneTwoWatches) {
                                Icons.AutoMirrored.Filled.ArrowForward
                            } else {
                                Icons.Default.Lock
                            },
                            contentDescription = "Episode tiếp theo",
                            tint = if (isCurrentVideoDoneTwoWatches) Color.White else SunnyYellow,
                            modifier = Modifier.size(if (isTablet) 17.dp else 15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = nextLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = if (isTablet) 13.sp else 11.sp,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Top-Right: English CC Badge + Rotate Fullscreen 90° + Power/Lock Button
        Row(
            horizontalArrangement = Arrangement.spacedBy(if (isTablet) 8.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (isEnglishSubtitlesEnabled) GrassGreen else Color(0xFF334155),
                border = BorderStroke(
                    1.dp,
                    if (isEnglishSubtitlesEnabled) GrassGreenLight else Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onToggleSubtitles() }
                    .testTag("subtitle_toggle_button")
            ) {
                Row(
                    modifier = Modifier.padding(
                        horizontal = if (isTablet) 10.dp else 8.dp,
                        vertical = if (isTablet) 7.dp else 5.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (isEnglishSubtitlesEnabled) {
                            Icons.Default.ClosedCaption
                        } else {
                            Icons.Default.ClosedCaptionOff
                        },
                        contentDescription = if (isEnglishSubtitlesEnabled) {
                            "Phụ đề English đang bật"
                        } else {
                            "Phụ đề English đang tắt"
                        },
                        tint = Color.White,
                        modifier = Modifier.size(if (isTablet) 18.dp else 16.dp)
                    )
                    Text(
                        text = if (isEnglishSubtitlesEnabled) "EN" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = if (isTablet) 12.sp else 10.sp,
                        color = Color.White
                    )
                }
            }

            IconButton(
                onClick = onToggleFullScreen,
                modifier = Modifier
                    .size(hudButtonSize)
                    .clip(CircleShape)
                    .background(
                        if (isVideoFullScreenRotated) SunshineOrange else Color.White.copy(alpha = 0.14f)
                    )
                    .testTag("toggle_focus_mode_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ScreenRotation,
                    contentDescription = "Xoay tràn màn hình",
                    tint = Color.White,
                    modifier = Modifier.size(hudIconSize)
                )
            }

            IconButton(
                onClick = onPowerOffAndLock,
                modifier = Modifier
                    .size(hudButtonSize)
                    .clip(CircleShape)
                    .background(com.example.ui.theme.BerryPink.copy(alpha = 0.9f))
                    .testTag("player_power_lock_button")
            ) {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = "Tắt ứng dụng và khóa màn hình",
                    tint = Color.White,
                    modifier = Modifier.size(hudIconSize)
                )
            }
        }
    }
}

@Composable
private fun ActiveVideoProgressCard(
    levelName: String,
    lessonOrder: Int,
    activeVideoOrder: Int,
    activeVideoTitle: String,
    activeVideoWatchCount: Int,
    isDoneTwoWatches: Boolean,
    onMarkWatchedOnce: () -> Unit
) {
    val cleanTitle = activeVideoTitle
        .replace(Regex("""^\d{1,3}\.\s*"""), "")
        .ifBlank { activeVideoTitle }
    val starsEarned = activeVideoWatchCount.coerceIn(0, 2)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF172554),
        border = BorderStroke(1.5.dp, if (isDoneTwoWatches) GrassGreen else SunnyYellow),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$levelName => Lesson $lessonOrder => Episode $activeVideoOrder: $cleanTitle",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isDoneTwoWatches) {
                        "✅ Đã học đủ 2/2 lần (+2/2 ⭐ ⭐⭐) • Đã mở khóa Episode ${activeVideoOrder + 1}!"
                    } else {
                        "Tiến độ Episode $activeVideoOrder: $activeVideoWatchCount/2 lần (+$starsEarned/2 ⭐) • Học đủ 2 lần để nhận 2 sao & mở Episode ${activeVideoOrder + 1}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 11.sp,
                    color = if (isDoneTwoWatches) GrassGreenLight else SunnyYellowLight
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = RoundedCornerShape(50),
                color = if (isDoneTwoWatches) GrassGreen else SunshineOrange,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onMarkWatchedOnce() }
                    .testTag("confirm_one_watch_card_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (activeVideoWatchCount == 0) "Xong lần 1 (+1 ⭐)" else "Xong lần 2 (+1 ⭐)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Native Jetpack Compose Sequential Episode Playlist for the current Lesson (Lesson 1, Lesson 2, ...).
 * - Dynamically displays all N episodes of the Lesson (whether 8, 12, 16, 20, 24, 40+ episodes).
 * - Episode 1 is unlocked initially; Episode K+1 is strictly LOCKED (`🔒 Khóa • ☆☆ 0/2`) until Episode K
 *   has been watched 2 times (`⭐⭐ 2/2`).
 */
@Composable
private fun NativeSequentialVideoEpisodeList(
    levelName: String,
    lessonOrder: Int,
    completedVideosCount: Int,
    totalVideosCount: Int,
    earnedLessonStars: Int,
    maxLessonStars: Int,
    episodes: List<EpisodeWithUnlockStatus>,
    activeVideoOrder: Int,
    onSelectVideoEpisode: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF111827))
            .padding(10.dp)
            .testTag("episode_selector_row"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Playlist Header showing Level => Lesson => Episode count & stars
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$levelName • Lesson $lessonOrder ($totalVideosCount Episode)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (completedVideosCount >= totalVideosCount) GrassGreen else Color(0xFF1E293B),
                    border = BorderStroke(1.dp, SunnyYellow.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = "Ep: $completedVideosCount/$totalVideosCount • ⭐ $earnedLessonStars/$maxLessonStars",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = SunnyYellow,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(
                items = episodes,
                key = { it.episode.videoOrder }
            ) { epStatus ->
                val ep = epStatus.episode
                val isSelected = ep.videoOrder == activeVideoOrder
                val isUnlocked = epStatus.isUnlocked
                val isDoneTwo = ep.isCompletedTwoWatches

                val cleanTitle = ep.videoTitle
                    .replace(Regex("""^\d{1,3}\.\s*"""), "")
                    .ifBlank { ep.videoTitle }

                val rowBg = when {
                    isSelected -> Color(0xFF2563EB)
                    !isUnlocked -> Color(0xFF1E293B).copy(alpha = 0.72f)
                    isDoneTwo -> Color(0xFF14532D)
                    else -> Color(0xFF1E3A8A)
                }
                val rowBorder = when {
                    isSelected -> BorderStroke(2.dp, SunnyYellow)
                    !isUnlocked -> BorderStroke(1.dp, Color(0xFF475569))
                    isDoneTwo -> BorderStroke(1.5.dp, GrassGreen)
                    else -> BorderStroke(1.5.dp, SkyBlue)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = rowBg,
                    border = rowBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelectVideoEpisode(ep.videoOrder) }
                        .testTag("episode_chip_${ep.videoOrder}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Left Icon / Episode Order Number Badge
                            Surface(
                                shape = CircleShape,
                                color = when {
                                    isSelected -> SunnyYellow
                                    !isUnlocked -> Color(0xFF334155)
                                    isDoneTwo -> GrassGreen
                                    else -> SkyBlue
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    if (!isUnlocked) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Đang khóa",
                                            tint = Color(0xFF94A3B8),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${ep.videoOrder}.",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (isSelected) DeepNavyText else Color.White
                                        )
                                    }
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Episode ${ep.videoOrder}: $cleanTitle",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected || isUnlocked) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isUnlocked) Color.White else Color(0xFF94A3B8),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = when {
                                        !isUnlocked -> "🔒 Chưa mở • Cần học xong Episode ${ep.videoOrder - 1} đủ 2 lần (⭐⭐)"
                                        isSelected && !isDoneTwo -> "▶ Đang học • Đã học ${ep.watchCount}/2 lần (+${ep.starsEarned}/2 ⭐)"
                                        isDoneTwo -> "✅ Đã học đủ 2/2 lần (+2/2 ⭐)"
                                        else -> "Đã mở khóa • ${ep.watchCount}/2 lần (+${ep.starsEarned}/2 ⭐)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp,
                                    color = when {
                                        !isUnlocked -> Color(0xFF94A3B8)
                                        isSelected -> SunnyYellowLight
                                        isDoneTwo -> GrassGreenLight
                                        else -> Color.White.copy(alpha = 0.8f)
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        // Right Status & 2-Star Pill
                        val badgeBg = when {
                            !isUnlocked -> Color(0xFF334155)
                            isSelected -> SunnyYellow
                            isDoneTwo -> GrassGreen
                            else -> SkyBlue
                        }
                        val badgeTextColor = when {
                            !isUnlocked -> Color(0xFFCBD5E1)
                            isSelected -> DeepNavyText
                            else -> Color.White
                        }
                        val starsLabel = when {
                            ep.watchCount >= 2 -> "⭐⭐ 2/2"
                            ep.watchCount == 1 -> "⭐☆ 1/2"
                            else -> "☆☆ 0/2"
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = badgeBg
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (!isUnlocked) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Khóa",
                                        tint = badgeTextColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = "Khóa • $starsLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeTextColor
                                    )
                                } else if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = "Đang học",
                                        tint = badgeTextColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = starsLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeTextColor
                                    )
                                } else {
                                    Text(
                                        text = if (isDoneTwo) "✅ $starsLabel" else starsLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = badgeTextColor
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoLoadingOverlay(
    levelName: String,
    lessonOrder: Int,
    lessonTitle: String,
    activeVideoOrder: Int,
    isTablet: Boolean
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.75f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                color = SunnyYellow,
                strokeWidth = 4.dp,
                modifier = Modifier.size(if (isTablet) 56.dp else 44.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "🎬 $levelName • Lesson $lessonOrder ($lessonTitle) • Episode $activeVideoOrder",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
        }
    }
}

private class WebViewSyncStateHolder(
    var pageKey: String = "",
    var isPageLoaded: Boolean = false,
    var activeVideoOrder: Int = 1,
    var activeVideoTitle: String = "",
    var maxUnlockedVideoOrder: Int = 1,
    var episodeWatchCountsJson: String = "{}",
    var isVideoFullScreenRotated: Boolean = false,
    var isEnglishSubtitlesEnabled: Boolean = true,
    var replayVideoTrigger: Int = 0
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun TiengAnhLiveVideoWebView(
    lessonId: Int,
    pageUrl: String,
    activeVideoOrder: Int,
    activeVideoTitle: String,
    maxUnlockedVideoOrder: Int,
    episodeWatchCountsJson: String,
    isVideoFullScreenRotated: Boolean,
    isEnglishSubtitlesEnabled: Boolean,
    reloadTrigger: Int,
    replayVideoTrigger: Int,
    onLoadingChanged: (Boolean) -> Unit,
    onAutoVideoStarted: () -> Unit,
    onAutoVideoEnded: () -> Unit,
    onEpisodesDiscovered: (List<String>) -> Unit,
    onEpisodeClickedFromWeb: (Int) -> Unit
) {
    AndroidView(
        modifier = Modifier
            .fillMaxSize()
            .testTag("tienganh_webview"),
        factory = { context ->
            val stateHolder = WebViewSyncStateHolder(
                activeVideoOrder = activeVideoOrder,
                activeVideoTitle = activeVideoTitle,
                maxUnlockedVideoOrder = maxUnlockedVideoOrder,
                episodeWatchCountsJson = episodeWatchCountsJson,
                isVideoFullScreenRotated = isVideoFullScreenRotated,
                isEnglishSubtitlesEnabled = isEnglishSubtitlesEnabled,
                replayVideoTrigger = replayVideoTrigger
            )

            val container = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
            }

            val customViewContainer = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                visibility = View.GONE
            }

            val webView = WebView(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.BLACK)
                keepScreenOn = true
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadsImagesAutomatically = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    javaScriptCanOpenWindowsAutomatically = false
                    userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
                }

                addJavascriptInterface(
                    KidVideoJsBridge(
                        onVideoStartedFromJs = {
                            onLoadingChanged(false)
                            onAutoVideoStarted()
                        },
                        onVideoPausedFromJs = {},
                        onVideoCompletedFromJs = onAutoVideoEnded,
                        onEpisodesDiscoveredFromJs = { titles ->
                            onEpisodesDiscovered(titles)
                        },
                        onEpisodeClickedFromJs = onEpisodeClickedFromWeb
                    ),
                    "KidVideoBridge"
                )

                webChromeClient = object : WebChromeClient() {
                    private var customView: View? = null
                    private var customViewCallback: CustomViewCallback? = null

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        if (customView != null) {
                            callback?.onCustomViewHidden()
                            return
                        }
                        customView = view
                        customViewCallback = callback
                        customViewContainer.addView(
                            view,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                        customViewContainer.visibility = View.VISIBLE
                        onLoadingChanged(false)
                        onAutoVideoStarted()
                    }

                    override fun onHideCustomView() {
                        val view = customView ?: return
                        customViewContainer.visibility = View.GONE
                        customViewContainer.removeView(view)
                        customView = null
                        customViewCallback?.onCustomViewHidden()
                    }
                }

                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): WebResourceResponse? {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (isAdUrl(reqUrl)) {
                            return WebResourceResponse(
                                "text/plain",
                                "UTF-8",
                                ByteArrayInputStream(ByteArray(0))
                            )
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val reqUrl = request?.url?.toString().orEmpty()
                        if (isAdUrl(reqUrl)) return true
                        return !(reqUrl.startsWith("http://") || reqUrl.startsWith("https://"))
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        stateHolder.isPageLoaded = true
                        if (view != null) {
                            injectAdFreeVideoPlayerScript(
                                webView = view,
                                activeVideoOrder = stateHolder.activeVideoOrder,
                                activeVideoTitle = stateHolder.activeVideoTitle,
                                maxUnlockedVideoOrder = stateHolder.maxUnlockedVideoOrder,
                                episodeWatchCountsJson = stateHolder.episodeWatchCountsJson,
                                isVideoFullScreenRotated = stateHolder.isVideoFullScreenRotated,
                                isEnglishSubtitlesEnabled = stateHolder.isEnglishSubtitlesEnabled,
                                replayVideoTrigger = stateHolder.replayVideoTrigger
                            )
                        }
                        onLoadingChanged(false)
                    }
                }
            }

            container.addView(webView)
            container.addView(customViewContainer)
            container.tag = Pair(webView, stateHolder)
            container
        },
        update = { container ->
            @Suppress("UNCHECKED_CAST")
            val (webView, stateHolder) = container.tag as Pair<WebView, WebViewSyncStateHolder>
            stateHolder.activeVideoOrder = activeVideoOrder
            stateHolder.activeVideoTitle = activeVideoTitle
            stateHolder.maxUnlockedVideoOrder = maxUnlockedVideoOrder
            stateHolder.episodeWatchCountsJson = episodeWatchCountsJson
            stateHolder.isVideoFullScreenRotated = isVideoFullScreenRotated
            stateHolder.isEnglishSubtitlesEnabled = isEnglishSubtitlesEnabled
            stateHolder.replayVideoTrigger = replayVideoTrigger

            val newPageKey = "${lessonId}_${pageUrl}_$reloadTrigger"
            if (stateHolder.pageKey != newPageKey) {
                stateHolder.pageKey = newPageKey
                stateHolder.isPageLoaded = false
                onLoadingChanged(true)
                webView.loadUrl(pageUrl)
            } else if (stateHolder.isPageLoaded) {
                injectAdFreeVideoPlayerScript(
                    webView = webView,
                    activeVideoOrder = stateHolder.activeVideoOrder,
                    activeVideoTitle = stateHolder.activeVideoTitle,
                    maxUnlockedVideoOrder = stateHolder.maxUnlockedVideoOrder,
                    episodeWatchCountsJson = stateHolder.episodeWatchCountsJson,
                    isVideoFullScreenRotated = stateHolder.isVideoFullScreenRotated,
                    isEnglishSubtitlesEnabled = stateHolder.isEnglishSubtitlesEnabled,
                    replayVideoTrigger = stateHolder.replayVideoTrigger
                )
            }
        }
    )
}

/**
 * 1. Strips Google AdSense ads, headers, footers, menus, and "Làm bài tập" boxes without disturbing
 *    the webpage's video player initialization script.
 * 2. Visually hides non-video sections below the video player (`opacity: 0 !important; pointer-events: none !important;`)
 *    both while the player placeholder ("Đang tải trình phát video...") is initializing and after `<video>` is created,
 *    so the user never sees the empty white box or the webpage's unlocked episode list.
 * 3. Uses Lowest Common Ancestor (LCA) DOM matching (`hasDescendantMatchingEpisode`) to discover
 *    ALL episodes (1..N, supporting lessons with >12 episodes, e.g. 16, 20, 24, 40+ episodes)
 *    and programmatically switches the video ONLY when `activeVideoOrder` changes after `<video>` is ready.
 * 4. Automatically enables English subtitles (`<track>` / `textTracks`, Video.js, JWPlayer, Plyr,
 *    YouTube embed `cc_load_policy=1`, custom CC buttons, and live DOM subtitle box mirroring)
 *    by default whenever videos play.
 */
private fun injectAdFreeVideoPlayerScript(
    webView: WebView,
    activeVideoOrder: Int,
    activeVideoTitle: String,
    maxUnlockedVideoOrder: Int,
    episodeWatchCountsJson: String,
    isVideoFullScreenRotated: Boolean,
    isEnglishSubtitlesEnabled: Boolean,
    replayVideoTrigger: Int
) {
    val safeTargetTitle = activeVideoTitle
        .replace(Regex("""^\d{1,3}\.\s*"""), "")
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("\n", " ")
        .trim()

    val js = """
        (function() {
            window.kidFullScreenActive = $isVideoFullScreenRotated;
            window.kidEnglishSubtitlesEnabled = $isEnglishSubtitlesEnabled;
            window.kidTargetVideoOrder = $activeVideoOrder;
            window.kidTargetVideoCleanTitle = '$safeTargetTitle';
            window.kidMaxUnlockedOrder = $maxUnlockedVideoOrder;
            window.kidEpisodeWatchCounts = $episodeWatchCountsJson;

            // Handle in-place replay (e.g. "Học Lần 2 Episode X Ngay" or Replay button) without reloading the page
            var incomingReplayTrigger = $replayVideoTrigger;
            if (typeof window.kidLastReplayTrigger === 'undefined') {
                window.kidLastReplayTrigger = incomingReplayTrigger;
            } else if (window.kidLastReplayTrigger !== incomingReplayTrigger) {
                window.kidLastReplayTrigger = incomingReplayTrigger;
                var existingVideo = document.querySelector('video');
                if (existingVideo) {
                    existingVideo.dataset.kidEndedForCurrentRun = '';
                    try { existingVideo.currentTime = 0; } catch (e) {}
                    try {
                        var playPromise = existingVideo.play();
                        if (playPromise && playPromise.catch) playPromise.catch(function() {});
                    } catch (e) {}
                }
            }

            // Helper: Extract text with spaces between child elements so <span>1.</span><span>The First Story...</span>
            // becomes "1. The First Story..." instead of "1.The First Story..."
            function getSpacedText(node) {
                if (!node) return '';
                if (node.nodeType === 3) return node.nodeValue || '';
                if (node.nodeType !== 1) return '';
                var tag = (node.tagName || '').toUpperCase();
                if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'NOSCRIPT') return '';
                var parts = [];
                for (var c = node.firstChild; c; c = c.nextSibling) {
                    var t = getSpacedText(c);
                    if (t) parts.push(t);
                }
                return parts.join(' ').replace(/\s+/g, ' ').trim();
            }

            // 1. Install global window capture-phase click blocker so locked episodes can NEVER be triggered
            if (!window.kidGlobalEpisodeGuardInstalled) {
                window.kidGlobalEpisodeGuardInstalled = true;
                var guardedEvents = ['click', 'mousedown', 'mouseup', 'pointerdown', 'pointerup', 'touchend'];
                guardedEvents.forEach(function(evtName) {
                    window.addEventListener(evtName, function(ev) {
                        if (window.kidProgrammaticEpisodeClick) return;
                        var target = ev.target;
                        if (!target || !target.closest) return;
                        var epRow = target.closest('[data-kid-episode-order]');
                        if (!epRow) return;

                        var epOrder = parseInt(epRow.getAttribute('data-kid-episode-order') || '0', 10);
                        if (!epOrder) return;

                        var maxUnlocked = window.kidMaxUnlockedOrder || 1;
                        if (epOrder > maxUnlocked) {
                            ev.preventDefault();
                            ev.stopPropagation();
                            ev.stopImmediatePropagation();
                            if (evtName === 'click' && window.KidVideoBridge && window.KidVideoBridge.onEpisodeClickedFromWeb) {
                                window.KidVideoBridge.onEpisodeClickedFromWeb(epOrder);
                            }
                            return false;
                        }
                    }, true);
                });
            }

            // 2. Remove Google AdSense ads and non-lesson links
            function cleanAdsAndButtons() {
                var adSelectors = [
                    'ins.adsbygoogle',
                    '.adsbygoogle',
                    '[id*="google_ads"]',
                    '[class*="adsbygoogle"]',
                    'iframe[id*="aswift"]',
                    'iframe[src*="googleads"]',
                    'iframe[src*="doubleclick"]',
                    'iframe[src*="googlesyndication"]',
                    '.google-auto-placed',
                    '.ap_container'
                ];
                var adNodes = document.querySelectorAll(adSelectors.join(','));
                adNodes.forEach(function(node) {
                    try { node.remove(); } catch (e) {}
                });

                var clickables = document.querySelectorAll('a, button');
                clickables.forEach(function(el) {
                    var txt = (el.innerText || '').trim().toLowerCase();
                    var href = (el.getAttribute('href') || '').toLowerCase();
                    if (txt.indexOf('làm bài tập') !== -1 ||
                        txt.indexOf('tải pdf') !== -1 ||
                        txt.indexOf('tải mp3') !== -1 ||
                        href.indexOf('.zip') !== -1) {
                        el.style.setProperty('display', 'none', 'important');
                    }
                });
            }
            cleanAdsAndButtons();

            // 3. Discover ALL Episodes (1..N, supporting lessons with >12 episodes) using Lowest Common Ancestor DOM check
            var epRegex = /^(\d{1,3})\.\s*([A-Za-z0-9"'\(\[\S][\s\S]*)$/;
            function hasDescendantMatchingEpisode(el) {
                if (!el || !el.children || el.children.length === 0) return false;
                for (var c = 0; c < el.children.length; c++) {
                    var child = el.children[c];
                    var ct = getSpacedText(child);
                    if (ct && ct.length >= 3 && ct.length <= 130 && epRegex.test(ct)) {
                        return true;
                    }
                    if (hasDescendantMatchingEpisode(child)) {
                        return true;
                    }
                }
                return false;
            }

            function syncEpisodesAndEnforceLocks() {
                var episodeMap = {};
                var episodeTitleMap = {};
                var orderedEpisodeOrders = [];

                var candidates = document.querySelectorAll('.entry-content *, article *, main *, body *');
                for (var i = 0; i < candidates.length; i++) {
                    var el = candidates[i];
                    var tag = (el.tagName || '').toUpperCase();
                    if (tag === 'SCRIPT' || tag === 'STYLE' || tag === 'VIDEO' || tag === 'SOURCE') continue;

                    var normText = getSpacedText(el);
                    if (!normText || normText.length < 3 || normText.length > 130) continue;

                    var m = normText.match(epRegex);
                    if (m && !hasDescendantMatchingEpisode(el)) {
                        var epNum = parseInt(m[1], 10);
                        var titlePart = m[2].trim();
                        if (epNum >= 1 && epNum <= 500 && titlePart.length >= 2) {
                            if (!episodeMap[epNum]) {
                                orderedEpisodeOrders.push(epNum);
                            }
                            episodeMap[epNum] = el;
                            episodeTitleMap[epNum] = epNum + '. ' + titlePart;
                        }
                    }
                }

                orderedEpisodeOrders.sort(function(a, b) { return a - b; });

                // Report all discovered Episodes (1..N) to Android Room DB whenever the discovered list changes
                if (orderedEpisodeOrders.length > 0) {
                    var titles = [];
                    for (var k = 0; k < orderedEpisodeOrders.length; k++) {
                        var ord = orderedEpisodeOrders[k];
                        titles.push(episodeTitleMap[ord] || (ord + '. Episode ' + ord));
                    }
                    var titlesSig = titles.join('|||');
                    if (window.kidLastReportedTitlesSig !== titlesSig) {
                        window.kidLastReportedTitlesSig = titlesSig;
                        if (window.KidVideoBridge && window.KidVideoBridge.onEpisodesDiscovered) {
                            window.KidVideoBridge.onEpisodesDiscovered(titlesSig);
                        }
                    }
                }

                var video = document.querySelector('video');
                var videoAnchor = video;
                if (!videoAnchor) {
                    for (var aIdx = 0; aIdx < candidates.length; aIdx++) {
                        var cNode = candidates[aIdx];
                        if (!cNode.children || cNode.children.length === 0) {
                            var cTxt = (cNode.textContent || '').trim();
                            if (cTxt.indexOf('Đang tải trình phát video') !== -1) {
                                videoAnchor = cNode;
                                break;
                            }
                        }
                    }
                }

                // Mark episode elements with lock state & make them (and their card containers) visually invisible inside the 16:9 video frame
                for (var j = 0; j < orderedEpisodeOrders.length; j++) {
                    var epOrder = orderedEpisodeOrders[j];
                    var epEl = episodeMap[epOrder];
                    if (!epEl) continue;
                    var isLocked = epOrder > (window.kidMaxUnlockedOrder || 1);
                    epEl.setAttribute('data-kid-episode-order', String(epOrder));
                    epEl.setAttribute('data-kid-episode-state', isLocked ? 'locked' : 'unlocked');
                    epEl.classList.add('kid-non-video-section');

                    var epAnc = epEl.parentElement;
                    while (epAnc && epAnc !== document.body && epAnc !== document.documentElement) {
                        if (videoAnchor && epAnc.contains(videoAnchor)) {
                            break;
                        }
                        epAnc.classList.add('kid-non-video-section');
                        epAnc = epAnc.parentElement;
                    }
                }

                // Helper to avoid hiding native/custom subtitle & caption nodes (excluding settings/menus/dialogs)
                function isSubtitleNode(el) {
                    if (!el) return false;
                    var tag = (el.tagName || '').toUpperCase();
                    if (tag === 'TRACK') return true;
                    if (el.id === 'kid-live-subtitle-overlay') return true;
                    var sig = ((el.id || '') + ' ' + (typeof el.className === 'string' ? el.className : '')).toLowerCase();
                    if (sig.indexOf('setting') !== -1 ||
                        sig.indexOf('menu') !== -1 ||
                        sig.indexOf('dialog') !== -1 ||
                        sig.indexOf('modal') !== -1 ||
                        sig.indexOf('control') !== -1 ||
                        sig.indexOf('button') !== -1) {
                        return false;
                    }
                    return sig.indexOf('sub') !== -1 ||
                           sig.indexOf('caption') !== -1 ||
                           sig.indexOf('cue') !== -1 ||
                           sig.indexOf('vjs-text-track') !== -1 ||
                           sig.indexOf('jw-captions') !== -1 ||
                           sig.indexOf('plyr__captions') !== -1;
                }

                // Hide any white-background non-video boxes (e.g. empty white box below the player),
                // while preserving live subtitle containers for mirroring/display.
                if (videoAnchor) {
                    for (var wIdx = 0; wIdx < candidates.length; wIdx++) {
                        var wEl = candidates[wIdx];
                        if (isSubtitleNode(wEl)) continue;
                        if (!wEl.contains(videoAnchor) && !videoAnchor.contains(wEl)) {
                            var computedBg = window.getComputedStyle ? window.getComputedStyle(wEl).backgroundColor : '';
                            if (computedBg === 'rgb(255, 255, 255)' || computedBg === '#ffffff' || computedBg === '#fff') {
                                wEl.classList.add('kid-non-video-section');
                            }
                        }
                    }
                }

                // Visually hide all non-video sibling sections below the video player
                var videoPlayerBox = videoAnchor;
                if (videoAnchor) {
                    var walk = videoAnchor.parentElement;
                    while (walk && walk !== document.body && walk !== document.documentElement) {
                        var walkText = getSpacedText(walk);
                        var hasMultipleEpisodes = /\b1\.\s*\S[\s\S]*\b2\.\s*\S/.test(walkText);
                        var hasExercise = walkText.toLowerCase().indexOf('làm bài tập') !== -1;
                        if (hasMultipleEpisodes || hasExercise) {
                            break;
                        }
                        videoPlayerBox = walk;
                        walk = walk.parentElement;
                    }

                    var curr = videoPlayerBox;
                    while (curr && curr !== document.body && curr !== document.documentElement) {
                        var parent = curr.parentElement;
                        if (parent && parent.children) {
                            for (var s = 0; s < parent.children.length; s++) {
                                var sib = parent.children[s];
                                if (sib !== curr && !sib.contains(videoAnchor)) {
                                    sib.classList.add('kid-non-video-section');
                                }
                            }
                        }
                        curr = parent;
                    }
                }

                if (!video) {
                    // Do NOT click episode rows before the webpage's video player has finished initializing!
                    return;
                }

                if (!window.kidVideoReadyNotified) {
                    window.kidVideoReadyNotified = true;
                    if (window.KidVideoBridge && window.KidVideoBridge.onVideoReady) {
                        window.KidVideoBridge.onVideoReady();
                    }
                }

                var targetOrder = window.kidTargetVideoOrder || 1;
                // On initial page load, Episode 1 is ALREADY loaded by the webpage by default!
                if (typeof window.kidCurrentLoadedOrder === 'undefined') {
                    window.kidCurrentLoadedOrder = 1;
                }

                var targetEl = episodeMap[targetOrder];
                if (!targetEl && window.kidTargetVideoCleanTitle && window.kidTargetVideoCleanTitle.length >= 3) {
                    var needle = window.kidTargetVideoCleanTitle.toLowerCase();
                    for (var cIdx = 0; cIdx < candidates.length; cIdx++) {
                        var cand = candidates[cIdx];
                        if (cand.children && cand.children.length > 6) continue;
                        var cText = getSpacedText(cand).toLowerCase();
                        if (cText && cText.length <= 120 && cText.indexOf(needle) !== -1) {
                            targetEl = cand;
                            break;
                        }
                    }
                }

                // Programmatically switch webpage video player ONLY when activeVideoOrder actually changes
                if (targetEl && window.kidCurrentLoadedOrder !== targetOrder) {
                    window.kidCurrentLoadedOrder = targetOrder;

                    window.kidProgrammaticEpisodeClick = true;
                    try {
                        var primaryClickNode = targetEl.querySelector('a, button, [onclick]') || targetEl;
                        primaryClickNode.click();
                    } catch (e) {}
                    window.kidProgrammaticEpisodeClick = false;

                    var streamUrl = targetEl.getAttribute('data-video') ||
                                    targetEl.getAttribute('data-src') ||
                                    targetEl.getAttribute('data-url') ||
                                    targetEl.getAttribute('data-file');
                    if (streamUrl && (streamUrl.indexOf('.mp4') !== -1 || streamUrl.indexOf('.m3u8') !== -1)) {
                        video.setAttribute('src', streamUrl);
                        try { video.load(); } catch (e) {}
                    }
                    video.dataset.kidEndedForCurrentRun = '';
                    setTimeout(function() {
                        var vNow = document.querySelector('video');
                        if (vNow) {
                            try {
                                var p = vNow.play();
                                if (p && p.catch) p.catch(function() {});
                            } catch (e) {}
                        }
                    }, 350);
                }

                if (!video.dataset.kidEventsHooked) {
                    video.dataset.kidEventsHooked = 'true';
                    video.setAttribute('controls', 'true');
                    video.setAttribute('playsinline', 'true');

                    video.addEventListener('play', function() {
                        enforceEnglishSubtitles();
                        if (window.KidVideoBridge) {
                            window.KidVideoBridge.onVideoStarted();
                        }
                    });
                    video.addEventListener('playing', function() {
                        enforceEnglishSubtitles();
                        if (window.KidVideoBridge) {
                            window.KidVideoBridge.onVideoStarted();
                        }
                    });
                    video.addEventListener('loadedmetadata', function() {
                        enforceEnglishSubtitles();
                    });
                    video.addEventListener('canplay', function() {
                        enforceEnglishSubtitles();
                    });
                    if (video.textTracks && video.textTracks.addEventListener) {
                        video.textTracks.addEventListener('addtrack', function() {
                            enforceEnglishSubtitles();
                        });
                    }
                    video.addEventListener('timeupdate', function() {
                        if (video.currentTime > 0.3 && !video.paused && !video.dataset.kidStartedNotified) {
                            video.dataset.kidStartedNotified = 'true';
                            if (window.KidVideoBridge) {
                                window.KidVideoBridge.onVideoStarted();
                            }
                        }
                        if (video.duration && video.duration > 8 && video.currentTime >= video.duration - 0.6) {
                            if (!video.dataset.kidEndedForCurrentRun) {
                                video.dataset.kidEndedForCurrentRun = 'true';
                                if (window.KidVideoBridge) {
                                    window.KidVideoBridge.onVideoEnded();
                                }
                            }
                        } else if (video.currentTime < 2) {
                            video.dataset.kidEndedForCurrentRun = '';
                        }
                    });
                    video.addEventListener('ended', function() {
                        if (!video.dataset.kidEndedForCurrentRun) {
                            video.dataset.kidEndedForCurrentRun = 'true';
                            if (window.KidVideoBridge) {
                                window.KidVideoBridge.onVideoEnded();
                            }
                        }
                    });
                }

                var parentNode = video.parentElement;
                while (parentNode && parentNode !== document.body && parentNode !== document.documentElement) {
                    parentNode.classList.add('kid-video-parent-chain');
                    parentNode = parentNode.parentElement;
                }

                // Align the video player to the exact top edge (y = 0) of the 16:9 WebView viewport
                if (!window.kidFullScreenActive && videoPlayerBox) {
                    var vRect = videoPlayerBox.getBoundingClientRect();
                    if (Math.abs(vRect.top) > 2) {
                        window.scrollBy(0, vRect.top);
                    }
                }
            }

            // 3b. Enforce English Subtitles by default across HTML5 <video>, Video.js, JWPlayer, Plyr,
            //     YouTube embeds, and custom subtitle overlays on tienganhchotreem.com
            function scoreEnglishTrack(lang, label, kind) {
                var l = (lang || '').toLowerCase().trim();
                var lbl = (label || '').toLowerCase().trim();
                var k = (kind || '').toLowerCase().trim();
                if (l === 'en' || l.indexOf('en-') === 0 || l.indexOf('en_') === 0 || l === 'eng') return 100;
                if (lbl.indexOf('english') !== -1 || lbl.indexOf('tiếng anh') !== -1 || lbl.indexOf('tieng anh') !== -1 || lbl === 'en' || lbl === 'eng') return 90;
                var isVietnamese = (l === 'vi' || l.indexOf('vi-') === 0 || l === 'vn' || lbl.indexOf('viet') !== -1 || lbl.indexOf('tiếng việt') !== -1);
                if (!isVietnamese && (k === 'subtitles' || k === 'captions' || k === '')) return 40;
                return 0;
            }

            function enforceEnglishSubtitles() {
                var enabled = !!window.kidEnglishSubtitlesEnabled;
                var video = document.querySelector('video');
                var hasNativeActiveCue = false;
                var hasNativeTrackShowing = false;
                var hasPlayerManagedCaptions = false;

                if (video) {
                    // Mark <track> DOM tags
                    var trackEls = video.querySelectorAll('track');
                    var bestTrackEl = null;
                    var bestElScore = 0;
                    for (var te = 0; te < trackEls.length; te++) {
                        var tEl = trackEls[te];
                        var scEl = scoreEnglishTrack(tEl.getAttribute('srclang'), tEl.getAttribute('label'), tEl.getAttribute('kind'));
                        if (scEl > bestElScore) {
                            bestElScore = scEl;
                            bestTrackEl = tEl;
                        }
                    }
                    if (enabled && bestTrackEl && !bestTrackEl.default) {
                        bestTrackEl.default = true;
                    }

                    // Activate HTML5 video.textTracks
                    var tracks = video.textTracks;
                    if (tracks && tracks.length > 0) {
                        var bestIdx = -1;
                        var bestScore = 0;
                        for (var i = 0; i < tracks.length; i++) {
                            var tr = tracks[i];
                            var sc = scoreEnglishTrack(tr.language, tr.label, tr.kind);
                            if (sc > bestScore) {
                                bestScore = sc;
                                bestIdx = i;
                            }
                        }
                        for (var j = 0; j < tracks.length; j++) {
                            try {
                                if (enabled && j === bestIdx) {
                                    if (tracks[j].mode !== 'showing') {
                                        tracks[j].mode = 'showing';
                                    }
                                    hasNativeTrackShowing = true;
                                    if (tracks[j].activeCues && tracks[j].activeCues.length > 0) {
                                        hasNativeActiveCue = true;
                                    }
                                } else {
                                    if (tracks[j].mode !== 'disabled') {
                                        tracks[j].mode = 'disabled';
                                    }
                                }
                            } catch (e) {}
                        }
                    }
                }

                // Video.js support
                if (window.videojs && typeof window.videojs.getAllPlayers === 'function') {
                    try {
                        var vjsPlayers = window.videojs.getAllPlayers();
                        for (var p = 0; p < vjsPlayers.length; p++) {
                            var player = vjsPlayers[p];
                            var pTracks = player.textTracks ? player.textTracks() : null;
                            if (!pTracks) continue;
                            var pBest = -1;
                            var pBestScore = 0;
                            for (var ti = 0; ti < pTracks.length; ti++) {
                                var pt = pTracks[ti];
                                var pSc = scoreEnglishTrack(pt.language, pt.label, pt.kind);
                                if (pSc > pBestScore) {
                                    pBestScore = pSc;
                                    pBest = ti;
                                }
                            }
                            if (pBest !== -1) {
                                hasPlayerManagedCaptions = true;
                            }
                            for (var tj = 0; tj < pTracks.length; tj++) {
                                pTracks[tj].mode = (enabled && tj === pBest) ? 'showing' : 'disabled';
                            }
                        }
                    } catch (e) {}
                }

                // JWPlayer support
                if (typeof window.jwplayer === 'function') {
                    try {
                        var jw = window.jwplayer();
                        if (jw && typeof jw.getCaptionsList === 'function') {
                            var capList = jw.getCaptionsList() || [];
                            if (!enabled) {
                                if (jw.getCurrentCaptions() !== 0) jw.setCurrentCaptions(0);
                            } else if (capList.length > 1) {
                                hasPlayerManagedCaptions = true;
                                var jwIdx = 1;
                                var jwBest = 0;
                                for (var c = 1; c < capList.length; c++) {
                                    var cSc = scoreEnglishTrack(capList[c].id, capList[c].label, 'captions');
                                    if (cSc > jwBest) {
                                        jwBest = cSc;
                                        jwIdx = c;
                                    }
                                }
                                if (jw.getCurrentCaptions() !== jwIdx) {
                                    jw.setCurrentCaptions(jwIdx);
                                }
                            }
                        }
                    } catch (e) {}
                }

                if (document.querySelector('.vjs-text-track-display, .jw-captions, .plyr__captions')) {
                    hasPlayerManagedCaptions = true;
                }

                // Plyr & custom web player CC/Subtitle toggle buttons (once per video source + target order)
                var currentRunKey = (video ? (video.currentSrc || video.src || '') : '') + '|' + (window.kidTargetVideoOrder || 1) + '|' + enabled;
                if (window.kidLastSubtitleToggleKey !== currentRunKey) {
                    var plyrBtn = document.querySelector('.plyr__control[data-plyr="captions"]');
                    if (plyrBtn) {
                        var pressed = plyrBtn.getAttribute('aria-pressed') === 'true';
                        if (pressed !== enabled) {
                            try { plyrBtn.click(); } catch (e) {}
                        }
                        window.kidLastSubtitleToggleKey = currentRunKey;
                    } else if (enabled) {
                        var ccButtons = document.querySelectorAll(
                            'button[aria-label*="caption" i], button[aria-label*="subtitle" i], ' +
                            'button[title*="caption" i], button[title*="subtitle" i], ' +
                            '[class*="subtitle" i] button, [class*="caption" i] button, ' +
                            'button[class*="cc" i], button[id*="sub" i], a[id*="sub" i]'
                        );
                        for (var cb = 0; cb < ccButtons.length; cb++) {
                            var btn = ccButtons[cb];
                            if (btn.closest && btn.closest('[data-kid-episode-order], [class*="setting" i], [class*="menu" i], [role="dialog"], [role="menu"]')) continue;
                            var ariaPressed = btn.getAttribute('aria-pressed');
                            var cls = (typeof btn.className === 'string' ? btn.className : '').toLowerCase();
                            var ariaLbl = (btn.getAttribute('aria-label') || btn.getAttribute('title') || '').toLowerCase();
                            if (cls.indexOf('setting') !== -1 || ariaLbl.indexOf('setting') !== -1 || ariaLbl.indexOf('cài đặt') !== -1 || ariaLbl.indexOf('thiết lập') !== -1) continue;
                            var txt = (btn.innerText || btn.textContent || '').trim().toLowerCase();
                            var isOff = ariaPressed === 'false' || cls.indexOf('off') !== -1 || cls.indexOf('disabled') !== -1 ||
                                txt.indexOf('bật phụ đề') !== -1 || txt === 'sub off';
                            if (isOff) {
                                try { btn.click(); } catch (e) {}
                                break;
                            }
                        }
                        window.kidLastSubtitleToggleKey = currentRunKey;
                    } else {
                        window.kidLastSubtitleToggleKey = currentRunKey;
                    }
                }

                // YouTube iframe embed: enforce cc_load_policy=1&cc_lang_pref=en
                if (enabled) {
                    var iframes = document.querySelectorAll('iframe[src*="youtube"]');
                    for (var f = 0; f < iframes.length; f++) {
                        var ifr = iframes[f];
                        var src = ifr.getAttribute('src') || '';
                        if (src && src.indexOf('cc_load_policy=1') === -1) {
                            var sep = src.indexOf('?') === -1 ? '?' : '&';
                            ifr.setAttribute('src', src + sep + 'cc_load_policy=1&cc_lang_pref=en');
                        }
                    }
                }

                // Mirror live DOM subtitle box text ONLY when the player does not already manage/render
                // captions natively (avoids scraping hidden caption-settings panels like "Màu phông chữ Trắng...")
                var overlay = document.getElementById('kid-live-subtitle-overlay');
                if (!overlay && video && video.parentElement) {
                    overlay = document.createElement('div');
                    overlay.id = 'kid-live-subtitle-overlay';
                    video.parentElement.appendChild(overlay);
                }
                if (overlay) {
                    var mirroredText = '';
                    if (enabled && !hasNativeActiveCue && !hasNativeTrackShowing && !hasPlayerManagedCaptions) {
                        var blockedContainerRe = /(setting|menu|control|button|btn|dialog|modal|panel|popup|popover|tooltip|toolbar|option|picker|config|icon|drawer)/i;
                        var blockedTextRe = /(màu phông|phông chữ|độ mờ|kích cỡ|viền kí tự|edge color|màu nền|màu cửa sổ|thiết lập lại|font color|font size|font family|background color|window color|character edge|caption settings|đang tải|phụ đề|subtitle)/i;
                        var blockedTags = {
                            BUTTON: 1, SELECT: 1, OPTION: 1, INPUT: 1, LABEL: 1, TEXTAREA: 1,
                            FORM: 1, FIELDSET: 1, DIALOG: 1, UL: 1, OL: 1, LI: 1, A: 1,
                            NAV: 1, MENU: 1, SCRIPT: 1, STYLE: 1
                        };
                        var domSubNodes = document.querySelectorAll(
                            '[id*="subtitle" i], [class*="subtitle" i], [id*="caption" i], [class*="caption" i]'
                        );
                        for (var ds = 0; ds < domSubNodes.length; ds++) {
                            var node = domSubNodes[ds];
                            if (node.id === 'kid-live-subtitle-overlay') continue;
                            var nodeTag = (node.tagName || '').toUpperCase();
                            if (blockedTags[nodeTag]) continue;
                            if (video && video.contains(node)) continue;
                            if (node.closest && node.closest('[data-kid-episode-order], [hidden], [aria-hidden="true"], [role="dialog"], [role="menu"], [role="menubar"], [role="listbox"], form, fieldset, nav, .vjs-hidden, .jw-hidden, .vjs-text-track-settings, .vjs-control-bar, .jw-settings-menu, .jw-controls, .plyr__controls, .plyr__menu')) continue;

                            var nodeSig = (node.id || '') + ' ' + (typeof node.className === 'string' ? node.className : '');
                            if (blockedContainerRe.test(nodeSig)) continue;
                            if (node.querySelector && node.querySelector('select, input, button, fieldset, option, form, [role="menuitem"], [role="menuitemradio"], [role="slider"]')) continue;

                            if (window.getComputedStyle) {
                                var cs = window.getComputedStyle(node);
                                if (!cs || cs.display === 'none' || cs.visibility === 'hidden' || cs.visibility === 'collapse' || parseFloat(cs.opacity) === 0) {
                                    continue;
                                }
                            }
                            var rect = node.getBoundingClientRect ? node.getBoundingClientRect() : null;
                            if (!rect || rect.width < 10 || rect.height < 8 || rect.height > 200) continue;

                            // Use innerText only (never textContent) so hidden descendant UI/settings text is never leaked
                            var subTxt = (node.innerText || '').replace(/\s+/g, ' ').trim();
                            if (subTxt.length >= 2 && subTxt.length <= 220 && !blockedTextRe.test(subTxt)) {
                                mirroredText = subTxt;
                                break;
                            }
                        }
                    }
                    if (enabled && mirroredText) {
                        overlay.textContent = mirroredText;
                        overlay.style.display = 'block';
                    } else {
                        overlay.textContent = '';
                        overlay.style.display = 'none';
                    }
                }
            }

            syncEpisodesAndEnforceLocks();
            enforceEnglishSubtitles();

            // 4. Inject clean cinema CSS so WebView displays ONLY the video player (no white boxes, no raw HTML list)
            function applyKidCinemaCss() {
                var styleId = 'kid-adfree-cinema-style';
                var styleEl = document.getElementById(styleId);
                if (!styleEl) {
                    styleEl = document.createElement('style');
                    styleEl.id = styleId;
                    (document.head || document.documentElement).appendChild(styleEl);
                }

                var isPortrait = window.innerHeight > window.innerWidth;
                var videoEl = document.querySelector('video');
                var hasActiveVideo = !!videoEl;

                var subtitleCss =
                    'video::cue { ' +
                    '  background-color: rgba(0, 0, 0, 0.78) !important; ' +
                    '  color: #FFFFFF !important; ' +
                    '  font-size: 1.05em !important; ' +
                    '  font-weight: 600 !important; ' +
                    '  text-shadow: 0 1px 3px rgba(0, 0, 0, 0.95) !important; ' +
                    '} ' +
                    '.vjs-text-track-display, .jw-captions, .plyr__captions { ' +
                    '  opacity: 1 !important; ' +
                    '  visibility: visible !important; ' +
                    '  pointer-events: none !important; ' +
                    '  z-index: 2147483647 !important; ' +
                    '} ' +
                    '#kid-live-subtitle-overlay { ' +
                    '  position: absolute; ' +
                    '  bottom: 12%; ' +
                    '  left: 50%; ' +
                    '  transform: translateX(-50%); ' +
                    '  max-width: 90%; ' +
                    '  padding: 6px 12px; ' +
                    '  border-radius: 8px; ' +
                    '  background: rgba(0, 0, 0, 0.78); ' +
                    '  color: #FFFFFF; ' +
                    '  font-size: 15px; ' +
                    '  font-weight: 700; ' +
                    '  line-height: 1.35; ' +
                    '  text-align: center; ' +
                    '  z-index: 2147483647; ' +
                    '  pointer-events: none; ' +
                    '} ';

                var baseAdFreeCss =
                    'header, footer, nav, aside, .site-header, .site-footer, .navbar, .sidebar, .breadcrumb, ' +
                    '.comments-area, .related-posts, .post-navigation, .entry-header, .entry-footer, ' +
                    '#header, #footer, #wpadminbar, ' +
                    'ins.adsbygoogle, .adsbygoogle, [id*="google_ads"], [class*="adsbygoogle"], ' +
                    'iframe[id*="aswift"], iframe[src*="googleads"], iframe[src*="doubleclick"], iframe[src*="googlesyndication"], ' +
                    '.google-auto-placed, .ap_container { ' +
                    '  display: none !important; ' +
                    '  width: 0 !important; ' +
                    '  height: 0 !important; ' +
                    '} ' +
                    'html, body, #page, #content, .site-content, main, article, .entry-content { ' +
                    '  background: #000000 !important; ' +
                    '  color: #FFFFFF !important; ' +
                    '  margin-top: 0 !important; ' +
                    '  padding-top: 0 !important; ' +
                    '} ' +
                    '.kid-video-parent-chain { ' +
                    '  position: relative !important; ' +
                    '  margin-top: 0 !important; ' +
                    '  padding-top: 0 !important; ' +
                    '} ' +
                    '.kid-non-video-section { ' +
                    '  opacity: 0 !important; ' +
                    '  pointer-events: none !important; ' +
                    '} ' +
                    subtitleCss;

                if (window.kidFullScreenActive && hasActiveVideo) {
                    var fullScreenVideoCss = isPortrait
                        ? (
                            'html, body { overflow: hidden !important; background: #000 !important; padding: 0 !important; max-width: none !important; } ' +
                            '.kid-video-parent-chain { transform: none !important; filter: none !important; perspective: none !important; overflow: visible !important; position: static !important; z-index: 2147483640 !important; } ' +
                            'video { ' +
                            '  position: fixed !important; ' +
                            '  top: 50% !important; ' +
                            '  left: 50% !important; ' +
                            '  width: 100vh !important; ' +
                            '  height: 100vw !important; ' +
                            '  max-width: 100vh !important; ' +
                            '  max-height: 100vw !important; ' +
                            '  margin: 0 !important; ' +
                            '  padding: 0 !important; ' +
                            '  border-radius: 0 !important; ' +
                            '  background: #000 !important; ' +
                            '  object-fit: contain !important; ' +
                            '  transform: translate(-50%, -50%) rotate(90deg) !important; ' +
                            '  z-index: 2147483646 !important; ' +
                            '} ' +
                            '#kid-live-subtitle-overlay { ' +
                            '  position: fixed !important; ' +
                            '  top: 50% !important; ' +
                            '  left: 14% !important; ' +
                            '  bottom: auto !important; ' +
                            '  transform: translate(-50%, -50%) rotate(90deg) !important; ' +
                            '  max-width: 82vh !important; ' +
                            '}'
                        )
                        : (
                            'html, body { overflow: hidden !important; background: #000 !important; padding: 0 !important; max-width: none !important; } ' +
                            '.kid-video-parent-chain { transform: none !important; filter: none !important; perspective: none !important; overflow: visible !important; position: static !important; z-index: 2147483640 !important; } ' +
                            'video { ' +
                            '  position: fixed !important; ' +
                            '  top: 0 !important; ' +
                            '  left: 0 !important; ' +
                            '  width: 100vw !important; ' +
                            '  height: 100vh !important; ' +
                            '  max-width: 100vw !important; ' +
                            '  max-height: 100vh !important; ' +
                            '  margin: 0 !important; ' +
                            '  padding: 0 !important; ' +
                            '  border-radius: 0 !important; ' +
                            '  background: #000 !important; ' +
                            '  object-fit: contain !important; ' +
                            '  transform: none !important; ' +
                            '  z-index: 2147483646 !important; ' +
                            '} ' +
                            '#kid-live-subtitle-overlay { ' +
                            '  position: fixed !important; ' +
                            '  bottom: 8% !important; ' +
                            '  left: 50% !important; ' +
                            '  transform: translateX(-50%) !important; ' +
                            '}'
                        );
                    styleEl.innerHTML = baseAdFreeCss + fullScreenVideoCss;
                } else {
                    styleEl.innerHTML = baseAdFreeCss;
                }
            }
            applyKidCinemaCss();

            if (!window.kidResizeListenerAttached) {
                window.kidResizeListenerAttached = true;
                window.addEventListener('resize', applyKidCinemaCss);
            }

            // Re-run latest sync function periodically (without MutationObserver loops)
            window.kidLatestSyncFn = function() {
                cleanAdsAndButtons();
                syncEpisodesAndEnforceLocks();
                enforceEnglishSubtitles();
                applyKidCinemaCss();
            };

            if (!window.kidPeriodicSyncTimer) {
                window.kidPeriodicSyncTimer = setInterval(function() {
                    if (window.kidLatestSyncFn) window.kidLatestSyncFn();
                }, 800);
            }
        })();
    """.trimIndent()
    webView.evaluateJavascript(js, null)
}
