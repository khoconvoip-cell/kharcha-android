package com.mdhossain.kharcha

import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.snackbar.Snackbar
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class HomeFragment : Fragment(R.layout.fragment_home) {

    private val vm: TxViewModel by activityViewModels()
    private var txs: List<Tx> = emptyList()
    private lateinit var adapter: TxAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val group = Settings.grouping(requireContext())

        adapter = TxAdapter(
            group,
            { tx -> (activity as MainActivity).openAddSheet(tx.id) },
            { tx -> confirmDelete(tx) }
        )
        view.findViewById<RecyclerView>(R.id.recent_list).apply {
            layoutManager = LinearLayoutManager(requireContext())
            this.adapter = this@HomeFragment.adapter
            isNestedScrollingEnabled = false
        }

        view.findViewById<ImageButton>(R.id.home_settings)
            .setOnClickListener { (activity as MainActivity).selectTab(3) }
        view.findViewById<MaterialButton>(R.id.action_expense)
            .setOnClickListener { (activity as MainActivity).openAddSheet(-1L, Tx.TYPE_EXPENSE) }
        view.findViewById<MaterialButton>(R.id.action_income)
            .setOnClickListener { (activity as MainActivity).openAddSheet(-1L, Tx.TYPE_INCOME) }
        view.findViewById<MaterialButton>(R.id.action_budget)
            .setOnClickListener { BudgetSheet().show(childFragmentManager, "budget") }
        view.findViewById<MaterialButton>(R.id.action_reports)
            .setOnClickListener { (activity as MainActivity).selectTab(2) }
        view.findViewById<MaterialButton>(R.id.see_all)
            .setOnClickListener { (activity as MainActivity).selectTab(1) }

        vm.txs.observe(viewLifecycleOwner) { txs = it; render(view) }
        vm.budgetVersion.observe(viewLifecycleOwner) { render(view) }
    }

    private fun render(view: View) {
        val group = Settings.grouping(requireContext())
        val today = Dates.today()
        val month = today.take(7)
        val expenses = txs.filter { it.type == Tx.TYPE_EXPENSE }
        val monthExpenses = expenses.filter { Dates.monthPrefix(it.date) == month }
        val spentToday = monthExpenses.filter { it.date == today }.sumOf { it.amountPaisa }
        val monthExpense = monthExpenses.sumOf { it.amountPaisa }
        val monthIncome = txs.filter {
            it.type == Tx.TYPE_INCOME && Dates.monthPrefix(it.date) == month
        }.sumOf { it.amountPaisa }
        val prevMonth = expenses.filter {
            Dates.monthPrefix(it.date) == Dates.previousMonthPrefix()
        }.sumOf { it.amountPaisa }

        val hour = LocalTime.now().hour
        view.findViewById<TextView>(R.id.greeting).text = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
        view.findViewById<TextView>(R.id.today_date).text =
            LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))

        view.findViewById<TextView>(R.id.today_amount).text = Bdt.fmt(spentToday, group)
        val budget = Settings.dailyBudget(requireContext())
        val remainingView = view.findViewById<TextView>(R.id.today_remaining)
        val warning = view.findViewById<TextView>(R.id.today_warning)
        val progress = view.findViewById<LinearProgressIndicator>(R.id.today_progress)

        if (budget > 0) {
            val left = budget - spentToday
            view.findViewById<TextView>(R.id.today_budget).text =
                "Daily budget ${Bdt.fmt(budget, group)}"
            remainingView.text = if (left >= 0) "Left ${Bdt.fmt(left, group)}"
            else "Over ${Bdt.fmt(-left, group)}"
            remainingView.setTextColor(
                androidx.core.content.ContextCompat.getColor(
                    requireContext(), if (left >= 0) R.color.income else R.color.expense
                )
            )
            val pct = (spentToday * 100 / budget).toInt().coerceIn(0, 100)
            progress.setProgress(pct, true)
            val threshold = Settings.threshold(requireContext())
            if (pct >= threshold) {
                warning.visibility = View.VISIBLE
                warning.text = if (left < 0) "Over today's budget" else "$pct% of today's budget used"
            } else warning.visibility = View.GONE
        } else {
            view.findViewById<TextView>(R.id.today_budget).text = "No daily budget set"
            remainingView.text = "Tap “Set budget”"
            remainingView.setTextColor(
                androidx.core.content.ContextCompat.getColor(requireContext(), R.color.text_secondary)
            )
            progress.setProgress(0, true)
            warning.visibility = View.GONE
        }

        view.findViewById<TextView>(R.id.month_label).text = Dates.monthLabel(month)
        view.findViewById<TextView>(R.id.month_expense).text = Bdt.fmt(monthExpense, group)
        view.findViewById<TextView>(R.id.month_income).text = Bdt.fmt(monthIncome, group)
        view.findViewById<TextView>(R.id.month_compare).text = when {
            prevMonth <= 0 -> "No previous month data"
            monthExpense <= prevMonth ->
                "${Bdt.fmt(prevMonth - monthExpense, group)} less than last month"
            else -> "${Bdt.fmt(monthExpense - prevMonth, group)} more than last month"
        }
        val top = monthExpenses.groupBy { it.category }
            .mapValues { e -> e.value.sumOf { it.amountPaisa } }
            .maxByOrNull { it.value }
        view.findViewById<TextView>(R.id.month_top).text = if (top != null)
            "Highest spending: ${top.key} · ${Bdt.fmt(top.value, group)}"
        else "No spending this month yet"

        adapter.submit(txs.sortedByDescending { it.createdAt }.take(6))
    }

    private fun confirmDelete(tx: Tx) {
        AlertDialog.Builder(requireContext())
            .setTitle("Delete transaction?")
            .setMessage("${tx.category} · ${Bdt.fmt(tx.amountPaisa, Settings.grouping(requireContext()))}")
            .setPositiveButton("Delete") { _, _ ->
                vm.delete(tx.id)
                Snackbar.make(requireView(), "Transaction deleted", Snackbar.LENGTH_LONG)
                    .setAction("Undo") { vm.add(tx) }
                    .show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
