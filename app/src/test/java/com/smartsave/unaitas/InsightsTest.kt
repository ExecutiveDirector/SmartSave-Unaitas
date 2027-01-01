package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class InsightsTest {
    private val today = LocalDate.of(2027, 1, 1)
    private fun on(day: LocalDate, source: String, amount: Double, status: Status = Status.COUNTED) =
        Deposit("$day$source$amount", source, amount, day.atTime(12, 0).atZone(NAIROBI).toInstant().toEpochMilli(), status)

    @Test fun firstDayPlan() {
        val plan = Insights.plan(emptyList(), 455_000.0, today)
        assertEquals(1247.0, plan.daily, 0.0)
        assertTrue(plan.onTrack)
    }

    @Test fun onlyThisYearsCountedSavingsReachTheGoal() {
        val list = listOf(
            on(today, SAVING, 500.0), on(today.minusDays(1), SAVING, 900.0),
            on(today, SAVING, 100.0, Status.IGNORED), on(today, JOB1, 7000.0),
        )
        assertEquals(500.0, Insights.plan(list, 455_000.0, today).saved, 0.0)
    }

    @Test fun periodsIncludeHistory() {
        val list = listOf(on(today.minusMonths(2), JOB1, 100.0), on(today.minusYears(2), JOB1, 50.0))
        assertEquals(0.0, Insights.total(list, JOB1, Period.MONTH, today), 0.0)
        assertEquals(100.0, Insights.total(list, JOB1, Period.YEAR, today), 0.0)
        assertEquals(150.0, Insights.total(list, JOB1, Period.ALL, today), 0.0)
        assertEquals(100.0, Insights.months(list, today)[2].mpesa, 0.0)
    }
}
