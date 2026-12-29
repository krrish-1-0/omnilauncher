package com.omnilauncher.app.core.launcher

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Process
import android.os.UserHandle
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.omnilauncher.app.data.model.AppInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IconCache @Inject constructor(
    @ApplicationContext private val context: Context,
    private val iconPackParser: IconPackParser,
    private val launcherAppsManager: LauncherAppsManager,
    private val studioCatalog: AppIconStudioCatalog
) {
    // Bounded low-memory LruCache (capped at 36 MB max; ~250 icons @ 192x192 ARGB_8888)
    private val cacheSizeKb = ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 8).coerceIn(4096, 36864)
    private val memoryCache = object : LruCache<String, ImageBitmap>(cacheSizeKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val iconDecoderDispatcher = Dispatchers.Default.limitedParallelism(2)

    val customIconsDir: File
        get() = File(context.filesDir, "custom_icons").apply { if (!exists()) mkdirs() }

    val appIconStudioCatalog: AppIconStudioCatalog
        get() = studioCatalog

    suspend fun getIcon(
        app: AppInfo,
        targetSizePx: Int = 192,
        globalPackId: String = BuiltInIconPack.STOCK_ADAPTIVE.id,
        globalShape: String = "SQUIRCLE",
        paddingScale: Float = 0.86f,
        accentColorInt: Int = 0xFFE6C79C.toInt()
    ): ImageBitmap? {
        return getIcon(
            packageName = app.packageName,
            activityName = app.activityName,
            customIconPath = app.customIconPath,
            iconPackPackage = app.iconPackPkg,
            iconPackDrawable = app.iconPackDrawable,
            userHandle = app.userHandle,
            targetSizePx = targetSizePx,
            globalPackId = globalPackId,
            globalShape = app.shapeOverride ?: globalShape,
            paddingScale = paddingScale,
            accentColorInt = accentColorInt,
            appKey = app.appKey
        )
    }

    suspend fun getIcon(
        packageName: String,
        activityName: String,
        customIconPath: String? = null,
        iconPackPackage: String? = null,
        iconPackDrawable: String? = null,
        userHandle: UserHandle = Process.myUserHandle(),
        targetSizePx: Int = 192,
        globalPackId: String = BuiltInIconPack.STOCK_ADAPTIVE.id,
        globalShape: String = "SQUIRCLE",
        paddingScale: Float = 0.86f,
        accentColorInt: Int = 0xFFE6C79C.toInt(),
        appKey: String? = null
    ): ImageBitmap? {
        val padKey = (paddingScale * 100).toInt()
        val cachePrefix = appKey ?: "$packageName/$activityName"
        val key = "$cachePrefix|${customIconPath.orEmpty()}|${iconPackPackage.orEmpty()}|${iconPackDrawable.orEmpty()}|$globalPackId|$globalShape|$padKey|$accentColorInt|$targetSizePx"
        memoryCache.get(key)?.let { return it }

        val bmp = withContext(iconDecoderDispatcher) {
            loadCustomBitmap(customIconPath, targetSizePx)
                ?: loadIconPackBitmap(packageName, activityName, iconPackPackage, iconPackDrawable, targetSizePx)
                ?: loadGlobalPackBitmap(packageName, activityName, userHandle, globalPackId, globalShape, paddingScale, accentColorInt, targetSizePx)
                ?: loadSystemDrawable(packageName, activityName, userHandle)?.let { drawableToBitmap(it, targetSizePx) }
        } ?: return null

        val imageBitmap = bmp.asImageBitmap()
        memoryCache.put(key, imageBitmap)
        return imageBitmap
    }

    suspend fun saveCustomIcon(appKey: String, bitmap: Bitmap): String = withContext(Dispatchers.IO) {
        val safe = appKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val file = File(customIconsDir, "$safe.png")
        val tmp = File(customIconsDir, "$safe.png.tmp")
        FileOutputStream(tmp).use { out -> bitmap.compress(Bitmap.CompressFormat.PNG, 100, out) }
        if (!tmp.renameTo(file)) {
            tmp.copyTo(file, overwrite = true)
            tmp.delete()
        }
        invalidateForKey(appKey)
        file.absolutePath
    }

    fun invalidateForKey(appKey: String) {
        memoryCache.snapshot().keys.filter { it.startsWith("$appKey|") }.forEach { memoryCache.remove(it) }
    }

    suspend fun prewarmIcons(
        apps: List<AppInfo>,
        globalPackId: String,
        globalShape: String,
        paddingScale: Float = 0.86f,
        maxCount: Int = 24
    ) = withContext(iconDecoderDispatcher) {
        apps.take(maxCount).forEach { app ->
            runCatching {
                getIcon(
                    app = app,
                    globalPackId = globalPackId,
                    globalShape = globalShape,
                    paddingScale = paddingScale
                )
            }
        }
    }

    fun clear() = memoryCache.evictAll()

    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            memoryCache.evictAll()
        }
    }

    private suspend fun loadGlobalPackBitmap(
        packageName: String,
        activityName: String,
        userHandle: UserHandle,
        globalPackId: String,
        globalShape: String,
        paddingScale: Float,
        accentColorInt: Int,
        targetSizePx: Int
    ): Bitmap? {
        val builtIn = BuiltInIconPack.fromId(globalPackId)

        // 1. Check per-app Studio override first (persists across restarts and applies across Home, Drawer, Folders)
        val perAppStudio = studioCatalog.getPerAppOverride(packageName)
        if (!perAppStudio.isNullOrBlank()) {
            studioCatalog.loadRenderedStudioBitmap(
                assetOrFilePath = perAppStudio,
                shapeName = globalShape,
                sizePx = targetSizePx
            )?.let { return it }
        }

        // 2. When Loom Studio 30 is active, auto-map all 30 primary + 30 bonus social icons by package name
        if (builtIn == BuiltInIconPack.LOOM_STUDIO_30) {
            val mapped = studioCatalog.resolveAssetPathForPackage(packageName, includeAutoMapping = true)
            if (!mapped.isNullOrBlank()) {
                studioCatalog.loadRenderedStudioBitmap(
                    assetOrFilePath = mapped,
                    shapeName = globalShape,
                    sizePx = targetSizePx
                )?.let { return it }
            }
            // Cohesive frosted liquid-glass fallback for unmapped third-party apps
            val systemDrawable = loadSystemDrawable(packageName, activityName, userHandle)
            return systemDrawable?.let {
                BuiltInIconPackEngine.transformIcon(
                    source = it,
                    pack = BuiltInIconPack.LIQUID_GLASS,
                    shapeName = globalShape,
                    sizePx = targetSizePx,
                    paddingScale = paddingScale,
                    accentColorInt = accentColorInt
                )
            }
        }

        val systemDrawable = loadSystemDrawable(packageName, activityName, userHandle)
        if (builtIn != null) {
            return systemDrawable?.let {
                BuiltInIconPackEngine.transformIcon(
                    source = it,
                    pack = builtIn,
                    shapeName = globalShape,
                    sizePx = targetSizePx,
                    paddingScale = paddingScale,
                    accentColorInt = accentColorInt
                )
            }
        }
        // External Play Store Icon Pack (ADW / Nova / GO)
        val direct = iconPackParser.getIconForComponent(globalPackId, packageName, activityName)
        if (direct != null) return drawableToBitmap(direct, targetSizePx)
        if (systemDrawable != null) {
            return iconPackParser.renderMaskedFallback(
                packPackage = globalPackId,
                componentKey = "$packageName/$activityName",
                original = systemDrawable,
                sizePx = targetSizePx
            ) ?: drawableToBitmap(systemDrawable, targetSizePx)
        }
        return null
    }

    private fun loadCustomBitmap(path: String?, targetSizePx: Int): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.exists() || !file.canRead()) return null
        val safeTarget = targetSizePx.coerceIn(1, 256)
        return runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while ((boundsOpts.outWidth / sampleSize) >= safeTarget * 2 &&
                (boundsOpts.outHeight / sampleSize) >= safeTarget * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null
            if (raw.width > safeTarget || raw.height > safeTarget) {
                val scaled = Bitmap.createScaledBitmap(raw, safeTarget, safeTarget, true)
                if (scaled !== raw && !raw.isRecycled) raw.recycle()
                scaled
            } else {
                raw
            }
        }.getOrNull()
    }

    private suspend fun loadIconPackBitmap(
        packageName: String,
        activityName: String,
        packPkg: String?,
        drawableName: String?,
        targetSizePx: Int
    ): Bitmap? {
        if (packPkg.isNullOrBlank()) return null
        val drawable = if (!drawableName.isNullOrBlank()) {
            iconPackParser.getDrawableByName(packPkg, drawableName)
        } else {
            iconPackParser.getIconForComponent(packPkg, packageName, activityName)
        }
        return drawable?.let { drawableToBitmap(it, targetSizePx) }
    }

    private fun loadSystemDrawable(packageName: String, activityName: String, userHandle: UserHandle): Drawable? {
        val density = context.resources.displayMetrics.densityDpi
        return launcherAppsManager.getActivityInfo(packageName, activityName, userHandle)?.getBadgedIcon(density)
            ?: runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val safeSize = sizePx.coerceIn(1, 256)
        if (drawable is BitmapDrawable) {
            val bmp = drawable.bitmap
            if (bmp != null && !bmp.isRecycled &&
                bmp.width == safeSize && bmp.height == safeSize &&
                bmp.config != Bitmap.Config.HARDWARE
            ) {
                bmp.copy(Bitmap.Config.ARGB_8888, false)?.let { return it }
            }
        }
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, safeSize, safeSize)
        drawable.draw(canvas)
        return bitmap
    }
}
