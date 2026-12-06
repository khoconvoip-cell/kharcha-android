package com.mdhossain.kharcha

import android.app.DatePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.os.bundleOf
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class AddTransactionSheet : BottomSheetDialogFragment() {

    private val vm: TxViewModel by activityViewModels()
    private var editingId = -1L
    private var original: Tx? = null
    private var type = Tx.TYPE_EXPENSE
    private var date = LocalDate.now()
    private var selectedCategory = ""
    private var saving = false
    private lateinit var catAdapter: CategoryAdapter

    companion object {
        fun newInstance(id: Long = -1L, presetType: String? = null): AddTransactionSheet =
            AddTransactionSheet().apply {
                arguments = bundleOf("id" to id, "type" to (presetType ?: ""))
            }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        editingId = arguments?.getLong("id", -1L) ?: -1L
        val preset = arguments?.getString("type").orEmpty()
        if (preset == Tx.TYPE_INCOME || preset == Tx.TYPE_EXPENSE) type = preset
        original = if (editingId >= 0) {
            vm.txs.value?.firstOrNull { it.id == editingId }
                ?: vm.database().all().firstOrNull { it.id == editingId }
        } else null
        original?.let {
            type = it.type
            date = Dates.isoToLocal(it.date)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_add_transaction, container, false)

    private fun categoriesFor(): List<String> {
        val custom = Settings.allCategories(requireContext()).filter {
            it !in Bdt.EXPENSE_CATEGORIES && it !in Bdt.INCOME_CATEGORIES
        }
        return if (type == Tx.TYPE_INCOME) Bdt.INCOME_CATEGORIES + custom
        else Bdt.EXPENSE_CATEGORIES + custom
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        val amount = view.findViewById<TextInputEditText>(R.id.tx_amount)
        val note = view.findViewById<TextInputEditText>(R.id.tx_note)
        val dateBtn = view.findViewById<MaterialButton>(R.id.tx_date)
        val payment = view.findViewById<Spinner>(R.id.tx_payment)
        val save = view.findViewById<MaterialButton>(R.id.tx_save)
        val toggle = view.findViewById<MaterialButtonToggleGroup>(R.id.type_toggle)

        view.findViewById<TextView>(R.id.sheet_title).text =
            if (original != null) "Edit transaction" else "Add transaction"

        toggle.check(if (type == Tx.TYPE_INCOME) R.id.toggle_income else R.id.toggle_expense)
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            type = if (checkedId == R.id.toggle_income) Tx.TYPE_INCOME else Tx.TYPE_EXPENSE
            val cats = categoriesFor()
            catAdapter.update(cats, cats.firstOrNull().orEmpty())
            selectedCategory = catAdapter.current()
        }

        catAdapter = CategoryAdapter(categoriesFor(), selectedCategory) { selectedCategory = it }
        selectedCategory = original?.category
            ?: Settings.prefs(ctx).getString(Settings.LAST_CATEGORY, null)
            ?: categoriesFor().firstOrNull().orEmpty()
        catAdapter.update(categoriesFor(), selectedCategory)

        view.findViewById<RecyclerView>(R.id.category_grid).apply {
            layoutManager = CategoryAdapter.grid(ctx)
            adapter = catAdapter
        }

        val methods = listOf("Cash", "Card", "Bank transfer", "Mobile banking", "Other")
        payment.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_item, methods)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        val pmIndex = methods.indexOf(original?.paymentMethod)
        if (pmIndex >= 0) payment.setSelection(pmIndex)

        original?.let {
            amount.setText("${it.amountPaisa / 100}.${"%02d".format(it.amountPaisa % 100)}")
            note.setText(it.note.orEmpty())
        }

        fun updateDate() {
            dateBtn.text = if (date == LocalDate.now()) "Today"
            else date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
        }
        updateDate()
        dateBtn.setOnClickListener {
            DatePickerDialog(
                ctx,
                { _, y, m, d -> date = LocalDate.of(y, m + 1, d); updateDate() },
                date.year, date.monthValue - 1, date.dayOfMonth
            ).show()
        }

        save.setOnClickListener {
            if (saving) return@setOnClickListener
            val paisa = Bdt.parsePaisa(amount.text?.toString() ?: "")
            if (paisa == null || paisa <= 0) {
                amount.error = "Enter a valid amount"
                amount.requestFocus()
                return@setOnClickListener
            }
            saving = true
            save.isEnabled = false

            val tx = Tx(
                id = editingId,
                date = Dates.format(date),
                amountPaisa = paisa,
                category = selectedCategory.ifEmpty { categoriesFor().firstOrNull().orEmpty() },
                note = note.text?.toString()?.trim()?.ifEmpty { null },
                paymentMethod = methods[payment.selectedItemPosition],
                type = type,
                createdAt = original?.createdAt ?: System.currentTimeMillis()
            )
            val isNew = original == null
            val newId: Long
            if (isNew) {
                newId = vm.add(tx.copy(id = 0L))
            } else {
                vm.update(tx)
                newId = tx.id
            }
            Settings.set(ctx) { putString(Settings.LAST_CATEGORY, tx.category) }

            com.google.android.material.snackbar.Snackbar.make(
                view, "Transaction saved", com.google.android.material.snackbar.Snackbar.LENGTH_LONG
            ).setAction("Undo") {
                if (isNew) vm.delete(newId) else original?.let { vm.update(it) }
            }.show()
            dismiss()
        }
    }
}
