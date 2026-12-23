package com.aissacode.mimo.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aissacode.mimo.MainActivity
import com.aissacode.mimo.R
import com.aissacode.mimo.domain.DurationFormat
import com.aissacode.mimo.domain.LimitAlertKind

/**
 * Posts the MVP daily-limit alerts as standard Android notifications.
 *
 * This is deliberately not the floating mascot experience: that overlay needs
 * separate permission/UX work and stays in the later phase. When Android or the
 * OEM blocks notifications, MIMO simply does not claim an alert happened;
 * callers check [canPostNotifications] before marking an alert as sent.
 */
class LimitNotifier(context: Context) {
    private val appContext = context.applicationContext

    fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = notificationManager() ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    appContext.getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = appContext.getString(R.string.notif_channel_desc)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun canPostNotifications(): Boolean {
        val notificationsEnabled = NotificationManagerCompat.from(appContext).areNotificationsEnabled()
        if (!notificationsEnabled) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return true
    }

    fun show(kind: LimitAlertKind, usedMinutes: Long, limitMinutes: Long) {
        ensureChannel()
        val remaining = (limitMinutes - usedMinutes).coerceAtLeast(0L)
        val overtime = (usedMinutes - limitMinutes).coerceAtLeast(0L)

        val title = appContext.getString(
            if (kind == LimitAlertKind.OVER_LIMIT) R.string.notif_over_title else R.string.notif_near_title,
        )
        val body = appContext.getString(
            if (kind == LimitAlertKind.OVER_LIMIT) R.string.notif_over_body else R.string.notif_near_body,
            formatDuration(if (kind == LimitAlertKind.OVER_LIMIT) overtime else remaining),
        )

        val openApp = PendingIntent.getActivity(
            appContext,
            requestCodeFor(kind),
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mimo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(appContext).notify(notificationIdFor(kind), notification)
        }
    }

    private fun notificationManager(): NotificationManager? =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    private fun formatDuration(totalMinutes: Long): String {
        val (hours, minutes) = DurationFormat.hoursAndMinutes(totalMinutes)
        return if (hours > 0) {
            appContext.getString(R.string.duration_hm, hours, minutes)
        } else {
            appContext.getString(R.string.duration_m, minutes)
        }
    }

    private fun notificationIdFor(kind: LimitAlertKind): Int =
        if (kind == LimitAlertKind.OVER_LIMIT) OVER_NOTIFICATION_ID else NEAR_NOTIFICATION_ID

    private fun requestCodeFor(kind: LimitAlertKind): Int =
        if (kind == LimitAlertKind.OVER_LIMIT) 2002 else 2001

    companion object {
        const val CHANNEL_ID = "mimo_daily_limit_alerts"
        const val NEAR_NOTIFICATION_ID = 1001
        const val OVER_NOTIFICATION_ID = 1002
    }
}
