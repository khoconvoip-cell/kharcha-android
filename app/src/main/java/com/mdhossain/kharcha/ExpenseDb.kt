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

    private val helper = object : SQLiteOpenHelper(context, "kharcha.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) = createSchema(db)
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // v1 -> v2: add columns without dropping any existing rows.
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN type TEXT NOT NULL DEFAULT 'expense'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN paymentMethod TEXT")
            }
            db.execSQL("CREATE TABLE IF NOT EXISTS category_budgets (category TEXT PRIMARY KEY, amountPaisa INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_exp_date ON expenses(date)")
        }
    }

    private val db: SQLiteDatabase = try {
        helper.apply { setWriteAheadLoggingEnabled(true) }.writableDatabase
    } catch (e: Exception) {
        helper.writableDatabase
    }

    init {
        createSchema(db)
        healSchema(db)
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
                    type TEXT NOT NULL DEFAULT 'expense',
                    paymentMethod TEXT,
                    createdAt INTEGER NOT NULL)"""
                    )
                    db.execSQL("CREATE TABLE IF NOT EXISTS category_budgets (category TEXT PRIMARY KEY, amountPaisa INTEGER NOT NULL)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS idx_exp_date ON expenses(date)")
        }

        /** Repairs a database whose schema version advanced without all columns. */
        private fun healSchema(db: SQLiteDatabase) {
            val columns = HashSet<String>()
            db.rawQuery("PRAGMA table_info(expenses)", null).use { c ->
                while (c.moveToNext()) columns += c.getString(1)
            }
            if ("type" !in columns) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN type TEXT NOT NULL DEFAULT 'expense'")
            }
            if ("paymentMethod" !in columns) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN paymentMethod TEXT")
            }
            db.execSQL("CREATE TABLE IF NOT EXISTS category_budgets (category TEXT PRIMARY KEY, amountPaisa INTEGER NOT NULL)")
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

    /** All transactions including income, newest first. */
    fun all(): List<Tx> {
        val out = ArrayList<Tx>()
        db.rawQuery(
            "SELECT id, date, amountPaisa, category, note, paymentMethod, type, createdAt " +
                "FROM expenses ORDER BY date DESC, createdAt DESC",
            null
        ).use { c ->
            while (c.moveToNext()) {
                out += Tx(
                    id = c.getLong(0),
                    date = c.getString(1),
                    amountPaisa = c.getLong(2),
                    category = c.getString(3),
                    note = c.getString(4)?.takeIf { it.isNotBlank() },
                    paymentMethod = c.getString(5)?.takeIf { it.isNotBlank() },
                    type = c.getString(6)?.takeIf { it.isNotBlank() } ?: Tx.TYPE_EXPENSE,
                    createdAt = c.getLong(7)
                )
            }
        }
        return out
    }

    fun insert(tx: Tx): Long {
        val cv = ContentValues().apply {
            put("date", tx.date)
            put("amountPaisa", tx.amountPaisa)
            put("category", tx.category)
            put("note", tx.note)
            put("paymentMethod", tx.paymentMethod)
            put("type", tx.type)
            put("createdAt", tx.createdAt)
        }
        return db.insert("expenses", null, cv)
    }

    fun update(tx: Tx) {
        val cv = ContentValues().apply {
            put("date", tx.date)
            put("amountPaisa", tx.amountPaisa)
            put("category", tx.category)
            put("note", tx.note)
            put("paymentMethod", tx.paymentMethod)
            put("type", tx.type)
            put("createdAt", tx.createdAt)
        }
        db.update("expenses", cv, "id = ?", arrayOf(tx.id.toString()))
    }

    fun clearAll() { db.delete("expenses", null, null) }

    fun replaceAll(list: List<Tx>) {
        db.beginTransaction()
        try {
            db.delete("expenses", null, null)
            list.forEach { insert(it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun categoryBudgets(): Map<String, Long> {
        val out = HashMap<String, Long>()
        db.rawQuery("SELECT category, amountPaisa FROM category_budgets", null).use { c ->
            while (c.moveToNext()) out[c.getString(0)] = c.getLong(1)
        }
        return out
    }

    fun setCategoryBudget(category: String, paisa: Long) {
        if (paisa <= 0) {
            db.delete("category_budgets", "category = ?", arrayOf(category))
        } else {
            val cv = ContentValues().apply {
                put("category", category)
                put("amountPaisa", paisa)
            }
            db.insertWithOnConflict("category_budgets", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }
}
