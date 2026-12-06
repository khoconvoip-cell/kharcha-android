package com.mdhossain.kharcha

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData

/** Local-only settings. No accounts, no network. */
object Settings {
    const val PREFS = "kharcha"
    const val DAILY_BUDGET = "daily_budget_paisa"
    const val MONTHLY_BUDGET = "monthly_budget_paisa"
    const val THEME = "theme_mode"           // 0 system, 1 light, 2 dark
    const val GROUPING = "amount_grouping"
    const val THRESHOLD = "alert_threshold"
    const val CATEGORIES = "custom_categories"
    const val LAST_CATEGORY = "last_category"
    const val PIN = "pin_lock"

    fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun dailyBudget(ctx: Context) = prefs(ctx).getLong(DAILY_BUDGET, 0L)
    fun monthlyBudget(ctx: Context) = prefs(ctx).getLong(MONTHLY_BUDGET, 0L)
    fun grouping(ctx: Context) = prefs(ctx).getBoolean(GROUPING, true)
    fun threshold(ctx: Context) = prefs(ctx).getInt(THRESHOLD, 80)

    fun themeMode(ctx: Context): Int = when (prefs(ctx).getInt(THEME, 0)) {
        1 -> AppCompatDelegate.MODE_NIGHT_NO
        2 -> AppCompatDelegate.MODE_NIGHT_YES
        else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
    }

    fun themeSetting(ctx: Context) = prefs(ctx).getInt(THEME, 0)

    fun set(ctx: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs(ctx).edit().apply(block).apply()
    }

    fun allCategories(ctx: Context): List<String> {
        val custom = prefs(ctx).getStringSet(CATEGORIES, emptySet()).orEmpty()
        return (Bdt.EXPENSE_CATEGORIES + Bdt.INCOME_CATEGORIES + custom).distinct()
    }

    fun addCategory(ctx: Context, name: String) {
        val clean = name.trim().take(24)
        if (clean.isEmpty()) return
        val current = prefs(ctx).getStringSet(CATEGORIES, emptySet()).orEmpty().toMutableSet()
        current.add(clean)
        set(ctx) { putStringSet(CATEGORIES, current) }
    }

    fun removeCategory(ctx: Context, name: String) {
        val current = prefs(ctx).getStringSet(CATEGORIES, emptySet()).orEmpty().toMutableSet()
        current.remove(name)
        set(ctx) { putStringSet(CATEGORIES, current) }
    }
}

class TxViewModel(app: Application) : AndroidViewModel(app) {
    private val db = ExpenseDb(app)
    private val _txs = MutableLiveData<List<Tx>>()
    val txs: LiveData<List<Tx>> = _txs
    private val _budgetVersion = MutableLiveData(0)
    val budgetVersion: LiveData<Int> = _budgetVersion

    init { refresh() }

    fun refresh() { _txs.value = db.all() }
    fun database(): ExpenseDb = db

    fun add(tx: Tx): Long {
        val id = db.insert(tx)
        refresh()
        return id
    }

    fun update(tx: Tx) { db.update(tx); refresh() }
    fun delete(id: Long) { db.delete(id); refresh() }
    fun deleteAll() { db.clearAll(); refresh() }
    fun restore(list: List<Tx>) { db.replaceAll(list); refresh() }
    fun budgetsChanged() { _budgetVersion.value = (_budgetVersion.value ?: 0) + 1 }
}
