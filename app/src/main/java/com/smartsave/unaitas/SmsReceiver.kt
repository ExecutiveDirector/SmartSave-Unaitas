package com.smartsave.unaitas

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val settings = SettingsStore(context).load()
        // Join the parts of a long SMS before reading it.
        val found = parts.groupBy { it.originatingAddress.orEmpty() }.mapNotNull { (sender, messages) ->
            val body = messages.joinToString("") { it.messageBody.orEmpty() }
            SmsParser.parse(sender, body)
                ?.takeIf { settings.filters.accepts(it.source, body) }
                ?.let { it to messages.first().timestampMillis }
        }
        DepositStore(context).addAll(found, settings.askFirst)
    }
}
