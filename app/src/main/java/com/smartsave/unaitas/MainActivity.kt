package com.smartsave.unaitas

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private const val TARGET = 455_000.0
private const val DAY_MS = 24L * 60L * 60L * 1000L

class MainActivity : ComponentActivity() {
    private val smsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasSmsPermission = it
    }
    private lateinit var store: DepositStore
    private lateinit var budgetStore: ExpenseBudgetStore
    private lateinit var depositPrefs: SharedPreferences
    private val depositListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> runOnUiThread { reload() } }
    private var deposits by mutableStateOf(emptyList<Deposit>())
    private var budget by mutableStateOf(ExpenseBudget())
    private var hasSmsPermission by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = DepositStore(this)
        budgetStore = ExpenseBudgetStore(this)
        budget = budgetStore.load()
        depositPrefs = getSharedPreferences("smartsave_v2", MODE_PRIVATE)
        depositPrefs.registerOnSharedPreferenceChangeListener(depositListener)
        hasSmsPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF087F68), secondary = Color(0xFFFFB547))) {
                Dashboard(
                    deposits = deposits,
                    budget = budget,
                    onBudgetChange = { budget = it; budgetStore.save(it) },
                    smsAllowed = hasSmsPermission,
                    onRequestSms = { smsPermission.launch(Manifest.permission.RECEIVE_SMS) },
                    onOpenSettings = {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                    },
                    onConfirm = { store.confirm(it); reload() },
                    onClassifyGreenSpoon = { store.classifyAsGreenSpoon(it); reload() },
                    onRemove = { store.remove(it); reload() },
                    onRefresh = ::reload
                )
            }
        }
        reload()
    }

    override fun onResume() {
        super.onResume()
        if (::store.isInitialized) reload()
        hasSmsPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        if (::depositPrefs.isInitialized) depositPrefs.unregisterOnSharedPreferenceChangeListener(depositListener)
        super.onDestroy()
    }

    private fun reload() { deposits = store.all() }
}

private fun ksh(amount: Double): String =
    "KSh " + NumberFormat.getNumberInstance(Locale("en", "KE")).format(amount)

private fun label(source: String) = when (source) {
    JOB1 -> "Job 1 · Green Spoon / Pesapal"
    JOB1_LEGACY -> "Older M-Pesa record · Unclassified"
    JOB1_UNMATCHED_PESAPAL -> "PesaPal receipt · Awaiting Green Spoon match"
    JOB2 -> "Job 2 · Equity · 5th & 20th"
    else -> "Other deposit"
}

