package com.example

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.AppDatabase
import com.example.data.VideoLessonRepository
import com.example.kiosk.KioskManager
import com.example.kiosk.KioskPrefs
import com.example.kiosk.LaunchAllowedAppResult
import com.example.kiosk.PowerLockResult
import kotlinx.coroutines.delay
import com.example.ui.AdminControlPanelDialog
import com.example.ui.AdminPasswordDialog
import com.example.ui.KidVideoPlayerScreen
import com.example.ui.KidVideoViewModel
import com.example.ui.KioskBlackScreenSleepOverlay
import com.example.ui.LessonListScreen
import com.example.ui.NeedsDeviceAdminDialog
import com.example.ui.PetAdoptionScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private lateinit var kioskManager: KioskManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        kioskManager = KioskManager(this)
        configureWakeAndLockscreenBypass()
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                KidEnglishVideoApp()
            }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // If user presses Home or Recent Apps while Kiosk is locked, immediately pull MainActivity back to front
        kioskManager.enforceKioskForegroundIfLocked(this)
    }

    override fun onPause() {
        super.onPause()
        kioskManager.enforceKioskForegroundIfLocked(this)
    }

    override fun onStop() {
        super.onStop()
        kioskManager.enforceKioskForegroundIfLocked(this)
    }

    @Suppress("DEPRECATION")
    private fun configureWakeAndLockscreenBypass() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            keyguardManager?.requestDismissKeyguard(this, null)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }
}

private enum class AppScreenState {
    PET_ADOPTION,
    LESSON_LIST,
    VIDEO_PLAYER
}

