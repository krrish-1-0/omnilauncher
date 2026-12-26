package com.omnilauncher.app.ui.folders

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.local.entity.FolderEntity
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.model.FolderWithApps
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.themeengine.parseHexColor
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniFilterChip
import com.omnilauncher.app.ui.design.components.OmniIconButton
import com.omnilauncher.app.ui.design.omniGlassSurface
import com.omnilauncher.app.ui.design.omniPressScale
import com.omnilauncher.app.ui.design.omniStaggeredEntrance
import com.omnilauncher.app.ui.home.AppIconTile
import kotlinx.coroutines.launch

@Composable
fun FolderOverlay(
    folderWithApps: FolderWithApps,
    allApps: List<AppInfo>,
    appsByKey: Map<String, AppInfo>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onDismiss: () -> Unit,
    onLaunchApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    onRenameFolder: (String) -> Unit,
    onUpdateFolderApps: (List<String>) -> Unit,
    onChangeDisplayMode: (String) -> Unit,
    onDeleteFolder: () -> Unit,
    onOpenIconPackPicker: () -> Unit = {}
) {
    val tokens = LocalOmniTokens.current
    val folder = folderWithApps.folder
    val apps = remember(folderWithApps, appsByKey) {
        folderWithApps.appKeys.mapNotNull { appsByKey[it] }
    }
    val preset = remember(folder.coverIconPreset) { FolderIconPreset.fromName(folder.coverIconPreset) }
    val iconStyle = remember(folder.coverIconStyle) { FolderIconStyle.fromName(folder.coverIconStyle) }
    val accentColor = remember(folder.coverTintHex, preset, tokens.colors.accent) {
        parseHexColor(folder.coverTintHex ?: preset?.defaultTintHex ?: "", tokens.colors.accent)
    }

    var titleText by remember(folder.folderId, folder.title) { mutableStateOf(folder.title) }
    var showAppPicker by remember { mutableStateOf(false) }

    val scaleAnim = remember { Animatable(if (tokens.motion.reducedMotion) 1f else 0.86f) }
    val alphaAnim = remember { Animatable(if (tokens.motion.reducedMotion) 1f else 0f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(folder.folderId) {
        if (!tokens.motion.reducedMotion) {
            launch {
                scaleAnim.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
                )
            }
            launch { alphaAnim.animateTo(1f, tween(200)) }
        }
    }

    fun dismissSmoothly() {
        if (titleText.isNotBlank() && titleText != folder.title) {
            onRenameFolder(titleText.trim())
        }
        if (tokens.motion.reducedMotion) {
            onDismiss()
        } else {
            scope.launch {
                launch { scaleAnim.animateTo(0.90f, tween(130)) }
                alphaAnim.animateTo(0f, tween(130))
                onDismiss()
            }
        }
    }

    val modes = listOf(
        FolderEntity.DISPLAY_MODE_MODAL to "Standard",
        FolderEntity.DISPLAY_MODE_LARGE_EXPANDABLE to "Expanded",
        FolderEntity.DISPLAY_MODE_COVER to "Cover"
    )

    Dialog(
        onDismissRequest = ::dismissSmoothly,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(tokens.colors.scrim.copy(alpha = (tokens.colors.scrim.alpha * alphaAnim.value).coerceIn(0f, 1f)))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = ::dismissSmoothly
                )
                .padding(horizontal = 20.dp, vertical = 36.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .graphicsLayer {
                        scaleX = scaleAnim.value
                        scaleY = scaleAnim.value
                        alpha = alphaAnim.value
                    }
                    .shadow(26.dp, RoundedCornerShape(32.dp))
                    .omniGlassSurface(shape = RoundedCornerShape(32.dp), strong = true, accentBorder = true)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header: Icon-pack badge + inline editable title + close button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .omniPressScale(0.90f, onClick = onOpenIconPackPicker),
                        contentAlignment = Alignment.Center
                    ) {
                        FolderIconBadge(
                            preset = preset ?: FolderIconPreset.entries.first(),
                            tintHex = folder.coverTintHex,
                            style = iconStyle,
                            customImageUri = folder.coverIconPath,
                            size = 46.dp,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        BasicTextField(
                            value = titleText,
                            onValueChange = { if (it.length <= 28) titleText = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = tokens.colors.textPrimary,
                                fontSize = (20f * tokens.typography.fontScale).sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp
                            ),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${apps.size} app${if (apps.size == 1) "" else "s"} · Tap icon to customize",
                            style = tokens.typography.labelSmall,
                            color = tokens.colors.textSecondary
                        )
                    }

                    OmniIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close folder",
                        onClick = ::dismissSmoothly,
                        tonal = true,
                        iconSize = 18.dp
                    )
                }

                // Segmented Pill Mode Switcher
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    modes.forEach { (modeKey, modeLabel) ->
                        OmniFilterChip(
                            label = modeLabel,
                            selected = folder.displayMode == modeKey,
                            onClick = { onChangeDisplayMode(modeKey) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Folder App Grid with staggered entrance
                if (apps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No apps in this folder yet",
                            style = tokens.typography.bodyMedium,
                            color = tokens.colors.textSecondary
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(apps, key = { _, app -> app.appKey }) { idx, app ->
                            AppIconTile(
                                app = app,
                                settings = settings,
                                iconCache = iconCache,
                                baseIconSize = 48.dp,
                                onTap = {
                                    onDismiss()
                                    onLaunchApp(app)
                                },
                                onLongPress = { onLongPressApp(app) },
                                modifier = Modifier.omniStaggeredEntrance(index = idx, stepDelayMs = 18L, slideOffsetPx = 18f)
                            )
                        }
                    }
                }

                // Clean Bottom Action Bar (48dp touch targets, Light & Dark theme-aware)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f))
                            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
                            .omniPressScale(0.95f) { showAppPicker = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                            Text("Edit Apps", style = tokens.typography.labelLarge, color = tokens.colors.textPrimary)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.surfaceRaised)
                            .border(1.dp, tokens.colors.outlineSubtle, CircleShape)
                            .omniPressScale(0.95f, onClick = onOpenIconPackPicker)
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = null, tint = tokens.colors.textPrimary, modifier = Modifier.size(16.dp))
                            Text("Icon", style = tokens.typography.labelLarge, color = tokens.colors.textPrimary)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(tokens.colors.error.copy(alpha = 0.15f))
                            .border(1.dp, tokens.colors.error.copy(alpha = 0.40f), CircleShape)
                            .omniPressScale(0.92f) {
                                onDeleteFolder()
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete Folder",
                            tint = tokens.colors.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        MultiAppPickerDialog(
            allApps = allApps,
            initialSelectedKeys = folderWithApps.appKeys,
            onConfirm = { newKeys ->
                showAppPicker = false
                onUpdateFolderApps(newKeys)
            },
            onDismiss = { showAppPicker = false },
            iconCache = iconCache
        )
    }
}
