package com.omnilauncher.app.ui.folders

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.parseHexColor
import com.omnilauncher.app.ui.tour.FeatureHelpDot
import com.omnilauncher.app.ui.tour.FeatureHelpId

enum class FolderIconCategory(val label: String) {
    ALL("All (30)"),
    CORE("Core"),
    MEDIA("Media"),
    LIFESTYLE("Lifestyle"),
    BADGES("Badges")
}

enum class FolderIconPreset(
    val displayName: String,
    val vector: ImageVector,
    val defaultTintHex: String,
    val category: FolderIconCategory = FolderIconCategory.CORE
) {
    FOLDER("Folder", Icons.Rounded.Folder, "#60A5FA", FolderIconCategory.CORE),
    SOCIAL("Social", Icons.Rounded.Forum, "#38BDF8", FolderIconCategory.CORE),
    WORK("Work", Icons.Rounded.Work, "#818CF8", FolderIconCategory.CORE),
    MEDIA("Media", Icons.Rounded.PlayCircle, "#F43F5E", FolderIconCategory.MEDIA),
    GAMES("Games", Icons.Rounded.SportsEsports, "#A855F7", FolderIconCategory.MEDIA),
    FINANCE("Finance", Icons.Rounded.AccountBalanceWallet, "#10B981", FolderIconCategory.CORE),
    UTILITIES("Utilities", Icons.Rounded.Build, "#94A3B8", FolderIconCategory.CORE),
    SHOPPING("Shopping", Icons.Rounded.ShoppingBag, "#FB923C", FolderIconCategory.LIFESTYLE),
    TRAVEL("Travel", Icons.Rounded.Flight, "#06B6D4", FolderIconCategory.LIFESTYLE),
    HEALTH("Health", Icons.Rounded.HealthAndSafety, "#22C55E", FolderIconCategory.LIFESTYLE),
    CODE("Code", Icons.Rounded.Code, "#6366F1", FolderIconCategory.CORE),
    AI_SPARK("AI Spark", Icons.Rounded.AutoAwesome, "#E879F9", FolderIconCategory.CORE),
    MUSIC("Music", Icons.Rounded.MusicNote, "#EC4899", FolderIconCategory.MEDIA),
    CAMERA("Camera", Icons.Rounded.PhotoCamera, "#F59E0B", FolderIconCategory.MEDIA),
    SECURITY("Security", Icons.Rounded.Lock, "#64748B", FolderIconCategory.CORE),
    CLOUD("Cloud", Icons.Rounded.Cloud, "#0EA5E9", FolderIconCategory.CORE),
    STAR("Star", Icons.Rounded.Star, "#FACC15", FolderIconCategory.BADGES),
    ROCKET("Rocket", Icons.Rounded.RocketLaunch, "#F97316", FolderIconCategory.BADGES),
    SHIELD("Shield", Icons.Rounded.Shield, "#14B8A6", FolderIconCategory.BADGES),
    BOLT("Bolt", Icons.Rounded.Bolt, "#EAB308", FolderIconCategory.BADGES),
    FLAME("Flame", Icons.Rounded.LocalFireDepartment, "#EF4444", FolderIconCategory.BADGES),
    LEAF("Leaf", Icons.Rounded.Eco, "#4ADE80", FolderIconCategory.LIFESTYLE),
    CROWN("Crown", Icons.Rounded.WorkspacePremium, "#FBBF24", FolderIconCategory.BADGES),
    HEART("Heart", Icons.Rounded.Favorite, "#FB7185", FolderIconCategory.BADGES),
    BOOKS("Books", Icons.Rounded.MenuBook, "#A78BFA", FolderIconCategory.MEDIA),
    MOVIES("Movies", Icons.Rounded.Movie, "#F43F5E", FolderIconCategory.MEDIA),
    MAPS("Maps", Icons.Rounded.Map, "#22C55E", FolderIconCategory.LIFESTYLE),
    CHAT("Chat", Icons.Rounded.ChatBubble, "#38BDF8", FolderIconCategory.CORE),
    FITNESS("Fitness", Icons.Rounded.FitnessCenter, "#FB923C", FolderIconCategory.LIFESTYLE),
    NEWS("News", Icons.Rounded.Newspaper, "#60A5FA", FolderIconCategory.MEDIA);

    companion object {
        fun fromName(name: String?): FolderIconPreset? =
            name?.let { v -> entries.firstOrNull { it.name.equals(v, ignoreCase = true) } }
    }
}

