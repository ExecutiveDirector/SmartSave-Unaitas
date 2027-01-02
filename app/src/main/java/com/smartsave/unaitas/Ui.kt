@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.smartsave.unaitas

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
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

internal val Green = Color(0xFF087F75)
internal val DarkGreen = Color(0xFF12333B)
internal val PaleGreen = Color(0xFFE6F2F0)
internal val Yellow = Color(0xFFD9A441)
internal val Red = Color(0xFFB45B5B)
private val Page = Color(0xFFF4F6F8)
internal val Muted = Color(0xFF687782)
internal val Border = Color(0xFFE2E8EC)
internal val Mint = Color(0xFF8FD9A8)
private val Blue = Color(0xFF3B74C4)

fun ksh(amount: Double): String = "KSh " + NumberFormat.getNumberInstance(Locale("en", "KE"))
    .apply { maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2 }.format(amount)

private enum class Tab(val label: String, val icon: String) {
    HOME("Dashboard", "⌂"), ADVISOR("Advisor", "✦"), ACTIVITY("Transactions", "≡"), REPORTS("Reports", "▥"), GOALS("Goals", "◎"), PROFILE("Profile", "☺")
}

@Composable
fun SmartSaveApp(state: UiState, actions: Actions, today: LocalDate = LocalDate.now(NAIROBI)) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Green, onPrimary = Color.White, secondary = DarkGreen, secondaryContainer = PaleGreen, background = Page, surface = Color.White, surfaceVariant = Color(0xFFEDF1F4), outline = Border)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val tabs = Tab.entries.filter { it != Tab.PROFILE }
            Scaffold(
                containerColor = Page,
                bottomBar = {
                    if (!wide) NavigationBar(containerColor = DarkGreen) {
                        tabs.forEach {
                            NavigationBarItem(
                                selected = tab == it, onClick = { tab = it },
                                icon = { Text(it.icon, fontSize = 21.sp) },
                                label = { Text(it.label, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("tab_${it.name}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DarkGreen, selectedTextColor = Color.White, indicatorColor = Mint,
                                    unselectedIconColor = Color.White.copy(alpha = .75f), unselectedTextColor = Color.White.copy(alpha = .75f),
                                ),
                            )
                        }
                    }
                },
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
                    if (wide) NavigationRail(containerColor = DarkGreen) {
                        Column(Modifier.verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                            tabs.forEach {
                                NavigationRailItem(
                                    selected = tab == it, onClick = { tab = it },
                                    icon = { Text(it.icon, fontSize = 21.sp) },
                                    label = { Text(it.label, fontSize = 10.sp, maxLines = 1) },
                                    modifier = Modifier.testTag("tab_${it.name}"),
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = DarkGreen, selectedTextColor = Color.White, indicatorColor = Mint,
                                        unselectedIconColor = Color.White.copy(alpha = .75f), unselectedTextColor = Color.White.copy(alpha = .75f),
                                    ),
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        Header { tab = Tab.PROFILE }
                        if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth())
                        // Each tab starts at its own top.
                        val listState = key(tab) { rememberLazyListState() }
                        LazyColumn(
                            Modifier.widthIn(max = 640.dp).fillMaxSize().align(Alignment.CenterHorizontally),
                            state = listState,
                            contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            when (tab) {
                                Tab.HOME -> home(state, actions, today, { tab = it }, { showAdd = true })
                                Tab.ADVISOR -> advisor(state, today)
                                Tab.ACTIVITY -> transactions(state, actions)
                                Tab.REPORTS -> reports(state, today)
                                Tab.GOALS -> goals(state, actions, today) { showAdd = true }
                                Tab.PROFILE -> profile(state, actions)
                            }
                        }
                    }
                }
            }
        }
        if (showAdd) AddDialog({ showAdd = false }) { actions.addSaving(it); showAdd = false }
    }
}

/** Small phones, or large system text. */
@Composable
private fun isCompact() = LocalConfiguration.current.screenWidthDp / LocalDensity.current.fontScale < 340

