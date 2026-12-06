package com.mdhossain.kharcha

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.github.mikephil.charting.charts.BarChart
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.charts.PieChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.data.Entry
import com.github.mikephil.charting.data.LineData
import com.github.mikephil.charting.data.LineDataSet
import com.github.mikephil.charting.data.PieData
import com.github.mikephil.charting.data.PieDataSet
import com.github.mikephil.charting.data.PieEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class InsightsFragment : Fragment(R.layout.fragment_insights) {

    private val vm: TxViewModel by activityViewModels()
    private var txs: List<Tx> = emptyList()
    private var period = 1 // 0 week, 1 month, 2 year

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val toggle = view.findViewById<com.google.android.material.button.MaterialButtonToggleGroup>(
            R.id.insights_period
        )
        toggle.check(R.id.period_month)
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            period = when (checkedId) {
                R.id.period_week -> 0
                R.id.period_year -> 2
                else -> 1
            }
            render(view)
        }
        vm.txs.observe(viewLifecycleOwner) { txs = it; render(view) }
    }

    private fun daysInPeriod(): Int = when (period) { 0 -> 7; 1 -> 30; else -> 365 }

    private fun render(view: View) {
        val ctx = requireContext()
        val group = Settings.grouping(ctx)
        val primary = ContextCompat.getColor(ctx, R.color.primary)
        val secondary = ContextCompat.getColor(ctx, R.color.text_secondary)
        val surface = ContextCompat.getColor(ctx, R.color.surface)

        val expenses = txs.filter { it.type == Tx.TYPE_EXPENSE }
        val today = LocalDate.now()
        val from = today.minusDays((daysInPeriod() - 1).toLong())
        val inPeriod = expenses.filter {
            val d = LocalDate.parse(it.date)
            !d.isBefore(from) && !d.isAfter(today)
        }
        val total = inPeriod.sumOf { it.amountPaisa }
        val byDay = inPeriod.groupBy { it.date }.mapValues { e -> e.value.sumOf { it.amountPaisa } }

        view.findViewById<TextView>(R.id.insight_total_label).text = when (period) {
            0 -> "Spending this week"
            1 -> "Spending this month"
            else -> "Spending this year"
        }
        view.findViewById<TextView>(R.id.insight_total).text = Bdt.fmt(total, group)
        view.findViewById<TextView>(R.id.insight_average).text =
            Bdt.fmt(if (byDay.isEmpty()) 0 else total / byDay.size, group)
        val topDay = byDay.maxByOrNull { it.value }
        view.findViewById<TextView>(R.id.insight_highest_day).text = if (topDay == null) "—"
        else "${Dates.label(topDay.key)} · ${Bdt.fmt(topDay.value, group)}"

        // Daily / monthly bars
        val barChart = view.findViewById<BarChart>(R.id.daily_chart)
        val barEmpty = view.findViewById<TextView>(R.id.daily_chart_empty)
        val labels: List<String>
        val values: List<Long>
        if (period == 2) {
            val fmt = DateTimeFormatter.ofPattern("MMM")
            labels = (11 downTo 0).map { today.minusMonths(it.toLong()).format(fmt) }
            values = labels.mapIndexed { i, _ ->
                val prefix = Dates.format(today.minusMonths((11 - i).toLong())).take(7)
                expenses.filter { Dates.monthPrefix(it.date) == prefix }.sumOf { it.amountPaisa }
            }
            view.findViewById<TextView>(R.id.daily_chart_title).text = "Monthly spending"
        } else {
            labels = (daysInPeriod() - 1 downTo 0).map {
                today.minusDays(it.toLong()).format(DateTimeFormatter.ofPattern("d MMM"))
            }
            values = labels.mapIndexed { i, _ ->
                byDay[Dates.format(today.minusDays((daysInPeriod() - 1 - i).toLong()))] ?: 0L
            }
            view.findViewById<TextView>(R.id.daily_chart_title).text = "Daily spending"
        }
        if (values.all { it == 0L }) {
            barChart.visibility = View.GONE
            barEmpty.visibility = View.VISIBLE
        } else {
            barChart.visibility = View.VISIBLE
            barEmpty.visibility = View.GONE
            val entries = values.mapIndexed { i, v -> BarEntry(i.toFloat(), v / 100f) }
            val set = BarDataSet(entries, "Spending").apply {
                color = primary
                valueTextColor = secondary
                setDrawValues(false)
            }
            barChart.apply {
                data = BarData(set)
                description.isEnabled = false
                legend.isEnabled = false
                setDrawGridBackground(false)
                axisRight.isEnabled = false
                axisLeft.setDrawGridLines(false)
                axisLeft.textColor = secondary
                xAxis.position = XAxis.XAxisPosition.BOTTOM
                xAxis.setDrawGridLines(false)
                xAxis.textColor = secondary
                xAxis.valueFormatter = IndexAxisValueFormatter(labels)
                xAxis.labelCount = if (period == 0) 7 else 6
                animateY(400)
                invalidate()
            }
        }

        // Six-month trend
        val trend = view.findViewById<LineChart>(R.id.trend_chart)
        val trendLabels = (5 downTo 0).map {
            today.minusMonths(it.toLong()).format(DateTimeFormatter.ofPattern("MMM"))
        }
        val trendValues = trendLabels.mapIndexed { i, _ ->
            val prefix = Dates.format(today.minusMonths((5 - i).toLong())).take(7)
            expenses.filter { Dates.monthPrefix(it.date) == prefix }.sumOf { it.amountPaisa } / 100f
        }
        val lineSet = LineDataSet(trendValues.mapIndexed { i, v -> Entry(i.toFloat(), v) }, "Monthly")
            .apply {
                color = primary
                lineWidth = 2.5f
                setCircleColor(primary)
                circleRadius = 3.5f
                setDrawValues(false)
                setFillColor(primary)
                setDrawFilled(true)
                fillAlpha = 30
            }
        trend.apply {
            data = LineData(lineSet)
            description.isEnabled = false
            legend.isEnabled = false
            setDrawGridBackground(false)
            axisRight.isEnabled = false
            axisLeft.setDrawGridLines(false)
            axisLeft.textColor = secondary
            xAxis.position = XAxis.XAxisPosition.BOTTOM
            xAxis.setDrawGridLines(false)
            xAxis.textColor = secondary
            xAxis.valueFormatter = IndexAxisValueFormatter(trendLabels)
            animateX(400)
            invalidate()
        }

        // Category donut
        val pie = view.findViewById<PieChart>(R.id.category_chart)
        val pieEmpty = view.findViewById<TextView>(R.id.category_empty)
        val cats = inPeriod.groupBy { it.category }
            .mapValues { e -> e.value.sumOf { it.amountPaisa } }
            .toList().sortedByDescending { it.second }
        if (cats.isEmpty()) {
            pie.visibility = View.GONE
            pieEmpty.visibility = View.VISIBLE
            view.findViewById<TextView>(R.id.insight_top_category).text = ""
        } else {
            pie.visibility = View.VISIBLE
            pieEmpty.visibility = View.GONE
            val top = cats.take(5).toMutableList()
            if (cats.size > 5) top += "Other" to cats.drop(5).sumOf { it.second }
            val pieEntries = top.map { PieEntry(it.second / 100f, it.first) }
            val pieSet = PieDataSet(pieEntries, "").apply {
                colors = top.map { Bdt.color(it.first) }.toMutableList()
                sliceSpace = 2f
                setDrawValues(false)
            }
            pie.apply {
                data = PieData(pieSet)
                description.isEnabled = false
                legend.textColor = secondary
                legend.textSize = 11f
                holeRadius = 55f
                setHoleColor(surface)
                transparentCircleRadius = 60f
                animateY(500)
                invalidate()
            }
            view.findViewById<TextView>(R.id.insight_top_category).text =
                "Highest spending: ${cats.first().first} · ${Bdt.fmt(cats.first().second, group)}"
        }
    }
}
