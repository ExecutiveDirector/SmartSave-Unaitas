package com.smartsave.unaitas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Instant
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class UiState(
    val deposits: List<Deposit> = emptyList(),
    val activities: List<MoneyActivity> = emptyList(),
    val settings: Settings = Settings(),
    val smsAllowed: Boolean = false,
    val scanning: Boolean = false,
    val unread: List<String> = emptyList(),
)

class Actions(
    val enableSms: () -> Unit = {},
    val scan: () -> Unit = {},
    val rescan: () -> Unit = {},
    val openAppSettings: () -> Unit = {},
    val addSaving: (Double) -> Unit = {},
    val setStatus: (Deposit, Status) -> Unit = { _, _ -> },
    val classifyGreenSpoon: (Deposit) -> Unit = {},
    val saveSettings: (Settings) -> Unit = {},
)

private val Green = Color(0xFF087F75)
private val DarkGreen = Color(0xFF12333B)
private val PaleGreen = Color(0xFFE6F2F0)
private val Yellow = Color(0xFFD9A441)
private val Red = Color(0xFFB45B5B)
private val Page = Color(0xFFF4F6F8)
private val Muted = Color(0xFF687782)
private val Border = Color(0xFFE2E8EC)

fun ksh(amount: Double): String = "KSh " + NumberFormat.getNumberInstance(Locale("en", "KE"))
    .apply { maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2 }.format(amount)

private enum class Tab(val label: String, val icon: String) {
    HOME("Home", "⌂"), REPORTS("Analysis", "▤"), GOALS("Goals", "◎"), PROFILE("Profile", "⚙")
}

@Composable
fun SmartSaveApp(state: UiState, actions: Actions, today: LocalDate = LocalDate.now(NAIROBI)) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Green, onPrimary = Color.White, secondary = DarkGreen, secondaryContainer = PaleGreen, background = Page, surface = Color.White, surfaceVariant = Color(0xFFEDF1F4), outline = Border)) {
        Scaffold(
            containerColor = Page,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it, onClick = { tab = it },
                            icon = { Text(it.icon, fontSize = 21.sp, fontWeight = FontWeight.Medium) }, label = { Text(it.label) },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding()),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Header { tab = Tab.PROFILE } }
                when (tab) {
                    Tab.HOME -> home(state, actions, today, { tab = it }, { showAdd = true })
                    Tab.REPORTS -> reports(state, actions, today)
                    Tab.GOALS -> goals(state, actions, today) { showAdd = true }
                    Tab.PROFILE -> profile(state, actions)
                }
            }
            // Keeps the white status bar icons readable while scrolling.
            Box(Modifier.fillMaxWidth().windowInsetsTopHeight(WindowInsets.statusBars).background(DarkGreen))
            }
        }
        if (showAdd) AddDialog({ showAdd = false }) { actions.addSaving(it); showAdd = false }
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(DarkGreen).statusBarsPadding()
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("SMARTSAVE", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            Text("UNAITAS  •  PERSONAL FINANCE", color = Color(0xFFB8D7D2), fontSize = 11.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.sp)
        }
        Surface(
            modifier = Modifier.size(42.dp).clickable(onClickLabel = "Settings", onClick = onSettings),
            shape = CircleShape, color = Color.White.copy(alpha = .12f),
        ) { Box(contentAlignment = Alignment.Center) { Text("⚙", color = Color.White, fontSize = 20.sp) } }
    }
}
@Composable
private fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        border = androidx.compose.foundation.BorderStroke(1.dp, Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
}

private val side = Modifier.padding(horizontal = 14.dp)

@Composable
private fun Title(text: String) = Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DarkGreen)

