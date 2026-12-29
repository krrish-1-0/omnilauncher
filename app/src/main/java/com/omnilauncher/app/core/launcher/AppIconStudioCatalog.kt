package com.omnilauncher.app.core.launcher

import android.content.Context
import android.graphics.*
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class StudioIconEntry(
    val index: Int = 0,
    val id: String,
    val name: String,
    val category: String,
    val material: String = "Liquid Glass",
    val primaryColor: String = "#38BDF8",
    val secondaryColor: String = "#1D4ED8",
    val assetPath: String,
    val monochromePath: String = "",
    val packages: List<String> = emptyList()
)

@Serializable
data class StudioIconCatalogPayload(
    val collectionId: String = "BUILTIN_LOOM_STUDIO_30",
    val collectionName: String = "Loom Studio 30",
    val version: Int = 1,
    val icons: List<StudioIconEntry> = emptyList(),
    val socialBonusIcons: List<StudioIconEntry> = emptyList(),
    val packageMappings: Map<String, String> = emptyMap()
)

/**
 * Runtime loader, package mapper, and persistent per-app override manager for
 * Loom's 30-App Icon Studio collection (+ 30 bonus social/media icons).
 *
 * Persists user per-app icon selections and previous-icon history across launcher restarts
 * via SharedPreferences so Restore Previous / Reset to Original work instantaneously.
 */
