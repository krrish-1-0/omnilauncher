package com.omnilauncher.app.core.search

import android.content.pm.ShortcutInfo
import com.omnilauncher.app.core.launcher.LauncherAppsManager
import com.omnilauncher.app.data.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SearchResult {
    data class MathOrUnit(val expression: String, val formattedAnswer: String) : SearchResult
    data class App(val app: AppInfo, val score: Int) : SearchResult
    data class Shortcut(val shortcut: ShortcutInfo, val label: String, val appLabel: String, val packageName: String) : SearchResult
    data class Contact(val match: ContactSearchMatch) : SearchResult
    data object ContactsPermissionNeeded : SearchResult
    data class SystemAction(val actionId: String, val title: String, val subtitle: String) : SearchResult
    data class WebSearch(val query: String) : SearchResult
}

/**
 * Universal Launcher Search Engine with fuzzy subsequence & word-initial/camelCase acronym
 * scoring, inline math/unit evaluation, app shortcuts, permission-aware contacts, and system panels.
 */
@Singleton
class UniversalSearchEngine @Inject constructor(
    private val launcherAppsManager: LauncherAppsManager,
    private val contactsSearchProvider: ContactsSearchProvider
) {
    fun hasContactsPermission(): Boolean = contactsSearchProvider.hasContactsPermission()

    suspend fun search(
        query: String,
        apps: List<AppInfo>,
        includeHidden: Boolean = false
    ): List<SearchResult> = withContext(Dispatchers.Default) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()
        val lower = trimmed.lowercase()
        val results = ArrayList<SearchResult>()

        // 1. Inline Math & Unit Conversions
        MathEvaluator.evaluate(trimmed)?.let { answer ->
            results.add(SearchResult.MathOrUnit(trimmed, answer))
        }

        // 2. Installed Apps (exact, prefix, acronym, substring & fuzzy subsequence)
        val filteredApps = apps.asSequence()
            .filter { includeHidden || !it.isHidden }
            .mapNotNull { app ->
                val displayScore = fuzzyMatchScore(lower, app.displayLabel)
                val defaultScore = if (app.defaultLabel != app.displayLabel) {
                    fuzzyMatchScore(lower, app.defaultLabel)
                } else 0
                val pkgScore = if (app.packageName.lowercase().contains(lower)) 30 else 0
                val bestScore = maxOf(displayScore, defaultScore, pkgScore)
                if (bestScore > 0) SearchResult.App(app, bestScore) else null
            }
            .sortedWith(compareByDescending<SearchResult.App> { it.score }.thenBy { it.app.displayLabel.lowercase() })
            .toList()
        results.addAll(filteredApps)

        // 3. Cached App Shortcuts
        val appLabelMap = apps.associate { it.packageName to it.displayLabel }
        launcherAppsManager.shortcutsByPackage.value.forEach { (pkg, shortcuts) ->
            val appLabel = appLabelMap[pkg] ?: pkg
            shortcuts.forEach { sc ->
                val label = sc.shortLabel?.toString() ?: sc.longLabel?.toString() ?: return@forEach
                if (fuzzyMatchScore(lower, label) >= 45 || appLabel.lowercase().contains(lower)) {
                    results.add(SearchResult.Shortcut(sc, label, appLabel, pkg))
                }
            }
        }

        // 4. Contacts Search (explicitly emits ContactsPermissionNeeded when READ_CONTACTS is denied)
        if (trimmed.length >= 2) {
            if (contactsSearchProvider.hasContactsPermission()) {
                contactsSearchProvider.searchContacts(trimmed, limit = 4).forEach { contact ->
                    results.add(SearchResult.Contact(contact))
                }
            } else {
                results.add(SearchResult.ContactsPermissionNeeded)
            }
        }

        // 5. Instant System Quick Actions (honest Android system panel wording)
        val quickActions = listOf(
            Triple("FLASHLIGHT", "Flashlight", "Turn rear camera torch on or off") to listOf("flash", "torch", "light"),
            Triple("WIFI", "Internet Settings", "Open Android connectivity panel") to listOf("wifi", "wi-fi", "internet", "data", "network"),
            Triple("BLUETOOTH", "Bluetooth Devices", "Open Android Bluetooth settings") to listOf("bluetooth", "bt", "earbuds"),
            Triple("BATTERY", "Battery Settings", "Open Android battery usage & power settings") to listOf("battery", "charge", "power"),
            Triple("DISPLAY", "Display Settings", "Open Android display & brightness settings") to listOf("display", "brightness", "screen"),
            Triple("VOLUME", "Sound & Volume Panel", "Open Android volume panel") to listOf("volume", "sound", "audio", "mute")
        )
        quickActions.forEach { (meta, keywords) ->
            if (keywords.any { it.startsWith(lower) || lower.contains(it) }) {
                results.add(SearchResult.SystemAction(meta.first, meta.second, meta.third))
            }
        }

        // 6. Web Search fallback
        results.add(SearchResult.WebSearch(trimmed))
        results
    }

    private fun fuzzyMatchScore(queryLower: String, targetOriginal: String): Int {
        if (queryLower.isEmpty() || targetOriginal.isEmpty()) return 0
        val targetLower = targetOriginal.lowercase()

        if (targetLower == queryLower) return 120
        if (targetLower.startsWith(queryLower)) return 100

        if (queryLower.length >= 2) {
            val initials = StringBuilder(8)
            for (i in targetOriginal.indices) {
                val c = targetOriginal[i]
                val isWordStart = i == 0 ||
                    targetOriginal[i - 1] == ' ' ||
                    targetOriginal[i - 1] == '-' ||
                    targetOriginal[i - 1] == '_' ||
                    (c.isUpperCase() && !targetOriginal[i - 1].isUpperCase())
                if (isWordStart && c.isLetterOrDigit()) {
                    initials.append(c.lowercaseChar())
                }
            }
            val acronym = initials.toString()
            if (acronym == queryLower) return 94
            if (acronym.startsWith(queryLower)) return 88
        }

        val idx = targetLower.indexOf(queryLower)
        if (idx >= 0) {
            val isBoundary = idx == 0 || targetLower[idx - 1] == ' '
            return if (isBoundary) 84 else 72
        }

        if (queryLower.length >= 2 && queryLower.length <= targetLower.length) {
            var qIdx = 0
            var score = 40
            var lastMatchIdx = -2
            for (tIdx in targetLower.indices) {
                if (qIdx < queryLower.length && targetLower[tIdx] == queryLower[qIdx]) {
                    if (tIdx == lastMatchIdx + 1) score += 6
                    if (tIdx == 0 || targetLower[tIdx - 1] == ' ') score += 5
                    lastMatchIdx = tIdx
                    qIdx++
                }
            }
            if (qIdx == queryLower.length) {
                return score.coerceAtMost(70)
            }
        }
        return 0
    }
}
