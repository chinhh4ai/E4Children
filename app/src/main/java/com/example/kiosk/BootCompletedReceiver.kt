package com.example.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity

class BootCompletedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val kioskManager = KioskManager(context)
        val isOwnerOrAdmin = kioskManager.isDeviceOwner() || kioskManager.isAdminActive()

        if (kioskManager.isDeviceOwner()) {
            KioskPrefs.setKioskPausedByAdmin(context, false)
        }

        if (isOwnerOrAdmin && KioskPrefs.isAutoLaunchOnBootEnabled(context) &&
            !KioskPrefs.isKioskPausedByAdmin(context)
        ) {
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            try {
                context.startActivity(launchIntent)
            } catch (_: Exception) {
            }
        }
    }
}
