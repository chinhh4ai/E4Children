package com.example.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.example.MainActivity

data class KioskAppInfo(
    val packageName: String,
    val appName: String,
    val studySecondsCompleted: Long = 0L,
    val requiredStudySeconds: Long = KioskPrefs.REQUIRED_STUDY_SECONDS,
    val remainingRewardSeconds: Long = 0L
) {
    val isUnlocked: Boolean
        get() = remainingRewardSeconds > 0L

    val remainingStudySeconds: Long
        get() = (requiredStudySeconds - studySecondsCompleted).coerceAtLeast(0L)
}

sealed class LaunchAllowedAppResult {
    data object Launched : LaunchAllowedAppResult()
    data class LockedNeedsStudy(val remainingStudySeconds: Long, val appName: String) : LaunchAllowedAppResult()
    data object NotAllowedOrNotInstalled : LaunchAllowedAppResult()
}

data class KioskStatus(
    val isDeviceOwner: Boolean,
    val isAdminActive: Boolean,
    val isInLockTaskMode: Boolean,
    val isDefaultHomeLauncher: Boolean,
    val isKioskPausedByAdmin: Boolean,
    val isAutoLaunchOnBoot: Boolean,
    val isUsingDefaultPassword: Boolean,
    val adbSetDeviceOwnerCommand: String,
    val allowedKioskPackages: List<String> = emptyList(),
    val requiredStudyMinutes: Int = KioskPrefs.DEFAULT_REQUIRED_STUDY_MINUTES,
    val rewardAppMinutes: Int = KioskPrefs.DEFAULT_REWARD_APP_MINUTES
)

enum class PowerLockResult {
    LOCKED_AND_CLOSED,
    NEEDS_ADMIN_PERMISSION
}

class KioskManager(private val context: Context) {

    private val appContext = context.applicationContext
    private val dpm: DevicePolicyManager? =
        appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    private val activityManager: ActivityManager? =
        appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    private val mainHandler = Handler(Looper.getMainLooper())

    val adminComponent = ComponentName(appContext, KioskDeviceAdminReceiver::class.java)
    private val kioskHomeComponent = ComponentName(
        appContext.packageName,
        "com.example.KioskHomeActivity"
    )

    companion object {
        const val EXTRA_RETURNED_FROM_REWARD_TIMEOUT = "extra_returned_from_reward_timeout"

        private val companionHandler = Handler(Looper.getMainLooper())

        @Volatile
        private var allowSystemDialogUntilUptimeMs: Long = 0L

        @Volatile
        private var activeAllowedAppPackage: String? = null

        @Volatile
        private var activeAllowedAppName: String = ""

        @Volatile
        private var activeSessionEndElapsedMs: Long = 0L

        @Volatile
        private var mainActivityTaskId: Int = -1

        @Volatile
        private var lastExpiredRewardBanner: String? = null

        private var backupTimeoutRunnable: Runnable? = null

        fun allowSystemDialogTemporarily(durationMs: Long = 15_000L) {
            allowSystemDialogUntilUptimeMs = SystemClock.uptimeMillis() + durationMs
        }

        fun clearSystemDialogAllowance() {
            allowSystemDialogUntilUptimeMs = 0L
        }

        fun isTemporarilyAllowingSystemDialog(): Boolean {
            return SystemClock.uptimeMillis() < allowSystemDialogUntilUptimeMs
        }

        fun clearActiveAllowedApp() {
            activeAllowedAppPackage = null
            activeAllowedAppName = ""
            activeSessionEndElapsedMs = 0L
            backupTimeoutRunnable?.let { companionHandler.removeCallbacks(it) }
            backupTimeoutRunnable = null
        }

        fun isInAllowedKioskApp(): Boolean {
            return activeAllowedAppPackage != null
        }

        fun consumeLastExpiredRewardBanner(): String? {
            val msg = lastExpiredRewardBanner
            lastExpiredRewardBanner = null
            return msg
        }

        fun handleRewardSessionExpired(context: Context, expiredPackage: String, appName: String) {
            val appCtx = context.applicationContext
            KioskPrefs.updateRemainingRewardSeconds(appCtx, expiredPackage, 0L)
            clearActiveAllowedApp()

            val displayName = appName.ifBlank { expiredPackage }
            val rewardMin = KioskPrefs.getRewardAppMinutes(appCtx)
            val studyMin = KioskPrefs.getRequiredStudyMinutes(appCtx)
            lastExpiredRewardBanner = "Đã hết $rewardMin phút dùng $displayName! Hãy học tiếp $studyMin phút để mở khóa lại nhé."

            // 1. If Device Owner, immediately revoke expiredPackage from LockTask whitelist so Android
            //    kicks the expired app out and locks strictly to the learning app.
            try {
                val dpm = appCtx.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
                val adminComp = ComponentName(appCtx, KioskDeviceAdminReceiver::class.java)
                if (dpm != null && dpm.isDeviceOwnerApp(appCtx.packageName)) {
                    dpm.setLockTaskPackages(adminComp, arrayOf(appCtx.packageName))
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        dpm.setLockTaskFeatures(adminComp, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
                    }
                }
            } catch (_: Exception) {
            }

            // 2. Pull MainActivity back to foreground immediately (with staggered retries)
            val am = appCtx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val returnIntent = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_RETURNED_FROM_REWARD_TIMEOUT, true)
            }

