package com.smartsave.unaitas

import android.content.Context

enum class Status { PENDING, COUNTED, IGNORED }

data class Deposit(val id: String, val source: String, val amount: Double, val date: Long, val status: Status)

// Only source, amount, time and a fingerprint are stored. The SMS text is never saved.
class DepositStore(context: Context) {
    private val prefs = context.getSharedPreferences("smartsave_v2", Context.MODE_PRIVATE)

    fun all(): List<Deposit> = prefs.all.mapNotNull { (id, value) ->
        val p = (value as? String)?.split("|") ?: return@mapNotNull null
        if (p.size != 4) return@mapNotNull null
        Deposit(
            id, p[0], p[1].toDoubleOrNull() ?: return@mapNotNull null,
            p[2].toLongOrNull() ?: return@mapNotNull null,
            Status.entries.getOrElse(p[3].toIntOrNull() ?: 0) { Status.PENDING },
        )
    }.sortedByDescending { it.date }

    /** Adds unseen transactions and returns how many were new. */
    fun addAll(found: List<Pair<ParsedCredit, Long>>, askFirst: Boolean): Int {
        val editor = prefs.edit()
        val seen = HashSet<String>()
        var added = 0
        for ((credit, date) in found) {
            if (prefs.contains(credit.key) || !seen.add(credit.key)) continue
            val status = if (askFirst) Status.PENDING else Status.COUNTED
            editor.putString(credit.key, encode(Deposit(credit.key, credit.source, credit.amount, date, status)))
            added++
        }
        editor.apply()
        return added
    }

    fun addManualSaving(amount: Double, date: Long) =
        save(Deposit("MANUAL-$date", SAVING, amount, date, Status.COUNTED))

    fun setStatus(d: Deposit, status: Status) = save(d.copy(status = status))

    /** Forgets SMS records before a rescan. Manual entries and ignored items are kept. */
    fun clearImported() {
        val editor = prefs.edit()
        all().filter { !it.id.startsWith("MANUAL-") && it.status != Status.IGNORED }.forEach { editor.remove(it.id) }
        editor.apply()
    }

    private fun encode(d: Deposit) = "${d.source}|${d.amount}|${d.date}|${d.status.ordinal}"
    private fun save(d: Deposit) = prefs.edit().putString(d.id, encode(d)).apply()
}

data class Settings(
    val target: Double = 455_000.0,
    val askFirst: Boolean = false,
    val mpesaFilter: String = "",
    val equityFilter: String = "",
    val name: String = "",
    val reminders: Boolean = false,
) {
    val filters get() = Filters(mpesaFilter, equityFilter)
}

class SettingsStore(context: Context) {
    private val p = context.getSharedPreferences("smartsave_settings", Context.MODE_PRIVATE)

    fun load() = Settings(
        target = p.getString("target", null)?.toDoubleOrNull() ?: 455_000.0,
        askFirst = p.getBoolean("askFirst", false),
        mpesaFilter = p.getString("mpesaFilter", "").orEmpty(),
        equityFilter = p.getString("equityFilter", "").orEmpty(),
        name = p.getString("name", "").orEmpty(),
        reminders = p.getBoolean("reminders", false),
    )

    fun save(s: Settings) = p.edit()
        .putString("target", s.target.toString())
        .putBoolean("askFirst", s.askFirst)
        .putString("mpesaFilter", s.mpesaFilter)
        .putString("equityFilter", s.equityFilter)
        .putString("name", s.name)
        .putBoolean("reminders", s.reminders)
        .apply()
}
