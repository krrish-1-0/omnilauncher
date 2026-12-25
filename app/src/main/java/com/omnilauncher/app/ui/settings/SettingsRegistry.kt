package com.omnilauncher.app.ui.settings

import com.omnilauncher.app.core.layout.HomeGridPolicy
import com.omnilauncher.app.data.prefs.LauncherPreferences
import com.omnilauncher.app.data.prefs.LauncherSettings

enum class SettingsGroup(val title: String) {
    APPEARANCE("Interface & Theme"),
    HOME("Home & Layout"),
    GESTURES("Controls & Gestures"),
    FOCUS("Focus & Wellbeing"),
    PRIVACY("Privacy & Hidden Space"),
    ACCESSIBILITY("Accessibility"),
    PERFORMANCE("Performance & Battery"),
    DATA("Data & Backup")
}

data class SettingsEntry(
    val id: String,
    val title: String,
    val summary: String,
    val keywords: List<String>,
    val group: SettingsGroup,
    val route: String,
    val statusProvider: (LauncherSettings) -> String? = { null }
)

/**
 * Authoritative v6 Settings Registry & token-prefix search engine.
 * Every visible entry maps to an active, wired setting or route — zero dead controls.
 */
object SettingsRegistry {

    const val ROUTE_THEME_HUB = "theme_hub"
    const val ROUTE_THEME_CREATOR = "theme_creator"
    const val ROUTE_WALLPAPER = "wallpaper_studio"
    const val ROUTE_ICON_STUDIO = "icon_studio"
    const val ROUTE_DEEP_CUSTOMIZATION = "deep_customization"
    const val ROUTE_GESTURES = "gesture_studio"
    const val ROUTE_QUICK_CONTROLS = "quick_controls"
    const val ROUTE_WELLBEING = "wellbeing"
    const val ROUTE_HIDDEN_SPACE = "hidden_space"
    const val ROUTE_BACKUP = "backup"
    const val ROUTE_SETTINGS = "settings"

    val allRoutes: Set<String> = setOf(
        ROUTE_THEME_HUB,
        ROUTE_THEME_CREATOR,
        ROUTE_WALLPAPER,
        ROUTE_ICON_STUDIO,
        ROUTE_DEEP_CUSTOMIZATION,
        ROUTE_GESTURES,
        ROUTE_QUICK_CONTROLS,
        ROUTE_WELLBEING,
        ROUTE_HIDDEN_SPACE,
        ROUTE_BACKUP,
        ROUTE_SETTINGS
    )

