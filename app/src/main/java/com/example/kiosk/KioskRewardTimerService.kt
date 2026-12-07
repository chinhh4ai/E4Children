package com.example.kiosk

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Foreground service that counts down the 5-minute reward session for an allowed Kiosk app
 * (e.g. YouTube) and automatically returns the device to the learning app + re-locks Kiosk
 * as soon as the 5 minutes expire.
 */
class KioskRewardTimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var activePackageName: String? = null
    private var activeAppName: String = ""
    private var endElapsedRealtimeMs: Long = 0L
    private var isCountingDown: Boolean = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isCountingDown) return
            val pkg = activePackageName ?: return

            val remainingMs = endElapsedRealtimeMs - SystemClock.elapsedRealtime()
            val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)

            if (remainingSeconds <= 0L) {
                isCountingDown = false
                activePackageName = null
                KioskPrefs.updateRemainingRewardSeconds(applicationContext, pkg, 0L)
                KioskManager.handleRewardSessionExpired(applicationContext, pkg, activeAppName)
                postExpiredFullScreenNotification(activeAppName)
                stopSelfCleanly()
            } else {
                KioskPrefs.updateRemainingRewardSeconds(applicationContext, pkg, remainingSeconds)
                updateCountdownNotification(activeAppName, remainingSeconds)
                handler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            saveRemainingAndCancelTimer()
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        val pkg = intent?.getStringExtra(EXTRA_PACKAGE_NAME)
        val appName = intent?.getStringExtra(EXTRA_APP_NAME).orEmpty().ifBlank { pkg.orEmpty() }
        val durationSeconds = intent?.getLongExtra(EXTRA_DURATION_SECONDS, 0L) ?: 0L

        if (pkg.isNullOrBlank() || durationSeconds <= 0L) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        ensureNotificationChannels()
        activePackageName = pkg
        activeAppName = appName
        endElapsedRealtimeMs = SystemClock.elapsedRealtime() + durationSeconds * 1000L
        isCountingDown = true

        val notification = buildCountdownNotification(appName, durationSeconds)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID_COUNTDOWN,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID_COUNTDOWN, notification)
            }
        } catch (_: Exception) {
            // Continue countdown even if foreground promotion is restricted
        }

        handler.removeCallbacks(tickRunnable)
        handler.postDelayed(tickRunnable, 1000L)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        saveRemainingAndCancelTimer()
        super.onDestroy()
    }

    private fun saveRemainingAndCancelTimer() {
        handler.removeCallbacks(tickRunnable)
        if (isCountingDown) {
            isCountingDown = false
            val pkg = activePackageName
            if (!pkg.isNullOrBlank()) {
                val remainingMs = endElapsedRealtimeMs - SystemClock.elapsedRealtime()
                val remainingSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
                KioskPrefs.updateRemainingRewardSeconds(applicationContext, pkg, remainingSeconds)
            }
        }
        activePackageName = null
    }

    private fun stopSelfCleanly() {
        handler.removeCallbacks(tickRunnable)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Exception) {
        }
        stopSelf()
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = getSystemService(NotificationManager::class.java) ?: return

        if (nm.getNotificationChannel(CHANNEL_ID_TIMER) == null) {
            val timerChannel = NotificationChannel(
                CHANNEL_ID_TIMER,
                "Đếm ngược ứng dụng Kiosk",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Hiển thị thời gian còn lại khi bé dùng ứng dụng được phép"
            }
            nm.createNotificationChannel(timerChannel)
        }

        if (nm.getNotificationChannel(CHANNEL_ID_EXPIRED) == null) {
            val expiredChannel = NotificationChannel(
                CHANNEL_ID_EXPIRED,
                "Hết giờ dùng ứng dụng thưởng",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Tự động quay về trang học tập khi hết thời gian dùng ứng dụng thưởng"
            }
            nm.createNotificationChannel(expiredChannel)
        }
    }

    private fun buildReturnPendingIntent(): PendingIntent {
        val returnIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(KioskManager.EXTRA_RETURNED_FROM_REWARD_TIMEOUT, true)
        }
        val piFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        return PendingIntent.getActivity(applicationContext, 1001, returnIntent, piFlags)
    }

    private fun buildCountdownNotification(appName: String, remainingSeconds: Long): Notification {
        val mins = remainingSeconds / 60L
        val secs = remainingSeconds % 60L
        val formatted = "%02d:%02d".format(mins, secs)

        return NotificationCompat.Builder(this, CHANNEL_ID_TIMER)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Đang dùng $appName — Còn $formatted")
            .setContentText("Hết giờ sẽ tự động khóa lại và quay về trang học tập.")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(buildReturnPendingIntent())
            .build()
    }

    private fun updateCountdownNotification(appName: String, remainingSeconds: Long) {
        try {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.notify(NOTIFICATION_ID_COUNTDOWN, buildCountdownNotification(appName, remainingSeconds))
        } catch (_: Exception) {
        }
    }

    private fun postExpiredFullScreenNotification(appName: String) {
        try {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            val returnPi = buildReturnPendingIntent()
            val rewardMin = KioskPrefs.getRewardAppMinutes(applicationContext)
            val studyMin = KioskPrefs.getRequiredStudyMinutes(applicationContext)
            val notif = NotificationCompat.Builder(this, CHANNEL_ID_EXPIRED)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Đã hết $rewardMin phút dùng $appName!")
                .setContentText("Quay lại trang học tập. Học tiếp $studyMin phút để mở khóa lại nhé.")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setAutoCancel(true)
                .setContentIntent(returnPi)
                .setFullScreenIntent(returnPi, true)
                .build()
            nm.notify(NOTIFICATION_ID_EXPIRED, notif)
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val CHANNEL_ID_TIMER = "kiosk_reward_timer_channel"
        private const val CHANNEL_ID_EXPIRED = "kiosk_reward_expired_channel"
        private const val NOTIFICATION_ID_COUNTDOWN = 9101
        private const val NOTIFICATION_ID_EXPIRED = 9102

        private const val ACTION_START = "com.example.kiosk.ACTION_START_REWARD_TIMER"
        private const val ACTION_STOP = "com.example.kiosk.ACTION_STOP_REWARD_TIMER"
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_APP_NAME = "extra_app_name"
        private const val EXTRA_DURATION_SECONDS = "extra_duration_seconds"

        fun start(context: Context, packageName: String, appName: String, durationSeconds: Long) {
            val intent = Intent(context.applicationContext, KioskRewardTimerService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_PACKAGE_NAME, packageName)
                putExtra(EXTRA_APP_NAME, appName)
                putExtra(EXTRA_DURATION_SECONDS, durationSeconds)
            }
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.applicationContext.startForegroundService(intent)
                } else {
                    context.applicationContext.startService(intent)
                }
            } catch (_: Exception) {
                try {
                    context.applicationContext.startService(intent)
                } catch (_: Exception) {
                }
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context.applicationContext, KioskRewardTimerService::class.java).apply {
                    action = ACTION_STOP
                }
                context.applicationContext.stopService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
