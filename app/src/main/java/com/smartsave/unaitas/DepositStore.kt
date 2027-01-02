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

    /** Adds unique transactions and merges Openfloat advice with its M-Pesa receipt by reference. */
    fun addAll(found: List<Pair<ParsedCredit, Long>>, askFirst: Boolean): Int {
        val editor = prefs.edit()
        val staged = linkedMapOf<String, Deposit>()
        var added = 0
        for ((credit, date) in found) {
            val old = staged[credit.key] ?: prefs.getString(credit.key, null)?.let { decode(credit.key, it) }
            when {
                credit.source == JOB1 && old?.source == JOB1_PENDING -> {
                    val ref = credit.key.substringAfter("GREEN-SPOON-", "")
                    if (ref.isNotBlank()) all().firstOrNull { it.source == JOB1_LEGACY && it.id.endsWith(ref) }?.let { editor.remove(it.id) }
                    staged[credit.key] = old.copy(source = JOB1, amount = credit.amount, date = maxOf(old.date, date),
                        status = if (askFirst) Status.PENDING else Status.COUNTED)
                }
                credit.source == JOB1 && old == null -> {
                    val ref = credit.key.substringAfter("GREEN-SPOON-", "")
                    val legacy = if (ref.isNotBlank()) all().firstOrNull {
                        it.source == JOB1_LEGACY && it.id.endsWith(ref)
                    } else null
                    if (legacy != null) editor.remove(legacy.id)
                    staged[credit.key] = Deposit(credit.key, JOB1, credit.amount, date,
                        if (askFirst) Status.PENDING else Status.COUNTED)
                    added++
                }
                credit.source == JOB1_PENDING && old == null -> {
                    staged[credit.key] = Deposit(credit.key, JOB1_PENDING, credit.amount, date, Status.PENDING)
                    added++
                }
                old == null -> {
                    staged[credit.key] = Deposit(credit.key, credit.source, credit.amount, date,
                        if (askFirst) Status.PENDING else Status.COUNTED)
                    added++
                }
            }
        }
        staged.values.forEach { editor.putString(it.id, encode(it)) }
        editor.apply()
        return added
    }

    private fun decode(id: String, value: String): Deposit? {
        val p = value.split("|")
        if (p.size != 4) return null
        return Deposit(id, p[0], p[1].toDoubleOrNull() ?: return null,
            p[2].toLongOrNull() ?: return null,
            Status.entries.getOrElse(p[3].toIntOrNull() ?: 0) { Status.PENDING })
    }

    fun addManualSaving(amount: Double, date: Long) =
        save(Deposit("MANUAL-$date", SAVING, amount, date, Status.COUNTED))

    fun setStatus(d: Deposit, status: Status) = save(d.copy(status = status))

    /** Only user-verified older M-Pesa entries may be moved into the Green Spoon stream. */
    fun classifyAsGreenSpoon(d: Deposit) {
        if (d.source != JOB1_LEGACY) return
        val ref = d.id.substringAfterLast("-", "")
        val newId = if (ref.matches(Regex("[A-Z0-9]{8,14}"))) "GREEN-SPOON-$ref" else d.id
        prefs.edit().remove(d.id).apply()
        save(d.copy(id = newId, source = JOB1))
    }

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
    val myNumber: String = "",
    val name: String = "",
    val reminders: Boolean = false,
    val bikeLoanWeekly: Double = 4550.0,
    val rentMonthly: Double = 6000.0,
    val foodMonthly: Double = 7500.0,
    val electricityWeekly: Double = 250.0,
    val airtimeMonthly: Double = 2100.0,
    val cashReserveWeekly: Double = 650.0,
) {
    val filters get() = Filters(mpesaFilter, equityFilter, myNumber)
}

class SettingsStore(context: Context) {
    private val p = context.getSharedPreferences("smartsave_settings", Context.MODE_PRIVATE)

    fun load() = Settings(
        target = p.getString("target", null)?.toDoubleOrNull() ?: 455_000.0,
        askFirst = p.getBoolean("askFirst", false),
        mpesaFilter = p.getString("mpesaFilter", "").orEmpty(),
        equityFilter = p.getString("equityFilter", "").orEmpty(),
        name = p.getString("name", "").orEmpty(),
        myNumber = p.getString("myNumber", "").orEmpty(),
        reminders = p.getBoolean("reminders", false),
        bikeLoanWeekly = p.getString("bikeLoanWeekly", "4550")?.toDoubleOrNull() ?: 4550.0,
        rentMonthly = p.getString("rentMonthly", "6000")?.toDoubleOrNull() ?: 6000.0,
        foodMonthly = p.getString("foodMonthly", "7500")?.toDoubleOrNull() ?: 7500.0,
        electricityWeekly = p.getString("electricityWeekly", "250")?.toDoubleOrNull() ?: 250.0,
        airtimeMonthly = p.getString("airtimeMonthly", "2100")?.toDoubleOrNull() ?: 2100.0,
        cashReserveWeekly = p.getString("cashReserveWeekly", "650")?.toDoubleOrNull() ?: 650.0,
    )

    fun save(s: Settings) = p.edit()
        .putString("target", s.target.toString())
        .putBoolean("askFirst", s.askFirst)
        .putString("mpesaFilter", s.mpesaFilter)
        .putString("equityFilter", s.equityFilter)
        .putString("name", s.name)
        .putString("myNumber", s.myNumber)
        .putBoolean("reminders", s.reminders)
        .putString("bikeLoanWeekly", s.bikeLoanWeekly.toString())
        .putString("rentMonthly", s.rentMonthly.toString())
        .putString("foodMonthly", s.foodMonthly.toString())
        .putString("electricityWeekly", s.electricityWeekly.toString())
        .putString("airtimeMonthly", s.airtimeMonthly.toString())
        .putString("cashReserveWeekly", s.cashReserveWeekly.toString())
        .apply()
}
