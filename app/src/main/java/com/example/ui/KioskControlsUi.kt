package com.example.ui

import android.app.Activity
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.kiosk.KioskAppInfo
import com.example.kiosk.KioskPrefs
import com.example.kiosk.KioskStatus
import com.example.ui.theme.BerryPink
import com.example.ui.theme.DeepNavyText
import com.example.ui.theme.GrassGreen
import com.example.ui.theme.GrassGreenLight
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.SkyBlue
import com.example.ui.theme.SkyBlueLight
import com.example.ui.theme.SunnyYellow
import com.example.ui.theme.SunnyYellowLight
import com.example.ui.theme.SunshineOrange
import kotlinx.coroutines.delay

/**
 * Full-screen pitch-black standby overlay activated when pressing "Tắt & Khóa".
 * - Turns screen completely black (#000000), hides system status/navigation bars, and lowers
 *   window screenBrightness to 0.0f (minimum backlight).
 * - Keeps the touch digitizer active so double-tapping anywhere on the screen ("Chạm 2 lần vào màn hình")
 *   immediately wakes the screen back up into the learning app on 100% of phones, tablets, and emulators.
 */
@Composable
fun KioskBlackScreenSleepOverlay(
    onWakeUpByDoubleTap: () -> Unit
) {
    BackHandler(enabled = true) {
        // Consume back press while screen is in sleep mode; double-tap to wake up.
    }

    val context = LocalContext.current
    val view = LocalView.current
    var lastTapUptimeMs by remember { mutableLongStateOf(0L) }
    var showSingleTapHint by remember { mutableStateOf(false) }

    LaunchedEffect(showSingleTapHint, lastTapUptimeMs) {
        if (showSingleTapHint) {
            delay(1800)
            showSingleTapHint = false
        }
    }

    DisposableEffect(Unit) {
        val window = (context as? Activity)?.window
        val insetsController = if (window != null) {
            WindowCompat.getInsetsController(window, view)
        } else null

        val previousBrightness = window?.attributes?.screenBrightness
            ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE

        window?.let { win ->
            val params = win.attributes
            params.screenBrightness = 0.0f
            win.attributes = params
        }

        insetsController?.apply {
            hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        onDispose {
            window?.let { win ->
                val params = win.attributes
                params.screenBrightness = previousBrightness
                win.attributes = params
            }
            insetsController?.show(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars()
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val up = waitForUpOrCancellation()
                    if (up != null) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapUptimeMs in 40L..550L) {
                            lastTapUptimeMs = 0L
                            showSingleTapHint = false
                            onWakeUpByDoubleTap()
                        } else {
                            lastTapUptimeMs = now
                            showSingleTapHint = true
                        }
                    }
                }
            }
            .testTag("kiosk_black_screen_sleep_overlay"),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = showSingleTapHint,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "Chạm 2 lần liên tiếp vào màn hình để mở máy",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.45f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun KioskControlTopStrip(
    kioskStatus: KioskStatus,
    onPowerOffAndLock: () -> Unit,
    onOpenAdminAuth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLockedKiosk = !kioskStatus.isKioskPausedByAdmin

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
        border = BorderStroke(
            1.5.dp,
            if (isLockedKiosk) GrassGreen.copy(alpha = 0.6f) else SkyBlue.copy(alpha = 0.5f)
        ),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("kiosk_control_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isLockedKiosk) GrassGreenLight else SunnyYellowLight
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (isLockedKiosk) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = if (isLockedKiosk) GrassGreen else SunshineOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = when {
                                kioskStatus.isKioskPausedByAdmin -> "Kiosk Tạm Dừng"
                                kioskStatus.isDeviceOwner -> "Kiosk Device Owner"
                                kioskStatus.isInLockTaskMode -> "Đang Khóa Kiosk"
                                else -> "Đang Khóa Kiosk"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = DeepNavyText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onPowerOffAndLock,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = BerryPink),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("kiosk_power_lock_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.PowerSettingsNew,
                        contentDescription = "Tắt ứng dụng và tắt màn hình (chạm 2 lần để mở lại)",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Tắt & Khóa",
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                OutlinedButton(
                    onClick = onOpenAdminAuth,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.5.dp, DeepNavyText.copy(alpha = 0.25f)),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("kiosk_admin_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AdminPanelSettings,
                        contentDescription = "Quản trị và thoát Kiosk",
                        tint = DeepNavyText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Admin",
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepNavyText
                    )
                }
            }
        }
    }
}

