package com.smartsave.unaitas

import android.content.Context
import android.provider.Telephony

/** [unread] holds money messages that were not recognised, digits masked, kept in memory only. */
data class ScanResult(val added: Int, val matched: Int, val unread: List<String>)

object SmsImporter {
    private val money = Regex("(KSHS?|KES)", RegexOption.IGNORE_CASE)

    fun scan(context: Context): ScanResult {
        val settings = SettingsStore(context).load()
        val found = mutableListOf<Pair<ParsedCredit, Long>>()
        val activities = mutableListOf<MoneyActivity>()
        val unread = mutableListOf<String>()
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            null, null, "${Telephony.Sms.DATE} DESC",
        )?.use { c ->
            while (c.moveToNext()) {
                val sender = c.getString(0) ?: continue
                if (!SmsParser.isSupportedSender(sender)) continue
                val body = c.getString(1) ?: continue
                val timestamp = c.getLong(2)
                val activity = ActivityParser.parse(sender, body, timestamp)
                activity?.let(activities::add)
                val parsed = SmsParser.parse(sender, body)
                if (parsed == null) {
                    if (activity == null && unread.size < 20 && money.containsMatchIn(body)) unread += "$sender: ${mask(body)}"
                } else if (settings.filters.accepts(parsed.source, body)) {
                    found += parsed to timestamp
                }
            }
        }
        val activityAdded = ActivityStore(context).addAll(activities)
        val depositAdded = DepositStore(context).addAll(found, settings.askFirst)
        return ScanResult(depositAdded + activityAdded, found.size + activities.size, unread)
    }

    fun mask(body: String) = body.replace(Regex("[0-9]"), "#")
}
