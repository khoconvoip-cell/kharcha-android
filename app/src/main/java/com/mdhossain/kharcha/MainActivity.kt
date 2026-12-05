package com.mdhossain.kharcha

import android.app.DatePickerDialog
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ListView
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.text.InputType
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.snackbar.Snackbar
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : AppCompatActivity() {

    private lateinit var db: ExpenseDb
    private lateinit var adapter: ExpenseAdapter
    private lateinit var prefs: SharedPreferences
    private lateinit var todayTotal: TextView
    private lateinit var budgetInfo: TextView
    private lateinit var remaining: TextView
    private lateinit var progress: ProgressBar
    private lateinit var monthInfo: TextView

    private val dateFmt = DateTimeFormatter.ofPattern("d MMM yyyy")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        db = ExpenseDb(this)
        adapter = ExpenseAdapter()
        prefs = getSharedPreferences("kharcha", MODE_PRIVATE)

        todayTotal = findViewById(R.id.today_total)
        budgetInfo = findViewById(R.id.budget_info)
        remaining = findViewById(R.id.remaining)
        progress = findViewById(R.id.progress)
        monthInfo = findViewById(R.id.month_info)
        val list = findViewById<ListView>(R.id.expense_list)
        list.adapter = adapter
        list.divider = null
        list.dividerHeight = 0
        list.emptyView = findViewById(R.id.empty)

        findViewById<FloatingActionButton>(R.id.fab).setOnClickListener { showAddDialog() }
        findViewById<ImageButton>(R.id.budget_button).setOnClickListener { showBudgetDialog() }

        list.setOnItemLongClickListener { _, _, position, _ ->
            val item = adapter.itemAt(position) ?: return@setOnItemLongClickListener false
            AlertDialog.Builder(this)
                .setTitle("Delete expense?")
                .setMessage("Remove ${Bdt.fmt(item.amountPaisa)} (${item.category})?")
                .setPositiveButton("Delete") { _, _ ->
                    db.delete(item.id)
                    refresh()
                    Snackbar.make(findViewById(R.id.root), "Deleted", Snackbar.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
            true
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val today = LocalDate.now()
        adapter.submit(db.recent())

        val spentToday = db.totalForDate(today.toString())
        todayTotal.text = Bdt.fmt(spentToday)

        val budget = prefs.getLong("daily_budget_paisa", 0L)
        if (budget > 0) {
            val left = budget - spentToday
            budgetInfo.text = "Daily budget ${Bdt.fmt(budget)}"
            remaining.text = if (left >= 0) "Left ${Bdt.fmt(left)}" else "Over ${Bdt.fmt(-left)}"
            remaining.setTextColor(
                ContextCompat.getColor(this, if (left >= 0) R.color.accent else R.color.danger)
            )
            progress.progress = (minOf(spentToday * 1000L / budget, 1000L)).toInt()
        } else {
            budgetInfo.text = "No daily budget set"
            remaining.text = "Tap the coin to set one"
            remaining.setTextColor(ContextCompat.getColor(this, R.color.muted))
            progress.progress = 0
        }

        val prefix = today.toString().take(7)
        val mTotal = db.monthTotal(prefix)
        val top = db.topCategoryInMonth(prefix)
        monthInfo.text = buildString {
            append(today.format(DateTimeFormatter.ofPattern("MMMM yyyy")))
            append("  •  Total ")
            append(Bdt.fmt(mTotal))
            if (top != null) {
                append("  •  Top: ")
                append(top.first)
                append(" ")
                append(Bdt.fmt(top.second))
            }
        }
    }

    private fun showAddDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_add, null)
        val amt = view.findViewById<EditText>(R.id.amt)
        val cat = view.findViewById<Spinner>(R.id.cat)
        val note = view.findViewById<EditText>(R.id.note)
        val dateBtn = view.findViewById<MaterialButton>(R.id.dateBtn)

        cat.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, Bdt.CATEGORIES)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        var date = LocalDate.now()
        fun updateDate() {
            dateBtn.text = if (date == LocalDate.now()) "Today" else date.format(dateFmt)
        }
        updateDate()

        dateBtn.setOnClickListener {
            DatePickerDialog(
                this,
                { _, y, m, d -> date = LocalDate.of(y, m + 1, d); updateDate() },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).show()
        }

        val dialog = AlertDialog.Builder(this).setView(view).create()
        view.findViewById<MaterialButton>(R.id.saveBtn).setOnClickListener {
            val paisa = Bdt.parsePaisa(amt.text.toString())
            if (paisa == null || paisa <= 0) {
                amt.error = "Enter a valid amount"
                amt.requestFocus()
                return@setOnClickListener
            }
            val category = Bdt.CATEGORIES[cat.selectedItemPosition]
            val noteText = note.text.toString().trim().ifEmpty { null }
            db.insert(date.toString(), paisa, category, noteText, System.currentTimeMillis())
            dialog.dismiss()
            refresh()
            Snackbar.make(
                findViewById(R.id.root),
                "Added ${Bdt.fmt(paisa)} to ${date.format(dateFmt)}",
                Snackbar.LENGTH_SHORT
            ).show()
        }
        dialog.show()
    }

    private fun showBudgetDialog() {
        val et = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            setPadding(48, 32, 48, 16)
            hint = "e.g. 2000"
        }
        val cur = prefs.getLong("daily_budget_paisa", 0L)
        if (cur > 0) et.setText("${cur / 100}.${("%02d".format(cur % 100))}")

        AlertDialog.Builder(this)
            .setTitle("Daily budget (BDT)")
            .setMessage("How much are you comfortable spending per day? Leave empty to disable.")
            .setView(et)
            .setPositiveButton("Save") { _, _ ->
                val paisa = Bdt.parsePaisa(et.text.toString()) ?: 0L
                prefs.edit().putLong("daily_budget_paisa", paisa).apply()
                refresh()
                Snackbar.make(
                    findViewById(R.id.root),
                    if (paisa > 0) "Budget set to ${Bdt.fmt(paisa)}/day" else "Budget disabled",
                    Snackbar.LENGTH_SHORT
                ).show()
            }
            .show()
    }
}
