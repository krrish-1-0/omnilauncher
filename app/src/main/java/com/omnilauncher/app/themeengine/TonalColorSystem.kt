package com.omnilauncher.app.themeengine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.util.Contrast
import com.omnilauncher.app.ui.design.LocalOmniTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Material Design 3 — Tonal Dark & Adaptive Harmony Color System.
 *
 * Default Deep Slate-Teal tokens (WCAG AA compliant):
 * - Surface:    #0E1315
 * - Low:        #141B1E
 * - Container:  #1B2428
 * - High:       #232E33
 * - Primary:    #A8E6CF
 * - On Primary: #0A261D
 * - Text High:  #E6EEEC
 * - Text Muted: #9AA8A5
 *
 * Any user-selected accent hex automatically derives a harmonious tonal surface ramp
 * (Surface, Low, Container, High, Primary, On Primary, Text High, Text Muted) while
 * maintaining WCAG AA legibility in both Dark and Light modes.
 */
@Immutable
data class TonalColorPreset(
    val id: String,
    val name: String,
    val hex: String
) {
    val color: Color get() = parseHexColor(hex, Color(0xFFA8E6CF))
}

@Immutable
data class TonalSurfacePalette(
    val surface: Color,
    val low: Color,
    val container: Color,
    val high: Color,
    val primary: Color,
    val secondary: Color,
    val onPrimary: Color,
    val textHigh: Color,
    val textMuted: Color,
    val textTertiary: Color
)

object TonalColorSystem {

    const val DEFAULT_ACCENT_HEX = "#A8E6CF"

    val PRESETS: List<TonalColorPreset> = listOf(
        TonalColorPreset("slate_teal", "Slate Teal", "#A8E6CF"),
        TonalColorPreset("ocean_mist", "Ocean Mist", "#9AD4F5"),
        TonalColorPreset("lavender_haze", "Lavender", "#CBB8FF"),
        TonalColorPreset("rose_quartz", "Rose Quartz", "#F5B8C8"),
        TonalColorPreset("warm_amber", "Warm Amber", "#F2CA85"),
        TonalColorPreset("sage_moss", "Sage Moss", "#B5DF9B"),
        TonalColorPreset("coral_dawn", "Coral Dawn", "#F7B49A"),
        TonalColorPreset("pure_titanium", "Titanium", "#D8E2E6")
    )

    fun normalizeHex(raw: String?): String {
        val clean = raw?.trim()?.removePrefix("#")?.uppercase(Locale.US).orEmpty()
        return if (clean.length == 6 && clean.all { it in '0'..'9' || it in 'A'..'F' }) {
            "#$clean"
        } else {
            ""
        }
    }

    fun colorToHex(color: Color): String {
        val argb = color.toArgb()
        val rgb = argb and 0x00FFFFFF
        return String.format(Locale.US, "#%06X", rgb)
    }

