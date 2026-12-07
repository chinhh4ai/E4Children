package com.example.kiosk

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest

object KioskPrefs {
    private const val PREFS_NAME = "kid_kiosk_prefs"
    private const val KEY_ADMIN_PIN_HASH = "admin_pin_hash"
    private const val KEY_KIOSK_PAUSED = "kiosk_paused_by_admin"
    private const val KEY_AUTO_LAUNCH_ON_BOOT = "auto_launch_on_boot"
    private const val DEFAULT_ADMIN_PIN = "123456"
    private const val SALT = "kid_english_kiosk_salt_v1"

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
}
