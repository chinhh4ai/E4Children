package com.example.kiosk

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

object KioskPrefs {
    private const val PREFS_NAME = "kid_kiosk_prefs"
    private const val KEY_ADMIN_PIN_HASH = "admin_pin_hash"
    private const val KEY_KIOSK_PAUSED = "kiosk_paused_by_admin"
    private const val KEY_AUTO_LAUNCH_ON_BOOT = "auto_launch_on_boot"
    private const val KEY_ALLOWED_KIOSK_PACKAGES = "allowed_kiosk_packages"
    private const val KEY_REQUIRED_STUDY_MINUTES = "kiosk_required_study_minutes"
    private const val KEY_REWARD_APP_MINUTES = "kiosk_reward_app_minutes"
    private const val KEY_PREFIX_STUDY_SECONDS = "kiosk_study_sec_"
    private const val KEY_PREFIX_REWARD_SECONDS = "kiosk_reward_sec_"
    private const val DEFAULT_ADMIN_PIN = "123456"
    private const val SALT = "kid_english_kiosk_salt_v1"

    const val MAX_ALLOWED_KIOSK_APPS = 3
    const val DEFAULT_REQUIRED_STUDY_MINUTES = 60
    const val DEFAULT_REWARD_APP_MINUTES = 5
    const val MIN_CONFIG_MINUTES = 1
    const val MAX_STUDY_CONFIG_MINUTES = 600
    const val MAX_REWARD_CONFIG_MINUTES = 180
    const val REQUIRED_STUDY_SECONDS = DEFAULT_REQUIRED_STUDY_MINUTES * 60L
    const val REWARD_APP_DURATION_SECONDS = DEFAULT_REWARD_APP_MINUTES * 60L

    private fun prefs(context: Context): SharedPreferences {
        return context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$SALT:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun verifyAdminPassword(context: Context, candidate: String): Boolean {
        val trimmed = candidate.trim()
        if (trimmed.isEmpty()) return false
        val savedHash = prefs(context).getString(KEY_ADMIN_PIN_HASH, null)
        val expectedHash = savedHash ?: hashPin(DEFAULT_ADMIN_PIN)
        return hashPin(trimmed) == expectedHash
    }

    fun isUsingDefaultPassword(context: Context): Boolean {
        return prefs(context).getString(KEY_ADMIN_PIN_HASH, null) == null
    }

    fun updateAdminPassword(context: Context, newPassword: String) {
        val trimmed = newPassword.trim()
        if (trimmed.length >= 4) {
            prefs(context).edit()
                .putString(KEY_ADMIN_PIN_HASH, hashPin(trimmed))
                .apply()
        }
    }

    fun isKioskPausedByAdmin(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_KIOSK_PAUSED, false)
    }

