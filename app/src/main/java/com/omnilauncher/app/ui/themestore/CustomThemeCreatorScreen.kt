package com.omnilauncher.app.ui.themestore

import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.OmniCard
import com.omnilauncher.app.ui.design.components.OmniSectionDivider

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.data.repository.ThemeRepository
import com.omnilauncher.app.themeengine.*
import com.omnilauncher.app.ui.design.*
import com.omnilauncher.app.ui.tour.FeatureHelpDot
import com.omnilauncher.app.ui.tour.FeatureHelpId
import kotlinx.coroutines.launch
import java.util.Locale

private val BG_SWATCHES_DARK = listOf("#070B12", "#0D0221", "#04141A", "#111827", "#140905", "#000000")
private val BG_SWATCHES_LIGHT = listOf("#F8FAFC", "#F5F0E6", "#EEF4FA", "#EEF7F3", "#F4F0FA", "#EDF0F4")
private val ACCENT_SWATCHES = listOf("#00F0FF", "#FF2A6D", "#8B5CF6", "#10B981", "#F59E0B", "#3B82F6", "#F43F5E", "#A3E635")
private val ICON_SHAPES = listOf("SQUIRCLE", "CIRCLE", "ROUNDED_SQUARE", "HEXAGON", "SHIELD", "TEARDROP")
private val CLOCK_STYLES = listOf("CONCENTRIC_HUD_DIAL", "EXECUTIVE_GEOMETRIC", "STACKED_BOLD", "ANALOG_CLASSIC", "NEON_GLOW", "COMPACT_INLINE")
private val DOCK_STYLES = listOf("FLOATING_GLASS_DOCK", "FLOATING_NEON", "TASKBAR", "MINIMAL_DOCK")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomThemeCreatorScreen(
    themeRepository: ThemeRepository,
    showHelpDots: Boolean = true,
    onBack: () -> Unit,
    onSavedAndApplied: () -> Unit
) {
    val omni = LocalOmniTheme.current
    val scope = rememberCoroutineScope()

    var themeName by remember { mutableStateOf("My Animated Theme") }
    var isDark by remember { mutableStateOf(true) }
    var bgHex by remember { mutableStateOf("#070B12") }
    var primaryHex by remember { mutableStateOf("#00F0FF") }
    var secondaryHex by remember { mutableStateOf("#8B5CF6") }
    var selectedEngine by remember { mutableStateOf(AnimatedBgType.COSMIC_PARTICLES) }
    var animSpeed by remember { mutableFloatStateOf(1.0f) }
    var iconShape by remember { mutableStateOf("SQUIRCLE") }
    var clockStyle by remember { mutableStateOf("CONCENTRIC_HUD_DIAL") }
    var dockStyle by remember { mutableStateOf("FLOATING_GLASS_DOCK") }

    val bgColor = parseHexColor(bgHex, Color(0xFF070B12))
    val primaryColor = parseHexColor(primaryHex, Color(0xFF00F0FF))
    val secondaryColor = parseHexColor(secondaryHex, Color(0xFF8B5CF6))
    val surfaceHex = if (isDark) "#301E293B" else "#CCFFFFFF"
    val surfaceColor = parseHexColor(surfaceHex, Color(0x301E293B))
    val textPrimaryHex = if (isDark) "#F8FAFC" else "#0F172A"
    val textSecondaryHex = if (isDark) "#94A3B8" else "#475569"
    val textPrimaryColor = parseHexColor(textPrimaryHex, Color.White)
    val saveContentColor = if (primaryColor.luminance() > 0.55f) Color(0xFF070B12) else Color.White

    Scaffold(
        containerColor = omni.backgroundColor,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = true)
                        .omniPressScale(0.97f, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = omni.textPrimaryColor, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Theme Studio", color = omni.textPrimaryColor, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                        FeatureHelpDot(FeatureHelpId.CUSTOM_THEME_CREATOR, enabled = showHelpDots)
                    }
                    Text("Live smooth phone preview", color = omni.textSecondaryColor.copy(alpha = 0.78f), fontSize = 11.sp)
                }
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(Color.Transparent, omni.backgroundColor.copy(alpha = 0.94f), omni.backgroundColor)))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Button(
                    onClick = {
                        val config = ThemePackConfig(
                            themeId = "custom_${System.currentTimeMillis()}",
                            name = themeName.trim().ifBlank { "Custom Theme" },
                            category = "CUSTOM",
                            isDark = isDark,
                            layoutPreset = "CLASSIC_GRID",
                            dockStyle = dockStyle,
                            colors = ThemeColors(
                                background = bgHex,
                                surfaceGlass = surfaceHex,
                                primaryAccent = primaryHex,
                                secondaryAccent = secondaryHex,
                                textPrimary = textPrimaryHex,
                                textSecondary = textSecondaryHex,
                                borderGlow = primaryHex
                            ),
                            typography = ThemeTypography(
                                clockFont = if (clockStyle == "CONCENTRIC_HUD_DIAL" || clockStyle == "NEON_GLOW") "orbitron_bold" else "inter_medium",
                                bodyFont = "inter_medium",
                                clockStyle = clockStyle
                            ),
                            icons = ThemeIcons(shapeMask = iconShape, borderWidthDp = 1.2f, tintMode = "NONE", showLabels = true),
                            backgroundEffect = ThemeBackgroundEffect(
                                type = if (selectedEngine == AnimatedBgType.NONE) "NONE" else "ANIMATED_CANVAS",
                                assetName = selectedEngine.name.lowercase(),
                                interactiveParticles = selectedEngine == AnimatedBgType.COSMIC_PARTICLES,
                                animatedBgType = selectedEngine.name,
                                animationSpeed = animSpeed
                            ),
                            isCustom = true
                        )
                        scope.launch {
                            val saved = themeRepository.saveCustomTheme(config)
                            themeRepository.applyTheme(saved.themeId)
                            onSavedAndApplied()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = primaryColor, contentColor = saveContentColor),
                    border = BorderStroke(0.75.dp, Color.White.copy(alpha = 0.28f))
                ) {
                    Icon(Icons.Rounded.Save, contentDescription = null, tint = saveContentColor, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Save & Apply Theme", color = saveContentColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                LivePhonePreviewCard(
                    themeName = themeName.ifBlank { "Custom Theme" },
                    selectedEngine = selectedEngine,
                    animSpeed = animSpeed,
                    bgColor = bgColor,
                    surfaceColor = surfaceColor,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    textPrimaryColor = textPrimaryColor,
                    iconShape = iconShape,
                    dockStyle = dockStyle
                )
            }

            item {
                Column {
                    OmniHeadingText("Identity & Palette")
                    OmniCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            OutlinedTextField(
                                value = themeName,
                                onValueChange = { if (it.length <= 36) themeName = it },
                                label = { Text("Theme Name") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Dark Mode Palette", color = omni.textPrimaryColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Switch(
                                    checked = isDark,
                                    onCheckedChange = { dark ->
                                        isDark = dark
                                        bgHex = if (dark) BG_SWATCHES_DARK.first() else BG_SWATCHES_LIGHT.first()
                                    }
                                )
                            }
                        }
                        OmniSectionDivider()
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            SwatchRow("Background", if (isDark) BG_SWATCHES_DARK else BG_SWATCHES_LIGHT, bgHex, primaryColor) { bgHex = it }
                            SwatchRow("Primary Accent", ACCENT_SWATCHES, primaryHex, primaryColor) { primaryHex = it }
                            SwatchRow("Secondary Accent", ACCENT_SWATCHES.reversed(), secondaryHex, secondaryColor) { secondaryHex = it }
                        }
                    }
                }
            }

            item {
                Column {
                    OmniHeadingText("Live smooth Motion Engine")
                    OmniCard {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnimatedBgType.entries.forEach { eng ->
                                    OmniFilterChip(eng.displayName, selectedEngine == eng, { selectedEngine = eng })
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Animation Speed", color = omni.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(String.format(Locale.US, "%.1fx", animSpeed), color = primaryColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(value = animSpeed, onValueChange = { animSpeed = it }, valueRange = 0.5f..2.0f)
                        }
                    }
                }
            }

            item {
                Column {
                    OmniHeadingText("Geometry & Chrome")
                    OmniCard {
                        SelectorRow("Icon Shape", ICON_SHAPES, iconShape) { iconShape = it }
                        OmniSectionDivider()
                        SelectorRow("Clock Style", CLOCK_STYLES, clockStyle) { clockStyle = it }
                        OmniSectionDivider()
                        SelectorRow("Dock Style", DOCK_STYLES, dockStyle) { dockStyle = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePhonePreviewCard(
    themeName: String,
    selectedEngine: AnimatedBgType,
    animSpeed: Float,
    bgColor: Color,
    surfaceColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    textPrimaryColor: Color,
    iconShape: String,
    dockStyle: String
) {
    val omni = LocalOmniTheme.current
    val resolvedShape = remember(iconShape) { resolveIconShapeMask(iconShape) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = true)
            .padding(vertical = 18.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(208.dp)
                .height(260.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(Color(0xFF05070C))
                .border(1.5.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), primaryColor.copy(alpha = 0.52f))), RoundedCornerShape(32.dp))
                .padding(6.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp))) {
                AnimatedThemeBackground(
                    bgType = selectedEngine,
                    animationSpeed = animSpeed,
                    primaryColor = primaryColor,
                    secondaryColor = secondaryColor,
                    backgroundColor = bgColor,
                    modifier = Modifier.fillMaxSize()
                )
                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("09:41", color = textPrimaryColor, fontSize = 32.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.2).sp)
                        Text(themeName, color = primaryColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(if (dockStyle == "TASKBAR") RoundedCornerShape(8.dp) else CircleShape)
                            .background(surfaceColor.copy(alpha = 0.75f))
                            .border(0.75.dp, primaryColor.copy(alpha = 0.45f), if (dockStyle == "TASKBAR") RoundedCornerShape(8.dp) else CircleShape)
                            .padding(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(primaryColor, secondaryColor, textPrimaryColor.copy(alpha = 0.7f), primaryColor.copy(alpha = 0.7f)).forEach { c ->
                            Box(Modifier.size(18.dp).clip(resolvedShape).background(c))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SwatchRow(label: String, hexes: List<String>, selectedHex: String, glowColor: Color, onSelect: (String) -> Unit) {
    val omni = LocalOmniTheme.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, color = omni.textPrimaryColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            hexes.forEach { hex ->
                val color = parseHexColor(hex, Color.Gray)
                val selected = hex.equals(selectedHex, true)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(if (selected) 2.2.dp else 1.dp, if (selected) glowColor else Color.White.copy(alpha = 0.25f), CircleShape)
                        .omniPressScale(0.97f) { onSelect(hex) },
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (color.luminance() > 0.5f) Color(0xFF070B12) else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectorRow(title: String, options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val omni = LocalOmniTheme.current
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(title, color = omni.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { opt ->
                OmniFilterChip(opt.replace('_', ' '), selected == opt, { onSelect(opt) })
            }
        }
    }
}
