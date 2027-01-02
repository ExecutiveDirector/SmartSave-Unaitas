package com.smartsave.unaitas

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private val monthName = DateTimeFormatter.ofPattern("MMM", Locale.UK)
private val dayName = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK)

private fun money(v: Double) = ksh(v.roundToInt().toDouble())

fun LazyListScope.advisor(state: UiState, today: LocalDate) {
    val advice = Advisor.advise(state.deposits, state.activities, state.settings, today)
    item { ScoreCard(advice) }
    item {
        Panel(side) {
            Title("What to do next")
            advice.tips.forEach { TipRow(it) }
            Text("General guidance from fixed rules, not licensed financial advice. Missed messages change the result.", color = Muted, fontSize = 11.sp)
        }
    }
    item { Simulator(state, today) }
    item { CashFlow(state, today) }
}

@Composable
private fun ScoreCard(advice: Advice) {
    val score = advice.health?.score
    val sweep by animateFloatAsState((score ?: 0) * 2.4f, tween(900), label = "score")
    val color = when {
        score == null -> Muted
        score >= 70 -> Mint
        score >= 40 -> Yellow
        else -> Color(0xFFFF9B9B)
    }
    Card(side.fillMaxWidth(), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = DarkGreen)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Money health · last 30 days", color = Color.White, fontSize = 14.sp)
            Box(Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize().padding(10.dp)) {
                    val ring = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(Color.White.copy(alpha = .15f), 150f, 240f, false, style = ring)
                    drawArc(color, 150f, sweep, false, style = ring)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(score?.toString() ?: "–", color = Color.White, fontSize = 46.sp, fontWeight = FontWeight.ExtraBold)
                    Text(if (score == null) "needs income" else "out of 100", color = Color.White.copy(alpha = .7f), fontSize = 12.sp)
                }
            }
            advice.health?.parts?.forEach { part ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(part.label, Modifier.width(120.dp), color = Color.White, fontSize = 12.sp)
                    LinearProgressIndicator(
                        progress = { part.points.toFloat() / part.max }, modifier = Modifier.weight(1f),
                        color = Mint, trackColor = Color.White.copy(alpha = .15f),
                    )
                    Text("${part.points}/${part.max}", Modifier.padding(start = 8.dp), color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun TipRow(tip: Tip) {
    val color = when (tip.tone) {
        Tone.ACT -> Red
        Tone.WATCH -> Yellow
        Tone.GOOD -> Green
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Box(Modifier.width(4.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(color))
        Column(Modifier.padding(start = 10.dp, top = 2.dp, bottom = 2.dp)) {
            Text(tip.title, color = DarkGreen, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text(tip.detail, color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun Simulator(state: UiState, today: LocalDate) {
    val plan = Insights.plan(state.deposits, state.settings.target, today)
    val max = maxOf(plan.weekly * 2, 1000.0).toFloat()
    var weekly by rememberSaveable { mutableFloatStateOf(plan.weekly.toFloat()) }
    val amount = (weekly.coerceIn(0f, max) / 50).roundToInt() * 50.0
    val result = Advisor.project(plan.saved, state.settings.target, amount, today)
    Panel(side) {
        Title("What if I save…")
        Text("${money(amount)} a week", color = Green, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
        Slider(weekly.coerceIn(0f, max), { weekly = it }, valueRange = 0f..max)
        GoalLine(plan.saved, result.yearEnd, state.settings.target)
        Text("By 31 December: ${money(result.yearEnd)}", color = DarkGreen, fontWeight = FontWeight.Bold)
        Text(
            if (result.shortfall > 0) "Short of the goal by ${money(result.shortfall)}" else "Goal reached in this scenario",
            color = if (result.shortfall > 0) Red else Green, fontSize = 13.sp,
        )
        result.goalDate?.let { Text("Goal date at this rate: ${it.format(dayName)}", color = Muted, fontSize = 13.sp) }
    }
}

/** Savings from today to year end; the yellow line is the goal. */
@Composable
private fun GoalLine(start: Double, end: Double, target: Double) {
    val top = maxOf(end, target, 1.0) * 1.08
    Canvas(Modifier.fillMaxWidth().height(110.dp)) {
        fun y(v: Double) = size.height - (v / top * size.height).toFloat()
        drawLine(Yellow, Offset(0f, y(target)), Offset(size.width, y(target)), 2.dp.toPx())
        drawLine(Green, Offset(0f, y(start)), Offset(size.width, y(end)), 4.dp.toPx(), cap = StrokeCap.Round)
        drawCircle(Green, 6.dp.toPx(), Offset(size.width - 6.dp.toPx(), y(end)))
    }
}

@Composable
private fun CashFlow(state: UiState, today: LocalDate) {
    val haptic = LocalHapticFeedback.current
    val months = Advisor.months(state.deposits, state.activities, today)
    var selected by rememberSaveable { mutableIntStateOf(months.lastIndex) }
    var open by rememberSaveable { mutableStateOf("") }
    val pick = months[selected.coerceIn(0, months.lastIndex)]
    val peak = months.maxOf { maxOf(it.income, it.spent) }.coerceAtLeast(1.0)
    val slices = Advisor.slices(state.activities, pick.month)
    Panel(side) {
        Title("Cash flow · tap a month")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            months.forEachIndexed { index, m ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                        .background(if (index == selected) PaleGreen else Color.Transparent)
                        .clickable { haptic.performHapticFeedback(HapticFeedbackType.LongPress); selected = index; open = "" }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.fillMaxWidth().height(100.dp).padding(horizontal = 6.dp)) {
                        val w = size.width / 2
                        listOf(m.income to Green, m.spent to Red).forEachIndexed { i, (v, c) ->
                            val h = (v / peak * size.height).toFloat()
                            drawRect(c, Offset(w * i + 1, size.height - h), Size(w - 2, h))
                        }
                    }
                    Text(m.month.format(monthName), color = Muted, fontSize = 11.sp)
                }
            }
        }
        Text("Income ${money(pick.income)}", color = Green, fontWeight = FontWeight.Bold)
        Text("Spent ${money(pick.spent)}", color = Red, fontWeight = FontWeight.Bold)
        Text("Saved to Unaitas ${money(pick.saved)}", color = DarkGreen, fontWeight = FontWeight.Bold)
        HorizontalDivider(color = Border)
        Title("Where it went · tap a category")
        if (slices.isEmpty()) Text("No outgoing messages recognised for this month.", color = Muted, fontSize = 13.sp)
        slices.forEach { slice ->
            val key = slice.kind.name
            Column(Modifier.fillMaxWidth().clickable { open = if (open == key) "" else key }.animateContentSize().heightIn(min = 48.dp).padding(vertical = 4.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(key.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }, fontSize = 13.sp)
                    Text(money(slice.total), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(progress = { (slice.total / slices.first().total).toFloat() }, modifier = Modifier.fillMaxWidth())
                if (open == key) slice.top.forEach { (who, total) ->
                    Text("$who · ${money(total)}", color = Muted, fontSize = 12.sp)
                }
            }
        }
    }
}
