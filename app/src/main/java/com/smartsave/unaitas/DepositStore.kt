package com.smartsave.unaitas

import android.content.Context

data class Deposit(
    val id: String,
    val source: String,
    val amount: Double,
    val date: Long,
    val confirmed: Boolean,
    val reference: String = ""
)

// Stores transaction metadata only; the original SMS body is never retained.
class DepositStore(context: Context) {
    private val prefs = context.getSharedPreferences("smartsave_v2", Context.MODE_PRIVATE)

    fun all(): List<Deposit> = prefs.all.mapNotNull { (id, value) ->
        val p = (value as? String)?.split("|") ?: return@mapNotNull null
        if (p.size < 4) return@mapNotNull null
        Deposit(
            id = id,
            source = p[0],
            amount = p[1].toDoubleOrNull() ?: return@mapNotNull null,
            date = p[2].toLongOrNull() ?: return@mapNotNull null,
            confirmed = p[3] == "1",
            reference = p.getOrNull(4).orEmpty()
        )
    }.sortedByDescending { it.date }

    fun add(credit: ParsedCredit, date: Long) {
        val reference = credit.reference.trim().uppercase()
        val id = if (reference.isNotBlank()) "ref-$reference" else "${credit.source}-$date-${credit.amount}"
        val old = read(id)
        val merged = if (old == null) {
            Deposit(id, credit.source, credit.amount, date, credit.confirmed, reference)
        } else {
            // Openfloat and M-Pesa alerts with the same M-Pesa reference are one payment.
            old.copy(
                source = if (old.source == JOB1 || credit.source == JOB1) JOB1 else credit.source,
                amount = if (credit.confirmed) credit.amount else old.amount,
                date = if (credit.confirmed) date else old.date,
                confirmed = old.confirmed || credit.confirmed,
                reference = reference.ifBlank { old.reference }
            )
        }
        save(merged)
    }

    fun confirm(deposit: Deposit) = save(deposit.copy(confirmed = true))

    // Lets the user classify older M-Pesa records after checking which ones came from Green Spoon.
    fun classifyAsGreenSpoon(deposit: Deposit) {
        val newId = if (deposit.reference.isNotBlank()) "ref-${deposit.reference}" else "JOB1_GREEN_SPOON-${deposit.date}-${deposit.amount}"
        prefs.edit().remove(deposit.id).apply()
        save(deposit.copy(id = newId, source = JOB1, confirmed = true))
    }

    fun remove(deposit: Deposit) = prefs.edit().remove(deposit.id).apply()

    private fun read(id: String): Deposit? {
        val p = (prefs.getString(id, null) ?: return null).split("|")
        if (p.size < 4) return null
        return Deposit(id, p[0], p[1].toDoubleOrNull() ?: return null,
            p[2].toLongOrNull() ?: return null, p[3] == "1", p.getOrNull(4).orEmpty())
    }

    private fun save(d: Deposit) =
        prefs.edit().putString(d.id, "${d.source}|${d.amount}|${d.date}|${if (d.confirmed) 1 else 0}|${d.reference}").apply()
}
