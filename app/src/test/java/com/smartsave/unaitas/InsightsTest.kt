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

    @Test fun greenSpoonEstimateDeductsWeeklyAndMonthlyExpensesAndExcludesPendingPesapal() {
        val first = LocalDate.of(2026, 12, 21)
        val second = LocalDate.of(2026, 12, 28)
        val list = listOf(
            on(first, JOB1, 12450.0),
            on(second, JOB1, 9650.0),
            on(second, JOB1_PENDING, 12350.0, Status.PENDING),
        )
        val estimate = Insights.job1Estimate(list, Settings())
        assertEquals(22100.0, estimate.income, 0.0)
        assertEquals(2, estimate.weeks)
        assertEquals(12350.0, estimate.pending, 0.0)
        assertEquals((22100.0 - estimate.essentials - estimate.reserve).coerceAtLeast(0.0), estimate.available, 0.0)
    }

    @Test fun twoWeekWindowStartsOnLastMondayWeek() {
        val list = listOf(
            on(LocalDate.of(2026, 12, 20), JOB1, 1.0), on(LocalDate.of(2026, 12, 21), JOB1, 2.0),
            on(today, JOB1, 3.0), on(today.plusDays(1), JOB1, 4.0),
        )
        assertEquals(listOf(2.0, 3.0), Insights.lastTwoWeeks(list, today).map { it.amount })
    }

    @Test fun periodsIncludeHistory() {
        val list = listOf(on(today.minusMonths(2), JOB1, 100.0), on(today.minusYears(2), JOB1, 50.0))
        assertEquals(0.0, Insights.total(list, JOB1, Period.MONTH, today), 0.0)
        assertEquals(100.0, Insights.total(list, JOB1, Period.YEAR, today), 0.0)
        assertEquals(150.0, Insights.total(list, JOB1, Period.ALL, today), 0.0)
        assertEquals(100.0, Insights.months(list, today)[2].mpesa, 0.0)
    }
}
