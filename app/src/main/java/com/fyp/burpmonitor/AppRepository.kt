package com.fyp.burpmonitor

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager

object AppRepository {

    private const val PREFS = "burp_monitor_prefs"
    private const val KEY_MONITORED = "monitored_packages"

    /** Returns all user-installed (non-system) apps, sorted by label. */
    fun getInstalledApps(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val monitored = getMonitoredPackages(context)

        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .map { appInfo ->
                AppInfo(
                    packageName = appInfo.packageName,
                    label = pm.getApplicationLabel(appInfo).toString(),
                    isMonitored = monitored.contains(appInfo.packageName)
                )
            }
            .sortedBy { it.label.lowercase() }

        return apps
    }

    fun getMonitoredPackages(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_MONITORED, emptySet()) ?: emptySet()
    }

    fun setMonitoredPackages(context: Context, packages: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_MONITORED, packages).apply()
    }

    fun toggleMonitored(context: Context, packageName: String, monitored: Boolean) {
        val current = getMonitoredPackages(context).toMutableSet()
        if (monitored) current.add(packageName) else current.remove(packageName)
        setMonitoredPackages(context, current)
    }
}