@Composable
private fun Badge(source: String) {
    val (letter, color) = when (source) {
        JOB1, JOB1_PENDING, JOB1_BENEFIT -> "G" to Green
        JOB2 -> "E" to Red
        else -> "U" to Color(0xFFB88700)
    }
    Box(Modifier.size(44.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        Text(letter, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
    }
}

private fun name(source: String) = when (source) {
    JOB1_LEGACY -> "Older M-Pesa credit · unverified"
    JOB1 -> "Green Spoon · Pesapal / Openfloat"
    JOB1_PENDING -> "PesaPal receipt · awaiting Green Spoon match"
    JOB1_BENEFIT -> "Green Spoon · Openfloat bill credit"
    JOB2 -> "Equity Deposit"
    else -> "Saved to Unaitas"
}

private val whenFormat = DateTimeFormatter.ofPattern("d MMM yyyy • hh:mm a", Locale.UK)

@Composable
private fun DepositRow(d: Deposit, actions: Actions?) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Badge(d.source)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(name(d.source), fontWeight = FontWeight.SemiBold)
            Text(java.time.Instant.ofEpochMilli(d.date).atZone(NAIROBI).format(whenFormat), color = Muted, fontSize = 13.sp)
        }
        Text(ksh(d.amount), color = if (d.status == Status.COUNTED) DarkGreen else Muted, fontWeight = FontWeight.Bold)
    }
    if (actions != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        if (d.source == JOB1_LEGACY) TextButton({ actions.classifyGreenSpoon(d) }) { Text("Verify Green Spoon") }
        if (d.source != JOB1_PENDING && d.status != Status.COUNTED) TextButton({ actions.setStatus(d, Status.COUNTED) }) { Text("Count it") }
        if (d.source == JOB1_PENDING) Text("Waiting for matching Green Spoon Openfloat notice", color = Muted, fontSize = 12.sp)
        if (d.status != Status.IGNORED) TextButton({ actions.setStatus(d, Status.IGNORED) }) { Text("Don't count") }
    }
}

@Composable
private fun EstimateLine(label: String, amount: Double, emphasis: Boolean = false) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = if (emphasis) DarkGreen else Muted, fontWeight = if (emphasis) FontWeight.SemiBold else FontWeight.Normal, fontSize = 13.sp)
        Text(ksh(amount), color = DarkGreen, fontWeight = if (emphasis) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp)
    }
}