private fun formatMinutesSeconds(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return "%02d:%02d".format(mins, secs)
}

private fun formatRemainingStudyLabel(remainingSeconds: Long): String {
    val safe = remainingSeconds.coerceAtLeast(0L)
    val minsCeil = (safe + 59L) / 60L
    return "Học thêm ${minsCeil}p"
}

@Composable
fun AllowedKioskAppsStrip(
    allowedApps: List<KioskAppInfo>,
    requiredStudyMinutes: Int = KioskPrefs.DEFAULT_REQUIRED_STUDY_MINUTES,
    rewardAppMinutes: Int = KioskPrefs.DEFAULT_REWARD_APP_MINUTES,
    feedbackMessage: String? = null,
    onLaunchApp: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (allowedApps.isEmpty() && feedbackMessage.isNullOrBlank()) return

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        border = BorderStroke(1.5.dp, SkyBlue.copy(alpha = 0.45f)),
        shadowElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("allowed_kiosk_apps_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Apps,
                    contentDescription = null,
                    tint = SkyBlue,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Ứng dụng thưởng (${allowedApps.size}/${KioskPrefs.MAX_ALLOWED_KIOSK_APPS}) • Học ${requiredStudyMinutes}p → ${rewardAppMinutes}p/app",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = DeepNavyText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (allowedApps.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(
                        items = allowedApps,
                        key = { it.packageName }
                    ) { app ->
                        val unlocked = app.isUnlocked
                        Button(
                            onClick = { onLaunchApp(app.packageName) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (unlocked) GrassGreenLight else Color(0xFFF1F5F9),
                                contentColor = DeepNavyText
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (unlocked) GrassGreen.copy(alpha = 0.6f) else Color(0xFFCBD5E1)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("launch_allowed_app_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = if (unlocked) Icons.Default.Apps else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (unlocked) GrassGreen else MutedSlateText,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (unlocked) {
                                        "Còn ${formatMinutesSeconds(app.remainingRewardSeconds)}"
                                    } else {
                                        formatRemainingStudyLabel(app.remainingStudySeconds)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (unlocked) GrassGreen else MutedSlateText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SunnyYellowLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DeepNavyText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AdminPasswordDialog(
    onDismiss: () -> Unit,
    onAuthenticated: () -> Unit
) {
    val context = LocalContext.current
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.LockOpen,
                contentDescription = null,
                tint = SunshineOrange,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Nhập Mật Khẩu Admin",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = DeepNavyText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Cần mật khẩu Admin để thoát chế độ Kiosk sang ứng dụng khác hoặc quản lý Device Owner.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlateText
                )

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        errorMessage = null
                    },
                    label = { Text("Mật khẩu Admin") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Default.VisibilityOff
                                } else {
                                    Icons.Default.Visibility
                                },
                                contentDescription = if (passwordVisible) "Ẩn mật khẩu" else "Hiện mật khẩu"
                            )
                        }
                    },
                    isError = errorMessage != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_password_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (KioskPrefs.verifyAdminPassword(context, passwordInput)) {
                        onAuthenticated()
                    } else {
                        errorMessage = "Mật khẩu Admin chưa đúng!"
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SunshineOrange),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("admin_password_confirm_button")
            ) {
                Text("Xác nhận")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Hủy")
            }
        }
    )
}

