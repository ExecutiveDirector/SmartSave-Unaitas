package com.smartsave.unaitas

import android.content.Context

data class Deposit(val id: String, val source: String, val amount: Double, val date: Long, val confirmed: Boolean)

// Only source, amount and time are stored. The SMS text is never saved.
class DepositStore(context: Context) {
    private val prefs = context.getSharedPreferences("smartsave_v2", Context.MODE_PRIVATE)

    fun all(): List<Deposit> = prefs.all.mapNotNull { (id, value) ->
        val p = (value as? String)?.split("|") ?: return@mapNotNull null
        if (p.size != 4) return@mapNotNull null
        Deposit(id, p[0], p[1].toDoubleOrNull() ?: return@mapNotNull null,
            p[2].toLongOrNull() ?: return@mapNotNull null, p[3] == "1")
    }.sortedByDescending { it.date }

    fun add(credit: ParsedCredit, date: Long) {
        // The same SMS delivered twice gets the same id.
        val id = "${credit.source}-$date-${credit.amount}"
        if (!prefs.contains(id)) save(Deposit(id, credit.source, credit.amount, date, false))
    }

    fun confirm(deposit: Deposit) = save(deposit.copy(confirmed = true))

    fun remove(deposit: Deposit) = prefs.edit().remove(deposit.id).apply()

    private fun save(d: Deposit) =
        prefs.edit().putString(d.id, "${d.source}|${d.amount}|${d.date}|${if (d.confirmed) 1 else 0}").apply()
}
