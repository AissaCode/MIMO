package com.aissacode.mimo.domain

/** Daily-limit alert kinds for the MVP. The floating mascot alert is a later phase. */
enum class LimitAlertKind {
    NEAR_LIMIT,
    OVER_LIMIT,
}

/**
 * Last alert actually sent by MIMO. MIMO stores only the day + kind + time of its
 * own alert here — never a copy of the user's usage history.
 */
data class LimitAlertState(
    val dayKey: String? = null,
    val kind: LimitAlertKind? = null,
    val notifiedAtMillis: Long = 0L,
)

/**
 * Decides whether a near/over-limit alert should be sent now.
 *
 * Anti-spam rule for this MVP (deliberately simple and testable):
 * - at most one NEAR_LIMIT alert per calendar day;
 * - at most one OVER_LIMIT alert per calendar day;
 * - an OVER_LIMIT alert may still follow a NEAR_LIMIT alert on the same day
 *   (escalation), because crossing the limit is a different fact;
 * - a NEAR_LIMIT alert is never sent after OVER_LIMIT on the same day.
 *
 * Richer repeat / snooze / cooldown preferences belong to the later alert phase.
 */
object LimitAlertPolicy {
    const val NEAR_FRACTION = 0.8f

    fun evaluate(
        usedMinutes: Long,
        limitMinutes: Long,
        dayKey: String,
        state: LimitAlertState,
    ): LimitAlertKind? {
        require(limitMinutes > 0) { "Daily limit must be positive" }
        if (dayKey.isBlank()) return null

        val used = usedMinutes.coerceAtLeast(0L)
        val desired = when {
            used >= limitMinutes -> LimitAlertKind.OVER_LIMIT
            used.toFloat() / limitMinutes.toFloat() >= NEAR_FRACTION -> LimitAlertKind.NEAR_LIMIT
            else -> return null
        }

        if (state.dayKey == dayKey) {
            if (state.kind == desired) return null
            if (state.kind == LimitAlertKind.OVER_LIMIT && desired == LimitAlertKind.NEAR_LIMIT) return null
            // NEAR -> OVER escalation on the same day is allowed.
        }
        return desired
    }

    fun stateAfter(dayKey: String, kind: LimitAlertKind, notifiedAtMillis: Long): LimitAlertState =
        LimitAlertState(dayKey = dayKey, kind = kind, notifiedAtMillis = notifiedAtMillis)
}