private fun weekKey(time: Long): Int {
    val c = Calendar.getInstance().apply {
        timeInMillis = time
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    return (c.get(Calendar.YEAR) * 1000) + c.get(Calendar.DAY_OF_YEAR)
}

@Composable
private fun MoneyInput(label: String, value: Double, onValue: (Double) -> Unit, suffix: String) {
    OutlinedTextField(
        value = if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString(),
        onValueChange = { it.toDoubleOrNull()?.takeIf { n -> n >= 0 }?.let(onValue) },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Dashboard(
    deposits: List<Deposit>,
    budget: ExpenseBudget,
    onBudgetChange: (ExpenseBudget) -> Unit,
    smsAllowed: Boolean,
    onRequestSms: () -> Unit,
    onOpenSettings: () -> Unit,
    onConfirm: (Deposit) -> Unit,
    onClassifyGreenSpoon: (Deposit) -> Unit,
    onRemove: (Deposit) -> Unit,
    onRefresh: () -> Unit
) {
    val confirmed = deposits.filter { it.confirmed }
    val job1 = confirmed.filter { it.source == JOB1 }
    val job1Total = job1.sumOf { it.amount }
    val job2Total = confirmed.filter { it.source == JOB2 }.sumOf { it.amount }
    val total = job1Total + job2Total
    val weeks = job1.map { weekKey(it.date) }.distinct().size.coerceAtLeast(if (job1.isEmpty()) 0 else 1)
    val essentials = budget.essentialsPerWeek * weeks
    val reserve = budget.reserveWeekly * weeks
    val recommended = (job1Total - essentials - reserve).coerceAtLeast(0.0)
    val pendingJob1 = deposits.filter { it.source == JOB1 && !it.confirmed }.sumOf { it.amount }
    var showBudget by remember { mutableStateOf(true) }

    Scaffold(containerColor = Color(0xFFF5F8F6)) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 18.dp),
            contentPadding = PaddingValues(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text("SmartSave", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF087F68))
                Text("UNAITAS SAVINGS COMPANION", style = MaterialTheme.typography.labelMedium, color = Color.DarkGray)
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF087F68)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("YOUR ANNUAL TARGET", color = Color.White.copy(alpha = .85f))
                        Text(ksh(TARGET), style = MaterialTheme.typography.headlineMedium, color = Color.White)
                        Text("Confirmed deposits: ${ksh(total)}", color = Color.White)
                        LinearProgressIndicator(
                            progress = { (total / TARGET).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color = Color(0xFFFFC66D),
                            trackColor = Color.White.copy(alpha = .25f)
                        )
                        Text("Income alerts are not the same as money already saved at Unaitas.", color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("GREEN SPOON · JOB 1 SAVINGS ESTIMATE", style = MaterialTheme.typography.titleMedium)
                        Text(ksh(job1Total), style = MaterialTheme.typography.headlineMedium, color = Color(0xFF087F68))
                        Text("Confirmed Green Spoon payments only. Matching Openfloat and M-Pesa references are merged.")
                        if (pendingJob1 > 0) Text("Pending Openfloat alerts (not counted yet): ${ksh(pendingJob1)}", color = Color(0xFF9A6500))
                        Divider()
                        Text("Expense period: ${if (weeks == 0) 0 else weeks} weekly assessment(s)")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Essential expenses")
                            Text(ksh(essentials))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cash reserve")
                            Text(ksh(reserve))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Balance after expenses and reserve")
                            Text(ksh((job1Total - essentials - reserve).coerceAtLeast(0.0)))
                        }
                        Divider()
                        Text("ESTIMATED SAVINGS", style = MaterialTheme.typography.labelLarge)
                        Text(ksh(recommended), style = MaterialTheme.typography.headlineLarge, color = Color(0xFF087F68))
                        Text("Calculated from confirmed Green Spoon income, less your weekly expense budget and cash reserve.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("YOUR EXPENSE BUDGET", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { showBudget = !showBudget }) { Text(if (showBudget) "Hide" else "Edit") }
                        }
                        if (showBudget) {
                            Text("These are starting figures from your previously shared budget. Change any amount here; changes are saved on this phone.")
                            MoneyInput("Bike loan", budget.bikeLoanWeekly, { onBudgetChange(budget.copy(bikeLoanWeekly = it)) }, "/ week")
                            MoneyInput("Rent", budget.rentMonthly, { onBudgetChange(budget.copy(rentMonthly = it)) }, "/ month")
                            MoneyInput("Food", budget.foodMonthly, { onBudgetChange(budget.copy(foodMonthly = it)) }, "/ month")
                            MoneyInput("Electricity", budget.electricityWeekly, { onBudgetChange(budget.copy(electricityWeekly = it)) }, "/ week")
                            MoneyInput("Airtime", budget.airtimeMonthly, { onBudgetChange(budget.copy(airtimeMonthly = it)) }, "/ month")
                            MoneyInput("Cash reserve", budget.reserveWeekly, { onBudgetChange(budget.copy(reserveWeekly = it)) }, "/ week")
                            Text("Weekly essentials: ${ksh(budget.essentialsPerWeek)}", style = MaterialTheme.typography.bodyMedium)
                            Text("Weekly total including reserve: ${ksh(budget.totalOutflowPerWeek)}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SMS DEPOSIT DETECTION", style = MaterialTheme.typography.titleMedium)
                        Text(if (smsAllowed) "SMS access is enabled. New matching alerts can be detected." else "SMS access is off. Enable it to detect new M-Pesa and Equity deposit alerts.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!smsAllowed) Button(onClick = onRequestSms) { Text("Enable SMS") }
                            OutlinedButton(onClick = onOpenSettings) { Text("App settings") }
                        }
                        Text("Only Green Spoon Ltd Openfloat transfers and their matching PesaPal M-Pesa confirmations enter Job 1. Other M-Pesa deposits are excluded. SMS text is not stored.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }
            item { Text("INCOME STREAMS", style = MaterialTheme.typography.titleMedium) }
            items(listOf(JOB1, JOB2)) { job ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label(job), style = MaterialTheme.typography.titleMedium)
                        Text(ksh(if (job == JOB1) job1Total else job2Total), style = MaterialTheme.typography.headlineSmall, color = Color(0xFF087F68))
                        Text(if (job == JOB1) "Review deposits every Monday" else "Review deposits on the 5th and 20th", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("DETECTED DEPOSITS", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onRefresh) { Text("Refresh") }
                }
            }
            if (deposits.isEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("No deposits detected yet", style = MaterialTheme.typography.titleMedium)
                            Text("After SMS access is enabled, new supported Green Spoon/Pesapal and Equity alerts will appear here.")
                        }
                    }
                }
            }
            items(deposits, key = { it.id }) { d ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label(d.source), style = MaterialTheme.typography.titleMedium)
                        Text(ksh(d.amount), style = MaterialTheme.typography.headlineSmall)
                        Text(DateFormat.getDateTimeInstance().format(Date(d.date)), style = MaterialTheme.typography.bodySmall)
                        if (d.reference.isNotBlank()) Text("Reference: ${d.reference}", style = MaterialTheme.typography.bodySmall)
                        Text(if (d.confirmed) "Confirmed and included in income totals" else "Pending M-Pesa confirmation", color = if (d.confirmed) Color(0xFF087F68) else Color(0xFF9A6500), style = MaterialTheme.typography.labelMedium)
                        Row {
                            if (d.source == JOB1_LEGACY || d.source == JOB1_UNMATCHED_PESAPAL) {
                                TextButton(onClick = { onClassifyGreenSpoon(d) }) { Text("Verify Green Spoon") }
                            }
                            if (!d.confirmed && d.source != JOB1) TextButton(onClick = { onConfirm(d) }) { Text("Count it") }
                            TextButton(onClick = { onRemove(d) }) { Text("Remove") }
                        }
                    }
                }
            }
            item {
                Text("Savings recommendations are estimates. The app does not initiate transfers or request your PIN, OTP or password.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    }
}
