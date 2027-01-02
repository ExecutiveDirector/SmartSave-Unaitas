package com.smartsave.unaitas

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class Tone { GOOD, WATCH, ACT }

data class Tip(val tone: Tone, val title: String, val detail: String)
data class ScorePart(val label: String, val points: Int, val max: Int)
data class Health(val parts: List<ScorePart>) {
    val score get() = parts.sumOf { it.points }
}

data class FlowMonth(val month: YearMonth, val income: Double, val spent: Double, val saved: Double)
data class Slice(val kind: FlowKind, val total: Double, val top: List<Pair<String, Double>>)
data class Projection(val yearEnd: Double, val shortfall: Double, val goalDate: LocalDate?)

data class Advice(val income: Double, val spent: Double, val saved: Double, val health: Health?, val tips: List<Tip>)

/** Fixed rules over the last 30 days of recognised messages. */
object Advisor {
    private fun MoneyActivity.day(): LocalDate = Instant.ofEpochMilli(date).atZone(NAIROBI).toLocalDate()

    // Money moved into Unaitas is saving, not spending.
    private fun spending(list: List<MoneyActivity>) = list.filter { !it.recipient.contains("unaitas", true) && !it.kind.isZiidi }

    private fun counted(list: List<Deposit>) = list.filter { it.status == Status.COUNTED }
    private fun isIncome(d: Deposit) = d.source == JOB1 || d.source == JOB2

    fun monthlyBudget(s: Settings) =
        (s.bikeLoanWeekly + s.electricityWeekly) * 4.345 + s.rentMonthly + s.foodMonthly + s.airtimeMonthly

    private fun share(value: Double, max: Int) = (value.coerceIn(0.0, 1.0) * max).roundToInt()

    fun advise(deposits: List<Deposit>, activities: List<MoneyActivity>, settings: Settings, today: LocalDate): Advice {
        val from = today.minusDays(29)
        val recent = counted(deposits).filter { it.day() in from..today }
        val out = spending(activities).filter { it.day() in from..today }
        val income = recent.filter(::isIncome).sumOf { it.amount }
        val saved = recent.filter { it.source == SAVING }.sumOf { it.amount }
        val spent = out.sumOf { it.amount }
        val plan = Insights.plan(deposits, settings.target, today)
        val needed = plan.weekly * 30 / 7
        val budget = monthlyBudget(settings)

        if (income <= 0) {
            return Advice(income, spent, saved, null, listOf(
                Tip(Tone.WATCH, "No confirmed income in 30 days", "Scan your SMS and confirm pending deposits. Advice needs income to compare against."),
            ))
        }

        val health = Health(listOf(
            ScorePart("Saving pace", if (needed <= 0) 40 else share(saved / needed, 40), 40),
            // Full marks up to 60% of income spent, none at 100% or more.
            ScorePart("Spending control", share((1 - spent / income) / 0.4, 30), 30),
            ScorePart("Budget cover", if (budget <= 0) 30 else share(income / budget, 30), 30),
        ))

        val tips = mutableListOf<Tip>()
        if (spent > income) tips += Tip(Tone.ACT, "Spending is above income",
            "${ksh(spent - income)} more went out than came in. Check for transfers between your own accounts first.")
        if (budget > income) tips += Tip(Tone.ACT, "Budget is larger than income",
            "Your planned costs exceed 30-day income by ${ksh(ceil(budget - income))}. Review them in Profile.")
        if (needed > 0 && saved < needed) {
            val gap = ceil(needed - saved)
            val free = (income - maxOf(spent, budget) - saved).coerceAtLeast(0.0)
            tips += Tip(Tone.WATCH, "Behind the goal pace",
                "Save ${ksh(gap)} more per 30 days to stay on course." +
                    if (free >= 1) " About ${ksh(minOf(free, gap).toLong().toDouble())} looks free after spending and budget." else "")
        }
        out.filter { it.recipient.isNotBlank() }.groupBy { it.recipient }
            .maxByOrNull { (_, rows) -> rows.sumOf { it.amount } }
            ?.let { (who, rows) ->
                val total = rows.sumOf { it.amount }
                if (total >= spent * 0.25) tips += Tip(Tone.WATCH, "Large share to $who",
                    "${ksh(total)} in ${rows.size} payment(s). If it is not essential, set a weekly limit.")
            }
        val reserve = settings.cashReserveWeekly
        if (reserve <= 0) tips += Tip(Tone.WATCH, "No cash reserve", "Set a small weekly reserve so a surprise cost does not undo your savings.")
        if (tips.isEmpty()) tips += Tip(Tone.GOOD, "On track", "Income covers spending and you are meeting the goal pace.")
        return Advice(income, spent, saved, health, tips.sortedByDescending { it.tone })
    }

    fun months(deposits: List<Deposit>, activities: List<MoneyActivity>, today: LocalDate, count: Int = 6): List<FlowMonth> =
        (count - 1 downTo 0).map { back ->
            val month = YearMonth.from(today).minusMonths(back.toLong())
            val rows = counted(deposits).filter { YearMonth.from(it.day()) == month }
            FlowMonth(
                month,
                rows.filter(::isIncome).sumOf { it.amount },
                spending(activities).filter { YearMonth.from(it.day()) == month }.sumOf { it.amount },
                rows.filter { it.source == SAVING }.sumOf { it.amount },
            )
        }

    fun slices(activities: List<MoneyActivity>, month: YearMonth): List<Slice> =
        spending(activities).filter { YearMonth.from(it.day()) == month }.groupBy { it.kind }.map { (kind, rows) ->
            val top = rows.groupBy { it.recipient.ifBlank { it.source } }
                .map { (who, r) -> who to r.sumOf { it.amount } }.sortedByDescending { it.second }.take(3)
            Slice(kind, rows.sumOf { it.amount }, top)
        }.sortedByDescending { it.total }

    /** What happens if [weekly] is saved from today to 31 December. */
    fun project(saved: Double, target: Double, weekly: Double, today: LocalDate): Projection {
        val days = ChronoUnit.DAYS.between(today, LocalDate.of(today.year, 12, 31)) + 1
        val yearEnd = saved + weekly * days / 7.0
        val remaining = target - saved
        val goalDate = when {
            remaining <= 0 -> today
            weekly <= 0 -> null
            else -> today.plusDays(ceil(remaining / weekly * 7).toLong())
        }
        return Projection(yearEnd, (target - yearEnd).coerceAtLeast(0.0), goalDate)
    }
}
