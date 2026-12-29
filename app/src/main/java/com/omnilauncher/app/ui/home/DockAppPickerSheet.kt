package com.omnilauncher.app.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniSearchField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Searchable single-select app picker sheet for adding or replacing an app in the bottom dock.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DockAppPickerSheet(
    allApps: List<AppInfo>,
    dockAppKeys: Set<String>,
    replacingAppLabel: String?,
    iconCache: IconCache,
    onSelectApp: (AppInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }

    val availableApps = remember(allApps, dockAppKeys, query) {
        allApps
            .filter { it.appKey !in dockAppKeys }
            .filter {
                query.isBlank() ||
                    it.displayLabel.contains(query, ignoreCase = true) ||
                    it.packageName.contains(query, ignoreCase = true)
            }
            .sortedBy { it.displayLabel.lowercase() }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = tokens.colors.surfaceSolid,
        contentColor = tokens.colors.textPrimary,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (replacingAppLabel != null) "Replace $replacingAppLabel in Dock" else "Add App to Bottom Dock",
                color = tokens.colors.textPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            )

            OmniSearchField(
                query = query,
                onQueryChange = { query = it },
                onClear = { query = "" },
                placeholder = "Search installed apps…"
            )

            if (availableApps.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No matching apps available",
                        color = tokens.colors.textSecondary,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp, max = 380.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(availableApps, key = { it.appKey }) { app ->
                        DockPickerAppTile(
                            app = app,
                            iconCache = iconCache,
                            onClick = { onSelectApp(app) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DockPickerAppTile(
    app: AppInfo,
    iconCache: IconCache,
    onClick: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = app.appKey) {
        value = withContext(Dispatchers.IO) { iconCache.getAppIcon(app) }
    }

    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(tokens.colors.surfaceRaised)
                .border(0.8.dp, tokens.colors.outlineSubtle, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            val bmp = bitmap
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = app.displayLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = app.displayLabel,
                    tint = tokens.colors.textSecondary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Text(
            text = app.displayLabel,
            color = tokens.colors.textPrimary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}
