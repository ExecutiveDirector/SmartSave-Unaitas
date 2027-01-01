package com.smartsave.unaitas

import java.security.MessageDigest

const val JOB1 = "JOB1_MPESA"
const val JOB2 = "JOB2_EQUITY"
const val SAVING = "SAVING_UNAITAS"

/** [key] identifies the transaction, so the live receiver and the inbox scan never count it twice. */
data class ParsedCredit(val source: String, val amount: Double, val key: String = "")

/** Optional employer names. A blank filter accepts every credit from that provider. */
data class Filters(val mpesa: String = "", val equity: String = "") {
    fun accepts(source: String, body: String): Boolean {
        val words = when (source) { JOB1 -> mpesa; JOB2 -> equity; else -> "" }
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        return words.isEmpty() || words.any { body.contains(it, ignoreCase = true) }
    }
}

object SmsParser {
    // Exact sender IDs only, so an ordinary phone number cannot add a deposit.
    private val mpesaSenders = setOf("MPESA")
    private val equitySenders = setOf("EQUITYBANK", "EQUITY BANK", "EQUITY")

    private const val AMOUNT = "(?:KSHS?|KES)[ .]*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val mpesaCredit = rx("you have received\\s+$AMOUNT")
    private val mpesaToUnaitas = rx("$AMOUNT\\s+(?:sent|paid)\\s+to\\s+[^.]{0,40}?UNAITAS")
    private val amountRegex = rx(AMOUNT)
    private val creditWords = rx("\\b(received|credited|deposited)\\b")
    private val debitWords = rx("\\b(debited|withdrawn|sent to|paid to|reversed)\\b")
    private val toUnaitas = rx("\\bto\\s+(?:(?!\\bfrom\\b)[^.]){0,40}?UNAITAS")
    private val failed = rx("\\b(failed|declined|unsuccessful|insufficient|reversed|reversal)\\b")
    private val mpesaRef = Regex("^\\s*([A-Z0-9]{10})\\b")

    fun isSupportedSender(sender: String) = sender.trim().uppercase().let { it in mpesaSenders || it in equitySenders }

    fun parse(sender: String, body: String): ParsedCredit? {
        val from = sender.trim().uppercase()
        if (failed.containsMatchIn(body)) return null
        val (source, match) = when (from) {
            in mpesaSenders -> {
                val saved = mpesaToUnaitas.find(body)
                if (saved != null) SAVING to saved else JOB1 to mpesaCredit.find(body)
            }
            in equitySenders -> when {
                toUnaitas.containsMatchIn(body) -> SAVING to amountRegex.find(body)
                !creditWords.containsMatchIn(body) || debitWords.containsMatchIn(body) -> return null
                else -> JOB2 to amountRegex.find(body)
            }
            else -> return null
        }
        val amount = match?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        if (amount <= 0) return null
        val ref = if (from in mpesaSenders) mpesaRef.find(body)?.groupValues?.get(1) else null
        return ParsedCredit(source, amount, "$source-${ref ?: hash(body)}")
    }

    // A one-way fingerprint: the message text itself is never stored.
    private fun hash(body: String) = MessageDigest.getInstance("SHA-256")
        .digest(body.trim().toByteArray()).take(8).joinToString("") { "%02x".format(it) }
}
