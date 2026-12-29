package com.omnilauncher.app.ui.customizer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnilauncher.app.core.launcher.AppIconStudioCatalog
import com.omnilauncher.app.core.launcher.BuiltInIconPack
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.IconPackInfo
import com.omnilauncher.app.core.launcher.IconPackParser
import com.omnilauncher.app.core.launcher.StudioIconEntry
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.IconShapeMask
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.resolveIconShapeMask
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Loom Icon Pack Studio + 30-App Icon Studio Gallery:
 * - Studio Tab: Live 4-icon preview floating over wallpaper, Icon Packs (including Loom Studio 30),
 *   Adaptive Shapes, Icon Size slider, Wallpaper Adaptive Tint, and Show App Labels.
 * - Gallery Tab: All 30 handcrafted Application Icons (+ 30 bonus Social & Media icons) with
 *   category filters, search bar, Light/Dark preview toggle, full-size individual preview,
 *   Apply to any installed app, Apply Collection, Restore Previous, Reset to Original,
 *   and Custom Icon Import from device storage.
 */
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
    val studioCatalog = iconCache.appIconStudioCatalog
    val scope = rememberCoroutineScope()

    var draft by remember(settings) { mutableStateOf(settings) }
    var installedPacks by remember { mutableStateOf<List<IconPackInfo>>(emptyList()) }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Style & Packs, 1 = 30-Icon Gallery
    var refreshNonce by remember { mutableIntStateOf(0) }

    // Gallery state
    val allStudioIcons = remember { studioCatalog.getAllIcons() }
    val categories = remember(allStudioIcons) {
        listOf("All", "Core 30") + allStudioIcons.map { it.category }.distinct()
    }
    var selectedCategory by remember { mutableStateOf("Core 30") }
    var searchQuery by remember { mutableStateOf("") }
    var lightPreviewMode by remember { mutableStateOf(false) }
    var inspectingIcon by remember { mutableStateOf<StudioIconEntry?>(null) }
    var importTargetApp by remember { mutableStateOf<AppInfo?>(null) }
    var statusBanner by remember { mutableStateOf<String?>(null) }

    val customImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        val target = importTargetApp
        if (uri != null && target != null) {
            scope.launch(Dispatchers.IO) {
                val imported = studioCatalog.importCustomIconFromUri(target.packageName, uri)
                withContext(Dispatchers.Main) {
                    if (imported != null) {
                        iconCache.clear()
                        refreshNonce++
                        statusBanner = "Imported custom icon for ${target.displayLabel}"
                    } else {
                        statusBanner = "Could not import image"
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        installedPacks = withContext(Dispatchers.IO) { iconPackParser.getInstalledIconPacks() }
    }

    val previewApps = remember(sampleApps) { sampleApps.take(4) }

    val featuredPacks = remember(installedPacks) {
        buildList {
            add(BuiltInIconPack.LOOM_STUDIO_30.id to "Loom Studio 30")
            add(BuiltInIconPack.OMNI_MINERAL.id to "Loom Mineral")
            add(BuiltInIconPack.MATERIAL_MONO.id to "Mono Line")
            add(BuiltInIconPack.STOCK_ADAPTIVE.id to "Adaptive")
            add(BuiltInIconPack.LIQUID_GLASS.id to "Liquid Glass")
            add(BuiltInIconPack.PASTEL_CLAY.id to "Pastel Clay")
            add(BuiltInIconPack.OBSIDIAN_DARK.id to "Obsidian")
            add(BuiltInIconPack.LUXURY_GOLD.id to "Luxury Gold")
            add(BuiltInIconPack.STEALTH_MINIMAL.id to "Stealth")
            installedPacks.forEach { ext ->
                add(ext.packageName to ext.label)
            }
        }
    }

    val primaryShapes = listOf(
        IconShapeMask.SQUIRCLE to "Squircle",
        IconShapeMask.CHAMFER to "Chamfer",
        IconShapeMask.CIRCLE to "Circle",
        IconShapeMask.ROUNDED_SQUARE to "Rounded"
    )

    val filteredGalleryIcons = remember(allStudioIcons, selectedCategory, searchQuery) {
        val q = searchQuery.trim().lowercase()
        allStudioIcons.filter { entry ->
            val catMatch = when (selectedCategory) {
                "All" -> true
                "Core 30" -> entry.index in 1..30
                else -> entry.category.equals(selectedCategory, ignoreCase = true)
            }
            val queryMatch = q.isEmpty() ||
                entry.name.lowercase().contains(q) ||
                entry.category.lowercase().contains(q) ||
                entry.material.lowercase().contains(q)
            catMatch && queryMatch
        }
    }

    fun applyAndClose() {
        iconCache.clear()
        onUpdateSettings(draft)
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.22f),
                        Color.Transparent,
                        Color(0xFF141E22).copy(alpha = 0.52f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar: Back arrow + Icon Pack Studio + Apply pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "Icon Pack Studio",
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    )
                }

                Box(
                    modifier = Modifier
                        .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.9.dp)
                        .omniPressScale(0.95f, onClick = ::applyAndClose)
                        .padding(horizontal = 20.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Apply",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Mode Switcher Pills: Style Studio | 30-Icon Gallery
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp)
                    .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.8.dp)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Style & Packs", "Studio 30 Gallery (${allStudioIcons.size})").forEachIndexed { idx, label ->
                    val selected = activeTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (selected) Color(0xFFDDE4E4) else Color.Transparent)
                            .clickable { activeTab = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF1A2327) else Color.White.copy(alpha = 0.88f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            statusBanner?.let { banner ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF1E3A3F).copy(alpha = 0.88f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = banner,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = Color.White.copy(alpha = 0.8f),
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { statusBanner = null }
                    )
                }
            }

            if (activeTab == 0) {
                // Live 4-Icon Preview Row Floating Directly Over Wallpaper
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        previewApps.forEach { app ->
                            LivePreviewIconTile(
                                app = app,
                                settings = draft,
                                iconCache = iconCache,
                                accentInt = omni.primaryAccentColor.toArgb(),
                                refreshNonce = refreshNonce
                            )
                        }
                    }
                }

                // Bottom Frosted Glass Sheet
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassSurface(
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            strong = true,
                            borderWidth = 0.9.dp
                        )
                        .navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // 1. Icon Packs
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Icon Packs",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(featuredPacks, key = { it.first }) { (packId, label) ->
                                val selected = draft.activeIconPackId == packId
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (selected) Color(0xFFDDE4E4)
                                            else Color.White.copy(alpha = 0.10f)
                                        )
                                        .border(
                                            0.9.dp,
                                            if (selected) Color.White else Color.White.copy(alpha = 0.24f),
                                            CircleShape
                                        )
                                        .clickable {
                                            draft = draft.copy(activeIconPackId = packId)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color(0xFF1A2327),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = label,
                                        color = if (selected) Color(0xFF1A2327) else Color.White.copy(alpha = 0.92f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    // 2. Shape (Squircle, Chamfer, Circle, Rounded)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Shape",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            primaryShapes.forEach { (shapeKey, label) ->
                                val selected = draft.iconShape.equals(shapeKey, ignoreCase = true)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { draft = draft.copy(iconShape = shapeKey) },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    ShapeGlyphTile(
                                        shapeKey = shapeKey,
                                        selected = selected
                                    )
                                    Text(
                                        text = label,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                        fontSize = 12.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }

                    // 3. Icon Size Slider with % Pill Badge
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Icon Size",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.16f))
                                    .padding(horizontal = 11.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${(draft.iconSizeScale * 100f).roundToInt()}%",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        Slider(
                            value = draft.iconSizeScale.coerceIn(0.75f, 1.25f),
                            onValueChange = { draft = draft.copy(iconSizeScale = it) },
                            valueRange = 0.75f..1.25f,
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFDDE4E4),
                                activeTrackColor = Color(0xFFDDE4E4),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.7.dp)

                    // 4. Wallpaper Adaptive Tint Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Wallpaper Adaptive Tint",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = draft.dynamicMaterialYou,
                            onCheckedChange = { draft = draft.copy(dynamicMaterialYou = it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF4F696E),
                                checkedTrackColor = Color(0xFFD2DDDD),
                                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.18f)
                            )
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f), thickness = 0.7.dp)

                    // 5. Show App Labels Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Show App Labels",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = !draft.hideIconLabels,
                            onCheckedChange = { show -> draft = draft.copy(hideIconLabels = !show) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color(0xFF4F696E),
                                checkedTrackColor = Color(0xFFD2DDDD),
                                uncheckedThumbColor = Color.White.copy(alpha = 0.8f),
                                uncheckedTrackColor = Color.White.copy(alpha = 0.18f)
                            )
                        )
                    }
                }
            } else {
                // TAB 1: FULL 30-APP ICON STUDIO GALLERY
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .omniGlassSurface(
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            strong = true,
                            borderWidth = 0.9.dp
                        )
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Search + Light/Dark Preview Toggle + Apply Collection Action
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Search 30 icons or materials...", fontSize = 13.sp, color = Color.White.copy(alpha = 0.6f)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = CircleShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Color.White.copy(alpha = 0.6f),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { lightPreviewMode = !lightPreviewMode },
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (lightPreviewMode) Color(0xFFF1F5F9) else Color.White.copy(alpha = 0.14f))
                        ) {
                            Icon(
                                imageVector = if (lightPreviewMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Toggle Light/Dark Preview",
                                tint = if (lightPreviewMode) Color(0xFF0F172A) else Color.White
                            )
                        }
                    }

                    // Quick Collection Actions: Apply Studio 30 Pack + Shape Preview Strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            primaryShapes.forEach { (shapeKey, label) ->
                                val sel = draft.iconShape.equals(shapeKey, ignoreCase = true)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (sel) Color(0xFFDDE4E4) else Color.White.copy(alpha = 0.12f))
                                        .clickable { draft = draft.copy(iconShape = shapeKey) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (sel) Color(0xFF1A2327) else Color.White,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color(0xFF38BDF8))
                                .clickable {
                                    draft = draft.copy(activeIconPackId = BuiltInIconPack.LOOM_STUDIO_30.id)
                                    iconCache.clear()
                                    onUpdateSettings(draft)
                                    statusBanner = "Applied Loom Studio 30 collection across launcher"
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Apply All 30",
                                color = Color(0xFF082032),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Category Filter Chips
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
                            val selected = selectedCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) Color(0xFFDDE4E4) else Color.White.copy(alpha = 0.10f))
                                    .border(0.8.dp, if (selected) Color.White else Color.White.copy(alpha = 0.22f), CircleShape)
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 13.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = cat,
                                    color = if (selected) Color(0xFF1A2327) else Color.White.copy(alpha = 0.9f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Icon Grid (Light or Dark Surface Preview)
                    val gridBg = if (lightPreviewMode) Color(0xFFF1F5F9) else Color(0xFF0F172A).copy(alpha = 0.55f)
                    val gridText = if (lightPreviewMode) Color(0xFF0F172A) else Color.White
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(gridBg)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(filteredGalleryIcons, key = { "${it.index}_${it.id}" }) { entry ->
                            StudioGalleryIconTile(
                                entry = entry,
                                shapeKey = draft.iconShape,
                                labelColor = gridText,
                                onClick = { inspectingIcon = entry }
                            )
                        }
                    }
                }
            }
        }
    }

    // Individual Full-Size Icon Preview & App Assignment Modal
    inspectingIcon?.let { entry ->
        StudioIconDetailDialog(
            entry = entry,
            shapeKey = draft.iconShape,
            lightPreview = lightPreviewMode,
            installedApps = sampleApps,
            studioCatalog = studioCatalog,
            onAssignToApp = { app ->
                studioCatalog.assignIconToPackage(app.packageName, entry.assetPath)
                iconCache.clear()
                refreshNonce++
                statusBanner = "Applied ${entry.name} icon to ${app.displayLabel}"
                inspectingIcon = null
            },
            onRestorePrevious = { app ->
                val ok = studioCatalog.restorePreviousForPackage(app.packageName)
                iconCache.clear()
                refreshNonce++
                statusBanner = if (ok) "Restored previous icon for ${app.displayLabel}" else "No previous icon saved for ${app.displayLabel}"
            },
            onResetOriginal = { app ->
                studioCatalog.resetPackageToOriginal(app.packageName)
                iconCache.clear()
                refreshNonce++
                statusBanner = "Reset ${app.displayLabel} to original icon"
            },
            onImportCustom = { app ->
                importTargetApp = app
                customImportLauncher.launch("image/*")
            },
            onDismiss = { inspectingIcon = null }
        )
    }
}

