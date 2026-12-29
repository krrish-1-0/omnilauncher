package com.omnilauncher.app.ui.themestore

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.data.repository.ThemeRepository
import com.omnilauncher.app.themeengine.LiveWallpaperMotionLayer
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.themeengine.WallpaperMotionMode
import com.omnilauncher.app.themeengine.rememberThemeThumbnail
import com.omnilauncher.app.ui.design.OmniSearchField
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class ThemeHubViewModel @Inject constructor(
    private val themeRepository: ThemeRepository
) : ViewModel() {
    val allThemes = themeRepository.allThemes
    val activeTheme = themeRepository.observeActiveTheme()
    val favoriteThemeIds = themeRepository.observeFavoriteThemeIds()

    init {
        viewModelScope.launch {
            themeRepository.migrateLegacyFavoritesIfNeeded()
            themeRepository.refreshThemes()
        }
    }

    fun applyTheme(themeId: String) {
        viewModelScope.launch { themeRepository.applyTheme(themeId) }
    }

    fun toggleFavorite(themeId: String) {
        viewModelScope.launch { themeRepository.toggleFavoriteThemeId(themeId) }
    }

    fun deleteCustomTheme(themeId: String) {
        viewModelScope.launch { themeRepository.deleteCustomTheme(themeId) }
    }
}

private data class AdaptiveMineralSwatch(
    val id: String,
    val accentHex: String,
    val leftColor: Color,
    val rightColor: Color
)

private val ADAPTIVE_SWATCHES = listOf(
    AdaptiveMineralSwatch("ivory", "#E6DDD0", Color(0xFFF0EAE0), Color(0xFFDCD3C5)),
    AdaptiveMineralSwatch("sage", "#A9BC9F", Color(0xFFBAC8AF), Color(0xFF96A78F)),
    AdaptiveMineralSwatch("mineral", "#7A9499", Color(0xFF8CA6AC), Color(0xFF5D787E)),
    AdaptiveMineralSwatch("terracotta", "#C98D69", Color(0xFFD49D78), Color(0xFFB37958)),
    AdaptiveMineralSwatch("slate", "#525B63", Color(0xFF4B5258), Color(0xFF33383D))
)

private val STUDIO_CATEGORIES = listOf(
    "ALL", "MINERAL", "NATURE", "MINIMAL", "LUXURY", "COSMIC", "CYBERPUNK", "SUPERHERO"
)

/**
 * Reference-matched Theme & Wallpaper Studio:
 * - Top bar with < back, "Theme & Wallpaper", + custom theme button, and frosted "Apply" pill.
 * - Centered live mini phone preview card over blurred backdrop.
 * - Bottom frosted glass sheet with Theme mode (Light / Dark / Adaptive),
 *   5 split-tone Adaptive Palette swatches, 100-wallpaper gallery with category filter,
 *   and Glass Blur slider.
 */
