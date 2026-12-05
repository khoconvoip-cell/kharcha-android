package com.mdhossain.kharcha

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView
import androidx.core.content.ContextCompat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * ListView adapter with two row types: a day header (date + day subtotal)
 * and an expense row. Groups are emitted in descending date order.
 */
class ExpenseAdapter : BaseAdapter() {

    sealed interface Row
    data class Header(val date: String, val total: Long) : Row
    data class Item(val item: ExpenseItem) : Row

    private var rows: List<Row> = emptyList()
    private val dateFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")
    private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

    fun submit(items: List<ExpenseItem>) {
        val out = ArrayList<Row>()
        var current: String? = null
        val buf = ArrayList<ExpenseItem>()

        fun flush() {
            val c = current ?: return
            out += Header(c, buf.sumOf { it.amountPaisa })
            out += buf.map { Item(it) }
            buf.clear()
        }
        for (i in items) {
            if (i.date != current) {
                flush()
                current = i.date
            }
            buf += i
        }
        flush()
        rows = out
        notifyDataSetChanged()
    }

    /** The expense at this ListView position, or null when it's a header. */
    fun itemAt(position: Int): ExpenseItem? = (rows[position] as? Item)?.item

    override fun getCount(): Int = rows.size
    override fun getItem(position: Int): Any = rows[position]
    override fun getItemId(position: Int): Long = (rows[position] as? Item)?.item?.id ?: -1L
    override fun getViewTypeCount(): Int = 2
    override fun getItemViewType(position: Int): Int = if (rows[position] is Header) 0 else 1

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val ctx = parent.context
        return when (val r = rows[position]) {
            is Header -> {
                val v = convertView ?: LayoutInflater.from(ctx).inflate(R.layout.row_header, parent, false)
                val today = LocalDate.now()
                val label = when (r.date) {
                    today.toString() -> "Today"
                    today.minusDays(1).toString() -> "Yesterday"
                    else -> LocalDate.parse(r.date).format(dateFormat)
                }
                v.findViewById<TextView>(R.id.header_date).text = label
                v.findViewById<TextView>(R.id.header_total).text = Bdt.fmt(r.total)
                v
            }

            is Item -> {
                val v = convertView ?: LayoutInflater.from(ctx).inflate(R.layout.row_expense, parent, false)
                val i = r.item
                v.findViewById<TextView>(R.id.category).text = i.category
                val time = Instant.ofEpochMilli(i.createdAt)
                    .atZone(ZoneId.systemDefault()).toLocalTime().format(timeFormat)
                val sub = i.note?.let { "$it • $time" } ?: "at $time"
                v.findViewById<TextView>(R.id.note).text = sub
                v.findViewById<TextView>(R.id.amount).text = Bdt.fmt(i.amountPaisa)
                val dot = v.findViewById<View>(R.id.dot)
                dot.backgroundTintList = ColorStateList.valueOf(Bdt.catColor(i.category))
                v
            }
        }
    }
}
