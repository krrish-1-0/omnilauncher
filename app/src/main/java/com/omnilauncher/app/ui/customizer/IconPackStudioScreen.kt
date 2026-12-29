package com.omnilauncher.app.ui.customizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.BuiltInIconPack
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.IconPackInfo
import com.omnilauncher.app.core.launcher.IconPackParser
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.IconShapeMask
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.resolveIconShapeMask
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Reference-matched Icon Pack Studio:
 * - Live 4-icon preview floating over the active wallpaper.
 * - Top bar with Back arrow, "Icon Pack Studio", and frosted "Apply" pill.
 * - Bottom frosted glass sheet with Icon Packs, Shape (Squircle/Chamfer/Circle/Rounded),
 *   Icon Size slider + % badge, Wallpaper Adaptive Tint toggle, and Show App Labels toggle.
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
    var draft by remember(settings) { mutableStateOf(settings) }
    var installedPacks by remember { mutableStateOf<List<IconPackInfo>>(emptyList()) }

    LaunchedEffect(Unit) {
        installedPacks = withContext(Dispatchers.IO) { iconPackParser.getInstalledIconPacks() }
    }

    val previewApps = remember(sampleApps) { sampleApps.take(4) }

    val featuredPacks = remember(installedPacks) {
        buildList {
            add(BuiltInIconPack.OMNI_MINERAL.id to "Omni Mineral")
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
                        Color.Black.copy(alpha = 0.16f),
                        Color.Transparent,
                        Color(0xFF141E22).copy(alpha = 0.45f)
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
                            accentInt = omni.primaryAccentColor.toArgb()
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
    accentInt: Int
) {
    val iconSizeDp = (58f * settings.iconSizeScale.coerceIn(0.75f, 1.25f)).dp
    val iconShape = remember(settings.iconShape) { resolveIconShapeMask(settings.iconShape) }
    val bmp by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = app.appKey,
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