    /**
     * Generates a complete WCAG-AA-compliant Material 3 tonal palette from [seedColor].
     * When [seedColor] matches the flagship Slate Teal (#A8E6CF) in Dark Mode, returns the
     * exact specification tokens verbatim.
     */
    fun generate(seedColor: Color, isDark: Boolean): TonalSurfacePalette {
        val hex = colorToHex(seedColor)
        if (isDark && hex.equals(DEFAULT_ACCENT_HEX, ignoreCase = true)) {
            return TonalSurfacePalette(
                surface = Color(0xFF0E1315),
                low = Color(0xFF141B1E),
                container = Color(0xFF1B2428),
                high = Color(0xFF232E33),
                primary = Color(0xFFA8E6CF),
                secondary = Color(0xFF7FD4B8),
                onPrimary = Color(0xFF0A261D),
                textHigh = Color(0xFFE6EEEC),
                textMuted = Color(0xFF9AA8A5),
                textTertiary = Color(0xFF6B7B78)
            )
        }

        val (hue, sat, _) = rgbToHsl(seedColor)
        val chroma = if (sat < 0.08f) 0.04f else sat.coerceIn(0.14f, 0.32f)

        return if (isDark) {
            val surface = hslToColor(hue, chroma * 0.72f, 0.070f)
            val low = hslToColor(hue, chroma * 0.74f, 0.100f)
            val container = hslToColor(hue, chroma * 0.76f, 0.132f)
            val high = hslToColor(hue, chroma * 0.78f, 0.168f)

            val rawPrimary = if (sat < 0.08f) {
                hslToColor(hue, 0.10f, 0.86f)
            } else {
                hslToColor(hue, sat.coerceIn(0.42f, 0.72f), 0.78f)
            }
            val primary = Contrast.ensureContrast(rawPrimary, container, Contrast.MIN_TEXT_RATIO)
            val secondary = Contrast.ensureContrast(
                hslToColor((hue + 24f) % 360f, sat.coerceIn(0.35f, 0.62f), 0.72f),
                container,
                Contrast.MIN_LARGE_TEXT_OR_UI_RATIO
            )
            val candidateOnPrimary = hslToColor(hue, (sat * 0.85f).coerceIn(0.18f, 0.65f), 0.095f)
            val onPrimary = if (Contrast.ratio(candidateOnPrimary, primary) >= Contrast.MIN_TEXT_RATIO) {
                candidateOnPrimary
            } else {
                Contrast.onColor(primary)
            }
            val textHigh = hslToColor(hue, chroma * 0.50f, 0.925f)
            val textMuted = hslToColor(hue, chroma * 0.35f, 0.635f)
            val textTertiary = hslToColor(hue, chroma * 0.28f, 0.455f)

            TonalSurfacePalette(
                surface = surface,
                low = low,
                container = container,
                high = high,
                primary = primary,
                secondary = secondary,
                onPrimary = onPrimary,
                textHigh = textHigh,
                textMuted = textMuted,
                textTertiary = textTertiary
            )
        } else {
            val surface = hslToColor(hue, chroma * 0.42f, 0.960f)
            val low = hslToColor(hue, chroma * 0.45f, 0.930f)
            val container = hslToColor(hue, chroma * 0.48f, 0.980f)
            val high = hslToColor(hue, chroma * 0.50f, 0.895f)

            val rawPrimary = hslToColor(hue, sat.coerceIn(0.40f, 0.68f), 0.32f)
            val primary = Contrast.ensureContrast(rawPrimary, container, Contrast.MIN_TEXT_RATIO)
            val secondary = Contrast.ensureContrast(
                hslToColor((hue + 24f) % 360f, sat.coerceIn(0.36f, 0.62f), 0.36f),
                container,
                Contrast.MIN_LARGE_TEXT_OR_UI_RATIO
            )
            val onPrimary = Contrast.onColor(primary)
            val textHigh = hslToColor(hue, chroma * 0.55f, 0.110f)
            val textMuted = hslToColor(hue, chroma * 0.35f, 0.360f)
            val textTertiary = hslToColor(hue, chroma * 0.28f, 0.500f)

            TonalSurfacePalette(
                surface = surface,
                low = low,
                container = container,
                high = high,
                primary = primary,
                secondary = secondary,
                onPrimary = onPrimary,
                textHigh = textHigh,
                textMuted = textMuted,
                textTertiary = textTertiary
            )
        }
    }

