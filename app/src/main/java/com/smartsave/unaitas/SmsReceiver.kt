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
        val activities = mutableListOf<MoneyActivity>()
        val found = parts.groupBy { it.originatingAddress.orEmpty() }.mapNotNull { (sender, messages) ->
            val body = messages.joinToString("") { it.messageBody.orEmpty() }
            ActivityParser.parse(sender, body, messages.first().timestampMillis)?.let(activities::add)
            SmsParser.parse(sender, body)
                ?.takeIf { settings.filters.accepts(it.source, body) }
                ?.let { it to messages.first().timestampMillis }
        }
        ActivityStore(context).addAll(activities)
        DepositStore(context).addAll(found, settings.askFirst)
    }
}
