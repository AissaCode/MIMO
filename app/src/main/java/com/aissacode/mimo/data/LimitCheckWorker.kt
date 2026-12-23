package com.aissacode.mimo.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aissacode.mimo.domain.LimitAlertPolicy
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Periodic background check for the daily-limit notifications.
 *
 * WorkManager gives a minimum 15-minute periodic interval and may defer runs
 * further (battery saver, OEM limits, doze). That is acceptable for a gentle
 * limit alert: MIMO must never claim a precise real-time alert, and it never
 * fabricates usage when Usage Access is missing — it simply does nothing.
 */
class LimitCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        val settings = SettingsRepository(context)

        if (!settings.limitAlertsEnabled.first()) return Result.success()
        val usageRepository = UsageRepository(context)
        if (!usageRepository.hasUsageAccess()) return Result.success()

        val limitMinutes = settings.dailyLimitMinutes.first().toLong()
        val usedMinutes = withContext(Dispatchers.IO) {
            usageRepository.todayForegroundUsage().sumOf { it.foregroundMinutes }
        }

        evaluateAndNotify(
            context = context,
            settings = settings,
            usedMinutes = usedMinutes,
            limitMinutes = limitMinutes,
        )
        return Result.success()
    }

    companion object {
        suspend fun evaluateAndNotify(
            context: Context,
            settings: SettingsRepository,
            usedMinutes: Long,
            limitMinutes: Long,
        ) {
            val dayKey = LocalDate.now().toString()
            val state = settings.lastAlertState.first()
            val kind = LimitAlertPolicy.evaluate(
                usedMinutes = usedMinutes,
                limitMinutes = limitMinutes,
                dayKey = dayKey,
                state = state,
            ) ?: return

            val notifier = LimitNotifier(context)
            if (!notifier.canPostNotifications()) {
                // Do not mark as sent: a later run may succeed after the user
                // grants the notification permission.
                return
            }
            notifier.show(kind, usedMinutes, limitMinutes)
            settings.markAlertSent(
                dayKey = dayKey,
                kind = kind,
                notifiedAtMillis = System.currentTimeMillis(),
            )
        }
    }
}

/** Schedules/cancels the periodic limit check. Scheduling grants no permission. */
object LimitWorkScheduler {
    private const val UNIQUE_WORK_NAME = "mimo_daily_limit_check"

    fun enqueue(context: Context) {
        val request = PeriodicWorkRequestBuilder<LimitCheckWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(UNIQUE_WORK_NAME)
    }
}
