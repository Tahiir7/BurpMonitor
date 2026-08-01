package com.fyp.burpmonitor

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppListAdapter(
    private val apps: List<AppInfo>,
    private val onToggle: (AppInfo, Boolean) -> Unit
) : RecyclerView.Adapter<AppListAdapter.ViewHolder>() {

    class ViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
        val label: TextView = view.findViewById(R.id.tvAppLabel)
        val pkg: TextView = view.findViewById(R.id.tvPackageName)
        val checkbox: CheckBox = view.findViewById(R.id.cbMonitored)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps[position]
        holder.label.text = app.label
        holder.pkg.text = app.packageName
        holder.checkbox.setOnCheckedChangeListener(null)
        holder.checkbox.isChecked = app.isMonitored
        holder.checkbox.setOnCheckedChangeListener { _, checked ->
            app.isMonitored = checked
            onToggle(app, checked)
        }
    }

    override fun getItemCount() = apps.size
}
