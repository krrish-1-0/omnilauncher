package com.omnilauncher.app.ui.tour

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnilauncher.app.themeengine.LocalOmniTheme

enum class FeatureHelpId(
    val title: String,
    val shortSummary: String,
    val howToUseSteps: List<String>,
    val proTip: String
) {
    HOME_CLOCK(
        "Glanceable Clock & Live Pills",
        "Dynamic header displaying time, date, battery, music controls, and your next calendar event.",
        listOf(
            "Customize between 7 distinct clock styles in Customization Studio → Clock & Typography.",
            "Tap the media controls right on the Now Playing pill to play, pause, or skip tracks.",
            "Switch themes to automatically adapt the clock typography and dial glow."
        ),
        "Pair Concentric HUD Dial with the Neon HUD Radar animated background for a full sci-fi cockpit feel."
    ),
    HOME_GRID(
        "Adaptive Home Grid",
        "Smooth smooth icon and folder grid with customizable columns, rows, icon sizes, and page transitions.",
        listOf(
            "Long-press any empty space on the home screen to launch the Live Theme Studio.",
            "Long-press any app icon to rename, change icon, lock with biometrics, or add a swipe-up action.",
            "Swipe left for the Focus & Animated Widgets Hub or swipe up for the Smart App Drawer."
        ),
        "Adjust Wallpaper Dim in Customization Studio so icons and labels stay crisp on bright wallpapers."
    ),
    ADAPTIVE_DOCK(
        "Adaptive Dock",
        "Your persistent bottom bar supporting 3 to 7 apps, quick search trigger, and theme-matched glass styling.",
        listOf(
            "Tap the center or dock apps for instant launch; swipe up on any dock icon for its custom swipe action.",
            "Use the Search icon or swipe down anywhere on Home to launch Universal Search.",
            "Change Dock Icon Count (3–7) and Dock Style in Customization Studio → Dock & Search."
        ),
        "Pin your most-used folders or communication apps to the dock for true one-handed speed."
    ),
    UNIVERSAL_SEARCH(
        "Universal Search",
        "Find installed apps, deep app shortcuts, inline math calculations, and web search in one bar.",
        listOf(
            "Swipe down on Home or tap the search bar inside the App Drawer.",
            "Type an app name, shortcut keyword, or math equation like (24*15)+120.",
            "Tap the top result to launch immediately or copy the math answer."
        ),
        "Instant math evaluation works completely offline with parentheses and decimal support."
    ),
    DRAWER_MODES(
        "Smart App Drawer Modes",
        "Switch effortlessly between 4 drawer layouts: Categorized Cards, Alphabetical Grid, Vertical List, and Horizontal Paged.",
        listOf(
            "Swipe up from Home to open the Smart App Drawer.",
            "Tap any mode chip below the search bar (Categorized, Grid, List, Paged) to switch immediately.",
            "Long-press any app in the drawer to customize, hide, or lock it."
        ),
        "Categorized mode automatically sorts newly installed apps into Social, Work, Media, Games, Finance, and Utilities."
    ),
    AZ_SCRUBBER(
        "A–Z Fast Scrubber",
        "Glide along the alphabetical index rail to jump through hundreds of apps with zero lag.",
        listOf(
            "Switch the App Drawer to Grid or List mode.",
            "Touch and drag along the A–Z edge rail to jump straight to that letter."
        ),
        "Works seamlessly with smooth smooth scrolling even with 200+ installed apps."
    ),
    FOLDER_MODES(
        "Universal Folder Modes",
        "Open folders as frosted glass modals, expandable large cards, or single-tap cover tiles.",
        listOf(
            "Tap any folder on Home to open its glass overlay.",
            "Tap the title inside the folder to rename it, or tap '+' to multi-select apps.",
            "Switch between Modal, Large Expandable, and Cover modes inside the folder menu."
        ),
        "Cover mode lets a single tap launch the lead app while a swipe/icon opens the full folder."
    ),
    FOLDER_ICON_PACK(
        "Folder Icon Pack (24 Icons)",
        "Style any folder with 24 built-in vector icons, 12 curated accent tints, 4 render styles, or a custom gallery photo.",
        listOf(
            "Open any folder and tap the Palette / Icon Pack button in its header.",
            "Choose Glass, Neon, Gradient, or Minimal style and pick your favorite accent tint.",
            "Pick one of the 24 vector icons or tap Gallery Cover to use your own image."
        ),
        "Auto-Folders automatically assign matching icons and tints to every category folder!"
    ),
    AUTO_FOLDERS(
        "One-Tap Smart Auto-Folders",
        "Automatically groups ALL installed apps into 6 organized folders on your Home Screen in one tap.",
        listOf(
            "Tap the Auto-Folders button on Home, inside the App Drawer, or in Settings.",
            "OmniLauncher groups every installed app into Social, Work, Media, Games, Finance, and Utilities.",
            "Each folder is saved to Room with a matching Folder Icon Pack badge and placed on Home."
        ),
        "You can freely rename, re-icon, or add/remove apps in any Auto-Folder afterward."
    ),
    THEME_STUDIO(
        "Live Theme Studio",
        "Tune grid columns, icon scale, icon shape, blur intensity, and Material You live without leaving Home.",
        listOf(
            "Long-press empty space on Home to slide up the Live Theme Studio sheet.",
            "Drag any slider or tap any icon shape chip to see real-time changes immediately."
        ),
        "Tap 'Open Full Customization Studio' for page transitions, clock styles, and dock overrides."
    ),
    THEME_HUB_50(
        "Theme Hub",
        "Browse curated static and live-animated themes across 10 categories plus your own custom themes.",
        listOf(
            "Filter by category chips (Sci-Fi, Cyberpunk, Aurora, Neon, Nature, Particles, Minimal, and more).",
            "Look for the Live Motion badge on themes with real-time smooth animated backgrounds.",
            "Tap any theme card to apply instantly, or tap '+ Create' to build your own!"
        ),
        "You can delete any custom theme you created with a single tap on its trash icon."
    ),
    CUSTOM_THEME_CREATOR(
        "Custom Animated Theme Creator",
        "Design and save unlimited custom animated themes with real-time preview.",
        listOf(
            "Name your theme and toggle Dark or Light mode.",
            "Choose Background, Primary Accent, Secondary Accent, and Glass Surface swatches.",
            "Pick one of 9 Animated Background Engines, adjust Animation Speed (0.5x–2.0x), and pick Icon, Clock, and Dock styles.",
            "Tap 'Save & Apply Theme' to store it permanently and activate it right away."
        ),
        "The top preview card runs the actual smooth live canvas engine as you customize!"
    ),
    ANIMATED_WIDGETS(
        "Animated UI/UX Widgets Suite",
        "6 interactive smooth animated widgets built right into your Focus Hub.",
        listOf(
            "Swipe left from Home to open the Focus & Animated Widgets Hub.",
            "Use the 4-7-8 Breathing Ring, 12-Bar Media Equalizer, Live Telemetry Radar, Animated Weather Card, Quick Checklist, and Sweeping Hybrid Clock.",
            "Tap the Weather Card to cycle animated conditions; add and check off tasks in the Quick Checklist."
        ),
        "Your Quick Checklist items persist automatically in DataStore across restarts."
    ),
    POMODORO_FOCUS(
        "Pomodoro Focus Hub",
        "Built-in 25-minute deep work timer paired with Distraction Shield focus mode.",
        listOf(
            "Toggle Focus Mode to automatically dim distracting apps across your launcher.",
            "Tap Start on the Pomodoro ring to begin a focused 25-minute sprint."
        ),
        "Mark individual apps as 'Distracting' inside their Per-App Customizer sheet."
    ),
    EDGE_RADIAL_WHEEL(
        "Edge Radial Quick Wheel",
        "One-handed thumb arc along the screen edge for instant access to Search, Camera, Torch, and Settings.",
        listOf(
            "Drag inward from the Edge Handle along the right (or left) side of Home.",
            "Glide your thumb to highlight an action and release to trigger it."
        ),
        "Switch the Edge Wheel between Left and Right side in Customization Studio → Gestures."
    ),
    GESTURES(
        "Home & App Gestures",
        "Speed through your phone with swipe-down search/notifications, double-tap lock, and per-icon swipe-up actions.",
        listOf(
            "Configure Swipe Down and Double-Tap Lock in Customization Studio → Gestures.",
            "Long-press any app → Customize to assign a dedicated Swipe-Up Action to that icon."
        ),
        "Enable OmniLauncher's Accessibility Service in Android Settings for instant Double-Tap Screen Lock."
    ),
    HIDDEN_SPACE(
        "Biometric Hidden Space",
        "Keep private apps out of your drawer and search behind fingerprint or face unlock.",
        listOf(
            "Long-press any app → Hide App to move it into Hidden Space.",
            "Tap the Lock icon in the App Drawer header and authenticate to view or restore hidden apps."
        ),
        "You can also lock individual visible apps with biometrics so they prompt before launching."
    ),
    BACKUP_RESTORE(
        "Full ZIP Backup & Restore",
        "Export your entire layout, folders, custom icons, custom themes, and settings into a portable ZIP file.",
        listOf(
            "Open Settings → Backup & Restore.",
            "Tap Export Backup ZIP to save your complete setup to any folder or cloud drive.",
            "Tap Import Backup ZIP anytime to restore everything on a new device."
        ),
        "Always export a quick backup before experimenting with radical layout or theme overhauls."
    ),
    APP_CUSTOMIZER(
        "Per-App Customizer",
        "Rename any app, pick a custom gallery icon or third-party icon pack, override icon shape/scale, and bind a swipe-up action.",
        listOf(
            "Long-press any app icon and tap Customize.",
            "Edit the label, pick an icon pack or gallery photo, and choose a Swipe-Up Action (Launch App, Search, Camera, Flashlight).",
            "Tap Save to apply immediately across Home, Dock, and Drawer."
        ),
        "Tap 'Reset' inside the customizer anytime to revert an app back to its original icon and label."
    )
}

