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
import java.time.format.DateTimeFormatter
import java.util.Locale

data class UiState(
    val deposits: List<Deposit> = emptyList(),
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

private val Green = Color(0xFF078A36)
private val DarkGreen = Color(0xFF04682A)
private val PaleGreen = Color(0xFFDDF5E2)
private val Yellow = Color(0xFFFFD21E)
private val Red = Color(0xFFA9232B)
private val Page = Color(0xFFF7F9F8)
private val Muted = Color(0xFF66706A)

fun ksh(amount: Double): String = "KSh " + NumberFormat.getNumberInstance(Locale("en", "KE"))
    .apply { maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2 }.format(amount)

private enum class Tab(val label: String, val icon: String) {
    HOME("Home", "🏠"), REPORTS("Reports", "📊"), GOALS("Goals", "🎯"), PROFILE("Profile", "👤")
}

@Composable
fun SmartSaveApp(state: UiState, actions: Actions, today: LocalDate = LocalDate.now(NAIROBI)) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var showAdd by rememberSaveable { mutableStateOf(false) }
    MaterialTheme(colorScheme = lightColorScheme(primary = Green, secondaryContainer = PaleGreen, background = Page, surface = Color.White)) {
        Scaffold(
            containerColor = Page,
            bottomBar = {
                NavigationBar(containerColor = Color.White) {
                    Tab.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it, onClick = { tab = it },
                            icon = { Text(it.icon, fontSize = 20.sp) }, label = { Text(it.label) },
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
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(Brush.linearGradient(listOf(DarkGreen, Color(0xFF12B04A))))
            .statusBarsPadding().padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        PiggyBank(Modifier.size(72.dp).align(Alignment.CenterStart))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("SmartSave", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Unaitas", color = Yellow, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Save • Plan • Grow", color = Color.White, fontStyle = FontStyle.Italic)
        }
        Box(
            Modifier.align(Alignment.CenterEnd).size(48.dp).clip(CircleShape)
                .background(Color.Black.copy(alpha = .2f)).clickable(onClickLabel = "Settings", onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) { Text("⚙", color = Color.White, fontSize = 24.sp) }
    }
}

@Composable
private fun PiggyBank(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val pink = Color(0xFFFFA6B4)
        val deep = Color(0xFFE77F92)
        drawCircle(Yellow, w * .15f, Offset(w * .5f, h * .18f))
        listOf(.24f, .62f).forEach { drawRect(deep, Offset(w * it, h * .76f), Size(w * .14f, h * .18f)) }
        drawOval(pink, Offset(w * .08f, h * .3f), Size(w * .76f, h * .56f))
        drawOval(deep, Offset(w * .62f, h * .26f), Size(w * .14f, h * .2f))
        drawOval(deep, Offset(w * .76f, h * .52f), Size(w * .2f, h * .18f))
        drawCircle(Color(0xFF3A2025), w * .025f, Offset(w * .68f, h * .5f))
        drawRect(Color(0xFF9C4657), Offset(w * .38f, h * .33f), Size(w * .24f, h * .035f))
    }
}

@Composable
private fun Panel(modifier: Modifier = Modifier, color: Color = Color.White, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = color),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
    ) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
}

private val side = Modifier.padding(horizontal = 14.dp)

@Composable
private fun Title(text: String) = Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold)

@Composable
private fun Badge(source: String) {
    val (letter, color) = when (source) {
        JOB1, JOB1_PENDING -> "G" to Green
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
                if (plan.onTrack) "✅ On track! Keep saving." else "⏳ ${ksh(plan.expected - plan.saved)} behind schedule",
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
                Title("🔔 Recent Deposits")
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
            Text("Essential expenses (${job1Estimate.weeks} income week(s)): ${ksh(job1Estimate.essentials)}")
            Text("Cash reserve: ${ksh(job1Estimate.reserve)}")
            HorizontalDivider()
            Text("Estimated amount available to save", fontWeight = FontWeight.Bold)
            Text(ksh(job1Estimate.available), color = Green, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            if (job1Estimate.pending > 0) Text("PesaPal receipts awaiting Green Spoon/Openfloat match: ${ksh(job1Estimate.pending)}", color = Color(0xFF9A6500))
            Text("This is an estimate, not a transfer to Unaitas.", color = Muted, fontSize = 12.sp)
        }
    }
    item {
        Panel(side, PaleGreen) {
            Title("💡 Savings Recommendation")
            if (plan.remaining == 0.0) Text("Goal reached. Well done!")
            else {
                Text("Save today: ${ksh(plan.daily)}", color = DarkGreen, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("Or ${ksh(plan.weekly)} a week to reach your goal by 31 Dec.")
            }
            Button(add) { Text("I saved — record it") }
        }
    }
    item {
        Column(side, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Title("⭐ Quick Actions")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Quick("💬", if (state.smsAllowed) "Scan SMS" else "Enable SMS", if (state.smsAllowed) actions.scan else actions.enableSms)
                Quick("🧮", "Savings Calculator") { go(Tab.GOALS) }
                Quick("📊", "View Reports") { go(Tab.REPORTS) }
                Quick("🛠", "App Settings") { go(Tab.PROFILE) }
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
    item {
        Panel(side) {
            Title("Last 12 months")
            val months = Insights.months(state.deposits, today)
            val max = months.maxOf { it.mpesa + it.equity }.coerceAtLeast(1.0)
            months.forEach { m ->
                val income = m.mpesa + m.equity
                Text(m.month.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.UK)), fontWeight = FontWeight.SemiBold)
                Text("Income ${ksh(income)}  •  Saved ${ksh(m.saved)}", color = Muted, fontSize = 13.sp)
                LinearProgressIndicator(progress = { (income / max).toFloat() }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
    item { Column(side) { Title("All transactions (${state.deposits.size})") } }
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
            Text("Amounts are editable. Monthly bills are spread across 4.345 weeks for the savings estimate.", color = Muted, fontSize = 13.sp)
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
