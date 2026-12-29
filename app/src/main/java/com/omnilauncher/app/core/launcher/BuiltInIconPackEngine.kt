package com.omnilauncher.app.core.launcher

import android.graphics.*
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 12 Built-In Pro Icon Packs (Zero External Downloads Needed).
 * Pre-rendered off-thread into IconCache LruCache so scrolling 200+ apps stays 100% zero-lag.
 */
enum class BuiltInIconPack(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val previewPrimaryHex: Long,
    val previewSecondaryHex: Long,
    val previewPlateHex: Long
) {
    LOOM_STUDIO_30("BUILTIN_LOOM_STUDIO_30", "Loom Studio 30", "30 handcrafted liquid-glass & metallic app icons + 30 social icons", 0xFF38BDF8, 0xFFA855F7, 0xFF14213D),
    OMNI_MINERAL("BUILTIN_OMNI_MINERAL", "Loom Mineral", "Adaptive mineral squircle plates with crisp monochrome glyphs", 0xFFEAE3D8, 0xFF7A9499, 0xFF6B8187),
    STOCK_ADAPTIVE("BUILTIN_STOCK", "Original Crisp", "Pure original app icons with clean flagship shape", 0xFF38BDF8, 0xFF818CF8, 0xFF1E293B),
    LIQUID_GLASS("BUILTIN_LIQUID_GLASS", "Liquid Glass", "Frosted translucent plate + specular rim", 0xFFE0F2FE, 0xFF38BDF8, 0xFF1E3A5F),
    ARC_REACTOR_HUD("BUILTIN_ARC_HUD", "Arc Reactor HUD", "Dark carbon octagon + cyan neon contour", 0xFF00E5FF, 0xFF7CF7FF, 0xFF0A0E17),
    OBSIDIAN_DARK("BUILTIN_OBSIDIAN", "Obsidian Dark Glass", "Deep #0F1117 bevel + vibrant popped glyph", 0xFF94A3B8, 0xFFE2E8F0, 0xFF0F1117),
    MATERIAL_MONO("BUILTIN_MATERIAL_MONO", "Material Monochrome", "Adaptive monochrome duotone finish", 0xFFCBD5E1, 0xFF64748B, 0xFF1E293B),
    NOTHING_DOT("BUILTIN_NOTHING_DOT", "Nothing Dot-Matrix", "High-contrast mono + tactile dot-grid", 0xFFF5F5F5, 0xFFD71921, 0xFF111111),
    LUXURY_GOLD("BUILTIN_LUXURY_GOLD", "Luxury Gold & Carbon", "Matte dark slate + brushed metallic gold rim", 0xFFF3D37A, 0xFF8C6A23, 0xFF14161B),
    CYBER_WIREFRAME("BUILTIN_CYBER_WIRE", "Cyber Wireframe", "Glowing magenta/cyan neon double frame", 0xFF00F0FF, 0xFFFF2E97, 0xFF080A10),
    PASTEL_CLAY("BUILTIN_PASTEL_CLAY", "Pastel Soft Clay", "Soft matte pastel squircle + clay depth", 0xFFFBCFE8, 0xFFC7D2FE, 0xFFE2E8F0),
    RETRO_SYNTH("BUILTIN_RETRO_SYNTH", "Retro 80s Synthwave", "Indigo plate + magenta/cyan scanline bevel", 0xFFFF2A85, 0xFF00F5D4, 0xFF120428),
    ARCTIC_FROST("BUILTIN_ARCTIC_FROST", "Arctic Frost Circle", "Icy frosted glass + crisp white rim", 0xFFEAF8FF, 0xFF7DD3FC, 0xFF1E3A5F),
    STEALTH_MINIMAL("BUILTIN_STEALTH", "Stealth Minimal", "Borderless clean glyph-only aesthetic", 0xFFE8EAEF, 0xFF94A3B8, 0xFF090B10),
    NEON_GRADIENT("BUILTIN_NEON_GRADIENT", "Neon Gradient Pop", "Electric cyan-to-violet gradient plate + luminous rim", 0xFF22D3EE, 0xFFA855F7, 0xFF0B1020),
    STAR_SHIELD("BUILTIN_STAR_SHIELD", "Star Shield Armor", "Deep navy armor plate + metallic star rivet", 0xFFE2E8F0, 0xFFEF4444, 0xFF0B1220),
    AURORA_GLASS("BUILTIN_AURORA_GLASS", "Aurora Glass", "Iridescent green-violet translucent glass + gloss streak", 0xFF34D399, 0xFF818CF8, 0xFF0A1626),
    PACIFIC_TEAL("BUILTIN_PACIFIC_TEAL", "Pacific Teal", "Deep ocean teal plate + warm coral rim light", 0xFF2DD4BF, 0xFFFF8A5B, 0xFF04202A),
    ROSE_GOLD("BUILTIN_ROSE_GOLD", "Rose Gold Luxe", "Blush metallic plate + champagne sweep sheen", 0xFFF9A8B8, 0xFFFDE68A, 0xFF2A141C),
    MIDNIGHT_VIOLET("BUILTIN_MIDNIGHT_VIOLET", "Midnight Violet", "Royal violet gradient + lavender rim light", 0xFFC4B5FD, 0xFF6D28D9, 0xFF100A24),
    EMERALD_LUXE("BUILTIN_EMERALD_LUXE", "Emerald Luxe", "Deep emerald velvet + fine gold bezel", 0xFFD4AF37, 0xFF10B981, 0xFF04140F),
    SUNSET_AMBER("BUILTIN_SUNSET_AMBER", "Sunset Amber", "Warm amber-orange gradient + bronze glow rim", 0xFFFBBF24, 0xFFF97316, 0xFF1C1006);

    companion object {
        fun fromId(id: String?): BuiltInIconPack? = entries.firstOrNull { it.id == id }
    }
}

