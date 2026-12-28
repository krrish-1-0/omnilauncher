package com.omnilauncher.app.ui.folders

import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.parseHexColor

@Composable
fun CoverFolderTile(
    folderWithApps: FolderWithApps,
    appsByKey: Map<String, AppInfo>,
    iconCache: IconCache,
    iconSize: Dp = 56.dp,
    showLabel: Boolean = true,
    onTapFolder: (FolderWithApps) -> Unit,
    onTapLeadApp: (AppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val folder = folderWithApps.folder
    val apps = remember(folderWithApps, appsByKey) {
        folderWithApps.appKeys.mapNotNull { appsByKey[it] }
    }
    CoverFolderTileContent(
        folder = folder,
        apps = apps,
        iconCache = iconCache,
        iconSize = iconSize,
        showLabel = showLabel,
        onTap = {
            if (folder.displayMode == FolderEntity.DISPLAY_MODE_COVER && apps.isNotEmpty()) {
                onTapLeadApp(apps.first())
            } else {
                onTapFolder(folderWithApps)
            }
        },
        onSwipeUp = { onTapFolder(folderWithApps) },
        modifier = modifier
    )
}

@Composable
fun CoverFolderTile(
    folder: FolderEntity,
    apps: List<AppInfo>,
    iconCache: IconCache,
    onLaunchFirstApp: () -> Unit,
    onOpenFolder: () -> Unit,
    iconSize: Dp = 56.dp,
    showLabel: Boolean = true,
    modifier: Modifier = Modifier
) {
    CoverFolderTileContent(
        folder = folder,
        apps = apps,
        iconCache = iconCache,
        iconSize = iconSize,
        showLabel = showLabel,
        onTap = {
            if (folder.displayMode == FolderEntity.DISPLAY_MODE_COVER && apps.isNotEmpty()) {
                onLaunchFirstApp()
            } else {
                onOpenFolder()
            }
        },
        onSwipeUp = onOpenFolder,
        modifier = modifier
    )
}

@Composable
private fun CoverFolderTileContent(
    folder: FolderEntity,
    apps: List<AppInfo>,
    iconCache: IconCache,
    iconSize: Dp,
    showLabel: Boolean,
    onTap: () -> Unit,
    onSwipeUp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    val preset = remember(folder.coverIconPreset) { FolderIconPreset.fromName(folder.coverIconPreset) }
    val iconStyle = remember(folder.coverIconStyle) { FolderIconStyle.fromName(folder.coverIconStyle) }
    val accentColor = remember(folder.coverTintHex, preset, theme.primaryAccentColor) {
        parseHexColor(folder.coverTintHex ?: preset?.defaultTintHex ?: "", theme.primaryAccentColor)
    }

    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.91f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "coverFolderScale"
    )

    Column(
        modifier = modifier
            .width(iconSize + 18.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .pointerInput(folder.folderId, apps.firstOrNull()?.appKey, folder.displayMode) {
                detectTapGestures(
                    onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    },
                    onTap = { onTap() }
                )
            }
            .then(
                if (folder.displayMode == FolderEntity.DISPLAY_MODE_COVER) {
                    Modifier.pointerInput(folder.folderId) {
                        var dragY = 0f
                        detectVerticalDragGestures(
                            onDragStart = { dragY = 0f },
                            onVerticalDrag = { _, dy -> dragY += dy },
                            onDragEnd = { if (dragY < -40f) onSwipeUp() }
                        )
                    }
                } else {
                    Modifier
                }
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            if (preset != null || !folder.coverIconPath.isNullOrBlank()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(iconSize)
                        .shadow(
                            elevation = 10.dp,
                            shape = theme.iconShape,
                            ambientColor = accentColor.copy(alpha = 0.55f),
                            spotColor = accentColor.copy(alpha = 0.45f)
                        )
                        .omniGlassSurface(shape = theme.iconShape)
                ) {
                    FolderIconBadge(
                        preset = preset,
                        tintHex = folder.coverTintHex,
                        style = iconStyle,
                        customImageUri = folder.coverIconPath,
                        size = iconSize,
                        shape = theme.iconShape
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(iconSize)
                        .shadow(
                            elevation = 8.dp,
                            shape = theme.iconShape,
                            ambientColor = Color.Black.copy(alpha = 0.45f),
                            spotColor = theme.borderGlowColor.copy(alpha = 0.25f)
                        )
                        .omniGlassSurface(shape = theme.iconShape)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val preview = apps.take(4)
                    val slotSize = (iconSize - 17.dp) / 2
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        for (r in 0..1) {
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                for (c in 0..1) {
                                    val app = preview.getOrNull(r * 2 + c)
                                    if (app != null) {
                                        MiniPreviewAppIcon(app = app, iconCache = iconCache, size = slotSize)
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(slotSize)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(tokens.colors.surfaceRaised.copy(alpha = if (tokens.colors.isDark) 0.35f else 0.65f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (apps.size > 4 && folder.displayMode == FolderEntity.DISPLAY_MODE_COVER) {
                Box(
                    modifier = Modifier
                        .offset(x = 3.dp, y = (-3).dp)
                        .sizeIn(minWidth = 16.dp, minHeight = 16.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.surfaceGlassStrong)
                        .border(0.6.dp, tokens.colors.outlineSubtle, CircleShape)
                        .padding(horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (apps.size > 99) "99" else apps.size.toString(),
                        color = tokens.colors.textPrimary,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        if (showLabel) {
            Spacer(Modifier.height(5.dp))
            Text(
                text = folder.title,
                color = tokens.colors.directWallpaperText,
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.15.sp,
                    shadow = Shadow(
                        color = tokens.colors.directWallpaperShadow,
                        offset = Offset(0f, 1.5f),
                        blurRadius = 4f
                    )
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MiniPreviewAppIcon(
    app: AppInfo,
    iconCache: IconCache,
    size: Dp
) {
    val tokens = LocalOmniTokens.current
    val bmp by produceState<ImageBitmap?>(null, app.appKey) {
        value = iconCache.getIcon(app, 96)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(5.dp))
            .background(tokens.colors.surfaceRaised.copy(alpha = if (tokens.colors.isDark) 0.55f else 0.80f)),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bmp
        if (loaded != null) {
            Image(bitmap = loaded, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(app.displayLabel.take(1).uppercase(), color = tokens.colors.textPrimary.copy(alpha = 0.80f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
        }
    }
}