enum class FolderIconStyle(val displayName: String) {
    GLASS("Glass"),
    NEON_OUTLINE("Neon"),
    SOLID_GRADIENT("Gradient"),
    MINIMAL("Minimal"),
    FROSTED_PAPER("Ceramic"),
    WIREFRAME("Outline");

    companion object {
        fun fromName(name: String?): FolderIconStyle =
            name?.let { v -> entries.firstOrNull { it.name.equals(v, ignoreCase = true) } } ?: GLASS
    }
}

data class FolderIconTint(val id: String, val label: String, val hex: String) {
    val color: Color get() = parseHexColor(hex, Color(0xFFE6C79C))
}

val FOLDER_ICON_TINTS: List<FolderIconTint> = listOf(
    FolderIconTint("sky", "Sky", "#38BDF8"),
    FolderIconTint("blue", "Blue", "#60A5FA"),
    FolderIconTint("indigo", "Indigo", "#818CF8"),
    FolderIconTint("violet", "Violet", "#A855F7"),
    FolderIconTint("fuchsia", "Fuchsia", "#E879F9"),
    FolderIconTint("rose", "Rose", "#F43F5E"),
    FolderIconTint("red", "Red", "#EF4444"),
    FolderIconTint("orange", "Orange", "#F97316"),
    FolderIconTint("amber", "Amber", "#F59E0B"),
    FolderIconTint("emerald", "Emerald", "#10B981"),
    FolderIconTint("teal", "Teal", "#14B8A6"),
    FolderIconTint("slate", "Slate", "#94A3B8")
)

data class FolderIconSelection(
    val preset: FolderIconPreset? = null,
    val tintHex: String? = null,
    val style: FolderIconStyle = FolderIconStyle.GLASS,
    val customImageUri: String? = null
)

