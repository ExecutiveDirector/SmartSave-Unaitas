package com.smartsave.unaitas

import android.content.Context

enum class FlowKind { TRANSFER, PURCHASE, BILL, AIRTIME, WITHDRAWAL, BANK_DEBIT, ZIIDI_DEPOSIT, ZIIDI_WITHDRAWAL }

val FlowKind.isZiidi get() = this == FlowKind.ZIIDI_DEPOSIT || this == FlowKind.ZIIDI_WITHDRAWAL

data class MoneyActivity(
    val id: String, val amount: Double, val date: Long, val kind: FlowKind,
    val recipient: String = "", val source: String = "MPESA"
)

object ActivityParser {
    private const val AMOUNT = "(?:KSHS?|KES)[ .]*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    private val sent = Regex("$AMOUNT\\s+sent\\s+to\\s+([^.,\\n]+)", RegexOption.IGNORE_CASE)
    private val paid = Regex("$AMOUNT\\s+paid\\s+to\\s+([^.,\\n]+)", RegexOption.IGNORE_CASE)
    private val withdrawn = Regex("$AMOUNT\\s+withdrawn(?:\\s+from)?\\s+([^.,\\n]+)?", RegexOption.IGNORE_CASE)
    private val debit = Regex("$AMOUNT\\s+debited(?:\\s+from)?(?:\\s+your)?(?:\\s+account)?(?:\\s+to\\s+([^.,\\n]+))?", RegexOption.IGNORE_CASE)
    private val airtime = Regex("(?:bought|purchase[d]?)\\s+$AMOUNT\\s+(?:of\\s+)?airtime", RegexOption.IGNORE_CASE)
    private val failed = Regex("\\b(failed|declined|unsuccessful|reversed|reversal)\\b", RegexOption.IGNORE_CASE)
    private val ref = Regex("^\\s*([A-Z0-9]{10})\\b")

    fun parse(sender: String, body: String, timestamp: Long = 0L): MoneyActivity? {
        if (failed.containsMatchIn(body)) return null
        val from = sender.trim().uppercase()
        if (body.contains("ziidi", true) && (from == "MPESA" || from == "ZIIDI")) return ziidi(body, timestamp)
        if (from !in setOf("MPESA", "EQUITYBANK", "EQUITY BANK", "EQUITY")) return null
        val match: MatchResult
        val kind: FlowKind
        var recipient = ""
        when {
            from == "MPESA" && airtime.containsMatchIn(body) -> {
                match = airtime.find(body) ?: return null
                kind = FlowKind.AIRTIME
            }
            from == "MPESA" && sent.containsMatchIn(body) -> {
                match = sent.find(body) ?: return null
                kind = FlowKind.TRANSFER
                recipient = match.groupValues[2].trim()
            }
            from == "MPESA" && paid.containsMatchIn(body) -> {
                match = paid.find(body) ?: return null
                recipient = match.groupValues[2].trim()
                kind = if (listOf("paybill", "bill", "utility", "water", "electricity").any { recipient.contains(it, true) }) FlowKind.BILL else FlowKind.PURCHASE
            }
            from == "MPESA" && withdrawn.containsMatchIn(body) -> {
                match = withdrawn.find(body) ?: return null
                recipient = match.groupValues.getOrNull(2).orEmpty().trim()
                kind = FlowKind.WITHDRAWAL
            }
            from != "MPESA" && debit.containsMatchIn(body) -> {
                match = debit.find(body) ?: return null
                recipient = match.groupValues.getOrNull(2).orEmpty().trim()
                kind = FlowKind.BANK_DEBIT
            }
            else -> return null
        }
        val value = match.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (value <= 0) return null
        val transactionRef = ref.find(body)?.groupValues?.get(1)
        val key = transactionRef ?: body.trim().hashCode().toString()
        recipient = recipient.substringBefore(" on ").substringBefore(" at ").substringBefore(" New M-PESA").trim()
        return MoneyActivity("$from-$key", value, timestamp, kind, recipient.take(90), from)
    }

    private val anyAmount = Regex(AMOUNT, RegexOption.IGNORE_CASE)
    private val fromZiidi = Regex("withdr[a-z]*|redeem|redemption|from\\s+(?:your\\s+)?ziidi", RegexOption.IGNORE_CASE)
    private val toZiidi = Regex("(?:to|into|in)\\s+(?:your\\s+)?ziidi|invested|deposited", RegexOption.IGNORE_CASE)

    // A transaction reference is required, so adverts that mention Ziidi are not counted.
    private fun ziidi(body: String, timestamp: Long): MoneyActivity? {
        val code = ref.find(body)?.groupValues?.get(1) ?: return null
        val value = anyAmount.find(body)?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        val kind = when {
            fromZiidi.containsMatchIn(body) -> FlowKind.ZIIDI_WITHDRAWAL
            toZiidi.containsMatchIn(body) -> FlowKind.ZIIDI_DEPOSIT
            else -> return null
        }
        return if (value > 0) MoneyActivity("MPESA-$code", value, timestamp, kind, "Ziidi") else null
    }
}

private val phone = Regex("\\s+(?:\\+?254|0)[0-9*]{8,}\\b")
private val spaces = Regex("\\s+")

/** Drops phone and account numbers from a payee name and marks paybills as bills. */
fun tidy(a: MoneyActivity): MoneyActivity {
    val paybill = a.recipient.contains(" for account", ignoreCase = true)
    val name = a.recipient.split(Regex("(?i)\\s+for account"))[0].replace(phone, "").replace(spaces, " ").trim()
    val kind = if (paybill && (a.kind == FlowKind.TRANSFER || a.kind == FlowKind.PURCHASE)) FlowKind.BILL else a.kind
    if (name.startsWith("ziidi", ignoreCase = true) && !kind.isZiidi) return a.copy(recipient = "Ziidi", kind = FlowKind.ZIIDI_DEPOSIT)
    return a.copy(recipient = name, kind = kind)
}

class ActivityStore(context: Context) {
    private val prefs = context.getSharedPreferences("smartsave_activity_v1", Context.MODE_PRIVATE)
    fun all(): List<MoneyActivity> = prefs.all.mapNotNull { (id, raw) ->
        val p = (raw as? String)?.split("|") ?: return@mapNotNull null
        if (p.size != 5) return@mapNotNull null
        MoneyActivity(id, p[0].toDoubleOrNull() ?: return@mapNotNull null,
            p[1].toLongOrNull() ?: return@mapNotNull null,
            runCatching { FlowKind.valueOf(p[2]) }.getOrNull() ?: return@mapNotNull null, p[3], p[4])
    }.map(::tidy).sortedByDescending { it.date }
    fun addAll(found: List<MoneyActivity>): Int {
        val edit = prefs.edit()
        var added = 0
        found.forEach { a ->
            if (!prefs.contains(a.id)) {
                edit.putString(a.id, "${a.amount}|${a.date}|${a.kind.name}|${a.recipient.replace("|", " ")}|${a.source}")
                added++
            }
        }
        edit.apply()
        return added
    }
}