    fun setKioskPausedByAdmin(context: Context, paused: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_KIOSK_PAUSED, paused)
            .apply()
    }

    fun isAutoLaunchOnBootEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_AUTO_LAUNCH_ON_BOOT, true)
    }

    fun setAutoLaunchOnBootEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean(KEY_AUTO_LAUNCH_ON_BOOT, enabled)
            .apply()
    }

    fun getAllowedKioskPackages(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_ALLOWED_KIOSK_PACKAGES, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        val selfPkg = context.applicationContext.packageName
        return raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != selfPkg }
            .distinct()
            .take(MAX_ALLOWED_KIOSK_APPS)
    }

    fun setAllowedKioskPackages(context: Context, packages: List<String>) {
        val selfPkg = context.applicationContext.packageName
        val sanitized = packages
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != selfPkg }
            .distinct()
            .take(MAX_ALLOWED_KIOSK_APPS)
        prefs(context).edit()
            .putString(KEY_ALLOWED_KIOSK_PACKAGES, sanitized.joinToString(","))
            .apply()
    }

    fun addAllowedKioskPackage(context: Context, packageName: String): Boolean {
        val trimmed = packageName.trim()
        val selfPkg = context.applicationContext.packageName
        if (trimmed.isEmpty() || trimmed == selfPkg) return false
        val current = getAllowedKioskPackages(context)
        if (trimmed in current || current.size >= MAX_ALLOWED_KIOSK_APPS) return false
        setAllowedKioskPackages(context, current + trimmed)
        return true
    }

    fun removeAllowedKioskPackage(context: Context, packageName: String): Boolean {
        val trimmed = packageName.trim()
        val current = getAllowedKioskPackages(context)
        if (trimmed !in current) return false
        setAllowedKioskPackages(context, current.filterNot { it == trimmed })
        prefs(context).edit()
            .remove(KEY_PREFIX_STUDY_SECONDS + trimmed)
            .remove(KEY_PREFIX_REWARD_SECONDS + trimmed)
            .apply()
        return true
    }

    fun getRequiredStudyMinutes(context: Context): Int {
        return prefs(context)
            .getInt(KEY_REQUIRED_STUDY_MINUTES, DEFAULT_REQUIRED_STUDY_MINUTES)
            .coerceIn(MIN_CONFIG_MINUTES, MAX_STUDY_CONFIG_MINUTES)
    }

    fun getRequiredStudySeconds(context: Context): Long {
        return getRequiredStudyMinutes(context) * 60L
    }

    fun getRewardAppMinutes(context: Context): Int {
        return prefs(context)
            .getInt(KEY_REWARD_APP_MINUTES, DEFAULT_REWARD_APP_MINUTES)
            .coerceIn(MIN_CONFIG_MINUTES, MAX_REWARD_CONFIG_MINUTES)
    }

    fun getRewardAppDurationSeconds(context: Context): Long {
        return getRewardAppMinutes(context) * 60L
    }

    fun updateKioskRewardConfig(context: Context, studyMinutes: Int, rewardMinutes: Int) {
        val safeStudyMin = studyMinutes.coerceIn(MIN_CONFIG_MINUTES, MAX_STUDY_CONFIG_MINUTES)
        val safeRewardMin = rewardMinutes.coerceIn(MIN_CONFIG_MINUTES, MAX_REWARD_CONFIG_MINUTES)
        val newRequiredStudySec = safeStudyMin * 60L
        val newRewardSec = safeRewardMin * 60L

        val shared = prefs(context)
        val editor = shared.edit()
            .putInt(KEY_REQUIRED_STUDY_MINUTES, safeStudyMin)
            .putInt(KEY_REWARD_APP_MINUTES, safeRewardMin)

        // Reconcile existing per-app progress with the new thresholds
        for (pkg in getAllowedKioskPackages(context)) {
            val currentReward = shared.getLong(KEY_PREFIX_REWARD_SECONDS + pkg, 0L)
            val currentStudy = shared.getLong(KEY_PREFIX_STUDY_SECONDS + pkg, 0L)
            if (currentReward > 0L) {
                if (currentReward > newRewardSec) {
                    editor.putLong(KEY_PREFIX_REWARD_SECONDS + pkg, newRewardSec)
                }
            } else if (currentStudy >= newRequiredStudySec) {
                editor.putLong(KEY_PREFIX_STUDY_SECONDS + pkg, newRequiredStudySec)
                editor.putLong(KEY_PREFIX_REWARD_SECONDS + pkg, newRewardSec)
            }
        }
        editor.apply()
    }

    fun getStudySecondsForApp(context: Context, packageName: String): Long {
        val requiredSec = getRequiredStudySeconds(context)
        return prefs(context)
            .getLong(KEY_PREFIX_STUDY_SECONDS + packageName, 0L)
            .coerceIn(0L, requiredSec)
    }

    fun getRemainingRewardSecondsForApp(context: Context, packageName: String): Long {
        val rewardSec = getRewardAppDurationSeconds(context)
        return prefs(context)
            .getLong(KEY_PREFIX_REWARD_SECONDS + packageName, 0L)
            .coerceIn(0L, rewardSec)
    }

    /**
     * Increments active foreground study time for every currently-locked allowed app.
     * Once an app reaches the configured study duration, it unlocks with the configured
     * per-app reward usage time.
     */
    fun recordActiveStudySeconds(context: Context, deltaSeconds: Long) {
        if (deltaSeconds <= 0L) return
        val allowedPackages = getAllowedKioskPackages(context)
        if (allowedPackages.isEmpty()) return

        val requiredStudySec = getRequiredStudySeconds(context)
        val rewardDurationSec = getRewardAppDurationSeconds(context)
        val shared = prefs(context)
        val editor = shared.edit()
        var changed = false

        for (pkg in allowedPackages) {
            val remainingReward = shared.getLong(KEY_PREFIX_REWARD_SECONDS + pkg, 0L)
            if (remainingReward > 0L) {
                // Already unlocked with reward time available; do not over-accumulate until used
                continue
            }
            val currentStudy = shared.getLong(KEY_PREFIX_STUDY_SECONDS + pkg, 0L)
            val nextStudy = (currentStudy + deltaSeconds).coerceAtMost(requiredStudySec)
            if (nextStudy >= requiredStudySec) {
                editor.putLong(KEY_PREFIX_STUDY_SECONDS + pkg, requiredStudySec)
                editor.putLong(KEY_PREFIX_REWARD_SECONDS + pkg, rewardDurationSec)
            } else {
                editor.putLong(KEY_PREFIX_STUDY_SECONDS + pkg, nextStudy)
            }
            changed = true
        }

        if (changed) {
            editor.apply()
        }
    }

    /**
     * Updates remaining reward seconds for an app while it is being used.
     * When remaining reaches 0, resets study progress to 0 so the child must study
     * another configured study cycle to unlock this app again.
     */
    fun updateRemainingRewardSeconds(context: Context, packageName: String, remainingSeconds: Long) {
        val rewardDurationSec = getRewardAppDurationSeconds(context)
        val clamped = remainingSeconds.coerceIn(0L, rewardDurationSec)
        val editor = prefs(context).edit()
        if (clamped <= 0L) {
            editor.putLong(KEY_PREFIX_REWARD_SECONDS + packageName, 0L)
            editor.putLong(KEY_PREFIX_STUDY_SECONDS + packageName, 0L)
        } else {
            editor.putLong(KEY_PREFIX_REWARD_SECONDS + packageName, clamped)
        }
        editor.apply()
    }

    /**
     * Admin helper: immediately unlocks the configured reward duration for a specific allowed app.
     */
    fun unlockAppRewardImmediately(context: Context, packageName: String) {
        if (packageName !in getAllowedKioskPackages(context)) return
        prefs(context).edit()
            .putLong(KEY_PREFIX_STUDY_SECONDS + packageName, getRequiredStudySeconds(context))
            .putLong(KEY_PREFIX_REWARD_SECONDS + packageName, getRewardAppDurationSeconds(context))
            .apply()
    }
}
