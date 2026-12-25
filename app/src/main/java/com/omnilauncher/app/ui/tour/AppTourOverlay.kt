package com.omnilauncher.app.ui.tour

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.themeengine.LocalOmniTheme

private data class TourStep(
    val icon: ImageVector,
    val badge: String,
    val title: String,
    val description: String,
    val highlightTip: String
)

private val TOUR_STEPS = listOf(
    TourStep(Icons.Rounded.AutoAwesome, "STEP 1 OF 8", "Welcome to OmniLauncher", "curated bundled & live themes, GPU-accelerated smooth page transitions, and complete visual freedom.", "Tap any pulsing blue/neon Help Dot anywhere in the app to see instant step-by-step instructions."),
    TourStep(Icons.Rounded.Schedule, "STEP 2 OF 8", "Glanceable Clock & Live Pills", "Choose from 7 clock styles including Concentric HUD Dial, Analog Classic, and Neon Glow, paired with live Now Playing and Calendar pills.", "Long-press empty Home space anytime to open Live Theme Studio."),
    TourStep(Icons.Rounded.Search, "STEP 3 OF 8", "Adaptive Dock & Universal Search", "Customize your dock from 3 to 7 icons and swipe down anywhere to search apps, deep shortcuts, and instant inline math.", "Try typing (48*12)+95 right in the search bar!"),
    TourStep(Icons.Rounded.Apps, "STEP 4 OF 8", "Smart App Drawer (4 Modes)", "Switch between Categorized Cards, Alphabetical Grid, Vertical List, and Horizontal Paged modes—complete with an A–Z Fast Scrubber.", "Tap any mode chip at the top of the drawer to switch instantly."),
    TourStep(Icons.Rounded.FolderSpecial, "STEP 5 OF 8", "Folder Icon Packs & Auto-Folders", "Group ALL installed apps into 6 smart category folders in one tap, and style any folder with 24 vector icons, 12 tints, 4 styles, or gallery covers.", "Look for the Auto-Folders button on Home or inside the App Drawer."),
    TourStep(Icons.Rounded.Palette, "STEP 6 OF 8", "67 Live Themes & Custom Theme Creator", "Pick from curated themes across multiple collections - photo wallpapers with live overlays, 3D hero art, cosmic, nature and minimal moods - or craft your own animated theme with real-time canvas engines.", "Open Theme Hub → '+ Create' to design your own live animated theme."),
    TourStep(Icons.Rounded.Widgets, "STEP 7 OF 8", "Focus Hub & 6 Animated Widgets", "Swipe left from Home for the Focus Hub featuring 4-7-8 Breathing, 12-Bar Media Equalizer, Telemetry Radar, Animated Weather, Quick Checklist, and Hybrid Clock.", "Enable Focus Mode to softly dim distracting apps during deep work."),
    TourStep(Icons.Rounded.TouchApp, "STEP 8 OF 8", "Edge Wheel, Gestures & Backup", "Use the one-handed Edge Radial Wheel, per-icon Swipe-Up actions, Biometric Hidden Space, and full ZIP Backup & Restore.", "You can replay this tour or toggle Help Dots anytime in Settings.")
)

@Composable
fun AppTourOverlay(
    keepHelpDotsEnabled: Boolean,
    onToggleKeepHelpDots: (Boolean) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    val theme = LocalOmniTheme.current
    val accent = theme.primaryAccentColor
    var currentIndex by remember { mutableIntStateOf(0) }
    val step = TOUR_STEPS[currentIndex]

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xD8050811))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clip(RoundedCornerShape(32.dp))
                .border(
                    BorderStroke(1.2.dp, Brush.linearGradient(listOf(accent.copy(alpha = 0.65f), Color.White.copy(alpha = 0.18f), theme.secondaryAccentColor.copy(alpha = 0.45f)))),
                    RoundedCornerShape(32.dp)
                ),
            shape = RoundedCornerShape(32.dp),
            color = Color(0xF0101626)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(step.badge, color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    TextButton(onClick = onFinish) { Text("Skip Tour", color = Color.White.copy(alpha = 0.7f)) }
                }

                AnimatedContent(
                    targetState = currentIndex,
                    transitionSpec = {
                        (fadeIn(tween(240)) + slideInHorizontally { if (targetState > initialState) it / 4 else -it / 4 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally { if (targetState > initialState) -it / 4 else it / 4 })
                    },
                    label = "tourStepContent"
                ) { idx ->
                    val s = TOUR_STEPS[idx]
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.35f), accent.copy(alpha = 0.08f))))
                                .border(1.5.dp, accent.copy(alpha = 0.65f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(s.icon, contentDescription = null, tint = accent, modifier = Modifier.size(38.dp))
                        }

                        Text(s.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center)
                        Text(s.description, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.84f), textAlign = TextAlign.Center, lineHeight = 21.sp)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.TipsAndUpdates, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
                                Text(s.highlightTip, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.90f))
                            }
                        }
                    }
                }

                // Step indicator dots
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TOUR_STEPS.indices.forEach { idx ->
                        val active = idx == currentIndex
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 20.dp else 7.dp, height = 7.dp)
                                .clip(CircleShape)
                                .background(if (active) accent else Color.White.copy(alpha = 0.24f))
                        )
                    }
                }

                // Keep Help Dots toggle on final step
                if (currentIndex == TOUR_STEPS.lastIndex) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Keep Feature Help Dots Enabled", color = Color.White, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                        Switch(checked = keepHelpDotsEnabled, onCheckedChange = onToggleKeepHelpDots)
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (currentIndex > 0) {
                        OutlinedButton(onClick = { currentIndex-- }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) {
                            Text("Back", color = Color.White)
                        }
                    }
                    Button(
                        onClick = {
                            if (currentIndex < TOUR_STEPS.lastIndex) currentIndex++ else onFinish()
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent)
                    ) {
                        Text(
                            text = if (currentIndex < TOUR_STEPS.lastIndex) "Next" else "Start Exploring",
                            color = Color(0xFF070B12),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
