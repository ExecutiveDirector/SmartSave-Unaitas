package com.smartsave.unaitas

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

private const val TARGET = 455_000.0

class MainActivity : ComponentActivity() {
    private val smsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasSmsPermission = it
    }
    private lateinit var store: DepositStore
    private var deposits by mutableStateOf(emptyList<Deposit>())
    private var hasSmsPermission by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = DepositStore(this)
        hasSmsPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF087F68), secondary = Color(0xFFFFB547))) {
                Dashboard(
                    deposits = deposits,
                    smsAllowed = hasSmsPermission,
                    onRequestSms = { smsPermission.launch(Manifest.permission.RECEIVE_SMS) },
                    onOpenSettings = {
                        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                    },
                    onConfirm = { store.confirm(it); reload() },
                    onRemove = { store.remove(it); reload() },
                    onRefresh = ::reload
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::store.isInitialized) reload()
        hasSmsPermission = ContextCompat.checkSelfPermission(this, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
    }

    private fun reload() { deposits = store.all() }
}

private fun ksh(amount: Double): String =
    "KSh " + NumberFormat.getNumberInstance(Locale("en", "KE")).format(amount)

private fun label(source: String) =
    if (source == JOB1) "Job 1 · M-Pesa" else "Job 2 · Equity · 5th & 20th"

@Composable
private fun Dashboard(
    deposits: List<Deposit>,
    smsAllowed: Boolean,
    onRequestSms: () -> Unit,
    onOpenSettings: () -> Unit,
    onConfirm: (Deposit) -> Unit,
    onRemove: (Deposit) -> Unit,
    onRefresh: () -> Unit
) {
    val confirmed = deposits.filter { it.confirmed }
    val total = confirmed.sumOf { it.amount }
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
                        Text("This tracks confirmed income alerts, not your SACCO balance.", color = Color.White.copy(alpha = .85f), style = MaterialTheme.typography.bodySmall)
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
                        Text("For privacy, the app stores the source, amount and time—not the message text. It does not import old inbox messages.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    }
                }
            }
            item {
                Text("INCOME STREAMS", style = MaterialTheme.typography.titleMedium)
            }
            items(listOf(JOB1, JOB2)) { job ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(label(job), style = MaterialTheme.typography.titleMedium)
                        Text(ksh(confirmed.filter { it.source == job }.sumOf { it.amount }), style = MaterialTheme.typography.headlineSmall, color = Color(0xFF087F68))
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
                            Text("After SMS access is enabled, new supported M-Pesa and Equity credit alerts will appear here.")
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
                        Text(if (d.confirmed) "Included in confirmed total" else "Needs your confirmation", color = if (d.confirmed) Color(0xFF087F68) else Color(0xFF9A6500), style = MaterialTheme.typography.labelMedium)
                        Row {
                            if (!d.confirmed) TextButton(onClick = { onConfirm(d) }) { Text("Count it") }
                            TextButton(onClick = { onRemove(d) }) { Text("Remove") }
                        }
                    }
                }
            }
            item {
                Text("Savings advice and payment transfers are not active yet. SmartSave never asks for your PIN, OTP or password.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    }
}