@Composable
private fun Header(onProfile: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(DarkGreen).statusBarsPadding()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp).clip(CircleShape).background(Green), contentAlignment = Alignment.Center) {
            Text("S", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("SmartSave", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Unaitas", color = Mint, fontSize = 15.sp)
            Text("Plan • Save • Grow", color = Color.White.copy(alpha = .7f), fontSize = 11.sp)
        }
        Surface(
            modifier = Modifier.size(42.dp).clickable(onClickLabel = "Profile", onClick = onProfile),
            shape = CircleShape, color = Color.White.copy(alpha = .12f),
        ) { Box(contentAlignment = Alignment.Center) { Text("☺", color = Color.White, fontSize = 22.sp) } }
    }
}

/** Coin stacks and a sprout, drawn in code so no image files are needed. */
@Composable
private fun Coins(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        listOf(2, 4, 6).forEachIndexed { column, count ->
            repeat(count) { level ->
                drawOval(Yellow, Offset(w * .34f * column, h - h * .09f * (level + 1)), Size(w * .3f, h * .11f))
            }
        }
        val x = w * .83f
        drawLine(Mint, Offset(x, h * .45f), Offset(x, h * .2f), strokeWidth = w * .04f)
        listOf(-1f, 1f).forEach { side ->
            drawPath(Path().apply {
                moveTo(x, h * .28f)
                quadraticBezierTo(x + side * w * .08f, h * .04f, x + side * w * .2f, h * .1f)
                quadraticBezierTo(x + side * w * .15f, h * .28f, x, h * .28f)
                close()
            }, Mint)
        }
    }
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        border = androidx.compose.foundation.BorderStroke(1.dp, Border),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
}

internal val side = Modifier.padding(horizontal = 14.dp)

