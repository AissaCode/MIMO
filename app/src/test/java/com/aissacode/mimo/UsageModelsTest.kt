package com.aissacode.mimo

import com.aissacode.mimo.domain.DailyLimitMath
import com.aissacode.mimo.domain.DurationFormat
import com.aissacode.mimo.domain.PackageHeuristic
import com.aissacode.mimo.domain.UsageCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UsageModelsTest {
    @Test
    fun withinLimit_reportsRemaining() {
        val p = DailyLimitMath.progress(usedMinutes = 90, limitMinutes = 180)
        assertEquals(90L, p.remainingMinutes)
        assertEquals(0L, p.overtimeMinutes)
        assertEquals(0.5f, p.fraction, 0.0001f)
    }

    @Test
    fun overLimit_clampsFractionAndReportsOvertime() {
        val p = DailyLimitMath.progress(usedMinutes = 200, limitMinutes = 180)
        assertEquals(0L, p.remainingMinutes)
        assertEquals(20L, p.overtimeMinutes)
        assertEquals(1f, p.fraction, 0.0001f)
    }

    @Test
    fun negativeUsed_isTreatedAsZero() {
        val p = DailyLimitMath.progress(usedMinutes = -5, limitMinutes = 180)
        assertEquals(0L, p.usedMinutes)
        assertEquals(180L, p.remainingMinutes)
    }

    @Test
    fun nonPositiveLimit_isRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DailyLimitMath.progress(usedMinutes = 0, limitMinutes = 0)
        }
    }

    @Test
    fun heuristic_mapsKnownPackagesAndFallsBackToOther() {
        assertEquals(UsageCategory.SOCIAL, PackageHeuristic.categoryFor("com.instagram.android"))
        assertEquals(UsageCategory.COMMUNICATION, PackageHeuristic.categoryFor("com.whatsapp"))
        assertEquals(UsageCategory.BROWSING, PackageHeuristic.categoryFor("com.android.chrome"))
        assertEquals(UsageCategory.OTHER, PackageHeuristic.categoryFor("com.example.unknown"))
    }

    @Test
    fun duration_splitsHoursAndMinutes() {
        assertEquals(2L to 5L, DurationFormat.hoursAndMinutes(125))
        assertEquals(0L to 0L, DurationFormat.hoursAndMinutes(-10))
    }
}
