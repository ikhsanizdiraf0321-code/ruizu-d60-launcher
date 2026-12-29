package com.ruizu.d60launcher

import android.graphics.Color
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.recyclerview.widget.RecyclerView

data class LauncherMenuItem(
    val title: String,
    @DrawableRes val iconRes: Int,
    val onClick: () -> Unit
)

class MenuAdapter(
    private val items: List<LauncherMenuItem>
) : RecyclerView.Adapter<MenuAdapter.MenuViewHolder>() {

    class MenuViewHolder(val container: LinearLayout) : RecyclerView.ViewHolder(container) {
        val ivIcon: ImageView
        val tvTitle: TextView

        init {
            val d = container.context.resources.displayMetrics.density
            val iconSize = (48 * d).toInt()

            ivIcon = ImageView(container.context).apply {
                layoutParams = LinearLayout.LayoutParams(iconSize, iconSize)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            tvTitle = TextView(container.context).apply {
                textSize = 11f
                setTextColor(Color.parseColor("#FFFFFF"))
                setShadowLayer(4f, 0f, 1f, Color.parseColor("#CC000000"))
                gravity = Gravity.CENTER
                maxLines = 1
                setPadding(0, (4 * d).toInt(), 0, 0)
            }

            container.addView(ivIcon)
            container.addView(tvTitle)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MenuViewHolder {
        val d = parent.context.resources.displayMetrics.density
        val card = LinearLayout(parent.context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding((6 * d).toInt(), (10 * d).toInt(), (6 * d).toInt(), (10 * d).toInt())
            isClickable = true
            isFocusable = true
            layoutParams = RecyclerView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        return MenuViewHolder(card)
    }

    override fun onBindViewHolder(holder: MenuViewHolder, position: Int) {
        val item = items[position]
        holder.ivIcon.setImageResource(item.iconRes)
        holder.tvTitle.text = item.title
        holder.container.setOnClickListener { item.onClick() }
    }

    override fun getItemCount(): Int = items.size
}
