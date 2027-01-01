package com.smartsave.unaitas

import android.content.Context

data class ExpenseBudget(
    val bikeLoanWeekly: Double = 4550.0,
    val rentMonthly: Double = 6000.0,
    val foodMonthly: Double = 7500.0,
    val electricityWeekly: Double = 250.0,
    val airtimeMonthly: Double = 2100.0,
    val reserveWeekly: Double = 650.0
) {
    private val weeksPerMonth = 4.345
    val essentialsPerWeek: Double
        get() = bikeLoanWeekly + rentMonthly / weeksPerMonth +
            foodMonthly / weeksPerMonth + electricityWeekly + airtimeMonthly / weeksPerMonth
    val totalOutflowPerWeek: Double get() = essentialsPerWeek + reserveWeekly
}

class ExpenseBudgetStore(context: Context) {
    private val prefs = context.getSharedPreferences("smartsave_budget", Context.MODE_PRIVATE)

    fun load() = ExpenseBudget(
        bikeLoanWeekly = prefs.getString("bike", "4550")?.toDoubleOrNull() ?: 4550.0,
        rentMonthly = prefs.getString("rent", "6000")?.toDoubleOrNull() ?: 6000.0,
        foodMonthly = prefs.getString("food", "7500")?.toDoubleOrNull() ?: 7500.0,
        electricityWeekly = prefs.getString("electricity", "250")?.toDoubleOrNull() ?: 250.0,
        airtimeMonthly = prefs.getString("airtime", "2100")?.toDoubleOrNull() ?: 2100.0,
        reserveWeekly = prefs.getString("reserve", "650")?.toDoubleOrNull() ?: 650.0
    )

    fun save(b: ExpenseBudget) {
        prefs.edit()
            .putString("bike", b.bikeLoanWeekly.toString())
            .putString("rent", b.rentMonthly.toString())
            .putString("food", b.foodMonthly.toString())
            .putString("electricity", b.electricityWeekly.toString())
            .putString("airtime", b.airtimeMonthly.toString())
            .putString("reserve", b.reserveWeekly.toString())
            .apply()
    }
}
