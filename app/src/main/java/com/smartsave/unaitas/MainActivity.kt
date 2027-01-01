package com.smartsave.unaitas

import android.Manifest
import android.os.Bundle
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
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

private const val TARGET = 455_000.0

class MainActivity : ComponentActivity() {
    private val smsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private lateinit var store: DepositStore
    private var deposits by mutableStateOf(emptyList<Deposit>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = DepositStore(this)
        if (savedInstanceState == null) smsPermission.launch(Manifest.permission.RECEIVE_SMS)
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(primary = Color(0xFF167D68))) {
                Dashboard(
                    deposits,
                    onConfirm = { store.confirm(it); reload() },
                    onRemove = { store.remove(it); reload() },
                    onRefresh = ::reload
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        reload()
    }

    private fun reload() {
        deposits = store.all()
    }
}

private fun ksh(amount: Double): String =
    "KSh " + NumberFormat.getNumberInstance(Locale("en", "KE")).format(amount)

private fun label(source: String) =
    if (source == JOB1) "Job 1 · M-Pesa" else "Job 2 · Equity · 5th & 20th"

@Composable
private fun Dashboard(
    deposits: List<Deposit>,
    onConfirm: (Deposit) -> Unit,
    onRemove: (Deposit) -> Unit,
    onRefresh: () -> Unit
) {
    val confirmed = deposits.filter { it.confirmed }
    val total = confirmed.sumOf { it.amount }
    Scaffold { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp),
            contentPadding = PaddingValues(vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Text("SmartSave Unaitas", style = MaterialTheme.typography.headlineMedium) }
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Target ${ksh(TARGET)}")
                        Text(ksh(total), style = MaterialTheme.typography.headlineLarge)
                        LinearProgressIndicator(
                            progress = { (total / TARGET).toFloat().coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text("Confirmed income alerts. This is not your SACCO balance.")
                    }
                }
            }
            items(listOf(JOB1, JOB2)) { job ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(label(job), style = MaterialTheme.typography.titleMedium)
                        Text(
                            ksh(confirmed.filter { it.source == job }.sumOf { it.amount }),
                            style = MaterialTheme.typography.headlineSmall
                        )
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Detected deposits", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = onRefresh) { Text("Refresh") }
                }
            }
            if (deposits.isEmpty()) {
                item { Text("Nothing yet. Allow SMS access; only new M-Pesa and Equity alerts are read.") }
            }
            items(deposits, key = { it.id }) { d ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(label(d.source), style = MaterialTheme.typography.titleMedium)
                        Text(ksh(d.amount), style = MaterialTheme.typography.headlineSmall)
                        Text(DateFormat.getDateTimeInstance().format(Date(d.date)))
                        Row {
                            if (!d.confirmed) TextButton(onClick = { onConfirm(d) }) { Text("Count it") }
                            TextButton(onClick = { onRemove(d) }) { Text("Remove") }
                        }
                    }
                }
            }
            item { Text("No money is moved. Never share PINs, OTPs or passwords.") }
        }
    }
}
