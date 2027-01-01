package com.smartsave.unaitas

const val JOB1 = "JOB1_MPESA"
const val JOB2 = "JOB2_EQUITY"

data class ParsedCredit(val source: String, val amount: Double)

object SmsParser {
    // Exact sender IDs only, so an ordinary phone number cannot add a deposit.
    private val mpesaSenders = setOf("MPESA")
    private val equitySenders = setOf("EQUITYBANK", "EQUITY BANK")

    private const val AMOUNT = "(?:KSHS?|KES)[ .]*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    private val mpesaCredit = Regex("you have received\\s+$AMOUNT", RegexOption.IGNORE_CASE)
    private val amountRegex = Regex(AMOUNT, RegexOption.IGNORE_CASE)
    private val creditWords = Regex("\\b(received|credited|deposited)\\b", RegexOption.IGNORE_CASE)
    private val debitWords = Regex("\\b(debited|withdrawn|sent to|paid to|reversed)\\b", RegexOption.IGNORE_CASE)

    fun parse(sender: String, body: String): ParsedCredit? {
        val from = sender.trim().uppercase()
        val (source, match) = when (from) {
            in mpesaSenders -> JOB1 to mpesaCredit.find(body)
            in equitySenders -> {
                if (!creditWords.containsMatchIn(body) || debitWords.containsMatchIn(body)) return null
                JOB2 to amountRegex.find(body)
            }
            else -> return null
        }
        val amount = match?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        return if (amount > 0) ParsedCredit(source, amount) else null
    }
}