    fun rgbToHsl(color: Color): Triple<Float, Float, Float> {
        val r = color.red
        val g = color.green
        val b = color.blue
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC
        val l = (maxC + minC) / 2f
        val s = if (delta < 1e-5f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f)).coerceAtLeast(1e-5f)
        }
        val h = when {
            delta < 1e-5f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return Triple((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    fun hslToColor(hueDeg: Float, saturation: Float, lightness: Float): Color {
        val h = ((hueDeg % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val l = lightness.coerceIn(0f, 1f)
        val c = (1f - abs(2f * l - 1f)) * s
        val x = c * (1f - abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }
}

/**
 * Interactive Accent Color & Tonal Palette Picker.
 * Lets the user tap any curated Material 3 Tonal preset or slide to any custom hue,
 * immediately deriving harmonious Surface / Low / Container / High / Primary / On Primary tokens.
 */
@Composable
fun AccentColorPickerSection(
    selectedHex: String,
    onSelectHex: (String) -> Unit,
    modifier: Modifier = Modifier,
    showTokenPreview: Boolean = true
) {
    val tokens = LocalOmniTokens.current
    val normalizedSelected = remember(selectedHex) {
        TonalColorSystem.normalizeHex(selectedHex).ifEmpty { TonalColorSystem.DEFAULT_ACCENT_HEX }
    }
    val currentColor = remember(normalizedSelected) {
        parseHexColor(normalizedSelected, Color(0xFFA8E6CF))
    }
    val (initialHue, initialSat, _) = remember(currentColor) { TonalColorSystem.rgbToHsl(currentColor) }
    var customHue by remember(normalizedSelected) { mutableFloatStateOf(initialHue) }
    var customSat by remember(normalizedSelected) { mutableFloatStateOf(initialSat.coerceIn(0.25f, 0.80f)) }
    var showCustomSlider by remember { mutableStateOf(false) }

    val previewPalette = remember(currentColor, tokens.colors.isDark) {
        TonalColorSystem.generate(currentColor, tokens.colors.isDark)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Accent Color & Tonal Harmony",
                    style = tokens.typography.titleMedium,
                    color = tokens.colors.textPrimary
                )
                Text(
                    text = "Auto-tints surfaces, buttons, and focus ring ($normalizedSelected)",
                    style = tokens.typography.labelMedium,
                    color = tokens.colors.textSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (showCustomSlider) tokens.colors.accent else tokens.colors.surfaceRaised)
                    .border(1.dp, tokens.colors.outlineSubtle, CircleShape)
                    .clickable(role = Role.Button) { showCustomSlider = !showCustomSlider }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Colorize,
                        contentDescription = "Custom color",
                        tint = if (showCustomSlider) tokens.colors.onAccent else tokens.colors.textPrimary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Custom",
                        style = tokens.typography.labelSmall,
                        color = if (showCustomSlider) tokens.colors.onAccent else tokens.colors.textPrimary
                    )
                }
            }
        }

        // Preset color swatch row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(TonalColorSystem.PRESETS, key = { it.id }) { preset ->
                val isSelected = normalizedSelected.equals(preset.hex, ignoreCase = true)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.RadioButton) { onSelectHex(preset.hex) }
                        .padding(horizontal = 2.dp, vertical = 2.dp)
                        .semantics { contentDescription = "${preset.name} accent color" }
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(preset.color)
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) tokens.colors.textPrimary else tokens.colors.outlineSubtle,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Contrast.onColor(preset.color),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Text(
                        text = preset.name,
                        style = tokens.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (isSelected) tokens.colors.textPrimary else tokens.colors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }

        // Custom Hue + Saturation picker
        if (showCustomSlider) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(tokens.colors.surfaceRaised)
                    .border(1.dp, tokens.colors.outlineSubtle, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Hue Spectrum",
                    style = tokens.typography.labelMedium,
                    color = tokens.colors.textSecondary
                )
                val spectrumColors = remember {
                    listOf(
                        Color(0xFFFF8A8A),
                        Color(0xFFF2CA85),
                        Color(0xFFB5DF9B),
                        Color(0xFFA8E6CF),
                        Color(0xFF9AD4F5),
                        Color(0xFFCBB8FF),
                        Color(0xFFF5B8C8),
                        Color(0xFFFF8A8A)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .clip(CircleShape)
                        .pointerInput(Unit) {
                            detectTapGestures { offset ->
                                val fraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                customHue = fraction * 360f
                                val picked = TonalColorSystem.hslToColor(customHue, customSat, 0.78f)
                                onSelectHex(TonalColorSystem.colorToHex(picked))
                            }
                        }
                        .pointerInput(Unit) {
                            detectHorizontalDragGestures { change, _ ->
                                val fraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                customHue = fraction * 360f
                                val picked = TonalColorSystem.hslToColor(customHue, customSat, 0.78f)
                                onSelectHex(TonalColorSystem.colorToHex(picked))
                            }
                        }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(spectrumColors),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                        val knobX = ((customHue / 360f).coerceIn(0f, 1f)) * size.width
                        drawCircle(
                            color = Color.White,
                            radius = size.height * 0.44f,
                            center = Offset(knobX.coerceIn(size.height * 0.5f, size.width - size.height * 0.5f), size.height / 2f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vibrance",
                        style = tokens.typography.labelMedium,
                        color = tokens.colors.textSecondary
                    )
                    Text(
                        text = "${(customSat * 100).toInt()}%",
                        style = tokens.typography.labelSmall,
                        color = tokens.colors.accent
                    )
                }
                Slider(
                    value = customSat,
                    onValueChange = { sat ->
                        customSat = sat
                        val picked = TonalColorSystem.hslToColor(customHue, sat, 0.78f)
                        onSelectHex(TonalColorSystem.colorToHex(picked))
                    },
                    valueRange = 0.15f..0.85f,
                    colors = SliderDefaults.colors(
                        thumbColor = tokens.colors.accent,
                        activeTrackColor = tokens.colors.accent,
                        inactiveTrackColor = tokens.colors.surfaceSolid
                    )
                )
            }
        }

        // Compact live tonal swatch strip (Surface -> Low -> Container -> High -> Primary)
        if (showTokenPreview) {
            val previewStops = listOf(
                "Surface" to previewPalette.surface,
                "Low" to previewPalette.low,
                "Container" to previewPalette.container,
                "High" to previewPalette.high,
                "Primary" to previewPalette.primary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                previewStops.forEach { (label, swatch) ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(swatch)
                            .border(0.75.dp, tokens.colors.outlineSubtle, RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Medium,
                            color = Contrast.onColor(swatch),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