@Composable
fun KidEnglishVideoApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val kioskManager = remember(context) { KioskManager(context) }
    var kioskStatus by remember { mutableStateOf(kioskManager.getStatus()) }
    var allowedKioskApps by remember { mutableStateOf(kioskManager.getAllowedKioskAppInfos()) }
    var allowedAppFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var isAppInForeground by remember { mutableStateOf(true) }
    var isBlackScreenSleepActive by rememberSaveable { mutableStateOf(false) }
    var showAdminPasswordDialog by remember { mutableStateOf(false) }
    var showAdminControlPanel by remember { mutableStateOf(false) }
    var showNeedsAdminDialog by remember { mutableStateOf(false) }
    var pendingHardwareLockAfterGrant by remember { mutableStateOf(false) }

    val repository = remember(context) {
        val db = AppDatabase.getInstance(context)
        VideoLessonRepository(db.videoLessonDao())
    }
    val viewModel: KidVideoViewModel = viewModel(
        factory = KidVideoViewModel.Factory(repository)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        KioskManager.clearSystemDialogAllowance()
        kioskStatus = kioskManager.getStatus()
        if (pendingHardwareLockAfterGrant) {
            pendingHardwareLockAfterGrant = false
            if (activity != null && (kioskStatus.isAdminActive || kioskStatus.isDeviceOwner)) {
                kioskManager.hardwareLockScreen(activity)
            }
        }
    }

    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        KioskManager.clearSystemDialogAllowance()
        kioskStatus = kioskManager.getStatus()
    }

    DisposableEffect(lifecycleOwner, activity) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppInForeground = true
                    if (activity != null) {
                        kioskManager.onReturnedToLearningApp(activity)
                    }
                    KioskManager.consumeLastExpiredRewardBanner()?.let { expiredMsg ->
                        allowedAppFeedbackMessage = expiredMsg
                    }
                    kioskStatus = kioskManager.getStatus()
                    allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    isAppInForeground = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Active foreground study tracker: accumulates 1 second per second ONLY while the learning
    // app is actively open on screen (not sleeping, not paused, not inside a reward app).
    LaunchedEffect(isAppInForeground, isBlackScreenSleepActive) {
        while (isAppInForeground && !isBlackScreenSleepActive) {
            delay(1000L)
            if (isAppInForeground && !isBlackScreenSleepActive && !KioskManager.isInAllowedKioskApp()) {
                KioskPrefs.recordActiveStudySeconds(context, 1L)
                allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
            }
        }
    }

    LaunchedEffect(allowedAppFeedbackMessage) {
        if (!allowedAppFeedbackMessage.isNullOrBlank()) {
            delay(5000L)
            allowedAppFeedbackMessage = null
        }
    }

    // Pressing "Tắt & Khóa" stops any active video playback and puts the screen into
    // pitch-black sleep mode (0% brightness) where double-tapping anywhere wakes the screen immediately.
    val handlePowerOffAndLock: () -> Unit = {
        viewModel.closeVideoPlayer()
        isBlackScreenSleepActive = true
    }

    val handleHardwareLockScreen: () -> Unit = {
        if (activity != null) {
            viewModel.closeVideoPlayer()
            when (kioskManager.hardwareLockScreen(activity)) {
                PowerLockResult.LOCKED_AND_CLOSED -> {
                    kioskStatus = kioskManager.getStatus()
                }
                PowerLockResult.NEEDS_ADMIN_PERMISSION -> {
                    showNeedsAdminDialog = true
                }
            }
        }
    }

    val screenState = when {
        uiState.activeLessonStatus != null -> AppScreenState.VIDEO_PLAYER
        uiState.showPetSelectionScreen -> AppScreenState.PET_ADOPTION
        else -> AppScreenState.LESSON_LIST
    }

    // Prevent Back button from exiting the Kiosk learning app on root screens
    if (screenState != AppScreenState.VIDEO_PLAYER) {
        BackHandler(enabled = true) {
            // Intentionally blocked in Kiosk Mode: use "Tắt & Khóa" to turn off screen or Admin Password to exit.
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Crossfade(
            targetState = screenState,
            label = "mainScreenCrossfade"
        ) { currentScreen ->
            when (currentScreen) {
                AppScreenState.PET_ADOPTION -> {
                    PetAdoptionScreen(
                        existingPet = uiState.petProfile,
                        kioskStatus = kioskStatus,
                        onPowerOffAndLock = handlePowerOffAndLock,
                        onOpenAdminAuth = { showAdminPasswordDialog = true },
                        onConfirmPet = { name, emoji, species ->
                            viewModel.savePetSelection(name, emoji, species)
                        }
                    )
                }

                AppScreenState.VIDEO_PLAYER -> {
                    val activeLesson = uiState.activeLessonStatus
                    if (activeLesson != null) {
                        KidVideoPlayerScreen(
                            lessonStatus = activeLesson,
                            activeEpisodeStatus = uiState.activeEpisodeStatus,
                            nextEpisodeInActiveLesson = uiState.nextEpisodeInActiveLesson,
                            nextLessonStatus = uiState.nextLessonStatus,
                            celebrationEvent = uiState.celebrationEvent,
                            lockedPromptMessage = uiState.lockedPromptMessage,
                            onBack = { viewModel.closeVideoPlayer() },
                            onPowerOffAndLock = handlePowerOffAndLock,
                            onSelectVideoEpisode = { videoOrder ->
                                viewModel.selectVideoEpisodeInActiveLesson(videoOrder)
                            },
                            onWebEpisodesDiscovered = { lessonId, titles ->
                                viewModel.onWebEpisodesDiscovered(lessonId, titles)
                            },
                            onMarkWatchedOnce = { viewModel.markCurrentVideoWatchedOnce() },
                            onGoToNextVideo = { viewModel.goToNextVideoIfUnlocked() },
                            onDismissCelebration = { viewModel.dismissCelebration() },
                            onDismissLockedPrompt = { viewModel.dismissLockedPrompt() }
                        )
                    }
                }

                AppScreenState.LESSON_LIST -> {
                    LessonListScreen(
                        uiState = uiState,
                        kioskStatus = kioskStatus,
                        allowedKioskApps = allowedKioskApps,
                        allowedAppFeedbackMessage = allowedAppFeedbackMessage,
                        onLaunchAllowedKioskApp = { packageName ->
                            if (activity != null) {
                                when (val res = kioskManager.launchAllowedKioskApp(activity, packageName)) {
                                    LaunchAllowedAppResult.Launched -> {
                                        allowedAppFeedbackMessage = null
                                    }
                                    is LaunchAllowedAppResult.LockedNeedsStudy -> {
                                        val minsLeft = ((res.remainingStudySeconds + 59L) / 60L).coerceAtLeast(1L)
                                        allowedAppFeedbackMessage =
                                            "🔒 ${res.appName} đang khóa! Bé cần học thêm $minsLeft phút trong app để mở ${kioskStatus.rewardAppMinutes} phút nhé."
                                    }
                                    LaunchAllowedAppResult.NotAllowedOrNotInstalled -> {
                                        allowedAppFeedbackMessage = "Ứng dụng này chưa được cài đặt hoặc không nằm trong danh sách cho phép."
                                    }
                                }
                                allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
                            }
                        },
                        onPowerOffAndLock = handlePowerOffAndLock,
                        onOpenAdminAuth = { showAdminPasswordDialog = true },
                        onSelectLesson = { viewModel.openLessonIfUnlocked(it) },
                        onSelectLevel = { viewModel.selectLevel(it) },
                        onFeedPetCake = { viewModel.feedPetOneCake() },
                        onEditPet = { viewModel.openPetSelectionScreen() },
                        onDismissLockedPrompt = { viewModel.dismissLockedPrompt() }
                    )
                }
            }
        }

        // When "Tắt & Khóa" is pressed, render the full-screen pitch-black sleep overlay (0% brightness)
        // that wakes up immediately when the user double-taps anywhere on the screen.
        if (isBlackScreenSleepActive) {
            KioskBlackScreenSleepOverlay(
                onWakeUpByDoubleTap = {
                    isBlackScreenSleepActive = false
                }
            )
        }
    }

    if (showAdminPasswordDialog) {
        AdminPasswordDialog(
            onDismiss = { showAdminPasswordDialog = false },
            onAuthenticated = {
                showAdminPasswordDialog = false
                kioskStatus = kioskManager.getStatus()
                showAdminControlPanel = true
            }
        )
    }

    if (showAdminControlPanel) {
        AdminControlPanelDialog(
            kioskStatus = kioskStatus,
            allowedApps = allowedKioskApps,
            installedAppsProvider = { kioskManager.getLaunchableInstalledApps() },
            onAddAllowedApp = { packageName ->
                val added = kioskManager.addAllowedKioskApp(packageName)
                if (added) {
                    allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
                    kioskStatus = kioskManager.getStatus()
                }
                added
            },
            onRemoveAllowedApp = { packageName ->
                val removed = kioskManager.removeAllowedKioskApp(packageName)
                if (removed) {
                    allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
                    kioskStatus = kioskManager.getStatus()
                }
                removed
            },
            onUnlockAllowedAppNow = { packageName ->
                kioskManager.unlockAllowedAppRewardForAdmin(packageName)
                allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
            },
            onUpdateRewardTimeConfig = { studyMinutes, rewardMinutes ->
                kioskManager.updateKioskRewardConfig(studyMinutes, rewardMinutes)
                kioskStatus = kioskManager.getStatus()
                allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
            },
            onDismiss = {
                showAdminControlPanel = false
                kioskStatus = kioskManager.getStatus()
                allowedKioskApps = kioskManager.getAllowedKioskAppInfos()
            },
            onExitToOtherApps = {
                if (activity != null) {
                    kioskManager.exitKioskToOtherApps(activity)
                    kioskStatus = kioskManager.getStatus()
                }
            },
            onResumeKioskMode = {
                if (activity != null) {
                    kioskManager.resumeKioskMode(activity)
                    kioskStatus = kioskManager.getStatus()
                }
            },
            onSetDefaultHomeLauncher = {
                KioskManager.allowSystemDialogTemporarily(15_000L)
                try {
                    homeRoleLauncher.launch(kioskManager.createRequestHomeRoleIntent())
                } catch (_: Exception) {
                    KioskManager.clearSystemDialogAllowance()
                }
            },
            onPowerOffAndLock = handlePowerOffAndLock,
            onHardwareLockScreen = handleHardwareLockScreen,
            onActivateDeviceAdmin = {
                pendingHardwareLockAfterGrant = false
                KioskManager.allowSystemDialogTemporarily(15_000L)
                deviceAdminLauncher.launch(kioskManager.createActivateDeviceAdminIntent())
            },
            onClearDeviceOwner = {
                val cleared = if (activity != null) {
                    kioskManager.clearDeviceOwner(activity)
                } else {
                    false
                }
                kioskStatus = kioskManager.getStatus()
                cleared
            },
            onPasswordChanged = {
                kioskStatus = kioskManager.getStatus()
            }
        )
    }

    if (showNeedsAdminDialog) {
        NeedsDeviceAdminDialog(
            onDismiss = { showNeedsAdminDialog = false },
            onRequestDeviceAdmin = {
                showNeedsAdminDialog = false
                pendingHardwareLockAfterGrant = true
                KioskManager.allowSystemDialogTemporarily(15_000L)
                deviceAdminLauncher.launch(kioskManager.createActivateDeviceAdminIntent())
            }
        )
    }
}
