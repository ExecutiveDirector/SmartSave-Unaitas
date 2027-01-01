package com.smartsave.unaitas

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.ceil

val NAIROBI: ZoneId = ZoneId.of("Africa/Nairobi")

fun Deposit.day(): LocalDate = Instant.ofEpochMilli(date).atZone(NAIROBI).toLocalDate()

enum class Period(val label: String) { MONTH("This month"), YEAR("12 months"), ALL("All time") }

data class Plan(
    val saved: Double, val remaining: Double, val progress: Float,
    val daily: Double, val weekly: Double, val expected: Double,
) {
    val onTrack get() = saved >= expected
}

data class MonthRow(val month: YearMonth, val mpesa: Double, val equity: Double, val saved: Double)

data class Job1Estimate(
    val income: Double, val essentials: Double, val reserve: Double,
    val available: Double, val pending: Double, val weeks: Int,
)

object Insights {
    /** Calculates verified Green Spoon income after weekly and prorated monthly costs. */
    fun job1Estimate(list: List<Deposit>, settings: Settings): Job1Estimate {
        val confirmed = list.filter { it.source == JOB1 && it.status == Status.COUNTED }
        val pending = list.filter { it.source == JOB1_PENDING && it.status != Status.IGNORED }.sumOf { it.amount }
        val income = confirmed.sumOf { it.amount }
        val weekStarts = confirmed.map { it.day().with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }.distinct()
        val weeks = weekStarts.size
        val monthlyPerWeek = (settings.rentMonthly + settings.foodMonthly + settings.airtimeMonthly) / 4.345
        val essentials = weeks * (settings.bikeLoanWeekly + settings.electricityWeekly + monthlyPerWeek)
        val reserve = weeks * settings.cashReserveWeekly
        return Job1Estimate(income, essentials, reserve, (income - essentials - reserve).coerceAtLeast(0.0), pending, weeks)
    }
    /** Deposits dated in the current or previous Monday-to-Sunday week. */
    fun lastTwoWeeks(list: List<Deposit>, today: LocalDate): List<Deposit> {
        val start = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(1)
        return list.filter { !it.day().isBefore(start) && !it.day().isAfter(today) }
    }

    fun total(list: List<Deposit>, source: String, period: Period, today: LocalDate): Double =
        list.filter { it.status == Status.COUNTED && it.source == source }.filter {
            when (period) {
                Period.MONTH -> YearMonth.from(it.day()) == YearMonth.from(today)
                Period.YEAR -> it.day().isAfter(today.minusYears(1))
                Period.ALL -> true
            }
        }.sumOf { it.amount }

    /** The goal runs over the calendar year. */
    fun plan(list: List<Deposit>, target: Double, today: LocalDate): Plan {
        val saved = list.filter { it.status == Status.COUNTED && it.source == SAVING && it.day().year == today.year }
            .sumOf { it.amount }
        val remaining = (target - saved).coerceAtLeast(0.0)
        val daysLeft = ChronoUnit.DAYS.between(today, LocalDate.of(today.year, 12, 31)) + 1
        val daily = ceil(remaining / daysLeft)
        return Plan(
            saved, remaining,
            if (target > 0) (saved / target).toFloat().coerceIn(0f, 1f) else 0f,
            daily, ceil(remaining / ceil(daysLeft / 7.0)),
            target * (today.dayOfYear - 1) / today.lengthOfYear(),
        )
    }

    fun months(list: List<Deposit>, today: LocalDate, count: Int = 12): List<MonthRow> {
        val counted = list.filter { it.status == Status.COUNTED }.groupBy { YearMonth.from(it.day()) }
        return (0 until count).map { back ->
            val month = YearMonth.from(today).minusMonths(back.toLong())
            val rows = counted[month].orEmpty()
            fun sum(s: String) = rows.filter { it.source == s }.sumOf { it.amount }
            MonthRow(month, sum(JOB1), sum(JOB2), sum(SAVING))
        }
    }

    fun isReviewDay(day: LocalDate) =
        day.dayOfWeek == DayOfWeek.MONDAY || day.dayOfMonth == 5 || day.dayOfMonth == 20
}
