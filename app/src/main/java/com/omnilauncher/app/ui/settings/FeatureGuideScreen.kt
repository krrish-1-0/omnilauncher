package com.omnilauncher.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.omniGlassSurface

private data class FeatureGuideItem(
    val title: String,
    val gestureHint: String,
    val summary: String,
    val icon: ImageVector,
    val actionLabel: String,
    val accentHex: Color,
    val onTryNow: () -> Unit
)

/**
 * Interactive "How Loom Works" Feature Guide.
 * Gives users a plain-English, 1-tap runnable guide to every major launcher capability.
 */
@Composable
fun FeatureGuideScreen(
    onBack: () -> Unit,
    onOpenHomeEdit: () -> Unit,
    onOpenThemeHub: () -> Unit,
    onOpenIconStudio: () -> Unit,
    onOpenGestures: () -> Unit,
    onOpenFocusHub: () -> Unit,
    onOpenHiddenSpace: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenBackup: () -> Unit,
    onCheckForUpdates: () -> Unit
) {
    val tokens = LocalOmniTokens.current

    val guides = remember(
        onOpenHomeEdit, onOpenThemeHub, onOpenIconStudio, onOpenGestures,
        onOpenFocusHub, onOpenHiddenSpace, onOpenSearch, onOpenBackup, onCheckForUpdates
    ) {
        listOf(
            FeatureGuideItem(
                title = "Edit Bottom Dock Apps",
                gestureHint = "Long-press Dock App · or Edit Mode",
                summary = "Add, remove, replace, or reorder up to 5 favorite apps right in your bottom dock without leaving the Home Screen.",
                icon = Icons.Rounded.Dock,
                actionLabel = "Edit Home & Dock",
                accentHex = Color(0xFF38BDF8),
                onTryNow = onOpenHomeEdit
            ),
            FeatureGuideItem(
                title = "30 Different Folder Icons",
                gestureHint = "Open any Folder → Tap '30 Icons'",
                summary = "Give every folder its own custom icon from 30 built-in folder types (Games, Social, Work, Media, Movies, Maps, and more) in 6 visual styles, or switch back to a 2×2 grid.",
                icon = Icons.Rounded.FolderSpecial,
                actionLabel = "Go to Home",
                accentHex = Color(0xFFA855F7),
                onTryNow = onOpenHomeEdit
            ),
            FeatureGuideItem(
                title = "Live Animated 4K Wallpapers",
                gestureHint = "Settings → Theme & Wallpaper",
                summary = "Browse 100+ built-in themes (Superhero, Cosmic, Cyberpunk, Nature) or import/download any 4K wallpaper from your gallery or a web URL, then animate it live with Cinema Pan, Stardust, Embers, Aurora, or Breath.",
                icon = Icons.Rounded.AutoAwesome,
                actionLabel = "Open Wallpaper Studio",
                accentHex = Color(0xFF10B981),
                onTryNow = onOpenThemeHub
            ),
            FeatureGuideItem(
                title = "30-App Icon Studio",
                gestureHint = "Settings → Icon Pack Studio",
                summary = "Apply the cohesive 30-icon Studio collection across your Home Screen, Dock, and App Drawer, or customize any single app icon.",
                icon = Icons.Rounded.Apps,
                actionLabel = "Open Icon Studio",
                accentHex = Color(0xFFF59E0B),
                onTryNow = onOpenIconStudio
            ),
            FeatureGuideItem(
                title = "Smart Gestures & Double-Tap Lock",
                gestureHint = "Swipe Up / Down · Double-Tap · Pinch",
                summary = "Swipe up for the App Drawer, swipe down for Universal Search or Quick Controls, double-tap empty space to lock your screen, and pinch-in for Hidden Space.",
                icon = Icons.Rounded.TouchApp,
                actionLabel = "Customize Gestures",
                accentHex = Color(0xFFEC4899),
                onTryNow = onOpenGestures
            ),
            FeatureGuideItem(
                title = "Universal Instant Search",
                gestureHint = "Tap Search Pill · or Swipe Down",
                summary = "Search installed apps, run instant math (e.g. 145*12), convert units, or jump straight to contacts and quick settings.",
                icon = Icons.Rounded.Search,
                actionLabel = "Try Search Now",
                accentHex = Color(0xFF60A5FA),
                onTryNow = onOpenSearch
            ),
            FeatureGuideItem(
                title = "Focus Hub & Digital Wellbeing",
                gestureHint = "Swipe Left from Page 1",
                summary = "Keep your Focus timer, quick tasks, stacked system widgets, and screen-time tracker one swipe away.",
                icon = Icons.Rounded.Adjust,
                actionLabel = "Open Focus & Wellbeing",
                accentHex = Color(0xFF22C55E),
                onTryNow = onOpenFocusHub
            ),
            FeatureGuideItem(
                title = "Biometric Hidden Space",
                gestureHint = "Pinch In on Home · or Settings",
                summary = "Hide private apps from your Home Screen and App Drawer behind your phone's fingerprint or face unlock.",
                icon = Icons.Rounded.VisibilityOff,
                actionLabel = "Open Hidden Space",
                accentHex = Color(0xFF818CF8),
                onTryNow = onOpenHiddenSpace
            ),
            FeatureGuideItem(
                title = "Direct In-App Updates",
                gestureHint = "Settings → Check for Updates",
                summary = "Download and install new Loom releases directly inside the app with zero re-downloading if you pause to allow install permission.",
                icon = Icons.Rounded.SystemUpdate,
                actionLabel = "Check Updates",
                accentHex = Color(0xFF14B8A6),
                onTryNow = onCheckForUpdates
            ),
            FeatureGuideItem(
                title = "Local Backup & Restore",
                gestureHint = "Settings → Local Backups",
                summary = "Save your entire Home layout, dock apps, folders, and theme settings into a local backup file you can restore anytime.",
                icon = Icons.Rounded.Storage,
                actionLabel = "Open Backups",
                accentHex = Color(0xFFFB923C),
                onTryNow = onOpenBackup
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.28f),
                        Color(0xFF141E22).copy(alpha = 0.56f),
                        Color(0xFF0E1619).copy(alpha = 0.82f)
                    )
                )
            )
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(modifier = Modifier.fillMaxWidth()) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-10).dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = "How Loom Works",
                        color = Color.White,
                        fontSize = 30.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.5).sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Every key feature explained in plain language with 1-tap shortcuts.",
                        color = Color.White.copy(alpha = 0.74f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }
            }

            items(guides, key = { it.title }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .omniGlassSurface(
                            shape = RoundedCornerShape(22.dp),
                            strong = false,
                            borderWidth = 0.9.dp
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(item.accentHex.copy(alpha = 0.22f))
                                .border(1.dp, item.accentHex.copy(alpha = 0.55f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = item.accentHex,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = item.gestureHint,
                                color = item.accentHex,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Text(
                        text = item.summary,
                        color = Color.White.copy(alpha = 0.80f),
                        fontSize = 13.5.sp,
                        lineHeight = 19.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(item.accentHex.copy(alpha = 0.20f))
                                .border(0.9.dp, item.accentHex.copy(alpha = 0.55f), CircleShape)
                                .clickable(onClick = item.onTryNow)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = item.actionLabel,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Icon(
                                imageVector = Icons.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
