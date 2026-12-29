package com.omnilauncher.app.themeengine

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.serialization.Serializable

enum class AnimatedBgType(val displayName: String, val subtitle: String, val is3D: Boolean = false) {
    NONE("Static / None", "Clean wallpaper or solid backdrop", false),

    // Flagship Real-Time 3D Focal Engines (AGSL API 33+ & 3D Canvas API 26-32)
    ENG_EARTH_REAL_3D("Real 3D Earth", "Photorealistic 3D Earth with continents, clouds, ocean glint & city lights", true),
    ENG_VIBRANIUM_SHIELD_3D("3D Vibranium Shield", "Brushed metallic concentric shield with beveled 5-point star & gyro sheen", true),
    ENG_ARC_REACTOR_3D("3D Arc Reactor", "Machined palladium core with 10 radial coils & calm plasma aperture", true),
    ENG_MJOLNIR_STORM_3D("3D Storm Forge", "Sculpted brushed Uru crest with distant atmospheric lightning", true),
    ENG_MYSTIC_PORTAL_3D("3D Sorcerer Mandala", "Counter-rotating golden sacred-geometry rings & ember sparks", true),
    ENG_PANTHER_KINETIC_3D("3D Kinetic Weave", "Matte carbon-hex armor plates with gyro-reactive kinetic ripples", true),

    // Real-Time 3D Cosmic, Nature & Luxury Engines
    ENG_PLANET_SPHERE("3D Planet Orbit", "Ray-traced 3D planet with terminator & atmospheric limb", true),
    ENG_RING_PLANET("3D Ringed World", "3D planet with tilted translucent Cassini orbital rings", true),
    ENG_BLACK_HOLE("3D Event Horizon", "3D gravitational lensing & swirling accretion disc", true),
    ENG_SOLAR_CORONA("3D Solar Corona", "3D eclipse corona & solar prominences", true),
    ENG_MANDALA_3D("3D Precision Dial", "Perspective 3D counter-rotating telemetry rings", true),
    ENG_HEX_MATRIX("3D Hex Lattice", "Perspective 3D architectural hex armor with subtle pulse", true),
    ENG_CYBER_GRID("3D Horizon Grid", "Infinite 3D perspective architectural horizon grid", true),
    ENG_TUNNEL_WARP("3D Starjump Warp", "3D starfield warp corridor & depth streaks", true),
    ENG_AURORA_CURTAINS("3D Aurora Curtains", "Volumetric 3D undulating northern light ribbons", true),
    ENG_TERRAIN_RAY("3D Living Terrain", "Ray-marched 3D dunes, basalt ridges & ocean swells", true),
    ENG_GLASS_RAIN("3D Rainy Glass", "Refractive 3D raindrops over soft city bokeh", true),
    ENG_PARTICLE_DEPTH("3D Depth Particles", "Multi-plane 3D drifting petals, snow & forest sunbeams", true),
    ENG_SDF_SCULPTURE("3D Liquid Sculpture", "Ray-marched 3D brushed gold, titanium & crystal forms", true),
    ENG_VOLUMETRIC_NEBULA("3D Deep Nebula", "Domain-warped 3D cosmic dust & misty atmosphere", true),

    // Legacy 2D/2.5D engines (backward compatibility for custom themes)
    COSMIC_PARTICLES("Cosmic Particles", "Soft drifting stardust & trails", false),
    CYBER_MATRIX_RAIN("Code Cascade", "Falling vertical digital rain", false),
    AURORA_WAVES("Aurora Waves", "Drifting northern lights ribbons", false),
    NEON_HUD_RADAR("Tactical Radar", "Rotating telemetry radar sweep", false),
    LIQUID_MESH_GRADIENT("Liquid Mesh", "Smoothly morphing radial gradient mesh", false),
    STARFIELD_WARP("Starfield Warp", "3D hyperspace stars flying outward", true),
    FIREFLY_FOREST("Firefly Forest", "Warm glowing bobbing fireflies", false),
    FROSTED_SNOW_BUBBLES("Frosted Drift", "Weightless drifting bokeh & snow", false);

    companion object {
        fun fromString(raw: String?): AnimatedBgType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ENG_EARTH_REAL_3D
    }
}

