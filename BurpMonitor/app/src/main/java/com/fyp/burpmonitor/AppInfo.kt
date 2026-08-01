package com.fyp.burpmonitor

data class AppInfo(
    val packageName: String,
    val label: String,
    var isMonitored: Boolean = false
)