@Composable
fun FolderIconBadge(
    preset: FolderIconPreset?,
    tintHex: String?,
    style: FolderIconStyle = FolderIconStyle.GLASS,
    customImageUri: String? = null,
    size: Dp = 56.dp,
    shape: Shape = RoundedCornerShape(16.dp),
    modifier: Modifier = Modifier
) {
    val activePreset = preset ?: FolderIconPreset.FOLDER
    val accentColor = parseHexColor(tintHex ?: activePreset.defaultTintHex, Color(0xFFE6C79C))

    if (!customImageUri.isNullOrBlank()) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(1.dp, accentColor.copy(alpha = 0.5f), shape)
        ) {
            AsyncImage(
                model = Uri.parse(customImageUri),
                contentDescription = "Custom folder icon",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        return
    }

    val iconSize = size * 0.54f
    when (style) {
        FolderIconStyle.GLASS -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(accentColor.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f), accentColor.copy(alpha = 0.16f))
                    )
                )
                .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.50f), accentColor.copy(alpha = 0.50f))), shape)
        ) {
            Icon(activePreset.vector, contentDescription = activePreset.displayName, tint = Color.White, modifier = Modifier.size(iconSize))
        }
        FolderIconStyle.NEON_OUTLINE -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .shadow(8.dp, shape, ambientColor = accentColor, spotColor = accentColor)
                .clip(shape)
                .background(Color(0xFF0B0F1A).copy(alpha = 0.90f))
                .border(1.75.dp, accentColor, shape)
        ) {
            Icon(activePreset.vector, contentDescription = activePreset.displayName, tint = accentColor, modifier = Modifier.size(iconSize))
        }
        FolderIconStyle.SOLID_GRADIENT -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Brush.linearGradient(listOf(accentColor, accentColor.copy(alpha = 0.72f), Color(0xFF0F172A).copy(alpha = 0.45f))))
        ) {
            Icon(activePreset.vector, contentDescription = activePreset.displayName, tint = Color.White, modifier = Modifier.size(iconSize))
        }
        FolderIconStyle.MINIMAL -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(accentColor.copy(alpha = 0.16f))
        ) {
            Icon(activePreset.vector, contentDescription = activePreset.displayName, tint = accentColor, modifier = Modifier.size(iconSize))
        }
        FolderIconStyle.FROSTED_PAPER -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFFF6F2EA), Color(0xFFE5DDD0))
                    )
                )
                .border(1.2.dp, accentColor.copy(alpha = 0.55f), shape)
        ) {
            Icon(activePreset.vector, contentDescription = activePreset.displayName, tint = accentColor, modifier = Modifier.size(iconSize))
        }
        FolderIconStyle.WIREFRAME -> Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color.Black.copy(alpha = 0.28f))
                .border(1.6.dp, Color.White.copy(alpha = 0.85f), shape)
        ) {
            Icon(activePreset.vector, contentDescription = activePreset.displayName, tint = Color.White, modifier = Modifier.size(iconSize))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderIconPackPickerSheet(
    folderName: String,
    initialPreset: FolderIconPreset? = null,
    initialTintHex: String? = null,
    initialStyle: FolderIconStyle = FolderIconStyle.GLASS,
    initialCustomImageUri: String? = null,
    showHelpDots: Boolean = true,
    onDismiss: () -> Unit,
    onApply: (FolderIconSelection) -> Unit
) {
    val theme = LocalOmniTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPreset by remember(initialPreset) { mutableStateOf(initialPreset ?: FolderIconPreset.FOLDER) }
    var selectedTintHex by remember(initialTintHex) { mutableStateOf(initialTintHex ?: (initialPreset?.defaultTintHex ?: FOLDER_ICON_TINTS.first().hex)) }
    var selectedStyle by remember(initialStyle) { mutableStateOf(initialStyle) }
    var selectedCategory by remember { mutableStateOf(FolderIconCategory.ALL) }
    var customImageUri by remember(initialCustomImageUri) { mutableStateOf(initialCustomImageUri) }

    val visiblePresets = remember(selectedCategory) {
        if (selectedCategory == FolderIconCategory.ALL) {
            FolderIconPreset.entries
        } else {
            FolderIconPreset.entries.filter { it.category == selectedCategory }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) customImageUri = uri.toString()
    }
    val accentColor = parseHexColor(selectedTintHex, theme.primaryAccentColor)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = theme.backgroundColor.copy(alpha = 0.97f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                FolderIconBadge(
                    preset = selectedPreset,
                    tintHex = selectedTintHex,
                    style = selectedStyle,
                    customImageUri = customImageUri,
                    size = 64.dp,
                    shape = RoundedCornerShape(18.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("30 Folder Icons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = theme.textPrimaryColor)
                        FeatureHelpDot(FeatureHelpId.FOLDER_ICON_PACK, enabled = showHelpDots)
                    }
                    Text(folderName, style = MaterialTheme.typography.bodyMedium, color = theme.textSecondaryColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { onApply(FolderIconSelection(null, null, FolderIconStyle.GLASS, null)) }) {
                    Text("2×2 Grid")
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                FolderIconStyle.entries.forEach { st ->
                    FilterChip(
                        selected = selectedStyle == st && customImageUri == null,
                        onClick = { customImageUri = null; selectedStyle = st },
                        label = { Text(st.displayName) }
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                FOLDER_ICON_TINTS.forEach { tint ->
                    val sel = selectedTintHex.equals(tint.hex, true)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(tint.color)
                            .then(if (sel) Modifier.border(2.5.dp, Color.White, CircleShape) else Modifier)
                            .clickable { selectedTintHex = tint.hex }
                    ) {
                        if (sel) Icon(Icons.Rounded.Check, contentDescription = tint.label, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    FolderIconCategory.entries.forEach { cat ->
                        val activeCat = selectedCategory == cat
                        Surface(
                            shape = CircleShape,
                            color = if (activeCat) accentColor.copy(alpha = 0.24f) else theme.surfaceGlassColor,
                            modifier = Modifier
                                .then(if (activeCat) Modifier.border(1.dp, accentColor, CircleShape) else Modifier)
                                .clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activeCat) Color.White else theme.textSecondaryColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Photo")
                }
            }

            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().height(236.dp)
            ) {
                items(visiblePresets, key = { it.name }) { preset ->
                    val sel = selectedPreset == preset && customImageUri == null
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (sel) accentColor.copy(alpha = 0.18f) else theme.surfaceGlassColor,
                        modifier = Modifier
                            .aspectRatio(1f)
                            .then(if (sel) Modifier.border(1.5.dp, accentColor, RoundedCornerShape(14.dp)) else Modifier)
                            .clickable { customImageUri = null; selectedPreset = preset }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, modifier = Modifier.padding(4.dp)) {
                            FolderIconBadge(preset = preset, tintHex = selectedTintHex, style = selectedStyle, size = 36.dp, shape = RoundedCornerShape(10.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(preset.displayName, style = MaterialTheme.typography.labelSmall, color = theme.textPrimaryColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(
                    onClick = {
                        onApply(
                            FolderIconSelection(
                                preset = if (customImageUri == null) selectedPreset else null,
                                tintHex = selectedTintHex,
                                style = selectedStyle,
                                customImageUri = customImageUri
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Apply Icon", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
