package com.omnilauncher.app.ui.customizer

import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.OmniCard
import com.omnilauncher.app.ui.design.OmniCardVariant

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.launcher.IconPackInfo
import com.omnilauncher.app.core.launcher.IconPackParser
import com.omnilauncher.app.data.local.entity.AppOverrideEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.repository.AppRepository
import com.omnilauncher.app.themeengine.IconShapeMask
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.resolveIconShapeMask
import com.omnilauncher.app.ui.tour.FeatureHelpDot
import com.omnilauncher.app.ui.tour.FeatureHelpId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale

private data class ParsedSwipeAction(val type: String, val target: String)

private fun parseSwipeUpAction(json: String?): ParsedSwipeAction {
    if (json.isNullOrBlank()) return ParsedSwipeAction("NONE", "")
    return runCatching {
        val obj = JSONObject(json)
        val rawType = obj.optString("type", "NONE").uppercase(Locale.US)
        val validType = when (rawType) {
            "LAUNCH_APP", "SEARCH", "CAMERA", "FLASHLIGHT" -> rawType
            else -> "NONE"
        }
        ParsedSwipeAction(validType, obj.optString("target", ""))
    }.getOrElse { ParsedSwipeAction("NONE", "") }
}

private fun drawableToPreviewBitmap(drawable: Drawable, sizePx: Int = 112): ImageBitmap {
    val safeSize = sizePx.coerceIn(1, 256)
    if (drawable is BitmapDrawable) {
        val bmp = drawable.bitmap
        if (bmp != null && !bmp.isRecycled && bmp.config != Bitmap.Config.HARDWARE) {
            val scaled = if (bmp.width == safeSize && bmp.height == safeSize) bmp
            else Bitmap.createScaledBitmap(bmp, safeSize, safeSize, true)
            return scaled.asImageBitmap()
        }
    }
    val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, safeSize, safeSize)
    drawable.draw(canvas)
    return bitmap.asImageBitmap()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppCustomizerSheet(
    app: AppInfo,
    installedApps: List<AppInfo>,
    appRepository: AppRepository,
    iconPackParser: IconPackParser,
    iconCache: IconCache,
    showHelpDots: Boolean = true,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val theme = LocalOmniTheme.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val parsedSwipe = remember(app.appKey, app.swipeUpActionJson) { parseSwipeUpAction(app.swipeUpActionJson) }

    var customLabel by remember(app.appKey) { mutableStateOf(app.customLabel ?: app.defaultLabel) }
    var customIconPath by remember(app.appKey) { mutableStateOf(app.customIconPath) }
    var selectedPackPkg by remember(app.appKey) { mutableStateOf(app.iconPackPkg) }
    var selectedPackDrawable by remember(app.appKey) { mutableStateOf(app.iconPackDrawable) }
    var shapeOverride by remember(app.appKey) { mutableStateOf(app.shapeOverride) }
    var scaleOverride by remember(app.appKey) { mutableFloatStateOf(app.scaleOverride ?: 1.0f) }
    var isDistracting by remember(app.appKey) { mutableStateOf(app.isDistracting) }
    var swipeType by remember(app.appKey) { mutableStateOf(parsedSwipe.type) }
    var swipeTargetKey by remember(app.appKey) { mutableStateOf(parsedSwipe.target) }
    var targetSearch by remember { mutableStateOf("") }
    var showDrawablePicker by remember { mutableStateOf(false) }

    val iconPacks = remember { iconPackParser.getInstalledIconPacks() }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
                    val out = File(dir, "${app.packageName.replace('.', '_')}_${System.currentTimeMillis()}.png")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                    customIconPath = out.absolutePath
                    selectedPackPkg = null
                    selectedPackDrawable = null
                }
            }
        }
    }

    val previewShape = remember(shapeOverride, theme.iconShape) {
        if (shapeOverride != null) resolveIconShapeMask(shapeOverride) else theme.iconShape
    }

    val previewBitmap by produceState<ImageBitmap?>(
        initialValue = null,
        app.appKey,
        customIconPath,
        selectedPackPkg,
        selectedPackDrawable
    ) {
        value = withContext(Dispatchers.IO) {
            val pkg = selectedPackPkg
            val drawableName = selectedPackDrawable
            when {
                !customIconPath.isNullOrBlank() -> runCatching {
                    BitmapFactory.decodeFile(customIconPath)?.asImageBitmap()
                }.getOrNull()
                !pkg.isNullOrBlank() && !drawableName.isNullOrBlank() -> runCatching {
                    iconPackParser.getDrawableByName(pkg, drawableName)
                        ?.let { drawableToPreviewBitmap(it, 192) }
                }.getOrNull()
                else -> iconCache.getIcon(
                    app.copy(
                        customIconPath = customIconPath,
                        iconPackPkg = selectedPackPkg,
                        iconPackDrawable = selectedPackDrawable
                    ),
                    targetSizePx = 192
                )
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        dragHandle = null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .navigationBarsPadding()
                .padding(bottom = 10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .omniGlassSurface(shape = RoundedCornerShape(30.dp), strong = true)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.26f))
                )

                // Top Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "App Customizer",
                            color = theme.textPrimaryColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        // FeatureHelpDot removed: SWIPE_UP_ICON_ACTION not in FeatureHelpId
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                            .omniPressScale(0.90f, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = theme.textSecondaryColor, modifier = Modifier.size(16.dp))
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Live Preview Card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .omniGlassSurface(shape = RoundedCornerShape(24.dp))
                            .padding(vertical = 18.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .graphicsLayer {
                                    scaleX = scaleOverride
                                    scaleY = scaleOverride
                                }
                                .clip(previewShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(0.9.dp, Color.White.copy(alpha = 0.28f), previewShape),
                            contentAlignment = Alignment.Center
                        ) {
                            val bmp = previewBitmap
                            if (bmp != null) {
                                Image(
                                    bitmap = bmp,
                                    contentDescription = customLabel,
                                    contentScale = ContentScale.Crop,
                                    colorFilter = if (isDistracting) {
                                        ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.35f) })
                                    } else null,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = theme.primaryAccentColor, modifier = Modifier.size(30.dp))
                            }
                        }
                        Text(
                            text = customLabel.ifBlank { app.defaultLabel },
                            color = theme.textPrimaryColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "LIVE PREVIEW • ${(scaleOverride * 100).toInt()}%",
                            color = theme.primaryAccentColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    // Label Editor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OmniHeadingText("Custom Label")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .omniGlassSurface(shape = RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            BasicTextField(
                                value = customLabel,
                                onValueChange = { customLabel = it },
                                singleLine = true,
                                textStyle = TextStyle(color = theme.textPrimaryColor, fontSize = 14.sp, fontWeight = FontWeight.Medium),
                                cursorBrush = SolidColor(theme.primaryAccentColor),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    // Icon Source & Pack Picker
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OmniHeadingText("Icon Source & Packs")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .omniGlassSurface(shape = RoundedCornerShape(16.dp))
                                    .omniPressScale(0.95f) {
                                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.Image, contentDescription = null, tint = theme.primaryAccentColor, modifier = Modifier.size(16.dp))
                                    Text("Pick Image", color = theme.textPrimaryColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                            if (!selectedPackPkg.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .omniGlassSurface(shape = RoundedCornerShape(16.dp))
                                        .omniPressScale(0.95f) { showDrawablePicker = true },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.GridView, contentDescription = null, tint = theme.secondaryAccentColor, modifier = Modifier.size(16.dp))
                                        Text("Browse Icons", color = theme.textPrimaryColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }

                        if (iconPacks.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    OmniFilterChip(
                                        label = "Default",
                                        selected = selectedPackPkg == null && customIconPath == null,
                                        onClick = {
                                            selectedPackPkg = null
                                            selectedPackDrawable = null
                                            customIconPath = null
                                        }
                                    )
                                }
                                items(iconPacks, key = { it.packageName }) { pack: IconPackInfo ->
                                    OmniFilterChip(
                                        label = pack.label,
                                        selected = selectedPackPkg == pack.packageName,
                                        onClick = {
                                            selectedPackPkg = pack.packageName
                                            customIconPath = null
                                            showDrawablePicker = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Shape Override
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OmniHeadingText("Icon Shape Override")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                OmniFilterChip(
                                    label = "Theme Default",
                                    selected = shapeOverride == null,
                                    onClick = { shapeOverride = null }
                                )
                            }
                            items(listOf("CIRCLE", "SQUIRCLE", "ROUNDED_SQUARE", "TEARDROP", "HEXAGON", "SHIELD")) { mask ->
                                OmniFilterChip(
                                    label = mask.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() },
                                    selected = shapeOverride == mask,
                                    onClick = { shapeOverride = mask }
                                )
                            }
                        }
                    }

                    // Scale & Focus Toggle
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = 4.dp)) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Icon Scale", color = theme.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("${(scaleOverride * 100).toInt()}%", color = theme.primaryAccentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = scaleOverride,
                                onValueChange = { scaleOverride = it },
                                valueRange = 0.7f..1.3f,
                                colors = SliderDefaults.colors(
                                    thumbColor = theme.primaryAccentColor,
                                    activeTrackColor = theme.primaryAccentColor
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Distracting App (Focus Mode)", color = theme.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Dim & mute badge when Focus Mode is on", color = theme.textSecondaryColor, fontSize = 11.sp)
                                }
                                Switch(
                                    checked = isDistracting,
                                    onCheckedChange = { isDistracting = it },
                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = theme.primaryAccentColor)
                                )
                            }
                        }
                    }

                    // Swipe-Up Icon Gesture
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OmniHeadingText("Swipe-Up Gesture on Icon")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("NONE" to "Default", "LAUNCH_APP" to "Launch App", "SEARCH" to "Search", "CAMERA" to "Camera", "FLASHLIGHT" to "Torch").forEach { (key, label) ->
                                item {
                                    OmniFilterChip(
                                        label = label,
                                        selected = swipeType == key,
                                        onClick = { swipeType = key }
                                    )
                                }
                            }
                        }

                        if (swipeType == "LAUNCH_APP") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .omniGlassSurface(shape = RoundedCornerShape(14.dp))
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.textSecondaryColor, modifier = Modifier.size(16.dp))
                                    BasicTextField(
                                        value = targetSearch,
                                        onValueChange = { targetSearch = it },
                                        singleLine = true,
                                        textStyle = TextStyle(color = theme.textPrimaryColor, fontSize = 13.sp),
                                        cursorBrush = SolidColor(theme.primaryAccentColor),
                                        modifier = Modifier.weight(1f),
                                        decorationBox = { inner ->
                                            if (targetSearch.isEmpty()) Text("Search target app...", color = theme.textSecondaryColor, fontSize = 13.sp)
                                            inner()
                                        }
                                    )
                                }
                            }
                            val filtered = remember(installedApps, targetSearch) {
                                val q = targetSearch.trim()
                                if (q.isEmpty()) installedApps.take(30)
                                else installedApps.filter { it.displayLabel.contains(q, ignoreCase = true) }.take(30)
                            }
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .omniGlassSurface(shape = RoundedCornerShape(18.dp))
                                    .padding(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                items(filtered, key = { it.appKey }) { targetApp ->
                                    val selected = swipeTargetKey == targetApp.appKey
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (selected) theme.primaryAccentColor.copy(alpha = 0.22f) else Color.Transparent)
                                            .clickable { swipeTargetKey = targetApp.appKey }
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(targetApp.displayLabel, color = theme.textPrimaryColor, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = theme.primaryAccentColor, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Bottom Action Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(46.dp)
                            .weight(1f)
                            .omniGlassSurface(shape = CircleShape)
                            .omniPressScale(0.94f) {
                                scope.launch {
                                    appRepository.resetOverride(app.appKey)
                                    iconCache.invalidateForKey(app.appKey)
                                    onDismiss()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = theme.textPrimaryColor, modifier = Modifier.size(16.dp))
                            Text("Reset", color = theme.textPrimaryColor, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .height(46.dp)
                            .weight(1.6f)
                            .clip(CircleShape)
                            .background(theme.primaryAccentColor)
                            .omniPressScale(0.95f) {
                                val swipeJson = if (swipeType == "NONE") null else {
                                    JSONObject().apply {
                                        put("type", swipeType)
                                        if (swipeType == "LAUNCH_APP") put("target", swipeTargetKey)
                                    }.toString()
                                }
                                val entity = AppOverrideEntity(
                                    appKey = app.appKey,
                                    packageName = app.packageName,
                                    activityName = app.activityName,
                                    customLabel = customLabel.trim().takeIf { it.isNotEmpty() && it != app.defaultLabel },
                                    customIconPath = customIconPath,
                                    iconPackPkg = selectedPackPkg,
                                    iconPackDrawable = selectedPackDrawable,
                                    shapeOverride = shapeOverride,
                                    scaleOverride = scaleOverride.takeIf { it != 1.0f },
                                    isHidden = app.isHidden,
                                    isLocked = app.isLocked,
                                    isDistracting = isDistracting,
                                    swipeUpActionJson = swipeJson
                                )
                                scope.launch {
                                    appRepository.saveOverride(entity)
                                    iconCache.invalidateForKey(app.appKey)
                                    onDismiss()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Save Changes", color = Color(0xFF070B12), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    val packPkg = selectedPackPkg
    if (showDrawablePicker && !packPkg.isNullOrBlank()) {
        IconPackDrawablePickerDialog(
            packPackage = packPkg,
            iconPackParser = iconPackParser,
            selectedDrawable = selectedPackDrawable,
            onSelect = { drawableName ->
                selectedPackDrawable = drawableName
                showDrawablePicker = false
            },
            onDismiss = { showDrawablePicker = false }
        )
    }
}

@Composable
private fun IconPackDrawablePickerDialog(
    packPackage: String,
    iconPackParser: IconPackParser,
    selectedDrawable: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val theme = LocalOmniTheme.current
    var query by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var drawables by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(packPackage) {
        loading = true
        drawables = iconPackParser.getAllDrawableNames(packPackage)
        loading = false
    }

    val filtered = remember(drawables, query) {
        val q = query.trim()
        if (q.isEmpty()) drawables.take(180)
        else drawables.filter { it.contains(q, ignoreCase = true) }.take(180)
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.76f)
                .omniGlassSurface(shape = RoundedCornerShape(28.dp), strong = true)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Select Pack Icon", color = theme.textPrimaryColor, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = theme.textSecondaryColor, modifier = Modifier.size(16.dp))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.textSecondaryColor, modifier = Modifier.size(16.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.textPrimaryColor, fontSize = 13.sp),
                        cursorBrush = SolidColor(theme.primaryAccentColor),
                        modifier = Modifier.weight(1f),
                        decorationBox = { inner ->
                            if (query.isEmpty()) Text("Search pack drawables...", color = theme.textSecondaryColor, fontSize = 13.sp)
                            inner()
                        }
                    )
                }
            }

            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = theme.primaryAccentColor)
                }
            } else if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No matching icons found in this pack", color = theme.textSecondaryColor, fontSize = 13.sp)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filtered, key = { it }) { name ->
                        val bmp by produceState<ImageBitmap?>(null, packPackage, name) {
                            value = withContext(Dispatchers.IO) {
                                iconPackParser.getDrawableByName(packPackage, name)?.let { drawableToPreviewBitmap(it, 112) }
                            }
                        }
                        val isSelected = selectedDrawable == name
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) theme.primaryAccentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.05f))
                                .border(0.75.dp, if (isSelected) theme.primaryAccentColor else Color.White.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
                                .clickable { onSelect(name) }
                                .padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val loadedBmp = bmp
                            if (loadedBmp != null) {
                                Image(bitmap = loadedBmp, contentDescription = name, modifier = Modifier.size(42.dp))
                            } else {
                                Box(Modifier.size(42.dp))
                            }
                            Text(name, color = theme.textSecondaryColor, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
    }
}