@Composable
fun AdminControlPanelDialog(
    kioskStatus: KioskStatus,
    allowedApps: List<KioskAppInfo>,
    installedAppsProvider: () -> List<KioskAppInfo>,
    onAddAllowedApp: (String) -> Boolean,
    onRemoveAllowedApp: (String) -> Boolean,
    onUnlockAllowedAppNow: (String) -> Unit,
    onUpdateRewardTimeConfig: (studyMinutes: Int, rewardMinutes: Int) -> Unit,
    onDismiss: () -> Unit,
    onExitToOtherApps: () -> Unit,
    onResumeKioskMode: () -> Unit,
    onSetDefaultHomeLauncher: () -> Unit,
    onPowerOffAndLock: () -> Unit,
    onHardwareLockScreen: () -> Unit,
    onActivateDeviceAdmin: () -> Unit,
    onClearDeviceOwner: () -> Boolean,
    onPasswordChanged: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var showConfirmClearOwner by remember { mutableStateOf(false) }
    var showChangePasswordSection by remember { mutableStateOf(false) }
    var showAppPickerDialog by remember { mutableStateOf(false) }
    var newPinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var studyMinutesInput by remember(kioskStatus.requiredStudyMinutes) {
        mutableStateOf(kioskStatus.requiredStudyMinutes.toString())
    }
    var rewardMinutesInput by remember(kioskStatus.rewardAppMinutes) {
        mutableStateOf(kioskStatus.rewardAppMinutes.toString())
    }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.AdminPanelSettings,
                contentDescription = null,
                tint = SkyBlue,
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Bảng Điều Khiển Admin",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = DeepNavyText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Status summary box
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SkyBlueLight,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StatusLine(
                            label = "Chặn thoát nút Home (Kiosk Guard)",
                            active = !kioskStatus.isKioskPausedByAdmin,
                            activeText = "Đang khóa chặt",
                            inactiveText = "Đang tạm dừng"
                        )
                        StatusLine(
                            label = "Màn hình chính mặc định (Home)",
                            active = kioskStatus.isDefaultHomeLauncher || kioskStatus.isDeviceOwner,
                            activeText = "Đã đặt mặc định",
                            inactiveText = "Chưa đặt mặc định"
                        )
                        StatusLine(
                            label = "Device Owner",
                            active = kioskStatus.isDeviceOwner,
                            activeText = "Đã kích hoạt",
                            inactiveText = "Chưa kích hoạt"
                        )
                        StatusLine(
                            label = "Lock Task Mode (Ghim app)",
                            active = kioskStatus.isInLockTaskMode,
                            activeText = "Đang ghim khóa",
                            inactiveText = "Chưa ghim"
                        )
                    }
                }

                if (statusMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GrassGreenLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = DeepNavyText,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // 1. Exit to use other apps
                Button(
                    onClick = {
                        onDismiss()
                        onExitToOtherApps()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SkyBlue),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_exit_kiosk_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Thoát Kiosk để dùng app khác")
                }

                // 2. Resume Kiosk / Pinning
                Button(
                    onClick = {
                        onResumeKioskMode()
                        statusMessage = "Đã bật lại chế độ Khóa Kiosk học tập!"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GrassGreen),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_resume_kiosk_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Bật lại Khóa Kiosk & Ghim ứng dụng")
                }

                // 2b. Set as Default Home App (if not yet default Home launcher)
                if (!kioskStatus.isDefaultHomeLauncher && !kioskStatus.isDeviceOwner) {
                    OutlinedButton(
                        onClick = onSetDefaultHomeLauncher,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_set_default_home_button")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Đặt làm Màn Hình Chính (Khóa nút Home)")
                    }
                }

                // 3. Turn off screen standby (Double-tap to wake up)
                Button(
                    onClick = {
                        onDismiss()
                        onPowerOffAndLock()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = BerryPink),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_power_lock_button")
                ) {
                    Icon(Icons.Default.PowerSettingsNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tắt màn hình (Chạm 2 lần để mở lại)")
                }

                // 3b. Optional Hardware Lock (DevicePolicyManager.lockNow)
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onHardwareLockScreen()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("admin_hardware_lock_button")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Khóa cứng màn hình (Mở bằng nút nguồn)")
                }

                // 4. Device Admin activation if not yet active
                if (!kioskStatus.isAdminActive && !kioskStatus.isDeviceOwner) {
                    OutlinedButton(
                        onClick = onActivateDeviceAdmin,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_activate_device_admin_button")
                    ) {
                        Icon(Icons.Default.Security, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cấp quyền Device Admin (Khóa màn hình)")
                    }
                }

                // 5. Clear Device Owner so app can be uninstalled or updated cleanly without factory reset
                if (kioskStatus.isDeviceOwner) {
                    if (!showConfirmClearOwner) {
                        OutlinedButton(
                            onClick = { showConfirmClearOwner = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_clear_device_owner_button")
                        ) {
                            Icon(Icons.Default.DeleteForever, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gỡ quyền Device Owner (Để gỡ/cập nhật app)")
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFFEE2E2),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Xác nhận gỡ Device Owner (clearDeviceOwnerApp)? Sau khi gỡ, bạn có thể gỡ hoặc cập nhật app bình thường mà không cần reset máy.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF991B1B)
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = { showConfirmClearOwner = false },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Hủy")
                                    }
                                    Button(
                                        onClick = {
                                            val cleared = onClearDeviceOwner()
                                            showConfirmClearOwner = false
                                            statusMessage = if (cleared) {
                                                "✅ Đã gỡ quyền Device Owner thành công! Giờ có thể gỡ hoặc cập nhật app."
                                            } else {
                                                "Không thể gỡ Device Owner trên thiết bị này."
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("confirm_clear_device_owner_button")
                                    ) {
                                        Text("Gỡ ngay")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Helpful ADB command for provisioning Device Owner on a clean device
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SunnyYellowLight,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Lệnh ADB bật Device Owner (Kiosk đầy đủ):",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = DeepNavyText
                            )
                            Text(
                                text = kioskStatus.adbSetDeviceOwnerCommand,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                color = DeepNavyText
                            )
                            TextButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString(kioskStatus.adbSetDeviceOwnerCommand))
                                    statusMessage = "Đã sao chép lệnh ADB Device Owner!"
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sao chép lệnh ADB")
                            }
                        }
                    }
                }

                // 6. Change Admin Password
                OutlinedButton(
                    onClick = { showChangePasswordSection = !showChangePasswordSection },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Default.Key, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Đổi mật khẩu Admin")
                }

                AnimatedVisibility(visible = showChangePasswordSection) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        OutlinedTextField(
                            value = newPinInput,
                            onValueChange = { newPinInput = it },
                            label = { Text("Mật khẩu mới (>= 4 ký tự)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = confirmPinInput,
                            onValueChange = { confirmPinInput = it },
                            label = { Text("Nhập lại mật khẩu mới") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                when {
                                    newPinInput.trim().length < 4 -> {
                                        statusMessage = "Mật khẩu mới cần ít nhất 4 ký tự."
                                    }
                                    newPinInput.trim() != confirmPinInput.trim() -> {
                                        statusMessage = "Mật khẩu nhập lại chưa khớp."
                                    }
                                    else -> {
                                        KioskPrefs.updateAdminPassword(context, newPinInput)
                                        newPinInput = ""
                                        confirmPinInput = ""
                                        showChangePasswordSection = false
                                        statusMessage = "✅ Đã cập nhật mật khẩu Admin mới!"
                                        onPasswordChanged()
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SunshineOrange),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Lưu mật khẩu mới")
                        }
                    }
                }

                // 7. Whitelisted Apps in Kiosk Mode (max 3 apps allowed; all other apps blocked)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, SkyBlue.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_allowed_apps_section")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Apps,
                                contentDescription = null,
                                tint = SkyBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Ứng dụng được phép khi khóa Kiosk (${allowedApps.size}/${KioskPrefs.MAX_ALLOWED_KIOSK_APPS})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = DeepNavyText
                            )
                        }

                        val totalMaxRewardMinutes = kioskStatus.rewardAppMinutes * KioskPrefs.MAX_ALLOWED_KIOSK_APPS
                        Text(
                            text = "Mỗi ứng dụng được phép dùng ${kioskStatus.rewardAppMinutes} phút sau khi bé học thực tế đủ ${kioskStatus.requiredStudyMinutes} phút trong app (tối đa ${KioskPrefs.MAX_ALLOWED_KIOSK_APPS} app = $totalMaxRewardMinutes phút). Hết giờ tự động khóa lại và quay về trang học tập. Mọi ứng dụng khác đều bị chặn.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedSlateText
                        )

                        // Customizable Study Time & Reward App Duration Config
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Tùy chỉnh thời gian học & mở app",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DeepNavyText
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedTextField(
                                        value = studyMinutesInput,
                                        onValueChange = { raw ->
                                            studyMinutesInput = raw.filter { it.isDigit() }.take(3)
                                        },
                                        label = { Text("Học (phút)", fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_study_minutes_input")
                                    )
                                    OutlinedTextField(
                                        value = rewardMinutesInput,
                                        onValueChange = { raw ->
                                            rewardMinutesInput = raw.filter { it.isDigit() }.take(3)
                                        },
                                        label = { Text("Mở app (phút)", fontSize = 11.sp) },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("admin_reward_minutes_input")
                                    )
                                }
                                Button(
                                    onClick = {
                                        val studyMin = studyMinutesInput.toIntOrNull()
                                        val rewardMin = rewardMinutesInput.toIntOrNull()
                                        when {
                                            studyMin == null || studyMin !in KioskPrefs.MIN_CONFIG_MINUTES..KioskPrefs.MAX_STUDY_CONFIG_MINUTES -> {
                                                statusMessage = "Thời gian học cần từ ${KioskPrefs.MIN_CONFIG_MINUTES} đến ${KioskPrefs.MAX_STUDY_CONFIG_MINUTES} phút."
                                            }
                                            rewardMin == null || rewardMin !in KioskPrefs.MIN_CONFIG_MINUTES..KioskPrefs.MAX_REWARD_CONFIG_MINUTES -> {
                                                statusMessage = "Thời gian mở app cần từ ${KioskPrefs.MIN_CONFIG_MINUTES} đến ${KioskPrefs.MAX_REWARD_CONFIG_MINUTES} phút."
                                            }
                                            else -> {
                                                onUpdateRewardTimeConfig(studyMin, rewardMin)
                                                statusMessage = "✅ Đã lưu cấu hình: Học $studyMin phút → Mở mỗi app $rewardMin phút!"
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = GrassGreen),
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("admin_save_reward_time_config_button")
                                ) {
                                    Text("Lưu cấu hình thời gian")
                                }
                            }
                        }

                        if (allowedApps.isEmpty()) {
                            Text(
                                text = "Chưa thêm ứng dụng nào (hiện chỉ được dùng ứng dụng học tiếng Anh này).",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MutedSlateText
                            )
                        } else {
                            allowedApps.forEachIndexed { index, app ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${index + 1}. ${app.appName}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = DeepNavyText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val studyMinutes = app.studySecondsCompleted / 60L
                                            Text(
                                                text = if (app.isUnlocked) {
                                                    "Đã mở khóa • Còn ${formatMinutesSeconds(app.remainingRewardSeconds)}"
                                                } else {
                                                    "Đang khóa • Đã học $studyMinutes/${kioskStatus.requiredStudyMinutes} phút"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (app.isUnlocked) GrassGreen else MutedSlateText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (!app.isUnlocked) {
                                            TextButton(
                                                onClick = {
                                                    onUnlockAllowedAppNow(app.packageName)
                                                    statusMessage = "✅ Đã mở khóa ngay ${kioskStatus.rewardAppMinutes} phút cho \"${app.appName}\"!"
                                                },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                modifier = Modifier.testTag("admin_unlock_allowed_app_${app.packageName}")
                                            ) {
                                                Text(
                                                    text = "Mở ${kioskStatus.rewardAppMinutes}p",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = SunshineOrange
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                if (onRemoveAllowedApp(app.packageName)) {
                                                    statusMessage = "Đã gỡ \"${app.appName}\" khỏi danh sách được phép."
                                                }
                                            },
                                            modifier = Modifier.testTag("admin_remove_allowed_app_${app.packageName}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Gỡ ${app.appName}",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Button(
                            onClick = { showAppPickerDialog = true },
                            enabled = allowedApps.size < KioskPrefs.MAX_ALLOWED_KIOSK_APPS,
                            colors = ButtonDefaults.buttonColors(containerColor = SkyBlue),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("admin_add_allowed_app_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (allowedApps.size >= KioskPrefs.MAX_ALLOWED_KIOSK_APPS) {
                                    "Đã đủ tối đa ${KioskPrefs.MAX_ALLOWED_KIOSK_APPS}/${KioskPrefs.MAX_ALLOWED_KIOSK_APPS} ứng dụng"
                                } else {
                                    "Thêm ứng dụng được phép (${allowedApps.size}/${KioskPrefs.MAX_ALLOWED_KIOSK_APPS})"
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Đóng")
            }
        }
    )

    if (showAppPickerDialog) {
        AllowedKioskAppPickerDialog(
            installedApps = remember(showAppPickerDialog) { installedAppsProvider() },
            alreadyAllowedPackages = allowedApps.map { it.packageName }.toSet(),
            remainingSlots = (KioskPrefs.MAX_ALLOWED_KIOSK_APPS - allowedApps.size).coerceAtLeast(0),
            onDismiss = { showAppPickerDialog = false },
            onSelectApp = { app ->
                val added = onAddAllowedApp(app.packageName)
                if (added) {
                    statusMessage = "✅ Đã thêm \"${app.appName}\" vào danh sách được phép khi khóa Kiosk!"
                    if (allowedApps.size + 1 >= KioskPrefs.MAX_ALLOWED_KIOSK_APPS) {
                        showAppPickerDialog = false
                    }
                }
            }
        )
    }
}

@Composable
private fun AllowedKioskAppPickerDialog(
    installedApps: List<KioskAppInfo>,
    alreadyAllowedPackages: Set<String>,
    remainingSlots: Int,
    onDismiss: () -> Unit,
    onSelectApp: (KioskAppInfo) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, alreadyAllowedPackages, searchQuery) {
        val query = searchQuery.trim().lowercase()
        installedApps.filter { app ->
            app.packageName !in alreadyAllowedPackages &&
                (query.isEmpty() ||
                    app.appName.lowercase().contains(query) ||
                    app.packageName.lowercase().contains(query))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Apps,
                contentDescription = null,
                tint = SkyBlue,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = "Chọn Ứng Dụng Được Phép",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = DeepNavyText
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Còn có thể thêm tối đa $remainingSlots ứng dụng (tổng tối đa ${KioskPrefs.MAX_ALLOWED_KIOSK_APPS}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlateText
                )

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Tìm tên ứng dụng...") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("allowed_app_search_input")
                )

                if (filteredApps.isEmpty()) {
                    Text(
                        text = "Không tìm thấy ứng dụng phù hợp trên thiết bị.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedSlateText,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(
                            items = filteredApps,
                            key = { it.packageName }
                        ) { app ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.appName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = DeepNavyText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedSlateText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = { onSelectApp(app) },
                                        enabled = remainingSlots > 0,
                                        colors = ButtonDefaults.buttonColors(containerColor = GrassGreen),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Thêm", fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Xong")
            }
        }
    )
}

@Composable
fun NeedsDeviceAdminDialog(
    onDismiss: () -> Unit,
    onRequestDeviceAdmin: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(SunnyYellowLight, RoundedCornerShape(50)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PowerSettingsNew,
                    contentDescription = null,
                    tint = BerryPink,
                    modifier = Modifier.size(30.dp)
                )
            }
        },
        title = {
            Text(
                text = "Cấp quyền Khóa Màn Hình",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = DeepNavyText
            )
        },
        text = {
            Text(
                text = "Để khóa cứng phần cứng màn hình điện thoại, vui lòng bật quyền Quản trị thiết bị (hoặc kích hoạt Device Owner).",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlateText
            )
        },
        confirmButton = {
            Button(
                onClick = onRequestDeviceAdmin,
                colors = ButtonDefaults.buttonColors(containerColor = SunshineOrange),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("grant_device_admin_button")
            ) {
                Text("Cấp quyền ngay")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Để sau")
            }
        }
    )
}

@Composable
private fun StatusLine(
    label: String,
    active: Boolean,
    activeText: String,
    inactiveText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = DeepNavyText,
            fontWeight = FontWeight.SemiBold
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (active) Icons.Default.CheckCircle else Icons.Default.Lock,
                contentDescription = null,
                tint = if (active) GrassGreen else SunnyYellow,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (active) activeText else inactiveText,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (active) GrassGreen else MutedSlateText
            )
        }
    }
}
