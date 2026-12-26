package com.omnilauncher.app.ui.customizer

import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.components.OmniHeadingText
import com.omnilauncher.app.ui.design.components.OmniSectionDivider
import com.omnilauncher.app.ui.design.OmniCard
import com.omnilauncher.app.ui.design.OmniCardVariant

import android.content.pm.ShortcutInfo
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.themeengine.LocalOmniTheme
import com.omnilauncher.app.themeengine.resolveIconShapeMask

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppQuickActionMenu(
    app: AppInfo,
    iconCache: IconCache,
    shortcuts: List<ShortcutInfo>,
    onDismiss: () -> Unit,
    onEdit: (AppInfo) -> Unit,
    onAddToFolder: (AppInfo) -> Unit,
    onToggleLock: (AppInfo) -> Unit,
    onToggleHide: (AppInfo) -> Unit,
    onAppInfo: (AppInfo) -> Unit,
    onUninstall: (AppInfo) -> Unit,
    onLaunchShortcut: (ShortcutInfo) -> Unit
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val iconShape = if (app.shapeOverride != null) resolveIconShapeMask(app.shapeOverride) else theme.iconShape

    val appIcon by produceState<ImageBitmap?>(initialValue = null, app.appKey, app.customIconPath, app.iconPackPkg, app.iconPackDrawable) {
        value = iconCache.getIcon(app, targetSizePx = 192)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = tokens.colors.scrim,
        dragHandle = null
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .omniGlassSurface(shape = RoundedCornerShape(30.dp), strong = true)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.colors.textTertiary.copy(alpha = 0.55f))
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassSurface(shape = RoundedCornerShape(22.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(iconShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        theme.primaryAccentColor.copy(alpha = 0.18f),
                                        tokens.colors.surfaceRaised
                                    )
                                )
                            )
                            .border(0.8.dp, tokens.colors.outlineSubtle, iconShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = appIcon
                        if (bmp != null) {
                            Image(
                                bitmap = bmp,
                                contentDescription = app.displayLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(iconShape)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = theme.primaryAccentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = app.displayLabel,
                            color = theme.textPrimaryColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = app.packageName,
                            color = theme.textSecondaryColor.copy(alpha = 0.76f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (app.isLocked || app.isHidden || app.isDistracting) {
                            Row(
                                modifier = Modifier.padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (app.isLocked) StatusChip("LOCKED", Color(0xFFFFB74D))
                                if (app.isHidden) StatusChip("HIDDEN", Color(0xFFA78BFA))
                                if (app.isDistracting) StatusChip("FOCUS DIM", theme.primaryAccentColor)
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.surfaceRaised)
                            .border(0.6.dp, tokens.colors.outlineSubtle, CircleShape)
                            .omniPressScale(0.90f, onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = theme.textSecondaryColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (shortcuts.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OmniHeadingText("Quick Shortcuts")
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(shortcuts.take(6), key = { it.id }) { sc ->
                                val title = sc.shortLabel?.toString()?.takeIf { it.isNotBlank() }
                                    ?: sc.longLabel?.toString()?.takeIf { it.isNotBlank() }
                                    ?: "Shortcut"
                                Row(
                                    modifier = Modifier
                                        .height(38.dp)
                                        .omniGlassSurface(shape = CircleShape)
                                        .omniPressScale(0.94f) {
                                            onLaunchShortcut(sc)
                                            onDismiss()
                                        }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bolt,
                                        contentDescription = null,
                                        tint = theme.primaryAccentColor,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = title,
                                        color = theme.textPrimaryColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    OmniHeadingText("Customize")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = 4.dp)) {
                        GlassActionRow(
                            label = "Edit Icon, Name & Swipe Action",
                            subtitle = "Shape, icon pack, label & gesture",
                            icon = Icons.Rounded.Tune,
                            iconTint = theme.primaryAccentColor
                        ) {
                            onDismiss()
                            onEdit(app)
                        }
                        OmniSectionDivider()
                        GlassActionRow(
                            label = "Add to Folder",
                            subtitle = "Place into an existing or new folder",
                            icon = Icons.Rounded.CreateNewFolder,
                            iconTint = theme.secondaryAccentColor
                        ) {
                            onDismiss()
                            onAddToFolder(app)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    OmniHeadingText("Privacy & System")
                    OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(vertical = 4.dp)) {
                        GlassActionRow(
                            label = if (app.isLocked) "Unlock App" else "Lock App",
                            subtitle = if (app.isLocked) "Remove biometric gate" else "Require fingerprint or PIN",
                            icon = if (app.isLocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            iconTint = Color(0xFFFFB74D)
                        ) {
                            onToggleLock(app)
                            onDismiss()
                        }
                        OmniSectionDivider()
                        GlassActionRow(
                            label = if (app.isHidden) "Unhide App" else "Hide App",
                            subtitle = if (app.isHidden) "Restore to drawer" else "Move to Hidden Space vault",
                            icon = if (app.isHidden) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            iconTint = Color(0xFFA78BFA)
                        ) {
                            onToggleHide(app)
                            onDismiss()
                        }
                        OmniSectionDivider()
                        GlassActionRow(
                            label = "App Info",
                            subtitle = "Storage, permissions & battery",
                            icon = Icons.Rounded.Info,
                            iconTint = Color(0xFF94A3B8)
                        ) {
                            onDismiss()
                            onAppInfo(app)
                        }
                        OmniSectionDivider()
                        GlassActionRow(
                            label = "Uninstall",
                            subtitle = "Remove app from device",
                            icon = Icons.Rounded.DeleteOutline,
                            iconTint = tokens.colors.error,
                            isDestructive = true
                        ) {
                            onDismiss()
                            onUninstall(app)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChip(label: String, color: Color) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.16f))
            .border(0.6.dp, color.copy(alpha = 0.40f), CircleShape)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            color = color,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.7.sp
        )
    }
}

@Composable
private fun GlassActionRow(
    label: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val theme = LocalOmniTheme.current
    val tokens = LocalOmniTokens.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconTint.copy(alpha = 0.16f))
                .border(0.6.dp, iconTint.copy(alpha = 0.36f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = label,
                color = if (isDestructive) tokens.colors.error else theme.textPrimaryColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = theme.textSecondaryColor.copy(alpha = 0.74f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = if (isDestructive) tokens.colors.error.copy(alpha = 0.65f) else theme.textSecondaryColor.copy(alpha = 0.45f),
            modifier = Modifier.size(18.dp)
        )
    }
}
