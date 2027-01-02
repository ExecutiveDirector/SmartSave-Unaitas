package com.smartsave.unaitas

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AdvisorTest {
    private val today = LocalDate.of(2027, 1, 18)
    private val at = today.atTime(12, 0).atZone(NAIROBI).toInstant().toEpochMilli()
    private fun income(amount: Double) = Deposit("i$amount", JOB1, amount, at, Status.COUNTED)
    private fun paid(amount: Double, to: String) = MoneyActivity("p$to", amount, at, FlowKind.PURCHASE, to)

    @Test fun noIncomeGivesNoScore() =
        assertNull(Advisor.advise(emptyList(), emptyList(), Settings(), today).health)

    @Test fun overspendingIsFlaggedFirst() {
        val advice = Advisor.advise(listOf(income(10_000.0)), listOf(paid(15_000.0, "Shop")), Settings(), today)
        assertEquals("Spending is above income", advice.tips.first().title)
        assertTrue(advice.health!!.score in 0..100)
    }

    @Test fun moneySentToUnaitasIsNotSpending() {
        val advice = Advisor.advise(listOf(income(10_000.0)), listOf(paid(4_000.0, "UNAITAS SACCO")), Settings(), today)
        assertEquals(0.0, advice.spent, 0.0)
    }

    @Test fun projectionReachesGoal() {
        val result = Advisor.project(0.0, 700.0, 700.0, today)
        assertEquals(today.plusDays(7), result.goalDate)
        assertEquals(0.0, result.shortfall, 0.0)
    }

    @Test fun savingNothingNeverReachesGoal() =
        assertNull(Advisor.project(0.0, 700.0, 0.0, today).goalDate)
}