@Immutable
@Serializable
data class ThemePackConfig(
    val themeId: String,
    val name: String,
    val category: String,
    val isDark: Boolean,
    val layoutPreset: String,
    val dockStyle: String,
    val colors: ThemeColors,
    val typography: ThemeTypography,
    val icons: ThemeIcons,
    val backgroundEffect: ThemeBackgroundEffect,
    val widgets: List<String> = emptyList(),
    val tagline: String = "",
    val isCustom: Boolean = false
) {
    val resolvedAnimatedBgType: AnimatedBgType
        get() {
            val explicit = AnimatedBgType.fromString(backgroundEffect.animatedBgType)
            if (explicit != AnimatedBgType.NONE) return explicit
            return when {
                backgroundEffect.interactiveParticles -> AnimatedBgType.ENG_PARTICLE_DEPTH
                backgroundEffect.type.equals("PARTICLES", true) -> AnimatedBgType.COSMIC_PARTICLES
                backgroundEffect.assetName.contains("shield", true) -> AnimatedBgType.ENG_VIBRANIUM_SHIELD_3D
                backgroundEffect.assetName.contains("earth", true) -> AnimatedBgType.ENG_EARTH_REAL_3D
                else -> AnimatedBgType.ENG_EARTH_REAL_3D
            }
        }

    companion object {
        fun default(): ThemePackConfig = ThemePackConfig(
            themeId = "travertine_terraces",
            name = "Travertine Terraces",
            category = "MINERAL",
            isDark = true,
            layoutPreset = "CLASSIC_GRID",
            dockStyle = "FLOATING_GLASS_DOCK",
            colors = ThemeColors(
                background = "#182124",
                surfaceGlass = "#992A383C",
                primaryAccent = "#7A9499",
                secondaryAccent = "#D4B89B",
                textPrimary = "#F5F3EE",
                textSecondary = "#C5CED0",
                borderGlow = "#66E6DDD0"
            ),
            typography = ThemeTypography(
                clockFont = "inter_medium",
                bodyFont = "inter_medium",
                clockStyle = "MINERAL_TWO_WEIGHT"
            ),
            icons = ThemeIcons(
                shapeMask = "SQUIRCLE",
                borderWidthDp = 0.8f,
                tintMode = "NONE",
                showLabels = true
            ),
            backgroundEffect = ThemeBackgroundEffect(
                type = "IMAGE_LIVE",
                assetName = "travertine_terraces",
                interactiveParticles = false,
                animatedBgType = AnimatedBgType.ENG_SDF_SCULPTURE.name,
                animationSpeed = 0.45f,
                wallpaper = "travertine_terraces.jpg",
                overlay = "MIST"
            ),
            widgets = listOf("LIVE_WEATHER_PILL", "DAILY_AGENDA"),
            tagline = "Warm travertine pools • calm adaptive mineral glass"
        )
    }
}

@Immutable
@Serializable
data class ThemeColors(
    val background: String,
    val surfaceGlass: String,
    val primaryAccent: String,
    val secondaryAccent: String,
    val textPrimary: String,
    val textSecondary: String,
    val borderGlow: String
) {
    val backgroundColor: Color get() = parseHexColor(background, Color(0xFF0B0B0C))
    val surfaceGlassColor: Color get() = parseHexColor(surfaceGlass, Color(0xCC18181B))
    val primaryAccentColor: Color get() = parseHexColor(primaryAccent, Color(0xFFE6C79C))
    val secondaryAccentColor: Color get() = parseHexColor(secondaryAccent, Color(0xFFDF7A5E))
    val textPrimaryColor: Color get() = parseHexColor(textPrimary, Color(0xFFF5F2EC))
    val textSecondaryColor: Color get() = parseHexColor(textSecondary, Color(0xFFADA79E))
    val borderGlowColor: Color get() = parseHexColor(borderGlow, Color(0x55E6C79C))
}

@Immutable
@Serializable
data class ThemeTypography(
    val clockFont: String,
    val bodyFont: String,
    val clockStyle: String
)

@Immutable
@Serializable
data class ThemeIcons(
    val shapeMask: String,
    val borderWidthDp: Float,
    val tintMode: String,
    val showLabels: Boolean
)

@Immutable
@Serializable
data class ThemeBackgroundEffect(
    val type: String = "AGSL_3D_SHADER",
    val assetName: String = "",
    val interactiveParticles: Boolean = false,
    val animatedBgType: String = AnimatedBgType.ENG_EARTH_REAL_3D.name,
    val animationSpeed: Float = 0.9f,
    /** Bundled real-photo / artwork wallpaper inside assets/wallpapers (e.g. "earth_blue_marble.jpg"). */
    val wallpaper: String = "",
    /** Animated light overlay style drawn above the wallpaper (ARC, STORM, SHIELD, ORBIT, SNOW, ...). */
    val overlay: String = "NONE"
)

@Serializable
data class ThemeCatalog(
    val version: Int = 4,
    val updatedAt: String = "",
    val themes: List<ThemeCatalogEntry> = emptyList()
)

@Serializable
data class ThemeCatalogEntry(
    val themeId: String,
    val name: String,
    val category: String,
    val isDark: Boolean,
    val previewPrimaryHex: String,
    val previewBgHex: String,
    val downloadUrl: String = "",
    val version: Int = 4,
    val isBundled: Boolean = false
)

fun parseHexColor(hex: String, fallback: Color = Color.Transparent): Color {
    val clean = hex.trim().removePrefix("#")
    val normalized = when (clean.length) {
        6 -> "FF$clean"
        8 -> clean
        else -> return fallback
    }
    return runCatching { Color(normalized.toLong(16).toInt()) }.getOrDefault(fallback)
}
