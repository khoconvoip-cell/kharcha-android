package com.mdhossain.kharcha

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/** One expense row as read from the database. [createdAt] is epoch millis. */
data class ExpenseItem(
    val id: Long,
    val date: String,        // "yyyy-MM-dd"
    val amountPaisa: Long,
    val category: String,
    val note: String?,
    val createdAt: Long
)

class ExpenseDb(context: Context) {

    private val helper = object : SQLiteOpenHelper(context, "kharcha.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) = createSchema(db)
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = createSchema(db)
    }

    private val db: SQLiteDatabase = helper.apply { setWriteAheadLoggingEnabled(true) }.writableDatabase

    init {
        createSchema(db)
    }

    companion object {
        private fun createSchema(db: SQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS expenses (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    date TEXT NOT NULL,
                    amountPaisa INTEGER NOT NULL,
                    category TEXT NOT NULL,
                    note TEXT,
                    createdAt INTEGER NOT NULL)"""
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_exp_date ON expenses(date)")
        }
    }

    fun insert(date: String, amountPaisa: Long, category: String, note: String?, createdAt: Long): Long {
        val cv = ContentValues().apply {
            put("date", date)
            put("amountPaisa", amountPaisa)
            put("category", category)
            put("note", note)
            put("createdAt", createdAt)
        }
        return db.insert("expenses", null, cv)
    }

    fun delete(id: Long) {
        db.delete("expenses", "id = ?", arrayOf(id.toString()))
    }

    /** Most recent expenses first, grouped order: date DESC then createdAt DESC. */
    fun recent(limit: Int = 400): List<ExpenseItem> {
        val out = ArrayList<ExpenseItem>()
        db.rawQuery(
            "SELECT id, date, amountPaisa, category, note, createdAt " +
                "FROM expenses ORDER BY date DESC, createdAt DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out += ExpenseItem(
                    c.getLong(0), c.getString(1), c.getLong(2),
                    c.getString(3), c.getString(4), c.getLong(5)
                )
            }
        }
        return out
    }

    fun totalForDate(date: String): Long {
        db.rawQuery(
            "SELECT COALESCE(SUM(amountPaisa),0) FROM expenses WHERE date = ?",
            arrayOf(date)
        ).use { c -> if (c.moveToFirst()) return c.getLong(0) }
        return 0L
    }

    /** [prefix] like "2026-12". */
    fun monthTotal(prefix: String): Long {
        db.rawQuery(
            "SELECT COALESCE(SUM(amountPaisa),0) FROM expenses WHERE date LIKE ?",
            arrayOf(prefix + "%")
        ).use { c -> if (c.moveToFirst()) return c.getLong(0) }
        return 0L
    }

    /** Top-spending category for the month, or null. */
    fun topCategoryInMonth(prefix: String): Pair<String, Long>? {
        db.rawQuery(
            "SELECT category, SUM(amountPaisa) s FROM expenses WHERE date LIKE ? " +
                "GROUP BY category ORDER BY s DESC LIMIT 1",
            arrayOf(prefix + "%")
        ).use { c ->
            if (c.moveToFirst()) return c.getString(0) to c.getLong(1)
        }
        return null
    }
}
