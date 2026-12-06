package com.mdhossain.kharcha

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView

/** Grouped transaction list: day headers, rows, and an empty state. */
class TxAdapter(
    private val grouping: Boolean,
    private val onClick: (Tx) -> Unit,
    private val onLongClick: (Tx) -> Unit,
    private val emptyMessage: String = "No transactions yet\nTap + to add your first"
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private sealed interface Entry {
        data class Day(val date: String, val total: Long) : Entry
        data class TxRow(val tx: Tx) : Entry
        data object Empty : Entry
    }

    private var entries: List<Entry> = emptyList()

    fun submit(txs: List<Tx>) {
        val out = ArrayList<Entry>()
        var lastDate = ""
        var dayTotal = 0L
        for (tx in txs) {
            if (tx.date != lastDate) {
                if (lastDate.isNotEmpty()) out += Entry.Day(lastDate, dayTotal)
                lastDate = tx.date
                dayTotal = 0L
            }
            dayTotal += if (tx.type == Tx.TYPE_INCOME) tx.amountPaisa else -tx.amountPaisa
            out += Entry.TxRow(tx)
        }
        if (lastDate.isNotEmpty()) out += Entry.Day(lastDate, dayTotal)
        if (out.isEmpty()) out += Entry.Empty
        entries = out
        notifyDataSetChanged()
    }

    private class RowHolder(v: View) : RecyclerView.ViewHolder(v) {
        val icon: TextView = v.findViewById(R.id.category_icon)
        val title: TextView = v.findViewById(R.id.title)
        val subtitle: TextView = v.findViewById(R.id.subtitle)
        val amount: TextView = v.findViewById(R.id.amount)
    }

    private class DayHolder(v: View) : RecyclerView.ViewHolder(v) {
        val label: TextView = v.findViewById(R.id.day_label)
        val total: TextView = v.findViewById(R.id.day_total)
    }

    private class EmptyHolder(v: View) : RecyclerView.ViewHolder(v) {
        val text: TextView = v.findViewById(R.id.empty_text)
    }

    override fun getItemViewType(position: Int) = when (entries[position]) {
        is Entry.Day -> 0
        is Entry.TxRow -> 1
        is Entry.Empty -> 2
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return when (type) {
            0 -> DayHolder(inf.inflate(R.layout.item_day_header, parent, false))
            1 -> RowHolder(inf.inflate(R.layout.item_tx, parent, false))
            else -> EmptyHolder(inf.inflate(R.layout.item_empty, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val entry = entries[position]) {
            is Entry.Day -> with(holder as DayHolder) {
                label.text = Dates.label(entry.date)
                total.text = Bdt.fmt(entry.total, grouping)
            }

            is Entry.TxRow -> with(holder as RowHolder) {
                val tx = entry.tx
                val income = tx.type == Tx.TYPE_INCOME
                val c = ContextCompat.getColor(itemView.context, Bdt.color(tx.category))
                icon.text = Bdt.initial(tx.category)
                icon.backgroundTintList = android.content.res.ColorStateList.valueOf(c)
                icon.setTextColor(Color.WHITE)
                title.text = tx.category
                subtitle.text = buildString {
                    append(tx.note ?: "No note")
                    tx.paymentMethod?.let { append(" • ").append(it) }
                }
                amount.text = (if (income) "+ " else "- ") + Bdt.fmt(tx.amountPaisa, grouping)
                amount.setTextColor(
                    ContextCompat.getColor(
                        itemView.context,
                        if (income) R.color.income else R.color.expense
                    )
                )
                itemView.setOnClickListener { onClick(tx) }
                itemView.setOnLongClickListener { onLongClick(tx); true }
            }

            is Entry.Empty -> (holder as EmptyHolder).text.text = emptyMessage
        }
    }

    override fun getItemCount() = entries.size
}
