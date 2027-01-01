package com.smartsave.unaitas

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val store = DepositStore(context)
        // Join the parts of a long SMS before reading it.
        parts.groupBy { it.originatingAddress.orEmpty() }.forEach { (sender, messages) ->
            val body = messages.joinToString("") { it.messageBody.orEmpty() }
            SmsParser.parse(sender, body)?.let { store.add(it, messages.first().timestampMillis) }
        }
    }
}
