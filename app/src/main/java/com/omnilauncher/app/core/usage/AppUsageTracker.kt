package com.omnilauncher.app.core.usage

import android.Manifest
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class AppUsageEntry(
    val packageName: String,
    val appLabel: String,
    val totalTimeMs: Long,
    val lastTimeUsedMs: Long
) {
    val formattedDuration: String
        get() {
            val totalMin = (totalTimeMs / 60_000L).toInt()
            val hrs = totalMin / 60
            val mins = totalMin % 60
            return when {
                hrs > 0 -> "${hrs}h ${mins}m"
                mins > 0 -> "${mins}m"
                else -> "<1m"
            }
        }
}

data class DailyWellbeingSummary(
    val hasPermission: Boolean = false,
    val totalScreenTimeMs: Long = 0L,
    val topApps: List<AppUsageEntry> = emptyList(),
    val lastUpdatedMs: Long = System.currentTimeMillis()
) {
    val formattedTotal: String
        get() {
            val totalMin = (totalScreenTimeMs / 60_000L).toInt()
            val hrs = totalMin / 60
            val mins = totalMin % 60
            return if (hrs > 0) "${hrs}h ${mins}m" else "${mins}m"
        }
}

/**
 * Real Android UsageStatsManager reader (API 26–35 safe) with proper AppOpsManager
 * MODE_DEFAULT handling and safe Usage Access Settings deep-link fallback.
 */
@Singleton
class AppUsageTracker @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return when (mode) {
            AppOpsManager.MODE_ALLOWED -> true
            AppOpsManager.MODE_DEFAULT ->
                context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) ==
                    PackageManager.PERMISSION_GRANTED
            else -> false
        }
    }

    fun openUsageAccessSettings() {
        val deepLink = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallback = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(deepLink) }.onFailure {
            runCatching { context.startActivity(fallback) }
        }
    }

    suspend fun loadTodayWellbeing(appLabelsByPkg: Map<String, String>): DailyWellbeingSummary =
        withContext(Dispatchers.IO) {
            if (!hasUsageAccess()) {
                return@withContext DailyWellbeingSummary(hasPermission = false)
            }
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext DailyWellbeingSummary(hasPermission = true)

            val now = System.currentTimeMillis()
            val startOfDay = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val stats = runCatching {
                usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startOfDay, now).orEmpty()
            }.getOrDefault(emptyList())

            // Aggregate per package (queryUsageStats can return multiple buckets per pkg)
            val byPkg = LinkedHashMap<String, Pair<Long, Long>>()
            for (item in stats) {
                val pkg = item.packageName ?: continue
                if (pkg == context.packageName || item.totalTimeInForeground < 15_000L) continue
                val prev = byPkg[pkg]
                val total = (prev?.first ?: 0L) + item.totalTimeInForeground
                val lastUsed = maxOf(prev?.second ?: 0L, item.lastTimeUsed)
                byPkg[pkg] = total to lastUsed
            }

            val pm = context.packageManager
            val entries = byPkg.entries
                .sortedByDescending { it.value.first }
                .take(15)
                .map { (pkg, pair) ->
                    val label = appLabelsByPkg[pkg] ?: runCatching {
                        val ai = pm.getApplicationInfo(pkg, 0)
                        pm.getApplicationLabel(ai).toString()
                    }.getOrDefault(pkg.substringAfterLast('.'))
                    AppUsageEntry(
                        packageName = pkg,
                        appLabel = label,
                        totalTimeMs = pair.first,
                        lastTimeUsedMs = pair.second
                    )
                }

            val totalMs = byPkg.values.sumOf { it.first }
            DailyWellbeingSummary(
                hasPermission = true,
                totalScreenTimeMs = totalMs,
                topApps = entries
            )
        }
}