@Composable
private fun StudioGalleryIconTile(
    entry: StudioIconEntry,
    shapeKey: String,
    labelColor: Color,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val shape = remember(shapeKey) { resolveIconShapeMask(shapeKey) }
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = entry.assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(entry.assetPath).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .omniPressScale(0.92f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(shape)
                .background(Color.White.copy(alpha = 0.14f))
                .border(0.7.dp, Color.White.copy(alpha = 0.28f), shape),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp!!,
                    contentDescription = entry.name,
                    modifier = Modifier.fillMaxSize().clip(shape)
                )
            }
        }
        Text(
            text = entry.name,
            color = labelColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun StudioIconDetailDialog(
    entry: StudioIconEntry,
    shapeKey: String,
    lightPreview: Boolean,
    installedApps: List<AppInfo>,
    studioCatalog: AppIconStudioCatalog,
    onAssignToApp: (AppInfo) -> Unit,
    onRestorePrevious: (AppInfo) -> Unit,
    onResetOriginal: (AppInfo) -> Unit,
    onImportCustom: (AppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var previewShape by remember(shapeKey) { mutableStateOf(shapeKey) }
    var appFilter by remember { mutableStateOf("") }
    var selectedApp by remember(installedApps, entry) {
        mutableStateOf(
            installedApps.firstOrNull { it.packageName in entry.packages }
                ?: installedApps.firstOrNull()
        )
    }
    val bmp by produceState<ImageBitmap?>(initialValue = null, key1 = entry.assetPath) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open(entry.assetPath).use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
            }.getOrNull()
        }
    }
    val filteredApps = remember(installedApps, appFilter) {
        val q = appFilter.trim().lowercase()
        if (q.isEmpty()) installedApps.take(40)
        else installedApps.filter {
            it.displayLabel.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        }.take(40)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.84f)
                .omniGlassSurface(shape = RoundedCornerShape(26.dp), strong = true, borderWidth = 1.dp)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = entry.name,
                        color = Color.White,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${entry.category} · ${entry.material}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            // Full-size adaptive shape preview card
            val mask = resolveIconShapeMask(previewShape)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (lightPreview) Color(0xFFF1F5F9) else Color(0xFF0B1220)),
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp!!,
                        contentDescription = entry.name,
                        modifier = Modifier
                            .size(104.dp)
                            .clip(mask)
                            .border(1.dp, Color.White.copy(alpha = 0.35f), mask)
                    )
                }
            }

            // Shape preview pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    IconShapeMask.SQUIRCLE to "Squircle",
                    IconShapeMask.CIRCLE to "Circle",
                    IconShapeMask.ROUNDED_SQUARE to "Rounded",
                    IconShapeMask.CHAMFER to "Chamfer"
                ).forEach { (k, lbl) ->
                    val sel = previewShape.equals(k, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (sel) Color(0xFFDDE4E4) else Color.White.copy(alpha = 0.12f))
                            .clickable { previewShape = k }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lbl,
                            color = if (sel) Color(0xFF1A2327) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Select target installed app
            OutlinedTextField(
                value = appFilter,
                onValueChange = { appFilter = it },
                placeholder = { Text("Pick installed app to apply icon...", fontSize = 12.sp, color = Color.White.copy(alpha = 0.6f)) },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White.copy(alpha = 0.6f),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.25f)
                ),
                modifier = Modifier.fillMaxWidth()
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.22f))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(filteredApps, key = { it.appKey }) { app ->
                    val isSel = selectedApp?.packageName == app.packageName
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) Color(0xFF38BDF8).copy(alpha = 0.25f) else Color.Transparent)
                            .clickable { selectedApp = app }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(app.displayLabel, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(app.packageName, color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (isSel) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Action Buttons: Apply, Restore Previous, Reset, Import Custom
            selectedApp?.let { target ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onAssignToApp(target) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF082032))
                    ) {
                        Text("Apply to ${target.displayLabel}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onRestorePrevious(target) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text("Restore Prev", color = Color.White, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onResetOriginal(target) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text("Reset Original", color = Color.White, fontSize = 11.sp, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onImportCustom(target) },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                    ) {
                        Text("Import PNG", color = Color.White, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShapeGlyphTile(
    shapeKey: String,
    selected: Boolean
) {
    val tileShape = resolveIconShapeMask(shapeKey)
    Box(
        modifier = Modifier
            .size(50.dp)
            .clip(tileShape)
            .background(Color.White.copy(alpha = if (selected) 0.22f else 0.12f))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) Color(0xFFE6ECEC) else Color.White.copy(alpha = 0.30f),
                shape = tileShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(22.dp)) {
            val stroke = Stroke(width = 1.8.dp.toPx())
            val color = Color.White.copy(alpha = if (selected) 0.95f else 0.75f)
            when (shapeKey.uppercase()) {
                IconShapeMask.CIRCLE -> drawCircle(color = color, style = stroke)
                IconShapeMask.CHAMFER -> {
                    val c = size.minDimension * 0.26f
                    val p = Path().apply {
                        moveTo(c, 0f)
                        lineTo(size.width - c, 0f)
                        lineTo(size.width, c)
                        lineTo(size.width, size.height - c)
                        lineTo(size.width - c, size.height)
                        lineTo(c, size.height)
                        lineTo(0f, size.height - c)
                        lineTo(0f, c)
                        close()
                    }
                    drawPath(p, color = color, style = stroke)
                }
                IconShapeMask.ROUNDED_SQUARE -> drawRoundRect(
                    color = color,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = stroke
                )
                else -> drawRoundRect(
                    color = color,
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                    style = stroke
                )
            }
        }
    }
}

@Composable
private fun LivePreviewIconTile(
    app: AppInfo,
    settings: LauncherSettings,
    iconCache: IconCache,
    accentInt: Int,
    refreshNonce: Int = 0
) {
    val iconSizeDp = (58f * settings.iconSizeScale.coerceIn(0.75f, 1.25f)).dp
    val iconShape = remember(settings.iconShape) { resolveIconShapeMask(settings.iconShape) }
    val bmp by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = "${app.appKey}_$refreshNonce",
        key2 = settings.activeIconPackId,
        key3 = "${settings.iconShape}_${settings.dynamicMaterialYou}_$accentInt"
    ) {
        value = iconCache.getIcon(
            app = app,
            globalPackId = settings.activeIconPackId,
            globalShape = settings.iconShape,
            paddingScale = settings.iconPaddingScale,
            accentColorInt = accentInt
        )
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier.width(74.dp)
    ) {
        Box(
            modifier = Modifier
                .size(iconSizeDp)
                .clip(iconShape)
                .background(Color.White.copy(alpha = 0.16f))
                .border(0.8.dp, Color.White.copy(alpha = 0.30f), iconShape),
            contentAlignment = Alignment.Center
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp!!,
                    contentDescription = app.displayLabel,
                    modifier = Modifier.fillMaxSize().clip(iconShape)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = app.displayLabel,
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        if (!settings.hideIconLabels) {
            Text(
                text = app.displayLabel,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}
