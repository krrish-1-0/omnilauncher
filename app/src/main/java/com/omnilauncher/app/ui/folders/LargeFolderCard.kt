package com.omnilauncher.app.ui.folders

import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.parseHexColor

@Composable
fun LargeFolderCard(
    folder: FolderEntity,
    apps: List<AppInfo>,
    iconCache: IconCache,
    onLaunchApp: (AppInfo) -> Unit,
    onOpenFolder: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    val emptySlotColor = tokens.colors.surfaceRaised.copy(alpha = if (tokens.colors.isDark) 0.35f else 0.65f)
    val accentColor = remember(folder.coverTintHex, theme.primaryAccentColor) {
        parseHexColor(folder.coverTintHex ?: "", theme.primaryAccentColor)
    }
    val cardShape = RoundedCornerShape(26.dp)
    val useThreeByThree = apps.size > 4 || folder.gridCols >= 3

    Column(
        modifier = modifier
            .shadow(
                elevation = 14.dp,
                shape = cardShape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = accentColor.copy(alpha = 0.22f)
            )
            .omniGlassSurface(shape = cardShape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (tokens.colors.isDark) 0.08f else 0.22f),
                        Color.Transparent,
                        accentColor.copy(alpha = 0.05f)
                    )
                )
            )
            .padding(horizontal = 10.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .omniPressScale(0.96f, onClick = onOpenFolder)
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = folder.title,
                color = theme.textPrimaryColor,
                style = TextStyle(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp,
                    shadow = if (tokens.colors.isDark) Shadow(color = Color.Black.copy(alpha = 0.55f), offset = Offset(0f, 1f), blurRadius = 3f) else null
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f))
                    .border(0.6.dp, accentColor.copy(alpha = 0.38f), CircleShape)
                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(apps.size.toString(), color = theme.textPrimaryColor.copy(alpha = 0.92f), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }

        Spacer(Modifier.height(7.dp))

        if (useThreeByThree) {
            val visibleApps = apps.take(8)
            val overflowCount = (apps.size - 8).coerceAtLeast(0)
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                for (row in 0..2) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        for (col in 0..2) {
                            val index = row * 3 + col
                            if (index == 8) {
                                OverflowFolderTile(overflowCount, accentColor, 10.dp, Modifier.weight(1f), onOpenFolder)
                            } else {
                                val app = visibleApps.getOrNull(index)
                                if (app != null) {
                                    MiniFolderIcon(app, iconCache, 10.dp, Modifier.weight(1f)) { onLaunchApp(app) }
                                } else {
                                    Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(emptySlotColor))
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val visibleApps = apps.take(3)
            val overflowCount = (apps.size - 3).coerceAtLeast(0)
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (i in 0..1) {
                        val app = visibleApps.getOrNull(i)
                        if (app != null) {
                            MiniFolderIcon(app, iconCache, 13.dp, Modifier.weight(1f)) { onLaunchApp(app) }
                        } else {
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(13.dp)).background(emptySlotColor))
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val thirdApp = visibleApps.getOrNull(2)
                    if (thirdApp != null) {
                        MiniFolderIcon(thirdApp, iconCache, 13.dp, Modifier.weight(1f)) { onLaunchApp(thirdApp) }
                    } else {
                        Box(Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(13.dp)).background(emptySlotColor))
                    }
                    OverflowFolderTile(overflowCount, accentColor, 13.dp, Modifier.weight(1f), onOpenFolder)
                }
            }
        }
    }
}

@Composable
private fun MiniFolderIcon(
    app: AppInfo,
    iconCache: IconCache,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    val bmp by produceState<ImageBitmap?>(null, app.appKey) {
        value = iconCache.getIcon(app, 96)
    }

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .omniPressScale(0.88f, onClick = onClick)
            .clip(shape)
            .background(tokens.colors.surfaceRaised.copy(alpha = if (tokens.colors.isDark) 0.55f else 0.80f))
            .border(0.6.dp, tokens.colors.outlineSubtle, shape),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = app.displayLabel,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().padding(2.dp).clip(RoundedCornerShape((cornerRadius - 2.dp).coerceAtLeast(4.dp)))
            )
        } else {
            Text(app.displayLabel.take(1).uppercase(), color = theme.textPrimaryColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OverflowFolderTile(
    overflowCount: Int,
    accentColor: Color,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val tokens = LocalOmniTokens.current
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .omniPressScale(0.88f, onClick = onClick)
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        accentColor.copy(alpha = if (tokens.colors.isDark) 0.28f else 0.20f),
                        accentColor.copy(alpha = if (tokens.colors.isDark) 0.14f else 0.10f)
                    )
                )
            )
            .border(0.75.dp, accentColor.copy(alpha = 0.45f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (overflowCount > 0) {
            Text("+$overflowCount", color = tokens.colors.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp, maxLines = 1)
        } else {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = "Open Folder", tint = tokens.colors.textPrimary.copy(alpha = 0.92f), modifier = Modifier.size(18.dp))
        }
    }
}
