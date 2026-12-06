package com.mdhossain.kharcha

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Spinner
import androidx.fragment.app.activityViewModels
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.textfield.TextInputEditText

class BudgetSheet : BottomSheetDialogFragment() {

    private val vm: TxViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.sheet_budget, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        val daily = view.findViewById<TextInputEditText>(R.id.budget_daily)
        val monthly = view.findViewById<TextInputEditText>(R.id.budget_monthly)
        val threshold = view.findViewById<TextInputEditText>(R.id.budget_threshold)
        val catSpinner = view.findViewById<Spinner>(R.id.budget_category)
        val catAmount = view.findViewById<TextInputEditText>(R.id.budget_category_amount)

        fun money(paisa: Long): String =
            if (paisa > 0) "${paisa / 100}.${"%02d".format(paisa % 100)}" else ""

        daily.setText(money(Settings.dailyBudget(ctx)))
        monthly.setText(money(Settings.monthlyBudget(ctx)))
        threshold.setText(Settings.threshold(ctx).toString())

        val categories = Settings.allCategories(ctx)
        catSpinner.adapter = ArrayAdapter(ctx, android.R.layout.simple_spinner_item, categories)
            .apply { setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        view.findViewById<View>(R.id.budget_save_category).setOnClickListener {
            val paisa = Bdt.parsePaisa(catAmount.text?.toString() ?: "") ?: 0L
            val category = categories[catSpinner.selectedItemPosition]
            vm.database().setCategoryBudget(category, paisa)
            vm.budgetsChanged()
            catAmount.text?.clear()
            dismiss()
        }

        view.findViewById<View>(R.id.budget_save).setOnClickListener {
            Settings.set(ctx) {
                putLong(Settings.DAILY_BUDGET, Bdt.parsePaisa(daily.text?.toString() ?: "") ?: 0L)
                putLong(Settings.MONTHLY_BUDGET, Bdt.parsePaisa(monthly.text?.toString() ?: "") ?: 0L)
                putInt(
                    Settings.THRESHOLD,
                    (threshold.text?.toString() ?: "").toIntOrNull()?.coerceIn(1, 100) ?: 80
                )
            }
            vm.budgetsChanged()
            dismiss()
        }
    }
}
