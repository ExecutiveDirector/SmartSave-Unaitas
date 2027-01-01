package com.smartsave.unaitas

const val JOB1 = "JOB1_GREEN_SPOON"
const val JOB1_LEGACY = "JOB1_MPESA"
const val JOB1_UNMATCHED_PESAPAL = "JOB1_PESAPAL_PENDING"
const val JOB2 = "JOB2_EQUITY"

data class ParsedCredit(
    val source: String,
    val amount: Double,
    val reference: String = "",
    val confirmed: Boolean = false
)

object SmsParser {
    private val equitySenders = setOf("EQUITYBANK", "EQUITY BANK")
    private val mpesaSenders = setOf("MPESA", "PESAPAL", "PESAPAL LTD", "PESAPAL LTD.")
    private const val AMOUNT = "(?:KSHS?|KES)[ .]*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
    private val amountRegex = Regex(AMOUNT, RegexOption.IGNORE_CASE)
    private val greenSpoonOpenfloat = Regex(
        "Green Spoon Ltd has transferred\\s+$AMOUNT.*?via Openfloat",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val mpesaPesapalCredit = Regex(
        "you have received\\s+(?:KSHS?|KES)[ .]*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s+from\\s+PesaPal Ltd",
        RegexOption.IGNORE_CASE
    )
    private val equityCredit = Regex("\\b(received|credited|deposited)\\b", RegexOption.IGNORE_CASE)
    private val debitWords = Regex("\\b(debited|withdrawn|sent to|paid to|reversed)\\b", RegexOption.IGNORE_CASE)

    fun parse(sender: String, body: String): ParsedCredit? {
        val from = sender.trim().uppercase().replace(Regex("\\s+"), " ")

        // Openfloat advice is accepted only when it explicitly names Green Spoon Ltd
        // and says the transfer was made via Openfloat.
        val openfloat = greenSpoonOpenfloat.find(body)
        if (openfloat != null) {
            val amount = openfloat.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val ref = Regex("Mpesa Ref\\s*:\\s*([A-Z0-9]+)", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.get(1).orEmpty()
            return if (amount > 0) ParsedCredit(JOB1, amount, ref, false) else null
        }

        // A Job 1 M-Pesa receipt must explicitly say PesaPal Ltd. This prevents
        // unrelated personal M-Pesa deposits from entering the Green Spoon stream.
        val pesapal = mpesaPesapalCredit.find(body)
        if (pesapal != null && (from in mpesaSenders || body.contains("PesaPal Ltd", true))) {
            if (debitWords.containsMatchIn(body)) return null
            val amount = pesapal.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
            val ref = Regex("^\\s*([A-Z0-9]{8,14})\\s+Confirmed", RegexOption.IGNORE_CASE)
                .find(body)?.groupValues?.get(1).orEmpty()
            return if (amount > 0) ParsedCredit(JOB1_UNMATCHED_PESAPAL, amount, ref, true) else null
        }

        // Equity remains a separate stream; ordinary M-Pesa deposits are not Job 1.
        if (from in equitySenders) {
            if (!equityCredit.containsMatchIn(body) || debitWords.containsMatchIn(body)) return null
            val amount = amountRegex.find(body)?.groupValues?.get(1)
                ?.replace(",", "")?.toDoubleOrNull() ?: return null
            return if (amount > 0) ParsedCredit(JOB2, amount) else null
        }
        return null
    }
}
