package com.aissacode.mimo.data

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Process
import com.aissacode.mimo.domain.AppUsage
import com.aissacode.mimo.domain.PackageHeuristic
import com.aissacode.mimo.domain.UsageCategory
import java.util.Calendar

/**
 * Reads real foreground usage from Android. It never fabricates a series when the
 * system returns nothing: callers must show their empty state in that case.
 *
 * Notes for the device-verification phase:
 * - Individual UsageStats totals are an approximation provided by Android and can
 *   differ by OEM, multi-window, and when stats are flushed.
 * - Sessions and unlock counts need UsageEvents; they are intentionally not claimed here.
 * - MIMO's own package is excluded from the per-app list and total so the dashboard
 *   does not reward opening MIMO itself.
 */
class UsageRepository(context: Context) {
    private val appContext = context.applicationContext

    fun hasUsageAccess(): Boolean {
        val ops = appContext.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                appContext.packageName,
            )
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), appContext.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun todayForegroundUsage(nowMillis: Long = System.currentTimeMillis()): List<AppUsage> {
        if (!hasUsageAccess()) return emptyList()
        val manager = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyList()
        val startOfDay = startOfTodayMillis(nowMillis)
        val stats = manager.queryUsageStats(
            UsageStatsManager.INTERVAL_BEST,
            startOfDay,
            nowMillis,
        ).orEmpty()

        val packageManager = appContext.packageManager
        return stats.asSequence()
            .filter { it.totalTimeInForeground > 0 }
            .filter { it.packageName != appContext.packageName }
            .map { stat ->
                val info = runCatching { packageManager.getApplicationInfo(stat.packageName, 0) }.getOrNull()
                AppUsage(
                    packageName = stat.packageName,
                    label = info?.let { runCatching { packageManager.getApplicationLabel(it).toString() }.getOrNull() }
                        ?: stat.packageName,
                    foregroundMinutes = stat.totalTimeInForeground / 60_000L,
                    category = categoryFor(info, stat.packageName),
                )
            }
            .filter { it.foregroundMinutes > 0 }
            .sortedByDescending { it.foregroundMinutes }
            .toList()
    }

    private fun categoryFor(info: ApplicationInfo?, packageName: String): UsageCategory {
        if (info != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val mapped = when (info.category) {
                ApplicationInfo.CATEGORY_SOCIAL -> UsageCategory.SOCIAL
                ApplicationInfo.CATEGORY_VIDEO, ApplicationInfo.CATEGORY_AUDIO,
                ApplicationInfo.CATEGORY_IMAGE -> UsageCategory.ENTERTAINMENT
                ApplicationInfo.CATEGORY_GAME -> UsageCategory.GAMES
                ApplicationInfo.CATEGORY_PRODUCTIVITY -> UsageCategory.PRODUCTIVITY
                // Android has no CATEGORY_COMMUNICATION; messaging apps fall through to the documented heuristic.
                else -> null
            }
            if (mapped != null) return mapped
        }
        return PackageHeuristic.categoryFor(packageName)
    }

    private fun startOfTodayMillis(nowMillis: Long): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = nowMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
