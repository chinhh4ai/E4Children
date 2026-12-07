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
    private const val KEY_PREFIX_STUDY_SECONDS = "kiosk_study_sec_"
    private const val KEY_PREFIX_REWARD_SECONDS = "kiosk_reward_sec_"
    private const val DEFAULT_ADMIN_PIN = "123456"
    private const val SALT = "kid_english_kiosk_salt_v1"

    const val MAX_ALLOWED_KIOSK_APPS = 3
    const val REQUIRED_STUDY_SECONDS = 60 * 60L // 60 phút học tích lũy trong app
    const val REWARD_APP_DURATION_SECONDS = 5 * 60L // 5 phút sử dụng cho mỗi app được phép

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

    fun getStudySecondsForApp(context: Context, packageName: String): Long {
        return prefs(context)
            .getLong(KEY_PREFIX_STUDY_SECONDS + packageName, 0L)
            .coerceIn(0L, REQUIRED_STUDY_SECONDS)
    }

    fun getRemainingRewardSecondsForApp(context: Context, packageName: String): Long {
        return prefs(context)
            .getLong(KEY_PREFIX_REWARD_SECONDS + packageName, 0L)
            .coerceIn(0L, REWARD_APP_DURATION_SECONDS)
    }

    /**
     * Increments active foreground study time for every currently-locked allowed app.
     * Once an app reaches 60 minutes (3600s) of active study, it unlocks with 5 minutes (300s)
     * of independent reward usage time.
     */
    fun recordActiveStudySeconds(context: Context, deltaSeconds: Long) {
        if (deltaSeconds <= 0L) return
        val allowedPackages = getAllowedKioskPackages(context)
        if (allowedPackages.isEmpty()) return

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
            val nextStudy = (currentStudy + deltaSeconds).coerceAtMost(REQUIRED_STUDY_SECONDS)
            if (nextStudy >= REQUIRED_STUDY_SECONDS) {
                editor.putLong(KEY_PREFIX_STUDY_SECONDS + pkg, REQUIRED_STUDY_SECONDS)
                editor.putLong(KEY_PREFIX_REWARD_SECONDS + pkg, REWARD_APP_DURATION_SECONDS)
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
     * another 60 minutes to unlock this app again.
     */
    fun updateRemainingRewardSeconds(context: Context, packageName: String, remainingSeconds: Long) {
        val clamped = remainingSeconds.coerceIn(0L, REWARD_APP_DURATION_SECONDS)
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
     * Admin helper: immediately unlocks 5 minutes of reward time for a specific allowed app.
     */
    fun unlockAppRewardImmediately(context: Context, packageName: String) {
        if (packageName !in getAllowedKioskPackages(context)) return
        prefs(context).edit()
            .putLong(KEY_PREFIX_STUDY_SECONDS + packageName, REQUIRED_STUDY_SECONDS)
            .putLong(KEY_PREFIX_REWARD_SECONDS + packageName, REWARD_APP_DURATION_SECONDS)
            .apply()
    }
}