            val bringBack = Runnable {
                try {
                    if (mainActivityTaskId != -1) {
                        am?.moveTaskToFront(mainActivityTaskId, ActivityManager.MOVE_TASK_WITH_HOME)
                    }
                } catch (_: Exception) {
                }
                try {
                    appCtx.startActivity(returnIntent)
                } catch (_: Exception) {
                }
            }

            bringBack.run()
            companionHandler.postDelayed(bringBack, 180L)
            companionHandler.postDelayed(bringBack, 450L)
        }
    }

    fun isDeviceOwner(): Boolean {
        return try {
            dpm?.isDeviceOwnerApp(appContext.packageName) == true
        } catch (_: Exception) {
            false
        }
    }

    fun isAdminActive(): Boolean {
        return try {
            dpm?.isAdminActive(adminComponent) == true
        } catch (_: Exception) {
            false
        }
    }

    fun isInLockTaskMode(): Boolean {
        return try {
            val state = activityManager?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
            state != ActivityManager.LOCK_TASK_MODE_NONE
        } catch (_: Exception) {
            false
        }
    }

    fun isDefaultHomeLauncher(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val roleManager = appContext.getSystemService(RoleManager::class.java)
                if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    if (roleManager.isRoleHeld(RoleManager.ROLE_HOME)) return true
                }
            }
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfo = appContext.packageManager.resolveActivity(
                homeIntent,
                PackageManager.MATCH_DEFAULT_ONLY
            )
            resolveInfo?.activityInfo?.packageName == appContext.packageName
        } catch (_: Exception) {
            false
        }
    }

    fun getStatus(): KioskStatus {
        return KioskStatus(
            isDeviceOwner = isDeviceOwner(),
            isAdminActive = isAdminActive(),
            isInLockTaskMode = isInLockTaskMode(),
            isDefaultHomeLauncher = isDefaultHomeLauncher(),
            isKioskPausedByAdmin = KioskPrefs.isKioskPausedByAdmin(appContext),
            isAutoLaunchOnBoot = KioskPrefs.isAutoLaunchOnBootEnabled(appContext),
            isUsingDefaultPassword = KioskPrefs.isUsingDefaultPassword(appContext),
            adbSetDeviceOwnerCommand =
                "adb shell dpm set-device-owner ${appContext.packageName}/${KioskDeviceAdminReceiver::class.java.name}",
            allowedKioskPackages = KioskPrefs.getAllowedKioskPackages(appContext),
            requiredStudyMinutes = KioskPrefs.getRequiredStudyMinutes(appContext),
            rewardAppMinutes = KioskPrefs.getRewardAppMinutes(appContext)
        )
    }

    /**
     * Returns all launchable installed apps on the device (excluding this Kiosk app itself),
     * sorted alphabetically by app name so Admin can pick up to 3 allowed apps.
     */
    @Suppress("DEPRECATION")
    fun getLaunchableInstalledApps(): List<KioskAppInfo> {
        return try {
            val pm = appContext.packageManager
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    launcherIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                pm.queryIntentActivities(launcherIntent, 0)
            }

            val seen = LinkedHashMap<String, KioskAppInfo>()
            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == appContext.packageName) continue
                if (seen.containsKey(pkg)) continue
                val label = try {
                    info.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                } catch (_: Exception) {
                    pkg
                }
                seen[pkg] = KioskAppInfo(packageName = pkg, appName = label)
            }
            seen.values.sortedBy { it.appName.lowercase() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Resolves display names + live 60-min study progress + 5-min reward balance
     * for the currently whitelisted Kiosk apps (max 3).
     */
    @Suppress("DEPRECATION")
    fun getAllowedKioskAppInfos(): List<KioskAppInfo> {
        val pm = appContext.packageManager
        return KioskPrefs.getAllowedKioskPackages(appContext).map { pkg ->
            val label = try {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    pm.getApplicationInfo(pkg, 0)
                }
                pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty().ifEmpty { pkg }
            } catch (_: Exception) {
                pkg
            }
            KioskAppInfo(
                packageName = pkg,
                appName = label,
                studySecondsCompleted = KioskPrefs.getStudySecondsForApp(appContext, pkg),
                requiredStudySeconds = KioskPrefs.getRequiredStudySeconds(appContext),
                remainingRewardSeconds = KioskPrefs.getRemainingRewardSecondsForApp(appContext, pkg)
            )
        }
    }

    fun updateKioskRewardConfig(studyMinutes: Int, rewardMinutes: Int) {
        KioskPrefs.updateKioskRewardConfig(appContext, studyMinutes, rewardMinutes)
    }

    fun addAllowedKioskApp(packageName: String): Boolean {
        return KioskPrefs.addAllowedKioskPackage(appContext, packageName)
    }

    fun removeAllowedKioskApp(packageName: String): Boolean {
        val removed = KioskPrefs.removeAllowedKioskPackage(appContext, packageName)
        if (removed) {
            if (activeAllowedAppPackage == packageName) {
                KioskRewardTimerService.stop(appContext)
                clearActiveAllowedApp()
            }
            applyLockTaskWhitelistIfDeviceOwner(activeRewardPackage = activeAllowedAppPackage)
        }
        return removed
    }

    fun unlockAllowedAppRewardForAdmin(packageName: String) {
        KioskPrefs.unlockAppRewardImmediately(appContext, packageName)
    }

    private fun applyLockTaskWhitelistIfDeviceOwner(activeRewardPackage: String? = null) {
        val policyManager = dpm ?: return
        if (!isDeviceOwner()) return

        // Only include an external reward app in LockTask packages while it is actively
        // in an unlocked 5-minute session; otherwise lock strictly to our learning app.
        val lockTaskPackages = buildList {
            add(appContext.packageName)
            if (!activeRewardPackage.isNullOrBlank()) {
                add(activeRewardPackage)
            }
        }.distinct().toTypedArray()

        try {
            policyManager.setLockTaskPackages(adminComponent, lockTaskPackages)
        } catch (_: Exception) {
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                // While inside an active 5-min reward app, enable ONLY the Home button
                // (routes straight back to KioskHomeActivity); otherwise hide all system buttons.
                val features = if (!activeRewardPackage.isNullOrBlank()) {
                    DevicePolicyManager.LOCK_TASK_FEATURE_HOME
                } else {
                    DevicePolicyManager.LOCK_TASK_FEATURE_NONE
                }
                policyManager.setLockTaskFeatures(adminComponent, features)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Called when MainActivity resumes: stops any running 5-min reward countdown (saving
     * any unused seconds), re-locks Device Owner whitelist strictly to our learning app,
     * and re-applies Kiosk policies.
     */
    fun onReturnedToLearningApp(activity: Activity) {
        mainActivityTaskId = activity.taskId

        val prevPkg = activeAllowedAppPackage
        if (!prevPkg.isNullOrBlank()) {
            val remainingMs = activeSessionEndElapsedMs - SystemClock.elapsedRealtime()
            val remainingSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
            KioskPrefs.updateRemainingRewardSeconds(appContext, prevPkg, remainingSec)
            KioskRewardTimerService.stop(appContext)
            clearActiveAllowedApp()
        }

        applyKioskPoliciesIfPermitted(activity)
    }

    /**
     * Launches one of the Admin-whitelisted apps for up to 5 minutes (only if it has been
     * unlocked by 60 minutes of active study).
     * - On Device Owner: whitelists the app in LockTask and launches with setLockTaskEnabled(true)
     *   (zero "unpin app" error, all other apps remain blocked at OS level).
     * - On non-Device-Owner (Screen Pinning): releases Screen Pinning cleanly before launching so
     *   Android does NOT show the "unpin app" blocker, then automatically returns to MainActivity
     *   and re-locks Kiosk when the 5-minute countdown expires.
     */
    fun launchAllowedKioskApp(activity: Activity, packageName: String): LaunchAllowedAppResult {
        val allowed = KioskPrefs.getAllowedKioskPackages(appContext)
        if (packageName !in allowed) return LaunchAllowedAppResult.NotAllowedOrNotInstalled

        val appInfo = getAllowedKioskAppInfos().firstOrNull { it.packageName == packageName }
            ?: return LaunchAllowedAppResult.NotAllowedOrNotInstalled

        if (!appInfo.isUnlocked) {
            return LaunchAllowedAppResult.LockedNeedsStudy(
                remainingStudySeconds = appInfo.remainingStudySeconds,
                appName = appInfo.appName
            )
        }

        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
            ?: return LaunchAllowedAppResult.NotAllowedOrNotInstalled

        val remainingSeconds = appInfo.remainingRewardSeconds
        mainActivityTaskId = activity.taskId
        activeAllowedAppPackage = packageName
        activeAllowedAppName = appInfo.appName
        activeSessionEndElapsedMs = SystemClock.elapsedRealtime() + remainingSeconds * 1000L
        mainHandler.removeCallbacksAndMessages(null)

        // Start 5-minute Foreground Service countdown + backup in-process timer
        KioskRewardTimerService.start(appContext, packageName, appInfo.appName, remainingSeconds)
        backupTimeoutRunnable?.let { companionHandler.removeCallbacks(it) }
        val backup = Runnable {
            if (activeAllowedAppPackage == packageName) {
                KioskRewardTimerService.stop(appContext)
                handleRewardSessionExpired(appContext, packageName, appInfo.appName)
            }
        }
        backupTimeoutRunnable = backup
        companionHandler.postDelayed(backup, remainingSeconds * 1000L + 500L)

        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isDeviceOwner()) {
                applyLockTaskWhitelistIfDeviceOwner(activeRewardPackage = packageName)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val options = ActivityOptions.makeBasic().apply {
                        setLockTaskEnabled(true)
                    }
                    activity.startActivity(launchIntent, options.toBundle())
                } else {
                    activity.startActivity(launchIntent)
                }
            } else {
                // Non-Device-Owner Screen Pinning blocks launching other apps with an "unpin app" toast.
                // Release Screen Pinning right before launching, while KioskHomeActivity + 5-min timer
                // automatically pull the child back to the learning app when time is up.
                if (isInLockTaskMode()) {
                    try {
                        activity.stopLockTask()
                    } catch (_: Exception) {
                    }
                }
                activity.startActivity(launchIntent)
            }
            LaunchAllowedAppResult.Launched
        } catch (_: Exception) {
            KioskRewardTimerService.stop(appContext)
            clearActiveAllowedApp()
            applyLockTaskWhitelistIfDeviceOwner(activeRewardPackage = null)
            LaunchAllowedAppResult.NotAllowedOrNotInstalled
        }
    }

    /**
     * Automatically configures Kiosk policies:
     * 1. Enables KioskHomeActivity (`CATEGORY_HOME`) whenever Kiosk is NOT paused by Admin,
     *    even on non-Device-Owner devices.
     * 2. If Device Owner is active, whitelists LockTask package, hides system bars/home/recents,
     *    disables keyguard, sets persistent preferred HOME activity, and enters Lock Task Mode.
     */
    fun applyKioskPoliciesIfPermitted(activity: Activity) {
        val paused = KioskPrefs.isKioskPausedByAdmin(appContext)
        if (paused) return

        // Always keep KioskHomeActivity enabled while Kiosk mode is active
        setKioskHomeComponentEnabled(true)

        val policyManager = dpm ?: return
        if (isDeviceOwner()) {
            applyLockTaskWhitelistIfDeviceOwner()

            try {
                policyManager.setKeyguardDisabled(adminComponent, true)
            } catch (_: Exception) {
            }

            enablePersistentKioskHome(policyManager)

            if (!isInLockTaskMode()) {
                try {
                    activity.startLockTask()
                } catch (_: Exception) {
                }
            }
        }
    }

    /**
     * Trigger Android Screen Pinning / Lock Task manually (works on both Device Owner and non-Device-Owner).
     */
    fun startLockTaskPinning(activity: Activity) {
        KioskPrefs.setKioskPausedByAdmin(appContext, false)
        setKioskHomeComponentEnabled(true)
        allowSystemDialogTemporarily(8_000L)
        if (isDeviceOwner()) {
            applyKioskPoliciesIfPermitted(activity)
        } else if (!isInLockTaskMode()) {
            try {
                activity.startLockTask()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Called from MainActivity.onUserLeaveHint() / onPause() / onStop() when Kiosk Mode is active
     * (not unlocked by Admin password). Immediately pulls MainActivity back to the foreground
     * so pressing Home or Recent Apps cannot escape to other apps!
     */
    fun enforceKioskForegroundIfLocked(activity: Activity) {
        if (KioskPrefs.isKioskPausedByAdmin(appContext)) return
        if (isTemporarilyAllowingSystemDialog()) return
        if (isInAllowedKioskApp()) return
        if (activity.isFinishing || activity.isDestroyed) return

        val taskId = activity.taskId
        val pullToFront = Runnable {
            if (!KioskPrefs.isKioskPausedByAdmin(appContext) &&
                !isTemporarilyAllowingSystemDialog() &&
                !isInAllowedKioskApp()
            ) {
                try {
                    activityManager?.moveTaskToFront(
                        taskId,
                        ActivityManager.MOVE_TASK_WITH_HOME
                    )
                } catch (_: Exception) {
                }
            }
        }

        // Execute immediately + at staggered intervals across the Home launcher animation window
        pullToFront.run()
        mainHandler.postDelayed(pullToFront, 50L)
        mainHandler.postDelayed(pullToFront, 160L)
        mainHandler.postDelayed(pullToFront, 320L)
        mainHandler.postDelayed(pullToFront, 550L)
    }

    private fun setKioskHomeComponentEnabled(enabled: Boolean) {
        try {
            val newState = if (enabled) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            appContext.packageManager.setComponentEnabledSetting(
                kioskHomeComponent,
                newState,
                PackageManager.DONT_KILL_APP
            )
        } catch (_: Exception) {
        }
    }

    private fun enablePersistentKioskHome(policyManager: DevicePolicyManager) {
        setKioskHomeComponentEnabled(true)
        try {
            val filter = IntentFilter(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
            }
            policyManager.addPersistentPreferredActivity(adminComponent, filter, kioskHomeComponent)
        } catch (_: Exception) {
        }
    }

    private fun disablePersistentKioskHome(policyManager: DevicePolicyManager?) {
        try {
            if (policyManager != null && isDeviceOwner()) {
                policyManager.clearPackagePersistentPreferredActivities(
                    adminComponent,
                    appContext.packageName
                )
                policyManager.setKeyguardDisabled(adminComponent, false)
            }
        } catch (_: Exception) {
        }
        setKioskHomeComponentEnabled(false)
    }

    /**
     * Allows parent/admin to temporarily exit Kiosk Mode after entering admin password
     * so they can use other apps on the device.
     */
    fun exitKioskToOtherApps(activity: Activity) {
        KioskPrefs.setKioskPausedByAdmin(appContext, true)
        mainHandler.removeCallbacksAndMessages(null)
        try {
            activity.stopLockTask()
        } catch (_: Exception) {
        }
        disablePersistentKioskHome(dpm)

        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            appContext.startActivity(homeIntent)
        } catch (_: Exception) {
        }
    }

    /**
     * Re-activates Kiosk Mode (enables Home lock + foreground guard + LockTask).
     */
    fun resumeKioskMode(activity: Activity) {
        KioskPrefs.setKioskPausedByAdmin(appContext, false)
        setKioskHomeComponentEnabled(true)
        if (isDeviceOwner()) {
            applyKioskPoliciesIfPermitted(activity)
        } else if (!isInLockTaskMode()) {
            allowSystemDialogTemporarily(8_000L)
            try {
                activity.startLockTask()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Locks the hardware screen via DevicePolicyManager.lockNow() while keeping MainActivity
     * alive and ready above the lock screen so waking the device opens the learning app immediately.
     */
    fun hardwareLockScreen(activity: Activity): PowerLockResult {
        val policyManager = dpm
        if (policyManager == null || (!isDeviceOwner() && !isAdminActive())) {
            return PowerLockResult.NEEDS_ADMIN_PERMISSION
        }

        if (isDeviceOwner()) {
            try {
                policyManager.setKeyguardDisabled(adminComponent, true)
            } catch (_: Exception) {
            }
        }

        return try {
            policyManager.lockNow()
            PowerLockResult.LOCKED_AND_CLOSED
        } catch (_: Exception) {
            PowerLockResult.NEEDS_ADMIN_PERMISSION
        }
    }

    /**
     * Removes Device Owner privileges (requires admin password in UI) so the app can be uninstalled
     * or updated without needing a factory reset even when android:testOnly is not set.
     */
    @Suppress("DEPRECATION")
    fun clearDeviceOwner(activity: Activity): Boolean {
        val policyManager = dpm ?: return false
        if (!isDeviceOwner()) return false

        KioskPrefs.setKioskPausedByAdmin(appContext, true)
        mainHandler.removeCallbacksAndMessages(null)
        try {
            activity.stopLockTask()
        } catch (_: Exception) {
        }
        disablePersistentKioskHome(policyManager)

        return try {
            policyManager.clearDeviceOwnerApp(appContext.packageName)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun createActivateDeviceAdminIntent(): Intent {
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Cấp quyền Quản trị thiết bị để khóa màn hình điện thoại ngay lập tức."
            )
        }
    }

    fun createRequestHomeRoleIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = appContext.getSystemService(RoleManager::class.java)
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_HOME)
            }
        }
        return Intent(Settings.ACTION_HOME_SETTINGS)
    }
}