@Composable
internal fun Title(text: String) = Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = DarkGreen)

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
    val recentPay = Insights.lastTwoWeeks(state.deposits, today)
    val estimate = Insights.job1Estimate(recentPay, state.settings)
    val gap = estimate.essentials + estimate.reserve - estimate.income
    item {
        Card(side.fillMaxWidth(), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = DarkGreen)) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Estimated amount you can save", color = Color.White, fontSize = 14.sp)
                    Text(ksh(estimate.available), color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Green Spoon pay, this week and last", color = Color.White.copy(alpha = .75f), fontSize = 12.sp)
                    Text(
                        when {
                            estimate.income == 0.0 -> "No confirmed pay yet"
                            gap > 0 -> "Short by ${ksh(gap)}"
                            else -> "Budget and reserve covered"
                        },
                        Modifier.clip(RoundedCornerShape(50)).background(PaleGreen).padding(horizontal = 12.dp, vertical = 5.dp),
                        color = if (gap > 0) Red else DarkGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    )
                }
                if (!isCompact()) Coins(Modifier.size(84.dp))
            }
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
        val compact = isCompact()
        FlowRow(side, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = if (compact) 1 else 2) {
            listOf(Triple(JOB1, "Green Spoon", Green), Triple(JOB2, "Equity Bank", Blue)).forEach { (source, title, accent) ->
                val rows = recentPay.filter { it.source == source && it.status == Status.COUNTED }
                Panel(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { go(Tab.ACTIVITY) }) {
                    Text(title, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(ksh(rows.sumOf { it.amount }), color = DarkGreen, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${rows.size} payment(s) in 2 weeks", color = Muted, fontSize = 11.sp)
                }
            }
        }
    }
    item {
        Panel(side) {
            SectionHeader("Two-week overview", "View report") { go(Tab.REPORTS) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isCompact()) Donut(estimate)
                Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Legend("Can save", estimate.available, Green)
                    Legend("Expenses", estimate.essentials, Blue)
                    Legend("Reserve", estimate.reserve, DarkGreen)
                    HorizontalDivider(color = Border)
                    Legend("Income", estimate.income, Color.Transparent)
                }
            }
            Text("Expenses are your budget for ${estimate.weeks} paid week(s), not actual spending.", color = Muted, fontSize = 11.sp)
            if (estimate.pending > 0) Text("Awaiting Green Spoon match: ${ksh(estimate.pending)} (not counted)", color = Color(0xFF9A6500), fontSize = 12.sp)
        }
    }
    item {
        val s = state.settings
        val perMonth = 2 / 4.345
        val budget = listOf(
            "Bike loan" to s.bikeLoanWeekly * 2, "Rent" to s.rentMonthly * perMonth, "Food" to s.foodMonthly * perMonth,
            "Electricity" to s.electricityWeekly * 2, "Airtime" to s.airtimeMonthly * perMonth, "Cash reserve" to s.cashReserveWeekly * 2,
        )
        Panel(side) {
            SectionHeader("Budget per 2 weeks", "Edit") { go(Tab.PROFILE) }
            budget.chunked(if (isCompact()) 2 else 3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { (label, amount) ->
                        Column(Modifier.weight(1f)) {
                            Text(label, color = Muted, fontSize = 12.sp)
                            Text(ksh(kotlin.math.round(amount)), color = DarkGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    item {
        Panel(side) {
            SectionHeader("Recent transactions", "View all") { go(Tab.ACTIVITY) }
            val recent = state.deposits.filter { it.status != Status.IGNORED }.take(3)
            if (recent.isEmpty()) Text(if (state.scanning) "Reading your messages…" else "No deposits detected yet.", color = Muted)
            recent.forEach { DepositRow(it, null); HorizontalDivider(color = Border) }
        }
    }
    item {
        Panel(side.clickable { go(Tab.GOALS) }, PaleGreen) {
            Title("${ksh(state.settings.target)} goal for ${today.year}")
            LinearProgressIndicator(progress = { plan.progress }, modifier = Modifier.fillMaxWidth().height(8.dp))
            Text("${ksh(plan.saved)} saved · ${"%.1f".format(Locale.UK, plan.progress * 100)}%", fontWeight = FontWeight.Bold)
            Text(
                if (plan.remaining == 0.0) "Goal reached." else "Needs ${ksh(plan.weekly)} a week from now.",
                color = Muted, fontSize = 13.sp,
            )
        }
    }
    item {
        Row(side, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(add, Modifier.weight(1f)) { Text("Record saving") }
            OutlinedButton(if (state.smsAllowed) actions.scan else actions.enableSms, Modifier.weight(1f), enabled = !state.scanning) {
                Text(if (state.smsAllowed) "Scan SMS" else "Enable SMS")
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        Title(title)
        TextButton(onClick) { Text("$action →") }
    }
}

@Composable
private fun Legend(label: String, amount: Double, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(color))
        Text(label, Modifier.weight(1f).padding(start = 6.dp), fontSize = 12.sp)
        Text(ksh(kotlin.math.round(amount)), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

/** Shows how income splits. The centre is the share of income that can be saved. */
@Composable
private fun Donut(e: Job1Estimate) {
    val total = maxOf(e.income, e.essentials + e.reserve)
    val rate = if (e.income > 0) kotlin.math.round(e.available / e.income * 100).toInt() else 0
    Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(9.dp)) {
            val ring = Stroke(16.dp.toPx())
            drawArc(Border, 0f, 360f, false, style = ring)
            if (total > 0) {
                var start = -90f
                listOf(e.available to Green, e.essentials to Blue, e.reserve to DarkGreen).forEach { (value, color) ->
                    val sweep = (value / total * 360).toFloat()
                    drawArc(color, start, sweep, false, style = ring)
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$rate%", color = DarkGreen, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("can save", color = Muted, fontSize = 11.sp)
        }
    }
}

private fun LazyListScope.transactions(state: UiState, actions: Actions) {
    item { Column(side) { Title("Income and SACCO savings (${state.deposits.size})") } }
    if (state.deposits.isEmpty()) item { Panel(side) { Text("No deposits detected yet.", color = Muted) } }
    items(state.deposits, key = { it.id }) { Panel(side) { DepositRow(it, actions) } }
    item {
        Panel(side) {
            Title("Recent outgoing activity")
            if (state.activities.isEmpty()) Text("No outgoing transactions recognised yet.", color = Muted)
            state.activities.take(30).forEach { activity ->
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
}

private fun LazyListScope.reports(state: UiState, today: LocalDate) {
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
