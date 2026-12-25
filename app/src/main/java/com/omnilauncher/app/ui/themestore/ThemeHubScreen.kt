package com.omnilauncher.app.ui.themestore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.omnilauncher.app.data.repository.ThemeRepository
import com.omnilauncher.app.themeengine.AnimatedBgType
import com.omnilauncher.app.themeengine.AnimatedThemeBackground
import com.omnilauncher.app.themeengine.ThemePackConfig
import com.omnilauncher.app.ui.design.LocalOmniLayoutPolicy
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniEmptyState
import com.omnilauncher.app.ui.design.OmniScaffold
import com.omnilauncher.app.ui.design.OmniTopBar
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.components.OmniThemePreviewCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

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

    fun refresh() {
        viewModelScope.launch { themeRepository.refreshThemes() }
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

private val HUB_CATEGORIES = listOf(
    "ALL", "FAVORITES", "LIVE", "SUPERHERO", "COSMIC", "NATURE", "CYBERPUNK", "LUXURY", "MINIMAL", "CUSTOM"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeHubScreen(
    onBack: () -> Unit,
    onCreateCustomTheme: () -> Unit = {},
    showHelpDots: Boolean = true,
    viewModel: ThemeHubViewModel = hiltViewModel()
) {
    val tokens = LocalOmniTokens.current
    val layoutPolicy = LocalOmniLayoutPolicy.current
    val themes by viewModel.allThemes.collectAsStateWithLifecycle()
    val active by viewModel.activeTheme.collectAsStateWithLifecycle(initialValue = ThemePackConfig.default())
    val favorites by viewModel.favoriteThemeIds.collectAsStateWithLifecycle(initialValue = emptySet())

    var selectedCategory by remember { mutableStateOf("ALL") }
    var search by remember { mutableStateOf("") }
    var inspectedTheme by remember { mutableStateOf<ThemePackConfig?>(null) }
    var pendingDeleteTheme by remember { mutableStateOf<ThemePackConfig?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val filtered = remember(themes, selectedCategory, search, favorites) {
        themes.filter { t ->
            val catOk = when (selectedCategory) {
                "ALL" -> true
                "LIVE" -> t.backgroundEffect.wallpaper.isNotBlank() || t.backgroundEffect.overlay != "NONE" || t.resolvedAnimatedBgType != AnimatedBgType.NONE
                "FAVORITES" -> t.themeId in favorites
                "CUSTOM" -> t.isCustom
                else -> t.category.equals(selectedCategory, ignoreCase = true)
            }
            catOk && (
                search.isBlank() ||
                    t.name.contains(search, ignoreCase = true) ||
                    t.category.contains(search, ignoreCase = true) ||
                    t.tagline.contains(search, ignoreCase = true)
                )
        }
    }

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Themes",
                subtitle = if (themes.isNotEmpty()) "${themes.size} themes · Active: ${active.name}" else "Loading catalog…",
                onBack = onBack,
                actions = {
                    OmniIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Create custom theme",
                        tint = tokens.colors.accent,
                        onClick = onCreateCustomTheme
                    )
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = layoutPolicy.horizontalMargin)
        ) {
            // 48dp Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = tokens.dimens.minTouchTarget)
                    .clip(tokens.radii.control)
                    .background(tokens.colors.surfaceSolid)
                    .border(1.dp, tokens.colors.outlineSubtle, tokens.radii.control)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (search.isEmpty()) {
                        Text(
                            text = "Search themes by name or style…",
                            style = tokens.typography.bodyMedium,
                            color = tokens.colors.textTertiary
                        )
                    }
                    BasicTextField(
                        value = search,
                        onValueChange = { search = it },
                        singleLine = true,
                        textStyle = tokens.typography.bodyLarge.copy(color = tokens.colors.textPrimary),
                        cursorBrush = SolidColor(tokens.colors.accent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (search.isNotEmpty()) {
                    OmniIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Clear theme search",
                        tint = tokens.colors.textSecondary,
                        onClick = { search = "" }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Sticky 48dp Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(HUB_CATEGORIES, key = { it }) { cat ->
                    val label = when (cat) {
                        "ALL" -> "All"
                        "FAVORITES" -> "Favorites (${favorites.size})"
                        "LIVE" -> "Ambient"
                        else -> cat.lowercase().replaceFirstChar { it.uppercase() }
                    }
                    OmniFilterChip(
                        label = label,
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat }
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            if (filtered.isEmpty()) {
                val (emptyTitle, emptyMsg, actionText, actionFn) = when {
                    selectedCategory == "FAVORITES" && search.isBlank() -> Quad(
                        "No favorite themes yet",
                        "Tap the heart on any theme card to keep your favorites here and include them in backups.",
                        "Browse All",
                        { selectedCategory = "ALL" }
                    )
                    selectedCategory == "CUSTOM" && search.isBlank() -> Quad(
                        "No custom themes yet",
                        "Design your own palette, wallpaper, and clock style in Theme Creator.",
                        "Create Theme",
                        onCreateCustomTheme
                    )
                    else -> Quad(
                        "No matching themes",
                        "No themes matched \"$search\" in this category.",
                        "Clear Search",
                        { search = ""; selectedCategory = "ALL" }
                    )
                }
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    OmniEmptyState(
                        icon = Icons.Rounded.Palette,
                        title = emptyTitle,
                        message = emptyMsg,
                        actionLabel = actionText,
                        onAction = actionFn
                    )
                }
            } else {
                // Static cached thumbnail grid (zero live AnimatedThemeBackground in LazyVerticalGrid)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(layoutPolicy.themeGridColumns),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        OmniHeadingText(
                            text = "${filtered.size} theme${if (filtered.size == 1) "" else "s"}"
                        )
                    }

                    items(
                        items = filtered,
                        key = { it.themeId },
                        contentType = { "theme_card" }
                    ) { theme ->
                        OmniThemePreviewCard(
                            theme = theme,
                            isActive = theme.themeId == active.themeId,
                            isFavorite = theme.themeId in favorites,
                            onSelect = { inspectedTheme = theme },
                            onToggleFavorite = { viewModel.toggleFavorite(theme.themeId) },
                            onOpenOverflow = if (theme.isCustom) {
                                { pendingDeleteTheme = theme }
                            } else {
                                null
                            }
                        )
                    }
                }
            }
        }
    }

    // Detail Sheet: hosts the single live preview (respecting reducedMotion & battery saver)
    inspectedTheme?.let { theme ->
        val isApplied = theme.themeId == active.themeId
        val isFav = theme.themeId in favorites
        val livePreviewRunning = tokens.liveBackgroundAllowed &&
            theme.resolvedAnimatedBgType != AnimatedBgType.NONE

        ModalBottomSheet(
            onDismissRequest = { inspectedTheme = null },
            containerColor = tokens.colors.surfaceSolid,
            contentColor = tokens.colors.textPrimary,
            shape = tokens.radii.bottomSheetTop
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Single Hero Preview
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(tokens.radii.card)
                        .border(1.dp, tokens.colors.outlineSubtle, tokens.radii.card)
                ) {
                    AnimatedThemeBackground(
                        bgType = if (livePreviewRunning) theme.resolvedAnimatedBgType else AnimatedBgType.NONE,
                        primaryColor = theme.colors.primaryAccentColor,
                        secondaryColor = theme.colors.secondaryAccentColor,
                        backgroundColor = theme.colors.backgroundColor,
                        gyroParallaxEnabled = false,
                        performanceMode = "BALANCED",
                        isPreview = !livePreviewRunning,
                        wallpaperName = theme.backgroundEffect.wallpaper,
                        overlayStyle = if (livePreviewRunning) theme.backgroundEffect.overlay else "NONE",
                        reducedMotion = tokens.motion.reducedMotion,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(72.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)))
                            )
                    )
                    if (livePreviewRunning) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.60f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Live preview",
                                style = tokens.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = theme.name,
                            style = tokens.typography.headlineSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (theme.tagline.isNotBlank()) {
                            Text(
                                text = theme.tagline,
                                style = tokens.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.84f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OmniButton(
                        label = if (isApplied) "Applied" else "Apply Theme",
                        icon = if (isApplied) Icons.Rounded.Check else Icons.Rounded.Palette,
                        style = if (isApplied) OmniButtonStyle.TONAL else OmniButtonStyle.PRIMARY,
                        enabled = !isApplied,
                        onClick = {
                            viewModel.applyTheme(theme.themeId)
                            inspectedTheme = null
                            scope.launch {
                                snackbarHostState.showSnackbar("Applied ${theme.name}")
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    OmniIconButton(
                        icon = if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = if (isFav) "Remove from favorites" else "Add to favorites",
                        tint = if (isFav) Color(0xFFFF6B81) else tokens.colors.textPrimary,
                        tonal = true,
                        onClick = { viewModel.toggleFavorite(theme.themeId) }
                    )
                    if (theme.isCustom) {
                        OmniIconButton(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete custom theme ${theme.name}",
                            tint = tokens.colors.error,
                            tonal = true,
                            onClick = {
                                inspectedTheme = null
                                pendingDeleteTheme = theme
                            }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }

    pendingDeleteTheme?.let { custom ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTheme = null },
            containerColor = tokens.colors.surfaceSolid,
            titleContentColor = tokens.colors.textPrimary,
            textContentColor = tokens.colors.textSecondary,
            title = { Text("Delete \"${custom.name}\"?") },
            text = { Text("This custom theme will be permanently removed from your device.") },
            confirmButton = {
                OmniButton(
                    label = "Delete",
                    style = OmniButtonStyle.DANGER,
                    onClick = {
                        viewModel.deleteCustomTheme(custom.themeId)
                        pendingDeleteTheme = null
                    }
                )
            },
            dismissButton = {
                OmniButton(
                    label = "Cancel",
                    style = OmniButtonStyle.GHOST,
                    onClick = { pendingDeleteTheme = null }
                )
            }
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