@Singleton
class AppIconStudioCatalog @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    @Volatile
    private var cachedCatalog: StudioIconCatalogPayload? = null

    fun getCatalog(): StudioIconCatalogPayload {
        cachedCatalog?.let { return it }
        val loaded = runCatching {
            context.assets.open(CATALOG_ASSET_PATH).bufferedReader().use { it.readText() }
        }.mapCatching { raw ->
            json.decodeFromString<StudioIconCatalogPayload>(raw)
        }.getOrElse {
            StudioIconCatalogPayload()
        }
        cachedCatalog = loaded
        return loaded
    }

    fun getPrimary30Icons(): List<StudioIconEntry> = getCatalog().icons

    fun getAllIcons(): List<StudioIconEntry> {
        val c = getCatalog()
        return c.icons + c.socialBonusIcons
    }

    /**
     * Resolves an installed app's package name to a Studio icon asset path, checking:
     * 1. Explicit per-app user override saved in SharedPreferences
     * 2. Exact package name mapping from `icon_catalog.json` (all 30 primary + 30 social apps)
     * 3. Smart package-name keyword heuristic for OEM variants (e.g. dialer, camera, clock, gallery)
     */
    fun resolveAssetPathForPackage(packageName: String, includeAutoMapping: Boolean): String? {
        val overridePath = prefs.getString(overrideKey(packageName), null)
        if (!overridePath.isNullOrBlank()) return overridePath

        if (!includeAutoMapping) return null
        val catalog = getCatalog()
        catalog.packageMappings[packageName]?.let { return it }

        val lower = packageName.lowercase()
        return when {
            "dialer" in lower || "telecom" in lower || ".phone" in lower -> "app_icon_studio/icons/phone.png"
            "messaging" in lower || ".mms" in lower || ".sms" in lower -> "app_icon_studio/icons/messages.png"
            "contacts" in lower -> "app_icon_studio/icons/contacts.png"
            "camera" in lower -> "app_icon_studio/icons/camera.png"
            "gallery" in lower || "photos" in lower -> "app_icon_studio/icons/photos.png"
            "chrome" in lower || "browser" in lower || "firefox" in lower -> "app_icon_studio/icons/browser.png"
            lower == "com.android.settings" -> "app_icon_studio/icons/settings.png"
            "calendar" in lower -> "app_icon_studio/icons/calendar.png"
            "clock" in lower || "alarm" in lower -> "app_icon_studio/icons/clock.png"
            "calc" in lower -> "app_icon_studio/icons/calculator.png"
            "myfiles" in lower || "filemanager" in lower || "documentsui" in lower || "nbu.files" in lower -> "app_icon_studio/icons/file_manager.png"
            "downloads" in lower -> "app_icon_studio/icons/downloads.png"
            "music" in lower || "audioplayer" in lower -> "app_icon_studio/icons/music_player.png"
            "video" in lower || "vlc" in lower -> "app_icon_studio/icons/video_player.png"
            "maps" in lower || "waze" in lower -> "app_icon_studio/icons/maps.png"
            "weather" in lower -> "app_icon_studio/icons/weather.png"
            "notes" in lower || "keep" in lower -> "app_icon_studio/icons/notes.png"
            "mail" in lower || "outlook" in lower -> "app_icon_studio/icons/email.png"
            "vending" in lower || "samsungapps" in lower -> "app_icon_studio/icons/app_store.png"
            "wallet" in lower || "pay" in lower || "paisa" in lower -> "app_icon_studio/icons/wallet.png"
            "security" in lower || "safetyhub" in lower -> "app_icon_studio/icons/security.png"
            "bitwarden" in lower || "1password" in lower || "keepass" in lower -> "app_icon_studio/icons/password_manager.png"
            "recorder" in lower || "voicenote" in lower -> "app_icon_studio/icons/voice_recorder.png"
            "compass" in lower -> "app_icon_studio/icons/compass.png"
            "flashlight" in lower || "torch" in lower -> "app_icon_studio/icons/flashlight.png"
            "fitness" in lower || "shealth" in lower || "workout" in lower -> "app_icon_studio/icons/fitness.png"
            "bard" in lower || "chatgpt" in lower || "claude" in lower || "perplexity" in lower -> "app_icon_studio/icons/ai_assistant.png"
            "games" in lower || "gamehome" in lower -> "app_icon_studio/icons/gaming.png"
            "drive" in lower || "dropbox" in lower || "skydrive" in lower -> "app_icon_studio/icons/cloud_storage.png"
            else -> null
        }
    }

    fun getPerAppOverride(packageName: String): String? =
        prefs.getString(overrideKey(packageName), null)

    fun hasPreviousOverride(packageName: String): Boolean =
        prefs.contains(previousKey(packageName))

    /**
     * Assigns a Studio asset path (or `file://...` imported custom icon path) to [packageName],
     * recording the previous value so the user can restore it with one tap.
     */
    fun assignIconToPackage(packageName: String, assetOrFilePath: String) {
        val prev = prefs.getString(overrideKey(packageName), "") ?: ""
        prefs.edit()
            .putString(previousKey(packageName), prev)
            .putString(overrideKey(packageName), assetOrFilePath)
            .apply()
    }

    fun resetPackageToOriginal(packageName: String) {
        val prev = prefs.getString(overrideKey(packageName), "") ?: ""
        prefs.edit()
            .putString(previousKey(packageName), prev)
            .remove(overrideKey(packageName))
            .apply()
    }

    fun restorePreviousForPackage(packageName: String): Boolean {
        if (!prefs.contains(previousKey(packageName))) return false
        val prev = prefs.getString(previousKey(packageName), "").orEmpty()
        val current = prefs.getString(overrideKey(packageName), "").orEmpty()
        val editor = prefs.edit().putString(previousKey(packageName), current)
        if (prev.isBlank()) {
            editor.remove(overrideKey(packageName))
        } else {
            editor.putString(overrideKey(packageName), prev)
        }
        editor.apply()
        return true
    }

    /**
     * Imports a user-selected image URI into `filesDir/studio_imported/` and assigns it to [packageName].
     */
    fun importCustomIconFromUri(packageName: String, uri: Uri): String? {
        return runCatching {
            val dir = File(context.filesDir, "studio_imported").apply { if (!exists()) mkdirs() }
            val safe = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(dir, "${safe}_${System.currentTimeMillis()}.png")
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            val scaled = Bitmap.createScaledBitmap(raw, 256, 256, true)
            if (scaled !== raw && !raw.isRecycled) raw.recycle()
            FileOutputStream(dest).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (!scaled.isRecycled) scaled.recycle()
            val ref = FILE_PREFIX + dest.absolutePath
            assignIconToPackage(packageName, ref)
            ref
        }.getOrNull()
    }

    /**
     * Loads and clips a Studio icon asset (or imported custom file) to [shapeName] at [sizePx].
     */
    fun loadRenderedStudioBitmap(
        assetOrFilePath: String,
        shapeName: String,
        sizePx: Int,
        monochromeTintColor: Int? = null
    ): Bitmap? {
        val safeSize = sizePx.coerceIn(64, 256)
        val raw = runCatching {
            if (assetOrFilePath.startsWith(FILE_PREFIX)) {
                BitmapFactory.decodeFile(assetOrFilePath.removePrefix(FILE_PREFIX))
            } else {
                context.assets.open(assetOrFilePath).use { BitmapFactory.decodeStream(it) }
            }
        }.getOrNull() ?: return null

        val out = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val clipPath = BuiltInIconPackEngine.buildPublicShapePath(shapeName, safeSize.toFloat())
        canvas.save()
        canvas.clipPath(clipPath)

        if (monochromeTintColor != null) {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = monochromeTintColor
                alpha = 46
            }
            canvas.drawRect(0f, 0f, safeSize.toFloat(), safeSize.toFloat(), bgPaint)
            val tintPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(monochromeTintColor, PorterDuff.Mode.SRC_IN)
            }
            canvas.drawBitmap(raw, null, Rect(0, 0, safeSize, safeSize), tintPaint)
        } else {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(raw, null, Rect(0, 0, safeSize, safeSize), paint)
        }

        // Subtle studio specular rim for crisp light & dark wallpaper separation
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (safeSize * 0.015f).coerceIn(1.2f, 2.4f)
            color = 0x30FFFFFF
        }
        canvas.drawPath(clipPath, rim)
        canvas.restore()
        if (!raw.isRecycled) raw.recycle()
        return out
    }

    private fun overrideKey(pkg: String) = "override_$pkg"
    private fun previousKey(pkg: String) = "prev_$pkg"

    companion object {
        const val PACK_ID_STUDIO_30 = "BUILTIN_LOOM_STUDIO_30"
        private const val CATALOG_ASSET_PATH = "app_icon_studio/icon_catalog.json"
        private const val PREFS_NAME = "loom_app_icon_studio_prefs"
        private const val FILE_PREFIX = "file://"
    }
}
