package com.ruizu.d60launcher

import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class LauncherMenuItem(
    val title: String,
    val icon: String,
    val onClick: () -> Unit
)

class MenuAdapter(
    private val items: List<LauncherMenuItem>
) : RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {

    class MenuViewHolder(val container: LinearLayout) : RecyclerView.ViewHolder(container) {
        val tvIcon = TextView(container.context).apply {
            textSize = 24f
            gravity = Gravity.CENTER
        }
        val tvTitle = TextView(container.context).apply {
            textSize = 13f
            setTextColor(Color.parseColor("#E6EDF3"))
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }

        init {
            container.addView(tvIcon)
            container.addView(tvTitle)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val card = LinearLayout(parent.context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(12, 18, 12, 18)
            setBackgroundColor(Color.parseColor("#161B22"))
            isClickable = true
            isFocusable = true
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(6, 6, 6, 6)
            }
        }
        return MenuViewHolder(card)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        val item = items[position]
        holder.tvIcon.text = item.icon
        holder.tvTitle.text = item.title
        holder.container.setOnClickListener { item.onClick() }
    }

    override fun getItemCount(): Int = items.size
}
