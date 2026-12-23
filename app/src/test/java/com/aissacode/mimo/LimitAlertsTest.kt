package com.aissacode.mimo

import com.aissacode.mimo.domain.LimitAlertKind
import com.aissacode.mimo.domain.LimitAlertPolicy
import com.aissacode.mimo.domain.LimitAlertState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LimitAlertsTest {
    private val day = "2026-12-23"
    private val nextDay = "2026-12-24"

    @Test
    fun belowNearThreshold_sendsNothing() {
        assertNull(LimitAlertPolicy.evaluate(100, 180, day, LimitAlertState()))
    }

    @Test
    fun atNearThreshold_sendsNearAlert() {
        // 144 of 180 is exactly 80%.
        assertEquals(
            LimitAlertKind.NEAR_LIMIT,
            LimitAlertPolicy.evaluate(144, 180, day, LimitAlertState()),
        )
    }

    @Test
    fun nearAlert_isNotRepeatedOnSameDay() {
        val state = LimitAlertPolicy.stateAfter(day, LimitAlertKind.NEAR_LIMIT, 1L)
        assertNull(LimitAlertPolicy.evaluate(160, 180, day, state))
    }

    @Test
    fun overLimit_escalatesAfterNearOnSameDay() {
        val state = LimitAlertPolicy.stateAfter(day, LimitAlertKind.NEAR_LIMIT, 1L)
        assertEquals(
            LimitAlertKind.OVER_LIMIT,
            LimitAlertPolicy.evaluate(200, 180, day, state),
        )
    }

    @Test
    fun overAlert_isNotRepeatedAndBlocksLaterNearOnSameDay() {
        val state = LimitAlertPolicy.stateAfter(day, LimitAlertKind.OVER_LIMIT, 2L)
        assertNull(LimitAlertPolicy.evaluate(240, 180, day, state))
        // Even if the user raises the limit afterwards, no NEAR replay that day.
        assertNull(LimitAlertPolicy.evaluate(170, 180, day, state))
    }

    @Test
    fun alertsResetOnANewDay() {
        val state = LimitAlertPolicy.stateAfter(day, LimitAlertKind.OVER_LIMIT, 2L)
        assertEquals(
            LimitAlertKind.NEAR_LIMIT,
            LimitAlertPolicy.evaluate(150, 180, nextDay, state),
        )
    }
}
