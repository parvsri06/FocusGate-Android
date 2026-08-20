package com.example.focusgate

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper

/**
 * Launchable apps on the device, with labels and icons.
 *
 * Loading these means hitting PackageManager once per app, which is far too slow for
 * the main thread, so [load] always runs off it. Results are cached for the process
 * lifetime — the dashboard and the picker both want the same list.
 */
object InstalledApps {

    class Entry(val label: String, val packageName: String, val icon: Drawable)

    @Volatile
    private var cache: List<Entry>? = null

    /** Already-loaded list, or null if nothing has loaded it yet. */
    fun cached(): List<Entry>? = cache

    /** Loads on a background thread and delivers the result on the main thread. */
    fun load(context: Context, onLoaded: (List<Entry>) -> Unit) {
        cache?.let {
            onLoaded(it)
            return
        }
        val appContext = context.applicationContext
        Thread {
            val pm = appContext.packageManager
            val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val entries = pm.queryIntentActivities(query, 0)
                .asSequence()
                .map { it.activityInfo.applicationInfo }
                .filter { it.packageName != appContext.packageName }
                .distinctBy { it.packageName }
                .map { Entry(pm.getApplicationLabel(it).toString(), it.packageName, pm.getApplicationIcon(it)) }
                .sortedBy { it.label.lowercase() }
                .toList()
            cache = entries
            Handler(Looper.getMainLooper()).post { onLoaded(entries) }
        }.start()
    }

    /** Human-readable labels for the given packages, falling back to the package name. */
    fun labelsFor(packages: Set<String>): List<String> {
        val byPackage = cache?.associateBy { it.packageName }
        return packages.map { byPackage?.get(it)?.label ?: it }.sorted()
    }
}
