package com.omnilauncher.app.ui.folders

import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.components.OmniFilterChip

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.ui.design.LocalOmniTokens

@Composable
fun MultiAppPickerDialog(
    allApps: List<AppInfo>,
    initialSelectedKeys: List<String>,
    onConfirm: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    iconCache: IconCache? = null
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    var query by remember { mutableStateOf("") }
    val selected = remember { mutableStateListOf<String>().apply { addAll(initialSelectedKeys) } }

    val filtered = remember(allApps, query) {
        val q = query.trim()
        if (q.isEmpty()) allApps
        else allApps.filter {
            it.displayLabel.contains(q, ignoreCase = true) ||
                it.packageName.contains(q, ignoreCase = true)
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .fillMaxHeight(0.82f)
                .imePadding()
                .omniGlassSurface(shape = RoundedCornerShape(30.dp), strong = true)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Select Apps", color = tokens.colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${selected.size} selected", color = tokens.colors.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.surfaceRaised)
                        .border(0.75.dp, tokens.colors.outlineSubtle, CircleShape)
                        .omniPressScale(0.90f, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = tokens.colors.textPrimary, modifier = Modifier.size(17.dp))
                }
            }

            // Sticky Glass Search Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = theme.textSecondaryColor, modifier = Modifier.size(16.dp))
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = theme.textPrimaryColor, fontSize = 13.sp),
                    cursorBrush = SolidColor(theme.primaryAccentColor),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Search apps...", color = theme.textSecondaryColor, fontSize = 13.sp)
                        inner()
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OmniFilterChip(
                    label = "Select Filtered",
                    selected = false,
                    onClick = {
                        filtered.forEach { if (!selected.contains(it.appKey)) selected.add(it.appKey) }
                    }
                )
                OmniFilterChip(
                    label = "Clear All",
                    selected = false,
                    onClick = { selected.clear() }
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.appKey }) { app ->
                    val isSelected = selected.contains(app.appKey)
                    val bmp by produceState<ImageBitmap?>(null, app.appKey, iconCache) {
                        value = iconCache?.getIcon(app, targetSizePx = 128)
                    }
                    Row(
                        modifier = Modifier
                            .animateItem()
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) tokens.colors.accent.copy(alpha = 0.16f) else tokens.colors.surfaceRaised.copy(alpha = 0.55f))
                            .border(
                                0.75.dp,
                                if (isSelected) tokens.colors.accent.copy(alpha = 0.55f) else tokens.colors.outlineSubtle,
                                RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                if (isSelected) selected.remove(app.appKey) else selected.add(app.appKey)
                            }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(theme.iconShape)
                                .background(tokens.colors.surfaceRaised),
                            contentAlignment = Alignment.Center
                        ) {
                            val loadedBmp = bmp
                            if (loadedBmp != null) {
                                Image(bitmap = loadedBmp, contentDescription = app.displayLabel, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Icon(Icons.Rounded.Apps, contentDescription = null, tint = tokens.colors.accent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(
                            text = app.displayLabel,
                            color = tokens.colors.textPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) tokens.colors.accent else tokens.colors.surfaceRaised)
                                .border(0.75.dp, if (isSelected) tokens.colors.accent else tokens.colors.outlineSubtle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = tokens.colors.onAccent, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .omniPressScale(0.94f, onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Cancel", color = theme.textPrimaryColor, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Box(
                    modifier = Modifier
                        .weight(1.5f)
                        .height(44.dp)
                        .clip(CircleShape)
                        .background(theme.primaryAccentColor)
                        .omniPressScale(0.95f) { onConfirm(selected.toList()) },
                    contentAlignment = Alignment.Center
                ) {
                    Text("Apply (${selected.size})", color = Color(0xFF070B12), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}