private fun LazyListScope.home(
    state: UiState, actions: Actions, today: LocalDate, go: (Tab) -> Unit, add: () -> Unit,
) {
    val plan = Insights.plan(state.deposits, state.settings.target, today)
    val job1Estimate = Insights.job1Estimate(state.deposits, state.settings)
    item {
        Panel(side, Green) {
            Text("Total Savings ${today.year}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text(ksh(plan.saved), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.ExtraBold)
            LinearProgressIndicator(
                progress = { plan.progress }, modifier = Modifier.fillMaxWidth().height(8.dp),
                color = Yellow, trackColor = Color.White.copy(alpha = .3f),
            )
            Text("of ${ksh(state.settings.target)} goal", color = Color.White)
            Text(
                if (plan.onTrack) "On track — keep building your savings." else "${ksh(plan.expected - plan.saved)} behind schedule",
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(PaleGreen).padding(8.dp),
                color = DarkGreen, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
            )
        }
    }
    if (!state.smsAllowed) item {
        Panel(side, Color(0xFFFFF3D1)) {
            Title("Import your past transactions")
            Text("Allow SMS access to find earlier M-Pesa and Equity messages. Message text is never saved or sent anywhere.")
            Button(actions.enableSms) { Text("Enable SMS") }
            TextButton(actions.openAppSettings) { Text("Blocked? Open app settings") }
        }
    }
    item {
        var period by rememberSaveable { mutableStateOf(Period.YEAR) }
        Column(side, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Period.entries.forEach { FilterChip(period == it, { period = it }, { Text(it.label) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(JOB1 to "Green Spoon", JOB2 to "Equity").forEach { (source, title) ->
                    Panel(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Badge(source)
                            Column(Modifier.padding(start = 8.dp)) { Text(title, fontWeight = FontWeight.Bold); Text("Income", color = Muted) }
                        }
                        Text(ksh(Insights.total(state.deposits, source, period, today)), color = DarkGreen, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
    item {
        Panel(side) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Title("Recent transactions")
                TextButton({ go(Tab.REPORTS) }) { Text("View All →") }
            }
            val recent = state.deposits.filter { it.status != Status.IGNORED }.take(3)
            if (recent.isEmpty()) Text(if (state.scanning) "Reading your messages…" else "No deposits detected yet.", color = Muted)
            recent.forEach { DepositRow(it, null); HorizontalDivider() }
        }
    }
    item {
        Panel(side) {
            Title("Green Spoon · Estimated savings")
            Text("Confirmed Green Spoon Openfloat payments", color = Muted, fontSize = 13.sp)
            Text(ksh(job1Estimate.income), color = DarkGreen, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text("Based on ${job1Estimate.weeks} distinct income week(s)", color = Muted, fontSize = 12.sp)
            HorizontalDivider(color = Border)
            EstimateLine("Bike loan", state.settings.bikeLoanWeekly * job1Estimate.weeks)
            EstimateLine("Rent allocation", state.settings.rentMonthly / 4.345 * job1Estimate.weeks)
            EstimateLine("Food allocation", state.settings.foodMonthly / 4.345 * job1Estimate.weeks)
            EstimateLine("Electricity", state.settings.electricityWeekly * job1Estimate.weeks)
            EstimateLine("Airtime allocation", state.settings.airtimeMonthly / 4.345 * job1Estimate.weeks)
            EstimateLine("Essential expenses", job1Estimate.essentials, true)
            EstimateLine("Cash reserve", job1Estimate.reserve)
            HorizontalDivider()
            Text("Estimated amount available to save", fontWeight = FontWeight.Bold)
            Text(ksh(job1Estimate.available), color = Green, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            if (job1Estimate.pending > 0) Text("PesaPal receipts awaiting Green Spoon/Openfloat match: ${ksh(job1Estimate.pending)}", color = Color(0xFF9A6500))
            Text("Planning estimate only. No money is moved to Unaitas.", color = Muted, fontSize = 12.sp)
        }
    }
    item {
        Panel(side, PaleGreen) {
            Title("Savings recommendation")
            if (plan.remaining == 0.0) Text("Goal reached. Well done!")
            else {
                Text("Save today: ${ksh(plan.daily)}", color = DarkGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Set aside ${ksh(plan.weekly)} per week to reach your annual goal.")
            }
            Button(add) { Text("I saved — record it") }
        }
    }
    item {
        Column(side, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title("Quick actions")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Quick("SMS", if (state.smsAllowed) "Scan SMS" else "Enable SMS", if (state.smsAllowed) actions.scan else actions.enableSms)
                Quick("CALC", "Savings Calculator") { go(Tab.GOALS) }
                Quick("DATA", "View Reports") { go(Tab.REPORTS) }
                Quick("SET", "App Settings") { go(Tab.PROFILE) }
            }
        }
    }
}

@Composable
private fun RowScope.Quick(icon: String, label: String, onClick: () -> Unit) {
    Card(
        onClick, Modifier.weight(1f).height(96.dp), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) {
        Column(Modifier.fillMaxSize().padding(4.dp), Arrangement.Center, Alignment.CenterHorizontally) {
            Text(icon, fontSize = 26.sp)
            Text(label, fontSize = 12.sp, lineHeight = 14.sp, textAlign = TextAlign.Center)
        }
    }
}

private fun LazyListScope.reports(state: UiState, actions: Actions, today: LocalDate) {
    val counted = state.deposits.filter { it.status == Status.COUNTED }
    val green = counted.filter { it.source == JOB1 }.sumOf { it.amount }
    val equity = counted.filter { it.source == JOB2 }.sumOf { it.amount }
    val benefits = counted.filter { it.source == JOB1_BENEFIT }.sumOf { it.amount }
    val outgoing = state.activities
    val monthStart = today.withDayOfMonth(1)
    val monthOut = outgoing.filter { Instant.ofEpochMilli(it.date).atZone(NAIROBI).toLocalDate() >= monthStart }
    val weekOut = outgoing.filter { Instant.ofEpochMilli(it.date).atZone(NAIROBI).toLocalDate() >= today.minusDays(6) }
    val totalOut = monthOut.sumOf { it.amount }
    val monthIn = counted.filter { (it.source == JOB1 || it.source == JOB2) && it.day() >= monthStart }.sumOf { it.amount }
    val kinds = monthOut.groupBy { it.kind }.mapValues { (_, rows) -> rows.sumOf { it.amount } }
    val recipients = monthOut.filter { it.kind == FlowKind.TRANSFER && it.recipient.isNotBlank() }
        .groupBy { it.recipient }.map { (who, rows) -> who to rows }.sortedByDescending { it.second.sumOf { row -> row.amount } }
    val recurring = outgoing.filter { Instant.ofEpochMilli(it.date).atZone(NAIROBI).toLocalDate() >= today.minusDays(89) }
        .filter { it.recipient.isNotBlank() }.groupBy { it.recipient }.filterValues { it.size >= 2 }
    item {
        Panel(side) {
            Title("Money analysis")
            Text("Cash income, cash expenses, transfers and employer benefits are kept separate.", color = Muted, fontSize = 12.sp)
            Title("Money in · cash received")
            EstimateLine("Green Spoon / Pesapal / Openfloat", green, true)
            EstimateLine("Equity", equity, true)
            EstimateLine("Total recorded cash income", green + equity, true)
            HorizontalDivider(color = Border)
            Title("Money out · this month")
            EstimateLine("Total recorded outflow", totalOut, true)
            EstimateLine("Purchases", kinds[FlowKind.PURCHASE] ?: 0.0)
            EstimateLine("Bills", kinds[FlowKind.BILL] ?: 0.0)
            EstimateLine("Airtime", kinds[FlowKind.AIRTIME] ?: 0.0)
            EstimateLine("Transfers", kinds[FlowKind.TRANSFER] ?: 0.0)
            EstimateLine("Withdrawals", kinds[FlowKind.WITHDRAWAL] ?: 0.0)
            EstimateLine("Equity debits", kinds[FlowKind.BANK_DEBIT] ?: 0.0)
            HorizontalDivider(color = Border)
            Title("Employer-paid benefits · not cash")
            EstimateLine("Openfloat bills and airtime", benefits)
            Text("Green Spoon paid these directly. They are not cash income or personal cash spending.", color = Muted, fontSize = 12.sp)
        }
    }
    item {
        Panel(side) {
            Title("Weekly activity")
            EstimateLine("Outflow in last 7 days", weekOut.sumOf { it.amount }, true)
            EstimateLine("Transactions", weekOut.size.toDouble())
            Title("Monthly comparison · last 6 months")
            val months = (5 downTo 0).map { back ->
                val month = YearMonth.from(today).minusMonths(back.toLong())
                val sum = outgoing.filter { YearMonth.from(Instant.ofEpochMilli(it.date).atZone(NAIROBI).toLocalDate()) == month }.sumOf { it.amount }
                month to sum
            }
            val max = months.maxOfOrNull { it.second }?.coerceAtLeast(1.0) ?: 1.0
            months.forEach { pair ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(pair.first.format(DateTimeFormatter.ofPattern("MMM", Locale.UK)), Modifier.width(42.dp), color = Muted, fontSize = 12.sp)
                    LinearProgressIndicator(progress = { (pair.second / max).toFloat() }, modifier = Modifier.weight(1f))
                    Text(ksh(pair.second), Modifier.width(92.dp), textAlign = TextAlign.End, fontSize = 12.sp)
                }
            }
            Text("Comparison uses recognised outgoing SMS only; missing messages make totals incomplete.", color = Muted, fontSize = 11.sp)
        }
    }
    item {
        Panel(side) {
            Title("Money sent to others")
            if (recipients.isEmpty()) Text("No person-to-person transfers recognised this month.", color = Muted)
            recipients.forEach { pair ->
                Text(pair.first, fontWeight = FontWeight.SemiBold)
                EstimateLine(pair.second.size.toString() + " transfer(s)", pair.second.sumOf { it.amount }, true)
            }
        }
    }
    item {
        Panel(side) {
            Title("Recurring recipients and merchants")
            if (recurring.isEmpty()) Text("No repeated recipient or merchant detected in the last 90 days yet.", color = Muted)
            recurring.toList().sortedByDescending { pair -> pair.second.sumOf { it.amount } }.take(8).forEach { pair ->
                EstimateLine(pair.first + " · " + pair.second.size + " times", pair.second.sumOf { it.amount })
            }
            Text("Repeated names are clues, not proof of a subscription.", color = Muted, fontSize = 11.sp)
        }
    }
    item {
        Panel(side) {
            Title("Warnings · where money may be leaking")
            when {
                totalOut == 0.0 -> Text("No outgoing transactions recognised yet. Scan SMS and review unrecognised messages before relying on these totals.", color = Muted)
                monthIn == 0.0 -> Text("No cash income recognised this month. Check that income messages have been imported before drawing conclusions.", color = Muted)
                totalOut > monthIn -> Text("Recorded outflows exceed recorded cash income by " + ksh(totalOut - monthIn) + ". Check missing income, transfers between your own accounts or duplicate notices before treating this as overspending.", color = Red)
                else -> Text("Recorded outflows use " + (totalOut / monthIn * 100).toInt() + "% of recorded cash income. Review the largest categories and frequent recipients first.", color = DarkGreen)
            }
            recipients.firstOrNull()?.let { pair ->
                Text("Largest transfer recipient: " + pair.first + " · " + ksh(pair.second.sumOf { it.amount }) + " across " + pair.second.size + " transfers. Include essential support in your budget; otherwise consider a weekly limit.", color = Muted, fontSize = 12.sp)
            }
        }
    }
    item {
        Panel(side) {
            Title("Planned budget · not actual spending")
            val monthly = state.settings.bikeLoanWeekly * 4.345 + state.settings.electricityWeekly * 4.345 +
                state.settings.rentMonthly + state.settings.foodMonthly + state.settings.airtimeMonthly
            EstimateLine("Bike loan", state.settings.bikeLoanWeekly * 4.345)
            EstimateLine("Rent", state.settings.rentMonthly)
            EstimateLine("Food", state.settings.foodMonthly)
            EstimateLine("Electricity", state.settings.electricityWeekly * 4.345)
            EstimateLine("Personal airtime", state.settings.airtimeMonthly)
            EstimateLine("Planned monthly expenses", monthly, true)
        }
    }
    item {
        Panel(side) {
            Title("Recent outgoing activity")
            outgoing.take(30).forEach { activity ->
                Text(activity.kind.name.replace("_", " "), fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(activity.recipient.ifBlank { activity.source }, Modifier.weight(1f), color = Muted, fontSize = 12.sp)
                    Text(ksh(activity.amount), fontWeight = FontWeight.Bold)
                }
                Text(Instant.ofEpochMilli(activity.date).atZone(NAIROBI).format(whenFormat), color = Muted, fontSize = 11.sp)
                HorizontalDivider(color = Border)
            }
        }
    }
    item { Column(side) { Title("Income and SACCO savings records") } }
    items(state.deposits, key = { it.id }) { Panel(side) { DepositRow(it, actions) } }
}

private fun LazyListScope.goals(state: UiState, actions: Actions, today: LocalDate, add: () -> Unit) {
    item {
        var target by rememberSaveable { mutableStateOf(state.settings.target.toLong().toString()) }
        val value = target.toDoubleOrNull()?.takeIf { it > 0 }
        val plan = Insights.plan(state.deposits, value ?: state.settings.target, today)
        Panel(side) {
            Title("Savings calculator")
            NumberField(target, "Goal for ${today.year} (KSh)") { target = it }
            Text("Saved: ${ksh(plan.saved)}")
            Text("Remaining: ${ksh(plan.remaining)}")
            Text("Per day: ${ksh(plan.daily)}", fontWeight = FontWeight.Bold)
            Text("Per week: ${ksh(plan.weekly)}", fontWeight = FontWeight.Bold)
            Button({ actions.saveSettings(state.settings.copy(target = value!!)) }, enabled = value != null) { Text("Save goal") }
            OutlinedButton(add) { Text("Record money saved") }
        }
    }
}

private fun LazyListScope.profile(state: UiState, actions: Actions) {
    item {
        var s by remember(state.settings) { mutableStateOf(state.settings) }
        Panel(side) {
            Title("Profile")
            OutlinedTextField(s.name, { s = s.copy(name = it) }, Modifier.fillMaxWidth(), label = { Text("Your name") }, singleLine = true)
            Title("Income separation")
            Text("Job 1 is restricted to Green Spoon Ltd transfers via Openfloat. Matching PesaPal M-Pesa receipts are joined by their M-Pesa reference; unrelated M-Pesa deposits are excluded.", color = Muted, fontSize = 13.sp)
            OutlinedTextField(s.equityFilter, { s = s.copy(equityFilter = it) }, Modifier.fillMaxWidth(), label = { Text("Equity employer filter") }, singleLine = true)
            Title("Expense budget")
            Text("Edit these amounts to keep your savings recommendation realistic. Monthly costs are prorated across weeks with confirmed income.", color = Muted, fontSize = 13.sp)
            NumberField(s.bikeLoanWeekly.toLong().toString(), "Bike loan per week (KSh)") { s = s.copy(bikeLoanWeekly = it.toDoubleOrNull() ?: 0.0) }
            NumberField(s.rentMonthly.toLong().toString(), "Rent per month (KSh)") { s = s.copy(rentMonthly = it.toDoubleOrNull() ?: 0.0) }
            NumberField(s.foodMonthly.toLong().toString(), "Food per month (KSh)") { s = s.copy(foodMonthly = it.toDoubleOrNull() ?: 0.0) }
            NumberField(s.electricityWeekly.toLong().toString(), "Electricity per week (KSh)") { s = s.copy(electricityWeekly = it.toDoubleOrNull() ?: 0.0) }
            NumberField(s.airtimeMonthly.toLong().toString(), "Airtime per month (KSh)") { s = s.copy(airtimeMonthly = it.toDoubleOrNull() ?: 0.0) }
            NumberField(s.cashReserveWeekly.toLong().toString(), "Cash reserve per week (KSh)") { s = s.copy(cashReserveWeekly = it.toDoubleOrNull() ?: 0.0) }
            Toggle("Ask before counting new deposits", s.askFirst) { s = s.copy(askFirst = it) }
            Toggle("Remind me Mondays, 5th and 20th", s.reminders) { s = s.copy(reminders = it) }
            Button({ actions.saveSettings(s) }) { Text("Save settings") }
        }
    }
    item {
        Panel(side) {
            Title("SMS")
            Text(if (state.smsAllowed) "SMS access is on." else "SMS access is off.")
            if (state.smsAllowed) {
                Button(actions.rescan, enabled = !state.scanning) { Text("Rescan all messages") }
                Text("Use after changing filters. Save settings first.", color = Muted, fontSize = 13.sp)
            } else Button(actions.enableSms) { Text("Enable SMS") }
            TextButton(actions.openAppSettings) { Text("Android app settings") }
        }
    }
    if (state.unread.isNotEmpty()) item {
        Panel(side) {
            Title("Messages not counted (${state.unread.size})")
            Text("Payments are normal here. If a real deposit is listed, copy it and remove names before sharing it.", color = Muted, fontSize = 13.sp)
            SelectionContainer { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { state.unread.forEach { Text(it, fontSize = 12.sp) } } }
        }
    }
    item { Text("SmartSave moves no money and never asks for your PIN, OTP or password.", side, color = Muted, fontSize = 12.sp) }
}

@Composable
private fun Toggle(label: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, change)
    }
}

@Composable
private fun NumberField(value: String, label: String, change: (String) -> Unit) {
    OutlinedTextField(
        value, { new -> change(new.filter { it.isDigit() }.take(9)) }, Modifier.fillMaxWidth(),
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}

@Composable
private fun AddDialog(dismiss: () -> Unit, add: (Double) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val value = text.toDoubleOrNull()?.takeIf { it > 0 }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Record money saved") },
        text = {
            Column {
                Text("Only for savings the app did not detect from SMS.")
                NumberField(text, "Amount (KSh)") { text = it }
            }
        },
        confirmButton = { TextButton({ add(value!!) }, enabled = value != null) { Text("Add") } },
        dismissButton = { TextButton(dismiss) { Text("Cancel") } },
    )
}