@Composable
fun ThemeHubScreen(
    onBack: () -> Unit,
    onCreateCustomTheme: () -> Unit = {},
    showHelpDots: Boolean = true,
    settings: LauncherSettings = LauncherSettings(),
    onUpdateSettings: (LauncherSettings) -> Unit = {},
    viewModel: ThemeHubViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val themes by viewModel.allThemes.collectAsStateWithLifecycle()
    val active by viewModel.activeTheme.collectAsStateWithLifecycle(initialValue = ThemePackConfig.default())

    var draftTheme by remember(active.themeId) { mutableStateOf(active) }
    var draftMode by remember(settings.darkThemeMode) { mutableStateOf(settings.darkThemeMode) }
    var draftAccentHex by remember(settings.accentColorHex) { mutableStateOf(settings.accentColorHex) }
    var draftBlur by remember(settings.blurIntensity) { mutableFloatStateOf(settings.blurIntensity.coerceIn(0f, 1f)) }
    var draftMotionMode by remember(settings.wallpaperAnimationMode) { mutableStateOf(settings.wallpaperAnimationMode) }
    var draftCustomWallpaper by remember(settings.customWallpaperUri) { mutableStateOf(settings.customWallpaperUri) }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showUrlDialog by remember { mutableStateOf(false) }
    var urlInput by remember { mutableStateOf("") }
    var isDownloadingUrl by remember { mutableStateOf(false) }

    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val dir = File(context.filesDir, "custom_wallpapers").apply { mkdirs() }
                        val outFile = File(dir, "custom_${System.currentTimeMillis()}.jpg")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                        if (outFile.exists() && outFile.length() > 1024L) outFile.absolutePath else null
                    }.getOrNull()
                }
                if (savedPath != null) {
                    draftCustomWallpaper = savedPath
                    Toast.makeText(context, "Wallpaper loaded — pick a Live Motion & tap Apply", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not read selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val filteredThemes = remember(themes, selectedCategory, searchQuery) {
        themes.filter { t ->
            val catOk = selectedCategory == "ALL" || t.category.equals(selectedCategory, ignoreCase = true)
            catOk && (
                searchQuery.isBlank() ||
                    t.name.contains(searchQuery, ignoreCase = true) ||
                    t.category.contains(searchQuery, ignoreCase = true) ||
                    t.tagline.contains(searchQuery, ignoreCase = true)
                )
        }
    }

    val previewThumb by rememberThemeThumbnail(draftTheme)

    fun applyAndClose() {
        viewModel.applyTheme(draftTheme.themeId)
        onUpdateSettings(
            settings.copy(
                activeThemeId = draftTheme.themeId,
                darkThemeMode = draftMode,
                accentColorHex = draftAccentHex,
                blurIntensity = draftBlur,
                wallpaperAnimationMode = draftMotionMode,
                customWallpaperUri = draftCustomWallpaper,
                liveWallpaperBgEnabled = true,
                dynamicMaterialYou = draftMode.equals("SYSTEM", ignoreCase = true)
            )
        )
        onBack()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.20f),
                        Color(0xFF141E22).copy(alpha = 0.35f),
                        Color(0xFF10191D).copy(alpha = 0.65f)
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top bar: < Theme & Wallpaper + search + custom + Apply pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        text = "Theme & Wallpaper",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            showSearch = !showSearch
                            if (!showSearch) searchQuery = ""
                        },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search themes",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onCreateCustomTheme,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Create custom theme",
                            tint = Color.White.copy(alpha = 0.88f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.9.dp)
                            .omniPressScale(0.95f, onClick = ::applyAndClose)
                            .padding(horizontal = 18.dp, vertical = 8.dp),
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
            }

            // Live Mini Phone Preview Card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .aspectRatio(0.49f)
                        .fillMaxHeight(0.94f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(draftTheme.colors.backgroundColor)
                        .border(1.5.dp, Color.White.copy(alpha = 0.36f), RoundedCornerShape(24.dp))
                ) {
                    LiveWallpaperMotionLayer(
                        modeId = draftMotionMode,
                        accentColor = draftTheme.colors.primaryAccentColor,
                        secondaryColor = draftTheme.colors.secondaryAccentColor,
                        reducedMotion = settings.reducedMotionEnabled,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (draftCustomWallpaper.isNotBlank()) {
                            val model: Any = remember(draftCustomWallpaper) {
                                if (draftCustomWallpaper.startsWith("/")) File(draftCustomWallpaper) else Uri.parse(draftCustomWallpaper)
                            }
                            AsyncImage(
                                model = model,
                                contentDescription = "Custom wallpaper preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            previewThumb?.let { bmp ->
                                Image(
                                    bitmap = bmp,
                                    contentDescription = draftTheme.name,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                    // Mini Home UI overlay inside phone mockup
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.14f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.42f)
                                    )
                                )
                            )
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Mini Clock + Focus Pill
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = buildAnnotatedString {
                                        withStyle(SpanStyle(fontWeight = FontWeight.ExtraLight)) { append("09:") }
                                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("42") }
                                    },
                                    color = Color.White,
                                    fontSize = 24.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text("• Focus", color = Color.White, fontSize = 8.sp)
                                }
                            }
                            Text(
                                text = draftTheme.name,
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 8.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Mini 4x2 Icon Grid + Dock + Search Pill
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            repeat(2) { rowIdx ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    val paletteTints = listOf(
                                        Color(0xFFEBE4D8), Color(0xFFC8CFC1),
                                        Color(0xFF7B939A), Color(0xFFD6AE89)
                                    )
                                    repeat(4) { colIdx ->
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(paletteTints[(rowIdx + colIdx) % paletteTints.size].copy(alpha = 0.88f))
                                        )
                                    }
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.22f))
                                    .border(0.5.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "Search apps, contacts, math…",
                                    color = Color.White.copy(alpha = 0.78f),
                                    fontSize = 6.sp
                                )
                            }
                        }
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
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Sheet Drag Handle
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .width(38.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.36f))
                    )
                }

                AnimatedVisibility(visible = showSearch) {
                    OmniSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onClear = { searchQuery = "" },
                        placeholder = "Search ${themes.size} themes & wallpapers…"
                    )
                }

                // 1. Theme Mode Segmented Control: Light | Dark | Adaptive
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Theme",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        val modeOptions = listOf(
                            "LIGHT" to "Light",
                            "DARK" to "Dark",
                            "SYSTEM" to "Adaptive"
                        )
                        modeOptions.forEach { (key, label) ->
                            val selected = draftMode.equals(key, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(if (selected) Color.White.copy(alpha = 0.24f) else Color.Transparent)
                                    .border(
                                        if (selected) 0.8.dp else 0.dp,
                                        if (selected) Color.White.copy(alpha = 0.45f) else Color.Transparent,
                                        CircleShape
                                    )
                                    .clickable { draftMode = key }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                                    fontSize = 14.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                // 2. Adaptive Palette (5 Split-Tone Circular Swatches)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Adaptive Palette",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ADAPTIVE_SWATCHES.forEach { swatch ->
                            val selected = draftAccentHex.equals(swatch.accentHex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clickable { draftAccentHex = swatch.accentHex },
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(
                                    modifier = Modifier
                                        .size(if (selected) 46.dp else 44.dp)
                                        .clip(CircleShape)
                                        .border(
                                            width = if (selected) 2.2.dp else 1.dp,
                                            color = if (selected) Color.White else Color.White.copy(alpha = 0.28f),
                                            shape = CircleShape
                                        )
                                ) {
                                    drawRect(
                                        color = swatch.leftColor,
                                        topLeft = Offset.Zero,
                                        size = Size(size.width / 2f, size.height)
                                    )
                                    drawRect(
                                        color = swatch.rightColor,
                                        topLeft = Offset(size.width / 2f, 0f),
                                        size = Size(size.width / 2f, size.height)
                                    )
                                }
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFE6ECEC)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = Color(0xFF1A2327),
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Wallpapers (100 Themes Gallery + Compact Category Filter)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Wallpapers",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${filteredThemes.size} / ${themes.size}",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(STUDIO_CATEGORIES, key = { it }) { cat ->
                            val activeCat = selectedCategory == cat
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (activeCat) Color(0xFFEAE5DC) else Color.White.copy(alpha = 0.10f))
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 11.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = if (cat == "ALL") "All" else cat.lowercase().replaceFirstChar { it.uppercase() },
                                    color = if (activeCat) Color(0xFF1E2427) else Color.White.copy(alpha = 0.80f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(filteredThemes, key = { it.themeId }) { item ->
                            WallpaperThemeCard(
                                theme = item,
                                selected = draftCustomWallpaper.isBlank() && item.themeId == draftTheme.themeId,
                                onClick = {
                                    draftCustomWallpaper = ""
                                    draftTheme = item
                                    draftAccentHex = item.colors.primaryAccent
                                }
                            )
                        }
                    }

                    // Import 4K wallpaper from Gallery or direct Web URL to animate live
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable {
                                    galleryPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Gallery 4K", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable { showUrlDialog = true }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.CloudDownload, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Text("Download URL", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (draftCustomWallpaper.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color(0xFFEF4444).copy(alpha = 0.22f))
                                    .border(0.8.dp, Color(0xFFEF4444).copy(alpha = 0.55f), CircleShape)
                                    .clickable { draftCustomWallpaper = "" }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Clear", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 4. Live Wallpaper Animation Mode
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Live Wallpaper Motion",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(WallpaperMotionMode.entries, key = { it.id }) { motion ->
                            val activeMotion = draftMotionMode.equals(motion.id, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (activeMotion) Color(0xFFEAE5DC) else Color.White.copy(alpha = 0.12f))
                                    .border(
                                        0.8.dp,
                                        if (activeMotion) Color.White else Color.White.copy(alpha = 0.24f),
                                        CircleShape
                                    )
                                    .clickable { draftMotionMode = motion.id }
                                    .padding(horizontal = 13.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = motion.label,
                                    color = if (activeMotion) Color(0xFF1E2427) else Color.White.copy(alpha = 0.88f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                // 5. Glass Blur Slider
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Glass Blur",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Slider(
                            value = draftBlur,
                            onValueChange = { draftBlur = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color(0xFFDDE4E4),
                                activeTrackColor = Color(0xFFDDE4E4),
                                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                            )
                        )
                        Text(
                            text = "${(draftBlur * 100f).roundToInt()}%",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = { if (!isDownloadingUrl) showUrlDialog = false },
            title = { Text("Download 4K Wallpaper from Web") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Paste a direct image link (JPG/PNG/WebP). Loom downloads it locally and animates it live on your Home Screen.",
                        fontSize = 13.sp
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        singleLine = true,
                        enabled = !isDownloadingUrl,
                        placeholder = { Text("https://…/wallpaper.jpg") }
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !isDownloadingUrl && urlInput.trim().startsWith("http", ignoreCase = true),
                    onClick = {
                        val targetUrl = urlInput.trim()
                        isDownloadingUrl = true
                        scope.launch {
                            val downloaded = withContext(Dispatchers.IO) {
                                runCatching {
                                    val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                                        connectTimeout = 15_000
                                        readTimeout = 20_000
                                        instanceFollowRedirects = true
                                        setRequestProperty("User-Agent", "LoomLauncher/7.1")
                                    }
                                    try {
                                        if (conn.responseCode !in 200..299) return@runCatching null
                                        val dir = File(context.filesDir, "custom_wallpapers").apply { mkdirs() }
                                        val outFile = File(dir, "web_${System.currentTimeMillis()}.jpg")
                                        conn.inputStream.use { input ->
                                            outFile.outputStream().use { output -> input.copyTo(output) }
                                        }
                                        if (outFile.exists() && outFile.length() > 1024L) outFile.absolutePath else null
                                    } finally {
                                        conn.disconnect()
                                    }
                                }.getOrNull()
                            }
                            isDownloadingUrl = false
                            if (downloaded != null) {
                                draftCustomWallpaper = downloaded
                                showUrlDialog = false
                                urlInput = ""
                                Toast.makeText(context, "Downloaded! Pick a Live Motion & tap Apply", Toast.LENGTH_SHORT).show()
                            } else {
                                Toast.makeText(context, "Could not download image from that URL", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                ) {
                    Text(if (isDownloadingUrl) "Downloading…" else "Download & Animate")
                }
            },
            dismissButton = {
                TextButton(enabled = !isDownloadingUrl, onClick = { showUrlDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun WallpaperThemeCard(
    theme: ThemePackConfig,
    selected: Boolean,
    onClick: () -> Unit
) {
    val thumb by rememberThemeThumbnail(theme)
    Column(
        modifier = Modifier
            .width(96.dp)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(theme.colors.backgroundColor)
                .border(
                    width = if (selected) 2.dp else 0.8.dp,
                    color = if (selected) Color.White else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(16.dp)
                )
        ) {
            thumb?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = theme.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE6ECEC)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = Color(0xFF1A2327),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Text(
            text = theme.name,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.82f),
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