object BuiltInIconPackEngine {

    fun transformIcon(
        source: Drawable,
        pack: BuiltInIconPack,
        shapeName: String,
        sizePx: Int,
        paddingScale: Float = 0.86f,
        accentColorInt: Int = 0xFFE6C79C.toInt()
    ): Bitmap {
        val safeSize = sizePx.coerceIn(64, 256)
        val out = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val clipPath = buildShapePath(
            if (pack == BuiltInIconPack.ARC_REACTOR_HUD) "OCTAGON"
            else if (pack == BuiltInIconPack.ARCTIC_FROST) "CIRCLE"
            else shapeName,
            safeSize.toFloat()
        )

        if (pack == BuiltInIconPack.STOCK_ADAPTIVE) {
            canvas.save()
            canvas.clipPath(clipPath)
            drawDrawableCentered(canvas, source, safeSize, 1.0f, null)
            canvas.restore()
            return out
        }

        if (pack == BuiltInIconPack.STEALTH_MINIMAL) {
            val fg = extractForegroundDrawable(source)
            val filter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            drawDrawableCentered(canvas, fg, safeSize, paddingScale.coerceIn(0.65f, 1.05f), filter)
            return out
        }

        canvas.save()
        canvas.clipPath(clipPath)

        // 1. Plate Background
        val platePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (pack) {
            BuiltInIconPack.OMNI_MINERAL -> {
                val topPlate = lighten(accentColorInt, 0.36f)
                val botPlate = blendDark(accentColorInt, 0.24f)
                platePaint.shader = LinearGradient(
                    0f, 0f, 0f, safeSize.toFloat(),
                    intArrayOf(topPlate, botPlate),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.LIQUID_GLASS -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0x55FFFFFF, 0x22A5D8FF, 0x3314243B),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.ARC_REACTOR_HUD -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF090E18.toInt(), 0xFF131E2E.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.OBSIDIAN_DARK -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, 0f, safeSize.toFloat(),
                    intArrayOf(0xFF1B1F2A.toInt(), 0xFF0A0C12.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.MATERIAL_MONO -> {
                platePaint.color = blendDark(accentColorInt, 0.78f)
            }
            BuiltInIconPack.NOTHING_DOT -> {
                platePaint.color = 0xFF111111.toInt()
            }
            BuiltInIconPack.LUXURY_GOLD -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF1C1E24.toInt(), 0xFF0D0F13.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.CYBER_WIREFRAME -> {
                platePaint.color = 0xE0080A12.toInt()
            }
            BuiltInIconPack.PASTEL_CLAY -> {
                platePaint.shader = RadialGradient(
                    safeSize * 0.3f, safeSize * 0.25f, safeSize * 0.9f,
                    0xFFF8FAFC.toInt(), 0xFFD6E0F0.toInt(), Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.RETRO_SYNTH -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF14052B.toInt(), 0xFF280D3E.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.ARCTIC_FROST -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, 0f, safeSize.toFloat(),
                    intArrayOf(0xDDEAF8FF.toInt(), 0xB89CC7E8.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.NEON_GRADIENT -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF0E7490.toInt(), 0xFF4338CA.toInt(), 0xFF7E22CE.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.STAR_SHIELD -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, 0f, safeSize.toFloat(),
                    intArrayOf(0xFF1B2A4A.toInt(), 0xFF0B1220.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.AURORA_GLASS -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF0F2E2B.toInt(), 0xFF122046.toInt(), 0xFF231447.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.PACIFIC_TEAL -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF0C4A57.toInt(), 0xFF04202A.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.ROSE_GOLD -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF4A2531.toInt(), 0xFF2A141C.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.MIDNIGHT_VIOLET -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF2A1A5E.toInt(), 0xFF100A24.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.EMERALD_LUXE -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF0E3B2C.toInt(), 0xFF04140F.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.SUNSET_AMBER -> {
                platePaint.shader = LinearGradient(
                    0f, 0f, 0f, safeSize.toFloat(),
                    intArrayOf(0xFF5A2A0A.toInt(), 0xFF1C1006.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            else -> platePaint.color = 0xFF121620.toInt()
        }
        canvas.drawRect(0f, 0f, safeSize.toFloat(), safeSize.toFloat(), platePaint)

        // 2. Foreground / Glyph Rendering
        val fgDrawable = extractForegroundDrawable(source)
        val glyphScale = (paddingScale * when (pack) {
            BuiltInIconPack.ARC_REACTOR_HUD, BuiltInIconPack.CYBER_WIREFRAME, BuiltInIconPack.LUXURY_GOLD -> 0.86f
            BuiltInIconPack.PASTEL_CLAY -> 0.84f
            BuiltInIconPack.STAR_SHIELD -> 0.80f
            else -> 0.92f
        }).coerceIn(0.60f, 1.05f)

        val glyphFilter: ColorFilter? = when (pack) {
            BuiltInIconPack.MATERIAL_MONO -> PorterDuffColorFilter(lighten(accentColorInt, 0.55f), PorterDuff.Mode.SRC_ATOP)
            BuiltInIconPack.NOTHING_DOT -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
            BuiltInIconPack.OBSIDIAN_DARK, BuiltInIconPack.ARC_REACTOR_HUD, BuiltInIconPack.NEON_GRADIENT, BuiltInIconPack.MIDNIGHT_VIOLET, BuiltInIconPack.SUNSET_AMBER -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.16f) })
            BuiltInIconPack.LUXURY_GOLD, BuiltInIconPack.ROSE_GOLD, BuiltInIconPack.AURORA_GLASS -> ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0.92f) })
            else -> null
        }
        drawDrawableCentered(canvas, fgDrawable, safeSize, glyphScale, glyphFilter)

        // 3. Pattern Overlays (Dot-Matrix / Scanlines)
        if (pack == BuiltInIconPack.NOTHING_DOT) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
            val step = (safeSize / 16f).coerceAtLeast(8f)
            var y = step * 0.5f
            while (y < safeSize) {
                var x = step * 0.5f
                while (x < safeSize) {
                    canvas.drawCircle(x, y, 1.5f, dotPaint)
                    x += step
                }
                y += step
            }
        } else if (pack == BuiltInIconPack.RETRO_SYNTH) {
            val scanPaint = Paint().apply { color = 0x22000000; strokeWidth = 2f }
            var y = 0f
            while (y < safeSize) {
                canvas.drawLine(0f, y, safeSize.toFloat(), y, scanPaint)
                y += 6f
            }
        } else if (pack == BuiltInIconPack.STAR_SHIELD) {
            // Embossed concentric rings + metallic star rivet watermark behind the glyph
            val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (safeSize * 0.022f).coerceAtLeast(1.5f)
                color = 0x33E2E8F0
            }
            canvas.drawCircle(safeSize * 0.5f, safeSize * 0.5f, safeSize * 0.40f, ringPaint)
            canvas.drawCircle(safeSize * 0.5f, safeSize * 0.5f, safeSize * 0.30f, ringPaint)
            val starPath = Path()
            val c = safeSize * 0.5f
            val outer = safeSize * 0.46f
            val inner = safeSize * 0.185f
            for (i in 0 until 10) {
                val rad = Math.toRadians(-90.0 + i * 36.0)
                val rr = if (i % 2 == 0) outer else inner
                val px = c + (rr * cos(rad)).toFloat()
                val py = c + (rr * sin(rad)).toFloat()
                if (i == 0) starPath.moveTo(px, py) else starPath.lineTo(px, py)
            }
            starPath.close()
            val starPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x26EF4444 }
            canvas.drawPath(starPath, starPaint)
            ringPaint.color = 0x55FFFFFF
            ringPaint.strokeWidth = (safeSize * 0.016f).coerceAtLeast(1.2f)
            canvas.drawPath(starPath, ringPaint)
        } else if (pack == BuiltInIconPack.AURORA_GLASS) {
            // Diagonal glossy glass streak
            val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x22FFFFFF }
            canvas.save()
            canvas.rotate(-32f, safeSize * 0.5f, safeSize * 0.5f)
            canvas.drawOval(
                RectF(-safeSize * 0.2f, -safeSize * 0.70f, safeSize * 0.72f, safeSize * 0.10f),
                glossPaint
            )
            canvas.restore()
        } else if (pack == BuiltInIconPack.NEON_GRADIENT) {
            // Soft diagonal sheen band
            val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x1AFFFFFF }
            canvas.save()
            canvas.rotate(-28f, safeSize * 0.5f, safeSize * 0.5f)
            canvas.drawRect(-safeSize * 0.1f, -safeSize * 0.10f, safeSize * 1.1f, safeSize * 0.22f, sheenPaint)
            canvas.restore()
        }

        // 4. Specular Rim / Neon Contour
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (safeSize * 0.018f).coerceIn(1.5f, 3.2f)
        }
        when (pack) {
            BuiltInIconPack.LIQUID_GLASS, BuiltInIconPack.ARCTIC_FROST -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xE6FFFFFF.toInt(), 0x22FFFFFF, 0x6680D8FF),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.ARC_REACTOR_HUD -> {
                strokePaint.color = accentColorInt
                strokePaint.strokeWidth = (safeSize * 0.022f).coerceIn(2f, 3.8f)
            }
            BuiltInIconPack.LUXURY_GOLD -> {
                strokePaint.shader = SweepGradient(
                    safeSize * 0.5f, safeSize * 0.5f,
                    intArrayOf(0xFF8C6A23.toInt(), 0xFFF3D37A.toInt(), 0xFFB58E35.toInt(), 0xFFFFE6A0.toInt(), 0xFF8C6A23.toInt()),
                    null
                )
            }
            BuiltInIconPack.CYBER_WIREFRAME, BuiltInIconPack.RETRO_SYNTH -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFFFF2A85.toInt(), 0xFF00F5D4.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.OBSIDIAN_DARK -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, 0f, safeSize.toFloat(),
                    intArrayOf(0x44FFFFFF, 0x10FFFFFF),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.PASTEL_CLAY -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0x99FFFFFF.toInt(), 0x22000000),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.NEON_GRADIENT -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF67E8F9.toInt(), 0xFFC084FC.toInt(), 0xFFFF7AD9.toInt()),
                    null, Shader.TileMode.CLAMP
                )
                strokePaint.strokeWidth = (safeSize * 0.024f).coerceIn(2f, 4f)
            }
            BuiltInIconPack.STAR_SHIELD -> {
                strokePaint.shader = SweepGradient(
                    safeSize * 0.5f, safeSize * 0.5f,
                    intArrayOf(0xFFF8FAFC.toInt(), 0xFF94A3B8.toInt(), 0xFFEF4444.toInt(), 0xFFE2E8F0.toInt(), 0xFFF8FAFC.toInt()),
                    null
                )
            }
            BuiltInIconPack.AURORA_GLASS -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xCC6EE7B7.toInt(), 0x99818CF8.toInt(), 0xCCF0ABFC.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.PACIFIC_TEAL -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFF5EEAD4.toInt(), 0xFFFF8A5B.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.ROSE_GOLD -> {
                strokePaint.shader = SweepGradient(
                    safeSize * 0.5f, safeSize * 0.5f,
                    intArrayOf(0xFFF9A8B8.toInt(), 0xFFFFF1D6.toInt(), 0xFFE8B4A0.toInt(), 0xFFFDE68A.toInt(), 0xFFF9A8B8.toInt()),
                    null
                )
            }
            BuiltInIconPack.MIDNIGHT_VIOLET -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFFE9D5FF.toInt(), 0xFF7C3AED.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            BuiltInIconPack.EMERALD_LUXE -> {
                strokePaint.shader = SweepGradient(
                    safeSize * 0.5f, safeSize * 0.5f,
                    intArrayOf(0xFF8C6A23.toInt(), 0xFFF3D37A.toInt(), 0xFF10B981.toInt(), 0xFFFFE6A0.toInt(), 0xFF8C6A23.toInt()),
                    null
                )
                strokePaint.strokeWidth = (safeSize * 0.022f).coerceIn(1.8f, 3.6f)
            }
            BuiltInIconPack.SUNSET_AMBER -> {
                strokePaint.shader = LinearGradient(
                    0f, 0f, safeSize.toFloat(), safeSize.toFloat(),
                    intArrayOf(0xFFFDE68A.toInt(), 0xFFF59E0B.toInt(), 0xFFEA580C.toInt()),
                    null, Shader.TileMode.CLAMP
                )
            }
            else -> strokePaint.color = 0x28FFFFFF
        }
        canvas.drawPath(clipPath, strokePaint)
        canvas.restore()
        return out
    }

    private fun extractForegroundDrawable(source: Drawable): Drawable {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && source is AdaptiveIconDrawable) {
            source.foreground?.let { return it }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source is AdaptiveIconDrawable) {
            source.foreground?.let { return it }
        }
        return source
    }

    private fun drawDrawableCentered(
        canvas: Canvas,
        drawable: Drawable,
        sizePx: Int,
        scale: Float,
        filter: ColorFilter?
    ) {
        val copy = drawable.constantState?.newDrawable()?.mutate() ?: drawable
        copy.colorFilter = filter
        val inset = (((1f - scale) * 0.5f) * sizePx).toInt()
        copy.setBounds(inset, inset, sizePx - inset, sizePx - inset)
        copy.draw(canvas)
    }

    fun buildPublicShapePath(shapeName: String, s: Float): Path = buildShapePath(shapeName, s)

    private fun buildShapePath(shapeName: String, s: Float): Path {
        val path = Path()
        val r = s * 0.5f
        when (shapeName.uppercase()) {
            "CIRCLE" -> path.addCircle(r, r, r, Path.Direction.CW)
            "HEXAGON" -> addRegularPolygon(path, r, r, r, 6, -30.0)
            "CHAMFER" -> {
                val c = s * 0.22f
                path.moveTo(c, 0f)
                path.lineTo(s - c, 0f)
                path.lineTo(s, c)
                path.lineTo(s, s - c)
                path.lineTo(s - c, s)
                path.lineTo(c, s)
                path.lineTo(0f, s - c)
                path.lineTo(0f, c)
                path.close()
            }
            "OCTAGON" -> addRegularPolygon(path, r, r, r, 8, 22.5)
            "TEARDROP" -> {
                val radii = floatArrayOf(r, r, r, r, s * 0.14f, s * 0.14f, r, r)
                path.addRoundRect(RectF(0f, 0f, s, s), radii, Path.Direction.CW)
            }
            "DIAMOND" -> addRegularPolygon(path, r, r, r, 4, -90.0)
            "STAR" -> {
                for (i in 0 until 10) {
                    val rad = Math.toRadians(-90.0 + i * 36.0)
                    val rr = if (i % 2 == 0) r else r * 0.48f
                    val x = r + (rr * cos(rad)).toFloat()
                    val y = r + (rr * sin(rad)).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                path.close()
            }
            "LEAF" -> {
                path.moveTo(s * 0.5f, 0f)
                path.cubicTo(s * 0.94f, s * 0.12f, s, s * 0.64f, s * 0.5f, s)
                path.cubicTo(s * 0.08f, s * 0.74f, s * 0.02f, s * 0.24f, s * 0.5f, 0f)
                path.close()
            }
            "ROUNDED_SQUARE", "ROUNDED" -> path.addRoundRect(RectF(0f, 0f, s, s), s * 0.22f, s * 0.22f, Path.Direction.CW)
            else -> path.addRoundRect(RectF(0f, 0f, s, s), s * 0.30f, s * 0.30f, Path.Direction.CW) // SQUIRCLE
        }
        return path
    }

    private fun addRegularPolygon(path: Path, cx: Float, cy: Float, radius: Float, sides: Int, startDeg: Double) {
        for (i in 0 until sides) {
            val rad = Math.toRadians(startDeg + i * (360.0 / sides))
            val x = cx + (radius * cos(rad)).toFloat()
            val y = cy + (radius * sin(rad)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
    }

    private fun blendDark(color: Int, factor: Float): Int {
        val r = (Color.red(color) * (1f - factor) + 12f * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * (1f - factor) + 16f * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * (1f - factor) + 24f * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun lighten(color: Int, factor: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
