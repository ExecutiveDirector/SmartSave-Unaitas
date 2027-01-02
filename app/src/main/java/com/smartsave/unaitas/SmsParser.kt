package com.smartsave.unaitas

import java.security.MessageDigest

const val JOB1_LEGACY = "JOB1_MPESA"
const val JOB1 = "JOB1_GREEN_SPOON"
const val JOB1_PENDING = "JOB1_PESAPAL_PENDING"
const val JOB2 = "JOB2_EQUITY"
const val SAVING = "SAVING_UNAITAS"
const val JOB1_BENEFIT = "JOB1_OPENFLOAT_BENEFIT"

data class ParsedCredit(val source: String, val amount: Double, val key: String = "")

data class Filters(val mpesa: String = "", val equity: String = "", val myNumber: String = "") {
    private fun mentionsMe(body: String): Boolean {
        val digits = myNumber.filter { it.isDigit() }.takeLast(9)
        return digits.length == 9 && body.contains(digits)
    }

    fun accepts(source: String, body: String): Boolean {
        return when (source) {
            JOB1 -> body.contains("Green Spoon Ltd", true) && body.contains("via Openfloat", true)
            JOB1_PENDING -> body.contains("PesaPal Ltd", true)
            JOB2 -> !mentionsMe(body) && equity.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                .let { words -> words.isEmpty() || words.any { body.contains(it, true) } }
            else -> true
        }
    }
}

object SmsParser {
    private val mpesaSenders = setOf("MPESA")
    private val openfloatSenders = setOf("OPENFLOAT", "PESAPAL", "PESAPAL LTD", "PESAPAL LTD.")
    private val equitySenders = setOf("EQUITYBANK", "EQUITY BANK", "EQUITY")

    private const val AMOUNT = "(?:KSHS?|KES)[ .]*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    private fun rx(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    private val pesapalMpesaCredit = rx("you have received\\s+$AMOUNT\\s+from\\s+PesaPal Ltd")
    private val greenSpoonOpenfloat = rx("Green Spoon Ltd has transferred\\s+$AMOUNT.*?via Openfloat")
    private val mpesaToUnaitas = rx("$AMOUNT\\s+(?:sent|paid)\\s+to\\s+[^.]{0,40}?UNAITAS")
    private val amountRegex = rx(AMOUNT)
    private val creditWords = rx("\\b(received|credited|deposited)\\b")
    private val debitWords = rx("\\b(debited|withdrawn|sent to|paid to|reversed)\\b")
    private val toUnaitas = rx("\\bto\\s+(?:(?!\\bfrom\\b)[^.]){0,40}?UNAITAS")
    // Money leaving the account: "KES 500 to JANE", "payment to ...", pay bill.
    private val equityOutgoing = rx("$AMOUNT\\s+(?:has been\\s+|was\\s+)?(?:sent\\s+|paid\\s+|transferred\\s+)?to\\s+(?!your\\b)|\\bpay ?bill\\b|\\b(?:payment|transfer)\\s+to\\s+(?!your\\b)|\\byou have (?:sent|paid)\\b")
    private val failed = rx("\\b(failed|declined|unsuccessful|insufficient|reversed|reversal)\\b")
    private val mpesaRef = Regex("^\\s*([A-Z0-9]{10})\\b")

    fun isSupportedSender(sender: String) = sender.trim().uppercase().let {
        it == "ZIIDI" || it in mpesaSenders || it in openfloatSenders || it in equitySenders
    }

    fun parse(sender: String, body: String): ParsedCredit? {
        val from = sender.trim().uppercase()

        // Employer-paid airtime/bills are benefits, never cash income or personal cash spending.
        // Parse this specific notice before generic failure/debit filtering.
        if (from in openfloatSenders &&
            body.contains("Green Spoon Ltd", ignoreCase = true) &&
            body.contains("bill payment", ignoreCase = true) &&
            body.contains("Safaricom Prepaid", ignoreCase = true) &&
            body.contains("Openfloat", ignoreCase = true)
        ) {
            val amountMatch = Regex(
                """KES\s+([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
                RegexOption.IGNORE_CASE
            ).find(body) ?: return null
            val amount = amountMatch.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val refMatch = Regex(
                """\bRef:\s*([A-Z0-9][A-Z0-9._-]*)""",
                RegexOption.IGNORE_CASE
            ).find(body) ?: return null
            val ref = refMatch.groupValues[1].trimEnd('.', ',', ';')
            return if (amount > 0 && ref.isNotBlank()) {
                ParsedCredit(JOB1_BENEFIT, amount, "OPENFLOAT-BILL-$ref")
            } else null
        }

        if (failed.containsMatchIn(body)) return null

        val openfloat = greenSpoonOpenfloat.find(body)
        if (from in openfloatSenders && openfloat != null) {
            val amount = openfloat.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val ref = rx("Mpesa Ref\\s*:\\s*([A-Z0-9]{8,14})").find(body)?.groupValues?.get(1) ?: return null
            return if (amount > 0) ParsedCredit(JOB1, amount, "GREEN-SPOON-$ref") else null
        }

        val (source, match) = when (from) {
            in mpesaSenders -> {
                val saved = mpesaToUnaitas.find(body)
                if (saved != null) SAVING to saved else JOB1_PENDING to pesapalMpesaCredit.find(body)
            }
            in openfloatSenders -> return null
            in equitySenders -> when {
                toUnaitas.containsMatchIn(body) -> SAVING to amountRegex.find(body)
                equityOutgoing.containsMatchIn(body) -> return null
                !creditWords.containsMatchIn(body) || debitWords.containsMatchIn(body) -> return null
                else -> JOB2 to amountRegex.find(body)
            }
            else -> return null
        }
        val amount = match?.groupValues?.get(1)?.replace(",", "")?.toDoubleOrNull() ?: return null
        if (amount <= 0) return null
        val ref = if (source == JOB1_PENDING) mpesaRef.find(body)?.groupValues?.get(1) else null
        if (source == JOB1_PENDING && ref == null) return null
        val key = if (source == JOB1_PENDING) "GREEN-SPOON-$ref" else {
            val txRef = if (from in mpesaSenders) mpesaRef.find(body)?.groupValues?.get(1) else null
            "$source-${txRef ?: hash(body)}"
        }
        return ParsedCredit(source, amount, key)
    }

    private fun hash(body: String) = MessageDigest.getInstance("SHA-256")
        .digest(body.trim().toByteArray()).take(8).joinToString("") { "%02x".format(it) }
}
