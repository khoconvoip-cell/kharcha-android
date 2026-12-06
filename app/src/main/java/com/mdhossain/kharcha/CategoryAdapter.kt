package com.mdhossain.kharcha

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class CategoryAdapter(
    private var items: List<String>,
    private var selected: String,
    private val onSelect: (String) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.VH>() {

    fun current(): String = selected

    fun update(newItems: List<String>, newSelected: String) {
        items = newItems
        selected = if (newSelected in newItems) newSelected else newItems.firstOrNull() ?: ""
        notifyDataSetChanged()
    }

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val root: View = v.findViewById(R.id.chip_root)
        val letter: TextView = v.findViewById(R.id.letter)
        val label: TextView = v.findViewById(R.id.label)
    }

    override fun onCreateViewHolder(parent: ViewGroup, type: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_category_chip, parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val name = items[position]
        val isSelected = name == selected
        // Bdt.color returns a raw ARGB colour int, so it is used directly.
        // Never pass it to ContextCompat.getColor(), which expects a resource ID.
        val color = Bdt.color(name)
        holder.letter.text = Bdt.initial(name)
        holder.label.text = name
        holder.root.backgroundTintList = android.content.res.ColorStateList.valueOf(
            if (isSelected) color else ContextCompat.getColor(
                holder.itemView.context, R.color.surface_variant
            )
        )
        holder.letter.setTextColor(
            if (isSelected) android.graphics.Color.WHITE
            else ContextCompat.getColor(holder.itemView.context, R.color.text)
        )
        holder.itemView.setOnClickListener {
            selected = name
            notifyDataSetChanged()
            onSelect(name)
        }
    }

    override fun getItemCount() = items.size

    companion object {
        fun grid(context: android.content.Context): GridLayoutManager =
            GridLayoutManager(context, 4)
    }
}