    fun entries(): List<SettingsEntry> = listOf(
        SettingsEntry(
            id = "appearance.interface_mode",
            title = "Interface mode",
            summary = "Choose Dark, Light, or follow System across all launcher chrome",
            keywords = listOf("dark", "light", "system", "night", "mode", "chrome", "appearance"),
            group = SettingsGroup.APPEARANCE,
            route = ROUTE_SETTINGS,
            statusProvider = {
                when (it.darkThemeMode.uppercase()) {
                    "LIGHT" -> "Light"
                    "SYSTEM" -> "System"
                    else -> "Dark"
                }
            }
        ),
        SettingsEntry(
            id = "appearance.themes",
            title = "Theme Hub",
            summary = "Browse bundled and custom themes with static cached previews",
            keywords = listOf("theme", "themes", "style", "colors", "favorites", "store"),
            group = SettingsGroup.APPEARANCE,
            route = ROUTE_THEME_HUB
        ),
        SettingsEntry(
            id = "appearance.custom_theme",
            title = "Custom Theme Creator",
            summary = "Build a custom palette, wallpaper, and clock style",
            keywords = listOf("custom", "create", "palette", "accent", "theme"),
            group = SettingsGroup.APPEARANCE,
            route = ROUTE_THEME_CREATOR
        ),
        SettingsEntry(
            id = "appearance.wallpaper",
            title = "Wallpaper Studio",
            summary = "Set launcher wallpaper, dimming, and Material You accent",
            keywords = listOf("wallpaper", "background", "photo", "dim", "material you", "dynamic"),
            group = SettingsGroup.APPEARANCE,
            route = ROUTE_WALLPAPER
        ),
        SettingsEntry(
            id = "appearance.icons",
            title = "Icon Pack Studio",
            summary = "Icon packs, shape mask, size, padding, and monochrome style",
            keywords = listOf("icon", "icons", "pack", "shape", "squircle", "monochrome"),
            group = SettingsGroup.APPEARANCE,
            route = ROUTE_ICON_STUDIO
        ),
        SettingsEntry(
            id = "home.grid_and_pages",
            title = "Home grid, dock & pages",
            summary = "Columns, rows, dock slots, Home pages (1–6), and Focus Hub page",
            keywords = listOf("grid", "columns", "rows", "dock", "pages", "layout", "home", "focus page"),
            group = SettingsGroup.HOME,
            route = ROUTE_DEEP_CUSTOMIZATION,
            statusProvider = { s ->
                val cols = HomeGridPolicy.clampColumns(s.gridColumns)
                val rows = HomeGridPolicy.clampRows(s.gridRows)
                val pages = HomeGridPolicy.pageCount(s)
                val dock = HomeGridPolicy.clampDockSlots(s.dockIconCount)
                "${cols}×${rows} grid · $dock dock · $pages pages"
            }
        ),
        SettingsEntry(
            id = "home.show_focus_page",
            title = "Show Focus Hub page",
            summary = "Place Focus Hub to the left of your first Home page",
            keywords = listOf("focus", "hub", "left", "page", "widgets", "swipe"),
            group = SettingsGroup.HOME,
            route = ROUTE_DEEP_CUSTOMIZATION,
            statusProvider = { if (it.showFocusPage) "Shown" else "Hidden" }
        ),
        SettingsEntry(
            id = "gestures.studio",
            title = "Gestures & Edge Wheel",
            summary = "Swipe down action, double-tap lock, edge wheel side, and parallax",
            keywords = listOf("gesture", "gestures", "swipe", "double tap", "lock", "edge", "wheel", "gyro"),
            group = SettingsGroup.GESTURES,
            route = ROUTE_GESTURES,
            statusProvider = { "Swipe down: ${it.swipeDownAction.lowercase().replaceFirstChar(Char::uppercase)}" }
        ),
        SettingsEntry(
            id = "controls.quick_deck",
            title = "Quick Controls",
            summary = "Direct launcher controls and Android system panel shortcuts",
            keywords = listOf("controls", "flashlight", "torch", "volume", "wifi", "bluetooth", "quick"),
            group = SettingsGroup.GESTURES,
            route = ROUTE_QUICK_CONTROLS
        ),
        SettingsEntry(
            id = "focus.wellbeing",
            title = "Focus & Digital Wellbeing",
            summary = "Launcher-only Focus Mode, timer defaults, and daily screen-time goal",
            keywords = listOf("focus", "wellbeing", "screen time", "timer", "goal", "usage"),
            group = SettingsGroup.FOCUS,
            route = ROUTE_WELLBEING,
            statusProvider = { if (it.focusModeEnabled) "Focus Mode on" else "Goal: ${it.dailyWellbeingGoalHours}h/day" }
        ),
        SettingsEntry(
            id = "privacy.hidden_space",
            title = "Hidden Space",
            summary = "Biometric-gated launcher space for hidden apps",
            keywords = listOf("hidden", "privacy", "lock", "biometric", "hide", "apps"),
            group = SettingsGroup.PRIVACY,
            route = ROUTE_HIDDEN_SPACE
        ),
        SettingsEntry(
            id = "accessibility.reduced_motion",
            title = "Reduced motion",
            summary = "Disables ambient animations, gyro parallax, press bounce, and heavy transitions",
            keywords = listOf("motion", "reduced", "accessibility", "animation", "parallax", "static"),
            group = SettingsGroup.ACCESSIBILITY,
            route = ROUTE_SETTINGS,
            statusProvider = { if (it.reducedMotionEnabled) "On" else "Off" }
        ),
        SettingsEntry(
            id = "accessibility.font_scale",
            title = "Text scale",
            summary = "Scale launcher typography from 85% to 125% alongside system font size",
            keywords = listOf("font", "text", "size", "scale", "accessibility", "large", "readable"),
            group = SettingsGroup.ACCESSIBILITY,
            route = ROUTE_DEEP_CUSTOMIZATION,
            statusProvider = { "${(it.fontScale.coerceIn(0.85f, 1.25f) * 100).toInt()}%" }
        ),
        SettingsEntry(
            id = "performance.mode",
            title = "Visual performance mode",
            summary = "Battery saver, Balanced, or High motion visual quality budget",
            keywords = listOf("performance", "battery", "saver", "eco", "balanced", "motion", "blur"),
            group = SettingsGroup.PERFORMANCE,
            route = ROUTE_SETTINGS,
            statusProvider = { LauncherPreferences.performanceModeLabel(it.performanceMode) }
        ),
        SettingsEntry(
            id = "data.backup",
            title = "Backup & Restore",
            summary = "Export or restore Home layout, settings, folders, and favorite themes",
            keywords = listOf("backup", "restore", "export", "import", "zip", "favorites", "data"),
            group = SettingsGroup.DATA,
            route = ROUTE_BACKUP
        )
    )

    fun search(query: String, settings: LauncherSettings): List<SettingsEntry> {
        val all = entries()
        val tokens = query.trim().lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (tokens.isEmpty()) return all

        return all.mapNotNull { entry ->
            val titleLower = entry.title.lowercase()
            val summaryLower = entry.summary.lowercase()
            val statusLower = entry.statusProvider(settings).orEmpty().lowercase()
            val keywordsLower = entry.keywords.joinToString(" ").lowercase()
            val haystack = "$titleLower $summaryLower $statusLower $keywordsLower"

            if (!tokens.all { haystack.contains(it) }) return@mapNotNull null

            var score = 0
            for (tok in tokens) {
                score += when {
                    titleLower == tok -> 100
                    titleLower.startsWith(tok) -> 70
                    titleLower.contains(tok) -> 45
                    entry.keywords.any { it.equals(tok, ignoreCase = true) } -> 40
                    entry.keywords.any { it.startsWith(tok, ignoreCase = true) } -> 30
                    summaryLower.contains(tok) -> 15
                    else -> 5
                }
            }
            entry to score
        }.sortedByDescending { it.second }.map { it.first }
    }
}
