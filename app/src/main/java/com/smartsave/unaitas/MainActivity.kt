package com.smartsave.unaitas

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings as AndroidSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private lateinit var store: DepositStore
    private lateinit var settingsStore: SettingsStore
    private var state by mutableStateOf(UiState())

    private val smsPermission = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        refreshPermission()
        if (state.smsAllowed) scan(announce = true)
        else Toast.makeText(this, "SMS access is off. Allow it in app settings.", Toast.LENGTH_LONG).show()
    }
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = DepositStore(this)
        settingsStore = SettingsStore(this)
        state = UiState(deposits = store.all(), activities = ActivityStore(this).all(), settings = settingsStore.load())
        val actions = Actions(
            enableSms = { smsPermission.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.RECEIVE_SMS)) },
            scan = { scan(announce = true) },
            rescan = { store.clearImported(); reload(); scan(announce = true) },
            openAppSettings = {
                startActivity(Intent(AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            },
            addSaving = { store.addManualSaving(it, System.currentTimeMillis()); reload() },
            setStatus = { d, s -> store.setStatus(d, s); reload() },
            classifyGreenSpoon = { d -> store.classifyAsGreenSpoon(d); reload() },
            saveSettings = ::saveSettings,
        )
        setContent { SmartSaveApp(state, actions) }
    }

    override fun onResume() {
        super.onResume()
        refreshPermission()
        reload()
        if (state.smsAllowed) scan(announce = false)
    }

    private fun refreshPermission() {
        val allowed = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        state = state.copy(smsAllowed = allowed)
    }

    private fun reload() { state = state.copy(deposits = store.all(), activities = ActivityStore(this).all()) }

    private fun saveSettings(s: Settings) {
        settingsStore.save(s)
        state = state.copy(settings = s)
        ReminderWorker.set(this, s.reminders)
        if (s.reminders && Build.VERSION.SDK_INT >= 33) notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun scan(announce: Boolean) {
        if (state.scanning) return
        state = state.copy(scanning = true)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { SmsImporter.scan(applicationContext) } }
            state = state.copy(scanning = false, unread = result.getOrNull()?.unread ?: state.unread)
            reload()
            if (announce) {
                val text = result.fold(
                    { "Found ${it.matched} transactions, ${it.added} new" },
                    { "Could not read SMS. Check app permissions." },
                )
                Toast.makeText(this@MainActivity, text, Toast.LENGTH_LONG).show()
            }
        }
    }
}
