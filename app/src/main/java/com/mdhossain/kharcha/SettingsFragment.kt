package com.mdhossain.kharcha

import android.os.Bundle
import android.os.Environment
import android.view.View
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.google.android.material.materialswitch.MaterialSwitch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    private val vm: TxViewModel by activityViewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        val themeGroup = view.findViewById<RadioGroup>(R.id.theme_group)
        val grouping = view.findViewById<MaterialSwitch>(R.id.switch_grouping)
        val budgetText = view.findViewById<TextView>(R.id.settings_budget)
        val categoryText = view.findViewById<TextView>(R.id.settings_categories)
        val versionText = view.findViewById<TextView>(R.id.settings_version)

        // Read from the manifest so the footer cannot drift from the installed build.
        versionText.text = try {
            @Suppress("DEPRECATION")
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            "খরচ Kharcha v${info.versionName} · offline-first · made in Bangladesh"
        } catch (_: Exception) {
            "খরচ Kharcha · offline-first · made in Bangladesh"
        }

        themeGroup.check(
            when (Settings.themeSetting(ctx)) {
                1 -> R.id.theme_light
                2 -> R.id.theme_dark
                else -> R.id.theme_system
            }
        )
        themeGroup.setOnCheckedChangeListener { _, id ->
            val mode = when (id) {
                R.id.theme_light -> 1
                R.id.theme_dark -> 2
                else -> 0
            }
            Settings.set(ctx) { putInt(Settings.THEME, mode) }
            AppCompatDelegate.setDefaultNightMode(Settings.themeMode(ctx))
        }

        grouping.isChecked = Settings.grouping(ctx)
        grouping.setOnCheckedChangeListener { _, checked ->
            Settings.set(ctx) { putBoolean(Settings.GROUPING, checked) }
        }

        fun refreshSummary() {
            val group = Settings.grouping(ctx)
            budgetText.text = "Daily ${Bdt.fmt(Settings.dailyBudget(ctx), group)} · " +
                "Monthly ${Bdt.fmt(Settings.monthlyBudget(ctx), group)} · " +
                "Warn at ${Settings.threshold(ctx)}%"
            val custom = ctx.getSharedPreferences(Settings.PREFS, 0)
                .getStringSet(Settings.CATEGORIES, emptySet()).orEmpty()
            categoryText.text = if (custom.isEmpty()) "No custom categories yet"
            else "Custom: ${custom.sorted().joinToString(", ")}"
        }
        refreshSummary()

        view.findViewById<View>(R.id.settings_budgets).setOnClickListener {
            BudgetSheet().show(childFragmentManager, "budget")
        }
        vm.budgetVersion.observe(viewLifecycleOwner) { refreshSummary() }

        view.findViewById<View>(R.id.add_category).setOnClickListener {
            val field = android.widget.EditText(ctx)
            field.hint = "Category name"
            AlertDialog.Builder(ctx)
                .setTitle("Add category")
                .setView(field)
                .setPositiveButton("Add") { _, _ ->
                    Settings.addCategory(ctx, field.text.toString())
                    refreshSummary()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
        view.findViewById<View>(R.id.remove_category).setOnClickListener {
            val custom = ctx.getSharedPreferences(Settings.PREFS, 0)
                .getStringSet(Settings.CATEGORIES, emptySet()).orEmpty().sorted().toTypedArray()
            if (custom.isEmpty()) {
                Toast.makeText(ctx, "No custom categories to remove", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            AlertDialog.Builder(ctx)
                .setTitle("Remove category")
                .setItems(custom) { _, i ->
                    Settings.removeCategory(ctx, custom[i])
                    refreshSummary()
                }
                .show()
        }

        view.findViewById<View>(R.id.export_csv).setOnClickListener {
            val rows = vm.database().all()
            val sb = StringBuilder("Date,Type,Category,Amount (BDT),Note,Payment method\n")
            rows.forEach {
                fun csv(v: String?) = "\"${(v ?: "").replace("\"", "\"\"")}\""
                sb.append(csv(it.date)).append(',')
                    .append(csv(it.type)).append(',')
                    .append(csv(it.category)).append(',')
                    .append("${it.amountPaisa / 100.0}").append(',')
                    .append(csv(it.note)).append(',')
                    .append(csv(it.paymentMethod)).append('\n')
            }
            val file = writeFile("kharcha-transactions.csv", sb.toString())
            Toast.makeText(
                ctx,
                if (file != null) "CSV exported to ${file.name}" else "Export failed",
                Toast.LENGTH_LONG
            ).show()
        }

        view.findViewById<View>(R.id.backup_json).setOnClickListener {
            val arr = JSONArray()
            vm.database().all().forEach {
                arr.put(JSONObject()
                    .put("id", it.id)
                    .put("date", it.date)
                    .put("amountPaisa", it.amountPaisa)
                    .put("category", it.category)
                    .put("note", it.note.orEmpty())
                    .put("paymentMethod", it.paymentMethod.orEmpty())
                    .put("type", it.type)
                    .put("createdAt", it.createdAt))
            }
            val json = JSONObject().put("app", "kharcha").put("version", 2)
                .put("transactions", arr).toString(2)
            val file = writeFile("kharcha-backup.json", json)
            Toast.makeText(
                ctx,
                if (file != null) "Backup saved as ${file.name}" else "Backup failed",
                Toast.LENGTH_LONG
            ).show()
        }

        view.findViewById<View>(R.id.restore_json).setOnClickListener {
            val file = File(dataDir(), "kharcha-backup.json")
            if (!file.exists()) {
                Toast.makeText(ctx, "No backup found", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                val arr = JSONObject(file.readText()).getJSONArray("transactions")
                val list = (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    Tx(
                        id = o.optLong("id"),
                        date = o.getString("date"),
                        amountPaisa = o.getLong("amountPaisa"),
                        category = o.getString("category"),
                        note = o.optString("note").ifEmpty { null },
                        paymentMethod = o.optString("paymentMethod").ifEmpty { null },
                        type = o.optString("type", Tx.TYPE_EXPENSE),
                        createdAt = o.optLong("createdAt", System.currentTimeMillis())
                    )
                }
                AlertDialog.Builder(ctx)
                    .setTitle("Restore ${list.size} transactions?")
                    .setMessage("This replaces all transactions currently on this device.")
                    .setPositiveButton("Restore") { _, _ -> vm.restore(list) }
                    .setNegativeButton("Cancel", null)
                    .show()
            } catch (e: Exception) {
                Toast.makeText(ctx, "Backup file is invalid", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dataDir(): File =
        requireContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: requireContext().filesDir

    private fun writeFile(name: String, content: String): File? = try {
        val dir = dataDir()
        if (!dir.exists()) dir.mkdirs()
        File(dir, name).apply { writeText(content) }
    } catch (e: Exception) {
        null
    }
}
