package com.smartsave.unaitas

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

private fun whole(v: Double) = ksh(v.roundToLong().toDouble())

@Composable
internal fun Chips(options: List<String>, selected: Int, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            FilterChip(selected == i, { change(i) }, { Text(label, maxLines = 1) }, Modifier.testTag("chip_$label"))
        }
    }
}

/** A name on the left that may shorten, and an amount on the right that never does. */
@Composable
private fun PayeeRow(name: String, detail: String, amount: Double, share: Float) {
    Column(Modifier.padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(detail, color = Muted, fontSize = 12.sp)
            }
            Text(whole(amount), maxLines = 1, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = DarkGreen)
        }
        Bar(share, Green)
    }
}

@Composable
private fun Bar(share: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(PaleGreen)) {
        Box(Modifier.fillMaxWidth(share.coerceIn(0f, 1f)).fillMaxHeight().background(color))
    }
}

@Composable
private fun Stat(label: String, amount: Double, color: Color, modifier: Modifier) {
    Panel(modifier) {
        Text(label, color = Muted, fontSize = 12.sp)
        Text(whole(amount), color = color, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

fun LazyListScope.reports(state: UiState, today: LocalDate) {
    item {
        var section by rememberSaveable { mutableIntStateOf(0) }
        var period by rememberSaveable { mutableIntStateOf(0) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(side) { Chips(listOf("Summary", "Trends", "Payees", "Budget"), section) { section = it } }
            when (section) {
                0 -> {
                    Column(side) { Chips(listOf("This month", "Last month", "12 months"), period) { period = it } }
                    Summary(state, today, period)
                }
                1 -> Trends(state, today)
                2 -> Payees(state, today)
                else -> Budget(state.settings)
            }
        }
    }
}

private fun inPeriod(day: LocalDate, today: LocalDate, period: Int) = when (period) {
    0 -> YearMonth.from(day) == YearMonth.from(today)
    1 -> YearMonth.from(day) == YearMonth.from(today).minusMonths(1)
    else -> day > today.minusYears(1) && day <= today
}

private fun MoneyActivity.localDay(): LocalDate = Instant.ofEpochMilli(date).atZone(NAIROBI).toLocalDate()

// Money moved to Unaitas is saving, not spending.
private fun outgoing(state: UiState) = state.activities.filter { !it.recipient.contains("unaitas", true) && !it.kind.isZiidi }

@Composable
private fun Summary(state: UiState, today: LocalDate, period: Int) {
    val counted = state.deposits.filter { it.status == Status.COUNTED && inPeriod(it.day(), today, period) }
    fun sum(source: String) = counted.filter { it.source == source }.sumOf { it.amount }
    val income = sum(JOB1) + sum(JOB2)
    val out = outgoing(state).filter { inPeriod(it.localDay(), today, period) }
    val spent = out.sumOf { it.amount }
    Row(side, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("Money in", income, Green, Modifier.weight(1f))
        Stat("Money out", spent, Red, Modifier.weight(1f))
    }
    Panel(side) {
        Title(if (income >= spent) "Left over ${whole(income - spent)}" else "Over by ${whole(spent - income)}")
        EstimateLine("Green Spoon", sum(JOB1))
        EstimateLine("Equity", sum(JOB2))
        EstimateLine("Employer-paid benefits (not cash)", sum(JOB1_BENEFIT))
    }
    val ziidi = state.activities.filter { it.kind.isZiidi && inPeriod(it.localDay(), today, period) }
    val put = ziidi.filter { it.kind == FlowKind.ZIIDI_DEPOSIT }.sumOf { it.amount }
    val took = ziidi.filter { it.kind == FlowKind.ZIIDI_WITHDRAWAL }.sumOf { it.amount }
    Panel(side) {
        Title("Ziidi")
        EstimateLine("Deposited", put)
        EstimateLine("Withdrawn", took)
        EstimateLine(if (put >= took) "Net added" else "Net taken out", kotlin.math.abs(put - took), true)
        Text("From SMS for this period. This is not your Ziidi balance.", color = Muted, fontSize = 11.sp)
    }
    Panel(side) {
        Title("Spending by type")
        val kinds = out.groupBy { it.kind }.mapValues { (_, r) -> r.sumOf { it.amount } }.toList().sortedByDescending { it.second }
        if (kinds.isEmpty()) Text("Nothing recognised for this period.", color = Muted, fontSize = 13.sp)
        kinds.forEach { (kind, total) ->
            EstimateLine(kind.name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, total)
            Bar((total / spent).toFloat(), Blue)
        }
        Text("Only recognised SMS are included.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun Trends(state: UiState, today: LocalDate) {
    val out = outgoing(state)
    val week = out.filter { it.localDay() > today.minusDays(7) }
    Panel(side) {
        Title("Last 7 days")
        EstimateLine("Money out", week.sumOf { it.amount }, true)
        Text("${week.size} transaction(s)", color = Muted, fontSize = 12.sp)
    }
    Panel(side) {
        Title("Money out · last 6 months")
        val months = (5 downTo 0).map { back ->
            val month = YearMonth.from(today).minusMonths(back.toLong())
            month to out.filter { YearMonth.from(it.localDay()) == month }.sumOf { it.amount }
        }
        val peak = months.maxOf { it.second }.coerceAtLeast(1.0)
        months.forEach { (month, total) ->
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(month.format(DateTimeFormatter.ofPattern("MMM", Locale.UK)), Modifier.width(44.dp), color = Muted, fontSize = 12.sp)
                Box(Modifier.weight(1f)) { Bar((total / peak).toFloat(), Green) }
                Text(whole(total), Modifier.widthIn(min = 96.dp), textAlign = TextAlign.End, maxLines = 1, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun Payees(state: UiState, today: LocalDate) {
    var all by rememberSaveable { mutableStateOf(false) }
    val rows = outgoing(state).filter { it.recipient.isNotBlank() && it.localDay() > today.minusDays(90) }
        .groupBy { it.recipient }.map { (who, r) -> Triple(who, r.size, r.sumOf { it.amount }) }
        .sortedByDescending { it.third }
    Panel(side) {
        Title("Who you paid · last 90 days")
        if (rows.isEmpty()) Text("No payees recognised yet.", color = Muted, fontSize = 13.sp)
        val top = rows.firstOrNull()?.third ?: 1.0
        rows.take(if (all) 40 else 8).forEach { (who, times, total) ->
            PayeeRow(who, "$times payment(s)", total, (total / top).toFloat())
        }
        if (rows.size > 8) Text(
            if (all) "Show fewer" else "Show more (${rows.size})",
            Modifier.fillMaxWidth().clickable { all = !all }.padding(vertical = 14.dp),
            color = Green, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun Budget(s: Settings) {
    Panel(side) {
        Title("Planned monthly budget")
        EstimateLine("Bike loan", (s.bikeLoanWeekly * 4.345).roundToLong().toDouble())
        EstimateLine("Rent", s.rentMonthly)
        EstimateLine("Food", s.foodMonthly)
        EstimateLine("Electricity", (s.electricityWeekly * 4.345).roundToLong().toDouble())
        EstimateLine("Personal airtime", s.airtimeMonthly)
        HorizontalDivider(color = Border)
        EstimateLine("Total", Advisor.monthlyBudget(s).roundToLong().toDouble(), true)
        Text("Your plan, not actual spending. Edit it in Profile.", color = Muted, fontSize = 12.sp)
    }
}
