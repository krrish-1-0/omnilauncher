package com.omnilauncher.app.ui.customizer

import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.OmniCard

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.BuiltInIconPack
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.IconPackInfo
import com.omnilauncher.app.core.launcher.IconPackParser
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import androidx.compose.foundation.Image
import com.omnilauncher.app.themeengine.rememberThemeThumbnail
import com.omnilauncher.app.themeengine.LocalOmniTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Dedicated Icon Pack Studio & Icon Page (v8 Pro).
 * - Live 5-Icon Interactive Preview over the active 3D animated theme
 * - 12 Built-In Pro Icon Packs (zero external downloads needed)
 * - External Play Store ADW / Nova / GO Icon Packs
 * - Global Icon Shape, Size, Padding/Scale, Label Visibility, and 3D Engine Performance Mode
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IconPackStudioScreen(
    settings: LauncherSettings,
    sampleApps: List<AppInfo>,
    iconCache: IconCache,
    iconPackParser: IconPackParser,
    onUpdateSettings: (LauncherSettings) -> Unit,
    onBack: () -> Unit
) {
    val omni = LocalOmniTheme.current
    var draft by remember(settings) { mutableStateOf(settings) }
    var installedPacks by remember { mutableStateOf<List<IconPackInfo>>(emptyList()) }

    LaunchedEffect(Unit) {
        installedPacks = withContext(Dispatchers.IO) { iconPackParser.getInstalledIconPacks() }
    }

    val previewApps = remember(sampleApps) { sampleApps.take(5) }
    val shapes = listOf("SQUIRCLE", "CIRCLE", "ROUNDED_SQUARE", "OCTAGON", "HEXAGON", "TEARDROP")
    val perfModes = listOf(
        Triple("ECO", "Battery saver", "Static previews & lower motion"),
        Triple("BALANCED", "Balanced", "Standard visual effects"),
        Triple("HIGH_REFRESH", "High motion", "Full ambient effects when enabled")
    )

    fun commit(updated: LauncherSettings, clearCache: Boolean = false) {
        draft = updated
        if (clearCache) iconCache.clear()
        onUpdateSettings(updated)
    }

    Box(modifier = Modifier.fillMaxSize().background(omni.backgroundColor)) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                    title = {
                        Column {
                            Text(
                                text = "Icon Pack Studio",
                                color = omni.textPrimaryColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp
                            )
                            Text(
                                text = "Built-In Icon Packs + Play Store Packs",
                                color = omni.textSecondaryColor,
                                fontSize = 11.sp
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = omni.textPrimaryColor)
                        }
                    }
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // 1. LIVE 5-ICON PREVIEW OVER ACTIVE 3D THEME
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.dp, omni.primaryAccentColor.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
                    ) {
                        val previewThumb by rememberThemeThumbnail(omni.config)
                        previewThumb?.let { bmp ->
                            Image(
                                bitmap = bmp,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f))
                        )
                        Column(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LIVE ICON PREVIEW",
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )
                                Text(
                                    text = BuiltInIconPack.fromId(draft.activeIconPackId)?.displayName
                                        ?: installedPacks.firstOrNull { it.packageName == draft.activeIconPackId }?.label
                                        ?: "Custom Pack",
                                    color = omni.primaryAccentColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                previewApps.forEach { app ->
                                    LivePreviewIconTile(
                                        app = app,
                                        settings = draft,
                                        iconCache = iconCache,
                                        accentInt = omni.primaryAccentColor.toArgb()
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. 12 BUILT-IN PRO ICON PACKS
                item {
                    Column {
                        OmniHeadingText("${BuiltInIconPack.entries.size} Built-In Pro Icon Packs")
                        Spacer(Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(BuiltInIconPack.entries, key = { it.id }) { pack ->
                                val selected = draft.activeIconPackId == pack.id
                                Column(
                                    modifier = Modifier
                                        .width(126.dp)
                                        .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = true)
                                        .omniPressScale(0.97f) {
                                            commit(draft.copy(activeIconPackId = pack.id), clearCache = true)
                                        }
                                        .padding(12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // 2x2 live swatch preview
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(Color(pack.previewPlateHex))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                brush = Brush.linearGradient(
                                                    listOf(Color(pack.previewPrimaryHex), Color(pack.previewSecondaryHex))
                                                ),
                                                shape = RoundedCornerShape(16.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Apps,
                                            contentDescription = null,
                                            tint = Color(pack.previewPrimaryHex),
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = pack.displayName,
                                        color = omni.textPrimaryColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = pack.subtitle,
                                        color = omni.textSecondaryColor,
                                        fontSize = 9.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. EXTERNAL PLAY STORE ICON PACKS (ADW / NOVA / GO)
                item {
                    Column {
                        OmniHeadingText("Installed Play Store Icon Packs (${installedPacks.size})")
                        Spacer(Modifier.height(6.dp))
                        OmniCard {
                            if (installedPacks.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = omni.secondaryAccentColor)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text("No external icon packs installed", color = omni.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        Text("Install any ADW / Nova / GO icon pack from Play Store and it will appear here automatically.", color = omni.textSecondaryColor, fontSize = 11.sp)
                                    }
                                }
                            } else {
                                installedPacks.forEach { pack ->
                                    val selected = draft.activeIconPackId == pack.packageName
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .omniPressScale(0.97f) {
                                                commit(draft.copy(activeIconPackId = pack.packageName), clearCache = true)
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = if (selected) Icons.Rounded.CheckCircle else Icons.Rounded.Style,
                                            contentDescription = null,
                                            tint = if (selected) omni.primaryAccentColor else omni.textSecondaryColor
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(pack.label, color = omni.textPrimaryColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                            Text(pack.packageName, color = omni.textSecondaryColor, fontSize = 11.sp)
                                        }
                                        if (selected) {
                                            Text("ACTIVE", color = omni.primaryAccentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. GLOBAL ICON SHAPE SELECTOR
                item {
                    Column {
                        OmniHeadingText("Global Icon Shape")
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shapes) { shape ->
                                val active = draft.iconShape.equals(shape, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = active, accentBorder = active)
                                        .omniPressScale(0.97f) {
                                            commit(draft.copy(iconShape = shape), clearCache = true)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = shape.replace("_", " "),
                                        color = if (active) omni.primaryAccentColor else omni.textPrimaryColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. GEOMETRY, LABELS & ZERO-LAG PERFORMANCE GOVERNOR
                item {
                    Column {
                        OmniHeadingText("Icon Geometry & Zero-Lag Engine")
                        Spacer(Modifier.height(6.dp))
                        OmniCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Icon Size: ${(draft.iconSizeScale * 100).toInt()}%", color = omni.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Slider(
                                    value = draft.iconSizeScale,
                                    onValueChange = { draft = draft.copy(iconSizeScale = it) },
                                    onValueChangeFinished = { commit(draft) },
                                    valueRange = 0.70f..1.25f
                                )

                                Text("Glyph Padding Scale: ${(draft.iconPaddingScale * 100).toInt()}%", color = omni.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Slider(
                                    value = draft.iconPaddingScale,
                                    onValueChange = { draft = draft.copy(iconPaddingScale = it) },
                                    onValueChangeFinished = { commit(draft, clearCache = true) },
                                    valueRange = 0.65f..1.10f
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Hide App Labels", color = omni.textPrimaryColor, fontSize = 13.sp)
                                    Switch(
                                        checked = draft.hideIconLabels,
                                        onCheckedChange = { commit(draft.copy(hideIconLabels = it)) }
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("3D Gyro-Parallax Depth", color = omni.textPrimaryColor, fontSize = 13.sp)
                                        Text("Subtle tilt parallax on Home (disabled in reduced motion)", color = omni.textSecondaryColor, fontSize = 11.sp)
                                    }
                                    Switch(
                                        checked = draft.gyroParallaxEnabled,
                                        onCheckedChange = { commit(draft.copy(gyroParallaxEnabled = it)) }
                                    )
                                }

                                Text("Animation Performance Governor", color = omni.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    perfModes.forEach { (id, title, sub) ->
                                        val selected = draft.performanceMode.equals(id, true)
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .omniGlassSurface(shape = RoundedCornerShape(20.dp), strong = true)
                                                .omniPressScale(0.97f) { commit(draft.copy(performanceMode = id)) }
                                                .padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(title, color = if (selected) omni.primaryAccentColor else omni.textPrimaryColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            Text(sub, color = omni.textSecondaryColor, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePreviewIconTile(
    app: AppInfo,
    settings: LauncherSettings,
    iconCache: IconCache,
    accentInt: Int
) {
    val bmp by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = app.appKey,
        key2 = settings.activeIconPackId,
        key3 = "${settings.iconShape}|${settings.iconPaddingScale}|$accentInt"
    ) {
        value = iconCache.getIcon(
            app = app,
            targetSizePx = 144,
            globalPackId = settings.activeIconPackId,
            globalShape = settings.iconShape,
            paddingScale = settings.iconPaddingScale,
            accentColorInt = accentInt
        )
    }

    val iconDp = (46.dp * settings.iconSizeScale.coerceIn(0.75f, 1.15f))
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(58.dp)) {
        Box(modifier = Modifier.size(iconDp), contentAlignment = Alignment.Center) {
            val loadedBmp = bmp
            if (loadedBmp != null) {
                Image(
                    bitmap = loadedBmp,
                    contentDescription = app.displayLabel,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            }
        }
        if (!settings.hideIconLabels) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = app.displayLabel,
                color = Color.White,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
