package com.aissacode.mimo.domain

/** Coarse, user-editable later categories. This is a scaffold heuristic, not a claim of perfect classification. */
enum class UsageCategory {
    SOCIAL,
    ENTERTAINMENT,
    GAMES,
    PRODUCTIVITY,
    EDUCATION,
    COMMUNICATION,
    BROWSING,
    OTHER,
}

data class AppUsage(
    val packageName: String,
    val label: String,
    val foregroundMinutes: Long,
    val category: UsageCategory,
)

data class LimitProgress(
    val usedMinutes: Long,
    val limitMinutes: Long,
    val remainingMinutes: Long,
    val overtimeMinutes: Long,
    /** 0f..1f for a progress indicator. */
    val fraction: Float,
)

/**
 * Pure limit maths, deliberately independent of Android so it can be unit-tested
 * without a device. The limit must be positive; callers clamp UI choices before saving.
 */
object DailyLimitMath {
    fun progress(usedMinutes: Long, limitMinutes: Long): LimitProgress {
        require(limitMinutes > 0) { "Daily limit must be positive" }
        val used = usedMinutes.coerceAtLeast(0L)
        return LimitProgress(
            usedMinutes = used,
            limitMinutes = limitMinutes,
            remainingMinutes = (limitMinutes - used).coerceAtLeast(0L),
            overtimeMinutes = (used - limitMinutes).coerceAtLeast(0L),
            fraction = (used.toFloat() / limitMinutes.toFloat()).coerceIn(0f, 1f),
        )
    }
}

/**
 * First-pass package heuristic used only when Android does not report a usable
 * ApplicationInfo category. Manual overrides are a later phase; never present this as exact.
 */
object PackageHeuristic {
    private val social = listOf("facebook", "instagram", "tiktok", "twitter", "reddit", "snapchat", "threads")
    private val entertainment = listOf("youtube", "netflix", "spotify", "disneyplus", "hbo", "twitch")
    private val communication = listOf("whatsapp", "telegram", "messenger", "signal", "viber", "skype", "zoom", "teams")
    private val browsing = listOf("chrome", "firefox", "browser", "opera", "samsung.internet", "duckduckgo", "brave")
    private val productivity = listOf("office", "docs", "sheets", "slides", "drive", "notion", "todo", "calendar", "keep.notes")
    private val education = listOf("duolingo", "khanacademy", "coursera", "edx", "udemy", "quizlet", "classroom")
    private val games = listOf("game", "games", "roblox", "minecraft", "pubg", "freefire", "genshin")

    fun categoryFor(packageName: String): UsageCategory {
        val p = packageName.lowercase()
        return when {
            social.any { p.contains(it) } -> UsageCategory.SOCIAL
            entertainment.any { p.contains(it) } -> UsageCategory.ENTERTAINMENT
            communication.any { p.contains(it) } -> UsageCategory.COMMUNICATION
            browsing.any { p.contains(it) } -> UsageCategory.BROWSING
            productivity.any { p.contains(it) } -> UsageCategory.PRODUCTIVITY
            education.any { p.contains(it) } -> UsageCategory.EDUCATION
            games.any { p.contains(it) } -> UsageCategory.GAMES
            else -> UsageCategory.OTHER
        }
    }
}

object DurationFormat {
    /** Minutes -> (hours, minutes) for display resources that format both parts. */
    fun hoursAndMinutes(totalMinutes: Long): Pair<Long, Long> {
        val safe = totalMinutes.coerceAtLeast(0L)
        return (safe / 60L) to (safe % 60L)
    }
}
