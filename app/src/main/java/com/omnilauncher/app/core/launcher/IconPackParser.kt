package com.omnilauncher.app.core.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.content.res.XmlResourceParser
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Xml
import androidx.core.content.res.ResourcesCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

data class IconPackInfo(
    val packageName: String,
    val label: String
)

data class AppFilterPackData(
    val componentToDrawable: Map<String, String>,
    val iconBacks: List<String> = emptyList(),
    val iconMasks: List<String> = emptyList(),
    val iconUpons: List<String> = emptyList(),
    val scaleFactor: Float = 0.86f
)

@Singleton
class IconPackParser @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val pm: PackageManager = context.packageManager
    private val packDataCache = ConcurrentHashMap<String, AppFilterPackData>()
    private val resourcesCache = ConcurrentHashMap<String, Resources>()

    fun getInstalledIconPacks(): List<IconPackInfo> {
        val actions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "com.gau.go.launcherex.theme"
        )
        val discovered = LinkedHashMap<String, IconPackInfo>()
        for (action in actions) {
            val intent = Intent(action)
            val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
            }
            for (ri in list) {
                val pkg = ri.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || discovered.containsKey(pkg)) continue
                val label = ri.loadLabel(pm)?.toString()?.trim().orEmpty().ifEmpty { pkg }
                discovered[pkg] = IconPackInfo(pkg, label)
            }
        }
        return discovered.values.sortedBy { it.label.lowercase() }
    }

    suspend fun loadPackData(packPackage: String): AppFilterPackData = withContext(Dispatchers.IO) {
        packDataCache[packPackage]?.let { return@withContext it }
        val res = getPackResources(packPackage) ?: return@withContext AppFilterPackData(emptyMap())
        val mapping = LinkedHashMap<String, String>(1024)
        val backs = mutableListOf<String>()
        val masks = mutableListOf<String>()
        val upons = mutableListOf<String>()
        var scale = 0.86f

        @SuppressLint("DiscouragedApi")
        val xmlId = res.getIdentifier("appfilter", "xml", packPackage)
        val parser: XmlPullParser? = when {
            xmlId != 0 -> res.getXml(xmlId)
            else -> runCatching {
                Xml.newPullParser().apply {
                    setInput(res.assets.open("appfilter.xml"), "UTF-8")
                }
            }.getOrNull()
        }
        if (parser != null) {
            try {
                var event = parser.eventType
                while (event != XmlPullParser.END_DOCUMENT) {
                    if (event == XmlPullParser.START_TAG) {
                        when (parser.name) {
                            "item" -> {
                                val comp = parser.getAttributeValue(null, "component")
                                val drawable = parser.getAttributeValue(null, "drawable")
                                if (!comp.isNullOrBlank() && !drawable.isNullOrBlank()) {
                                    mapping[comp] = drawable
                                    mapping[comp.removePrefix("ComponentInfo{").removeSuffix("}")] = drawable
                                }
                            }
                            "iconback" -> collectImgAttrs(parser, backs)
                            "iconmask" -> collectImgAttrs(parser, masks)
                            "iconupon" -> collectImgAttrs(parser, upons)
                            "scale" -> parser.getAttributeValue(null, "factor")?.toFloatOrNull()?.let { scale = it }
                        }
                    }
                    event = parser.next()
                }
            } catch (_: Throwable) {
            } finally {
                (parser as? XmlResourceParser)?.close()
            }
        }
        AppFilterPackData(mapping, backs, masks, upons, scale.coerceIn(0.45f, 1.4f)).also {
            packDataCache[packPackage] = it
        }
    }

    suspend fun loadAppFilter(packPackage: String): Map<String, String> =
        loadPackData(packPackage).componentToDrawable

    suspend fun getAllDrawableNames(packPackage: String): List<String> =
        loadAppFilter(packPackage).values.distinct().sorted()

    suspend fun getIconForComponent(packPackage: String, packageName: String, activityName: String): Drawable? {
        val map = loadAppFilter(packPackage)
        val drawableName = map["ComponentInfo{$packageName/$activityName}"]
            ?: map["$packageName/$activityName"]
            ?: return null
        return getDrawableByName(packPackage, drawableName)
    }

    /**
     * Composites ADW/Nova fallback iconback + iconmask (DST_OUT) + iconupon for unthemed apps.
     */
    suspend fun renderMaskedFallback(
        packPackage: String,
        componentKey: String,
        original: Drawable,
        sizePx: Int
    ): Bitmap? {
        val data = loadPackData(packPackage)
        if (data.iconBacks.isEmpty() && data.iconMasks.isEmpty() && data.iconUpons.isEmpty()) return null
        val hash = abs(componentKey.hashCode())
        val back = data.iconBacks.takeIf { it.isNotEmpty() }?.let { getDrawableByName(packPackage, it[hash % it.size]) }
        val mask = data.iconMasks.takeIf { it.isNotEmpty() }?.let { getDrawableByName(packPackage, it[hash % it.size]) }
        val upon = data.iconUpons.takeIf { it.isNotEmpty() }?.let { getDrawableByName(packPackage, it[hash % it.size]) }

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val temp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val tempCanvas = Canvas(temp)
        val inset = ((1f - data.scaleFactor) * sizePx * 0.5f).toInt().coerceAtLeast(0)
        original.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        original.draw(tempCanvas)

        if (mask != null) {
            val maskBmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val maskCanvas = Canvas(maskBmp)
            mask.setBounds(0, 0, sizePx, sizePx)
            mask.draw(maskCanvas)
            val dstOut = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            tempCanvas.drawBitmap(maskBmp, 0f, 0f, dstOut)
            maskBmp.recycle()
        }

        back?.apply { setBounds(0, 0, sizePx, sizePx); draw(outCanvas) }
        outCanvas.drawBitmap(temp, 0f, 0f, null)
        upon?.apply { setBounds(0, 0, sizePx, sizePx); draw(outCanvas) }
        temp.recycle()
        return out
    }

    @SuppressLint("DiscouragedApi")
    fun getDrawableByName(packPackage: String, drawableName: String): Drawable? {
        val res = getPackResources(packPackage) ?: return null
        val id = res.getIdentifier(drawableName, "drawable", packPackage).takeIf { it != 0 }
            ?: res.getIdentifier(drawableName, "mipmap", packPackage)
        if (id == 0) return null
        return runCatching { ResourcesCompat.getDrawable(res, id, null) }.getOrNull()
    }

    private fun collectImgAttrs(parser: XmlPullParser, out: MutableList<String>) {
        for (i in 0 until parser.attributeCount) {
            if (parser.getAttributeName(i).startsWith("img")) {
                parser.getAttributeValue(i)?.takeIf { it.isNotBlank() }?.let(out::add)
            }
        }
    }

    private fun getPackResources(packPackage: String): Resources? {
        resourcesCache[packPackage]?.let { return it }
        return runCatching { pm.getResourcesForApplication(packPackage) }.getOrNull()?.also {
            resourcesCache[packPackage] = it
        }
    }
}
