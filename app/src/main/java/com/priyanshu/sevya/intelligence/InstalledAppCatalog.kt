package com.priyanshu.sevya.intelligence

import android.content.Context
import android.content.Intent

data class InstalledApp(
    val label: String,
    val packageName: String
)

/** Lightweight local index of launchable apps; no app data is inspected. */
class InstalledAppCatalog(context: Context) {
    private val packageManager = context.packageManager

    fun listLaunchableApps(): List<InstalledApp> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(intent, 0)
            .mapNotNull { info ->
                val packageName = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(packageManager)?.toString()?.trim().orEmpty()
                if (label.isBlank()) null else InstalledApp(label, packageName)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun find(query: String): InstalledApp? {
        val q = query.trim().lowercase()
        if (q.isBlank()) return null
        val apps = listLaunchableApps()
        return apps.firstOrNull { it.label.equals(q, true) }
            ?: apps.firstOrNull { it.label.lowercase().contains(q) }
            ?: apps.firstOrNull { it.packageName.substringAfterLast('.').contains(q) }
    }
}
