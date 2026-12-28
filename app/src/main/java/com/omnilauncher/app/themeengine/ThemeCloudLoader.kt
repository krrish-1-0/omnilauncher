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
        val safeId = config.themeId.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "theme_${System.currentTimeMillis()}" }
        val target = File(themesCacheDir, "$safeId.json")
        val tmp = File(themesCacheDir, "$safeId.json.tmp")
        tmp.writeText(json.encodeToString(config))
        if (!tmp.renameTo(target)) {
            target.writeText(tmp.readText())
            tmp.delete()
        }
        target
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
        require(isValidHttpsUrl(urlString)) { "Only HTTPS URLs are permitted for theme downloads." }
        var currentUrl = urlString.trim()
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "application/json")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                        ?: error("Redirect ($code) missing Location header")
                    val resolved = URL(URL(currentUrl), location).toString()
                    require(isValidHttpsUrl(resolved)) { "Blocked non-HTTPS redirect target." }
                    currentUrl = resolved
                } else if (code in 200..299) {
                    val buffer = ByteArray(8 * 1024)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    conn.inputStream.use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            total += read
                            if (total > MAX_THEME_JSON_BYTES) error("Theme payload exceeded size limit.")
                            out.write(buffer, 0, read)
                        }
                    }
                    return out.toString(Charsets.UTF_8.name())
                } else {
                    error("HTTP $code")
                }
            } finally {
                conn.disconnect()
            }
        }
        error("Too many redirects while fetching theme.")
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
        private const val MAX_REDIRECTS = 5
        private const val MAX_THEME_JSON_BYTES = 2 * 1024 * 1024

        fun isValidHttpsUrl(url: String): Boolean {
            val trimmed = url.trim()
            if (!trimmed.startsWith("https://", ignoreCase = true)) return false
            return runCatching {
                val parsed = URL(trimmed)
                parsed.protocol.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
            }.getOrDefault(false)
        }
    }
}
