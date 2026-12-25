package com.omnilauncher.app.themeengine

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThemeCloudLoader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val themesCacheDir: File by lazy {
        File(context.filesDir, "themes").apply { if (!exists()) mkdirs() }
    }

    private val customThemesDir: File by lazy {
        File(context.filesDir, "themes/custom").apply { if (!exists()) mkdirs() }
    }

    @Volatile
    private var bundledCache: List<ThemePackConfig>? = null

    suspend fun loadBundledThemes(): List<ThemePackConfig> = withContext(Dispatchers.IO) {
        bundledCache?.let { return@withContext it }
        val result = build50Real3DThemes()
        bundledCache = result
        result
    }

    suspend fun loadCachedThemes(): List<ThemePackConfig> = withContext(Dispatchers.IO) {
        themesCacheDir.listFiles { f -> f.isFile && f.name.endsWith(".json", true) }
            ?.sortedBy { it.name }.orEmpty()
            .mapNotNull { file -> runCatching { json.decodeFromString<ThemePackConfig>(file.readText()) }.getOrNull() }
    }

    suspend fun loadCustomThemes(): List<ThemePackConfig> = withContext(Dispatchers.IO) {
        customThemesDir.listFiles { f -> f.isFile && f.name.endsWith(".json", true) }
            ?.sortedByDescending { it.lastModified() }.orEmpty()
            .mapNotNull { file ->
                runCatching {
                    json.decodeFromString<ThemePackConfig>(file.readText()).copy(isCustom = true)
                }.getOrNull()
            }
    }

    suspend fun saveCustomTheme(config: ThemePackConfig): ThemePackConfig = withContext(Dispatchers.IO) {
        val safeId = config.themeId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "custom_${System.currentTimeMillis()}" }
        val normalized = config.copy(themeId = safeId, isCustom = true)
        val target = File(customThemesDir, "$safeId.json")
        val tmp = File(customThemesDir, "$safeId.json.tmp")
        tmp.writeText(json.encodeToString(normalized))
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
        normalized
    }

    suspend fun deleteCustomTheme(themeId: String): Boolean = withContext(Dispatchers.IO) {
        val safeId = themeId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val target = File(customThemesDir, "$safeId.json")
        if (target.exists()) target.delete() else false
    }

    suspend fun saveThemePackToCache(config: ThemePackConfig): File = withContext(Dispatchers.IO) {
        val safeId = config.themeId.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        File(themesCacheDir, "$safeId.json").apply { writeText(json.encodeToString(config)) }
    }

    suspend fun loadAllAvailableThemes(): List<ThemePackConfig> {
        val custom = loadCustomThemes()
        val bundledThemes = loadBundledThemes()
        val cached = loadCachedThemes()
        val merged = LinkedHashMap<String, ThemePackConfig>()
        custom.forEach { merged[it.themeId] = it }
        bundledThemes.forEach { if (!merged.containsKey(it.themeId)) merged[it.themeId] = it }
        cached.forEach { if (!merged.containsKey(it.themeId)) merged[it.themeId] = it }
        return merged.values.toList()
    }

    suspend fun loadThemeById(themeId: String): ThemePackConfig {
        val all = loadAllAvailableThemes()
        return all.firstOrNull { it.themeId == themeId }
            ?: all.firstOrNull { it.themeId == ThemePackConfig.default().themeId }
            ?: all.firstOrNull()
            ?: ThemePackConfig.default()
    }

    suspend fun fetchRemoteCatalog(catalogUrl: String = DEFAULT_CATALOG_URL): List<ThemeCatalogEntry> =
        withContext(Dispatchers.IO) {
            if (catalogUrl.isNotBlank()) {
                runCatching {
                    val body = performHttpGet(catalogUrl)
                    val catalog = json.decodeFromString<ThemeCatalog>(body)
                    if (catalog.themes.isNotEmpty()) return@withContext catalog.themes
                }
            }
            val bundledIds = loadBundledThemes().map { it.themeId }.toSet()
            loadAllAvailableThemes().map { pack ->
                ThemeCatalogEntry(
                    themeId = pack.themeId,
                    name = pack.name,
                    category = pack.category,
                    isDark = pack.isDark,
                    previewPrimaryHex = pack.colors.primaryAccent,
                    previewBgHex = pack.colors.background,
                    isBundled = pack.themeId in bundledIds
                )
            }
        }

    suspend fun downloadAndCacheThemePack(downloadUrl: String): Result<ThemePackConfig> =
        withContext(Dispatchers.IO) {
            runCatching {
                val config = json.decodeFromString<ThemePackConfig>(performHttpGet(downloadUrl))
                saveThemePackToCache(config)
                config
            }
        }

    private fun performHttpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 8_000
            readTimeout = 8_000
            setRequestProperty("Accept", "application/json")
        }
        return try {
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private fun t3d(
        id: String,
        name: String,
        category: String,
        isDark: Boolean,
        primary: String,
        secondary: String,
        bg: String,
        shader: AnimatedBgType,
        clockStyle: String,
        iconShape: String,
        dockStyle: String,
        speed: Float = 0.9f
    ): ThemePackConfig {
        val surface = if (isDark) "#2B0F172A" else "#CCF8FAFC"
        val textPrimary = if (isDark) "#F8FAFC" else "#0F172A"
        val textSecondary = if (isDark) "#94A3B8" else "#475569"
        val borderGlow = if (isDark) "#55${primary.removePrefix("#")}" else "#44${primary.removePrefix("#")}"
        return ThemePackConfig(
            themeId = id,
            name = name,
            category = category,
            isDark = isDark,
            layoutPreset = "CLASSIC_GRID",
            dockStyle = dockStyle,
            colors = ThemeColors(
                background = bg,
                surfaceGlass = surface,
                primaryAccent = primary,
                secondaryAccent = secondary,
                textPrimary = textPrimary,
                textSecondary = textSecondary,
                borderGlow = borderGlow
            ),
            typography = ThemeTypography(
                clockFont = when (category) {
                    "LUXURY", "NATURE" -> "serif_semibold"
                    "CYBERPUNK" -> "orbitron_bold"
                    else -> "inter_medium"
                },
                bodyFont = "inter_medium",
                clockStyle = clockStyle
            ),
            icons = ThemeIcons(
                shapeMask = iconShape,
                borderWidthDp = 0.85f,
                tintMode = if (category == "MINIMAL" && !isDark) "MONOCHROME" else "NONE",
                showLabels = true
            ),
            backgroundEffect = ThemeBackgroundEffect(
                type = "AGSL_3D_SHADER",
                assetName = id,
                interactiveParticles = true,
                animatedBgType = shader.name,
                animationSpeed = speed
            )
        )
    }

    /**
     * Curated flagship theme catalog bundled with the app.
     * Each entry pairs a real bundled artwork / photo wallpaper (assets/wallpapers/<id>.jpg)
     * with a bespoke animated light overlay and a full palette / typography / icon system.
     * Loaded from assets/theme_catalog.json (generated art pipeline) with a safe default fallback.
     */
    private suspend fun build50Real3DThemes(): List<ThemePackConfig> {
        val parsed = runCatching {
            context.assets.open(CATALOG_ASSET).bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.mapCatching { raw ->
            json.decodeFromString<List<ThemePackConfig>>(raw)
        }.getOrNull().orEmpty().filter { it.themeId.isNotBlank() && it.name.isNotBlank() }
        return parsed.ifEmpty { listOf(ThemePackConfig.default()) }
    }

    companion object {
        const val ASSETS_THEMES_DIR = "themes"
        const val CATALOG_ASSET = "theme_catalog.json"
        const val DEFAULT_CATALOG_URL = "https://raw.githubusercontent.com/omnilauncher/themes/main/catalog.json"
    }
}
