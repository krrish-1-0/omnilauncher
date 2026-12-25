package com.omnilauncher.app.ui.drawer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppCategory
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.home.AppIconTile

@Composable
fun CategoryCardsView(
    categorizedApps: Map<AppCategory, List<AppInfo>>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onLaunchApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val theme = LocalOmniTheme.current
    val entries = remember(categorizedApps) {
        categorizedApps.entries.filter { it.value.isNotEmpty() }.toList()
    }
    var expandedCategory by remember { mutableStateOf<AppCategory?>(null) }

    expandedCategory?.let { currentCategory ->
        val catApps = categorizedApps[currentCategory].orEmpty()
        Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(categoryAccent(currentCategory, tokens.colors.accent)))
                    Text(currentCategory.displayName, style = tokens.typography.headlineSmall, color = tokens.colors.textPrimary)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.colors.surfaceRaised)
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("${catApps.size}", style = tokens.typography.labelSmall, color = tokens.colors.textSecondary)
                    }
                }
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .omniGlassSurface(shape = CircleShape, strong = true)
                        .omniPressScale(0.97f) { expandedCategory = null }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("All Categories", style = tokens.typography.labelLarge, color = tokens.colors.textPrimary)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(catApps, key = { it.appKey }) { app ->
                    AppIconTile(
                        app = app,
                        settings = settings,
                        iconCache = iconCache,
                        onTap = onLaunchApp,
                        onLongPress = onLongPressApp
                    )
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 24.dp)
    ) {
        items(entries, key = { it.key.name }) { (category, apps) ->
            val accent = categoryAccent(category, theme.primaryAccentColor)
            val preview = apps.take(4)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(22.dp), strong = true)
                    .omniPressScale(0.97f) { expandedCategory = category }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                        Box(Modifier.size(7.dp).clip(CircleShape).background(accent))
                        Text(
                            text = category.displayName,
                            color = theme.textPrimaryColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text("${apps.size}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (row in 0..1) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (col in 0..1) {
                                val app = preview.getOrNull(row * 2 + col)
                                if (app != null) {
                                    AppIconTile(
                                        app = app,
                                        settings = settings,
                                        iconCache = iconCache,
                                        baseIconSize = 44.dp,
                                        showLabel = false,
                                        onTap = onLaunchApp,
                                        onLongPress = onLongPressApp,
                                        modifier = Modifier.weight(1f)
                                    )
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun categoryAccent(category: AppCategory, fallback: Color): Color = when (category) {
    AppCategory.SOCIAL -> Color(0xFFEC4899)
    AppCategory.WORK -> Color(0xFF3B82F6)
    AppCategory.FINANCE -> Color(0xFF10B981)
    AppCategory.MEDIA -> Color(0xFFF59E0B)
    AppCategory.GAMES -> Color(0xFF8B5CF6)
    AppCategory.UTILITIES -> Color(0xFF06B6D4)
    else -> fallback
}