@Composable
fun FeatureHelpDot(
    helpId: FeatureHelpId,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    accentColor: Color = LocalOmniTheme.current.primaryAccentColor
) {
    if (!enabled) return
    var showDialog by remember { mutableStateOf(false) }

    val transition = rememberInfiniteTransition(label = "helpDot_${helpId.name}")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse"
    )
    val coreScale by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "core"
    )

    Box(
        modifier = modifier
            .size(13.dp)
            .semantics { contentDescription = "How to use ${helpId.title}" }
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = { showDialog = true }
            )
            .drawBehind {
                val r = size.minDimension / 2f
                drawCircle(accentColor.copy(alpha = (1f - pulse) * 0.38f), radius = r * (0.38f + pulse * 0.58f))
                drawCircle(accentColor.copy(alpha = 0.25f), radius = r * 0.58f * coreScale)
                drawCircle(accentColor.copy(alpha = 0.96f), radius = r * 0.32f * coreScale)
                drawCircle(Color.White.copy(alpha = 0.90f), radius = r * 0.14f * coreScale)
            }
    )

    if (showDialog) {
        FeatureHelpDialog(helpId = helpId, accentColor = accentColor, onDismiss = { showDialog = false })
    }
}

@Composable
private fun FeatureHelpDialog(
    helpId: FeatureHelpId,
    accentColor: Color,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.52f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .padding(horizontal = 22.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .clip(RoundedCornerShape(28.dp))
                    .border(
                        BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), accentColor.copy(alpha = 0.4f)))),
                        RoundedCornerShape(28.dp)
                    ),
                shape = RoundedCornerShape(28.dp),
                color = Color(0xEC101624)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(accentColor.copy(alpha = 0.18f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("HOW TO USE", color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            }
                            Text(helpId.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                        IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.08f))) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }

                    Text(helpId.shortSummary, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.82f), lineHeight = 20.sp)

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        helpId.howToUseSteps.forEachIndexed { idx, step ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier.size(24.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.22f))
                                        .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("${idx + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Text(step, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f), modifier = Modifier.weight(1f))
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f))
                    ) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = accentColor, modifier = Modifier.size(13.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("PRO TIP", color = accentColor, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text(helpId.proTip, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.88f))
                            }
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor)
                    ) {
                        Text("Got it!", color = Color(0xFF070B12), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
