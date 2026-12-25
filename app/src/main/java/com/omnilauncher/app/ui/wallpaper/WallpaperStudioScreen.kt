package com.omnilauncher.app.ui.wallpaper

import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.OmniCard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.wallpaper.WallpaperColorPalette
import com.omnilauncher.app.core.wallpaper.WallpaperStudioManager
import com.omnilauncher.app.core.wallpaper.WallpaperTarget
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.themeengine.parseHexColor
import kotlinx.coroutines.launch

@Composable
fun WallpaperStudioScreen(
    wallpaperStudioManager: WallpaperStudioManager,
    allThemes: List<ThemePackConfig>,
    dynamicMaterialYouEnabled: Boolean,
    onToggleDynamicMaterialYou: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val theme = LocalOmniTheme.current
    val scope = rememberCoroutineScope()
    var palette by remember { mutableStateOf<WallpaperColorPalette?>(null) }
    var selectedTarget by remember { mutableStateOf(WallpaperTarget.BOTH) }
    var applyingThemeId by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        palette = wallpaperStudioManager.extractSystemWallpaperPalette(
            fallbackPrimary = theme.primaryAccentColor.toArgb(),
            fallbackSecondary = theme.secondaryAccentColor.toArgb(),
            fallbackTertiary = theme.backgroundColor.toArgb()
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(theme.backgroundColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = theme.textPrimaryColor)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("Wallpaper Studio", color = theme.textPrimaryColor, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text("System palette extractor & Procedural wallpaper generator", color = theme.textSecondaryColor, fontSize = 12.sp)
            }
        }

        // Extracted Live System Wallpaper Palette (API 27+ WallpaperColors, zero SecurityException)
        OmniHeadingText("Extracted System Wallpaper Palette")
        OmniCard {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val p = palette
                Text(
                    text = p?.sourceLabel ?: "Reading wallpaper colors...",
                    color = theme.textPrimaryColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (p != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PaletteSwatchChip("Primary", Color(p.primaryArgb), Modifier.weight(1f))
                        PaletteSwatchChip("Secondary", Color(p.secondaryArgb), Modifier.weight(1f))
                        PaletteSwatchChip("Tertiary", Color(p.tertiaryArgb), Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Dynamic Material You Sync",
                            color = theme.textSecondaryColor,
                            fontSize = 12.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (dynamicMaterialYouEnabled) theme.primaryAccentColor else theme.textSecondaryColor.copy(alpha = 0.2f))
                                .omniPressScale(0.97f) { onToggleDynamicMaterialYou(!dynamicMaterialYouEnabled) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                if (dynamicMaterialYouEnabled) "Synced ON" else "Enable Sync",
                                color = if (dynamicMaterialYouEnabled) Color(0xFF070B12) else theme.textPrimaryColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Target Selector (Home / Lock / Both)
        OmniHeadingText("Apply Destination")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WallpaperTarget.entries.forEach { target ->
                val selected = selectedTarget == target
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(if (selected) theme.primaryAccentColor else theme.surfaceGlassColor.copy(alpha = 0.8f))
                        .border(0.75.dp, if (selected) theme.primaryAccentColor else Color.White.copy(alpha = 0.14f), CircleShape)
                        .omniPressScale(0.97f) { selectedTarget = target },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        target.label,
                        color = if (selected) Color(0xFF070B12) else theme.textPrimaryColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        if (statusMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = true)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(statusMessage.orEmpty(), color = theme.textPrimaryColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        // Procedural 3D Theme-to-Wallpaper Gallery
        OmniHeadingText("Procedural Theme Wallpapers")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            itemsIndexed(allThemes, key = { _, item -> item.themeId }) { idx, item ->
                val bg = item.colors.backgroundColor
                val pri = item.colors.primaryAccentColor
                val sec = item.colors.secondaryAccentColor
                val isApplying = applyingThemeId == item.themeId

                Column(
                    modifier = Modifier
                        .width(142.dp)
                        .height(230.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(bg, pri.copy(alpha = 0.42f), sec.copy(alpha = 0.38f), bg)))
                        .border(1.dp, pri.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                        .omniPressScale(0.97f) {
                            if (applyingThemeId != null) return@omniPressScale
                            applyingThemeId = item.themeId
                            statusMessage = null
                            scope.launch {
                                val res = wallpaperStudioManager.applyProceduralThemeWallpaper(
                                    bgArgb = bg.toArgb(),
                                    primaryArgb = pri.toArgb(),
                                    secondaryArgb = sec.toArgb(),
                                    seed = idx + 7,
                                    target = selectedTarget
                                )
                                applyingThemeId = null
                                statusMessage = res.fold(
                                    onSuccess = { "Applied '${item.name}' to ${selectedTarget.label}!" },
                                    onFailure = { "Could not set wallpaper: ${it.message}" }
                                )
                            }
                        }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = pri)
                        } else {
                            Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = pri, modifier = Modifier.size(15.dp))
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            item.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            if (isApplying) "Rendering..." else "Tap to Set",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteSwatchChip(label: String, color: Color, modifier: Modifier = Modifier) {
    val theme = LocalOmniTheme.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(theme.backgroundColor.copy(alpha = 0.55f))
            .border(0.75.dp, color.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
        )
        Text(label, color = theme.textPrimaryColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}
