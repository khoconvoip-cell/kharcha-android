package com.mdhossain.kharcha

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SearchView
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.textfield.TextInputEditText

class ActivityFragment : Fragment(R.layout.fragment_activity) {

    private val vm: TxViewModel by activityViewModels()
    private lateinit var adapter: TxAdapter
    private var all: List<Tx> = emptyList()
    private var query = ""
    private var typeFilter = "all"
    private var categoryFilter = "All categories"
    private var period = 0
    private var sort = 0

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        val search = view.findViewById<TextInputEditText>(R.id.activity_search)
        val count = view.findViewById<TextView>(R.id.activity_count)
        val categorySpinner = view.findViewById<Spinner>(R.id.filter_category)
        val periodSpinner = view.findViewById<Spinner>(R.id.filter_period)
        val sortSpinner = view.findViewById<Spinner>(R.id.filter_sort)

        adapter = TxAdapter(
            Settings.grouping(ctx),
            { tx -> (activity as MainActivity).openAddSheet(tx.id) },
            { tx -> confirmDelete(tx) }
        )
        view.findViewById<RecyclerView>(R.id.activity_list).apply {
            layoutManager = LinearLayoutManager(ctx)
            this.adapter = this@ActivityFragment.adapter
        }

        fun spinner(items: List<String>): ArrayAdapter<String> =
            ArrayAdapter(ctx, android.R.layout.simple_spinner_item, items).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }

        categorySpinner.adapter = spinner(listOf("All categories") + Settings.allCategories(ctx))
        periodSpinner.adapter = spinner(
            listOf("All time", "Today", "Last 7 days", "This month", "Last 30 days")
        )
        sortSpinner.adapter = spinner(listOf("Newest", "Oldest", "Highest", "Lowest"))

        search.addTextChangedListener { query = it?.toString().orEmpty().trim(); render(count) }
        view.findViewById<MaterialButtonToggleGroup>(R.id.activity_type_toggle)
            .addOnButtonCheckedListener { _, checkedId, isChecked ->
                if (!isChecked) return@addOnButtonCheckedListener
                typeFilter = when (checkedId) {
                    R.id.filter_expense -> Tx.TYPE_EXPENSE
                    R.id.filter_income -> Tx.TYPE_INCOME
                    else -> "all"
                }
                render(count)
            }
        categorySpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, i: Int, id: Long) {
                categoryFilter = p.getItemAtPosition(i) as String
                render(count)
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }
        periodSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, i: Int, id: Long) {
                period = i; render(count)
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }
        sortSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>, v: View?, i: Int, id: Long) {
                sort = i; render(count)
            }
            override fun onNothingSelected(p: AdapterView<*>) {}
        }

        vm.txs.observe(viewLifecycleOwner) { all = it; render(count) }
    }

    private fun render(count: TextView) {
        val today = Dates.today()
        var list = all.filter { tx ->
            val matchesQuery = query.isEmpty() || listOf(
                tx.category, tx.note.orEmpty(), tx.paymentMethod.orEmpty()
            ).any { it.contains(query, ignoreCase = true) }
            val matchesType = typeFilter == "all" || tx.type == typeFilter
            val matchesCategory = categoryFilter == "All categories" || tx.category == categoryFilter
            val matchesPeriod = when (period) {
                1 -> tx.date == today
                2 -> tx.date >= Dates.format(java.time.LocalDate.now().minusDays(6))
                3 -> Dates.monthPrefix(tx.date) == today.take(7)
                4 -> tx.date >= Dates.format(java.time.LocalDate.now().minusDays(29))
                else -> true
            }
            matchesQuery && matchesType && matchesCategory && matchesPeriod
        }
        list = when (sort) {
            1 -> list.sortedBy { it.createdAt }
            2 -> list.sortedByDescending { it.amountPaisa }
            3 -> list.sortedBy { it.amountPaisa }
            else -> list.sortedByDescending { it.createdAt }
        }
        val expenses = list.filter { it.type == Tx.TYPE_EXPENSE }.sumOf { it.amountPaisa }
        val income = list.filter { it.type == Tx.TYPE_INCOME }.sumOf { it.amountPaisa }
        count.text = "${list.size} transactions · ${Bdt.fmt(expenses, Settings.grouping(requireContext()))} spent · ${Bdt.fmt(income, Settings.grouping(requireContext()))} income"
        adapter.submit(list)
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
