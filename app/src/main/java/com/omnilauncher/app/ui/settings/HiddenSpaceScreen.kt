package com.omnilauncher.app.ui.settings

import android.view.WindowManager
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.core.security.BiometricAuthManager
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.ui.design.*
import kotlinx.coroutines.delay

/**
 * Security-hardened Hidden Space screen matching reference Mineral Glass UI.
 * - Always requires biometric / device-credential authentication at the boundary.
 * - Zero non-FragmentActivity auto-unlock fallback (fails closed).
 * - Hides hidden-app count and package names until authenticated.
 * - Relocks automatically on ON_PAUSE / ON_STOP and after 2-minute inactivity timeout.
 * - Sets FLAG_SECURE while open to prevent Recents thumbnail leakage.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HiddenSpaceScreen(
    hiddenApps: List<AppInfo>,
    biometricAuthManager: BiometricAuthManager,
    onLaunchApp: (AppInfo) -> Unit,
    onUnhideApp: (AppInfo) -> Unit,
    onBack: () -> Unit,
    alreadyAuthenticated: Boolean = false, // Ignored at security boundary for safety
    iconCache: IconCache? = null,
    visibleApps: List<AppInfo> = emptyList(),
    onHideApp: ((AppInfo) -> Unit)? = null
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val tokens = LocalOmniTokens.current

    var unlocked by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showAddAppDialog by remember { mutableStateOf(false) }
    var pendingUnhideApp by remember { mutableStateOf<AppInfo?>(null) }

    // Prevent screenshots and Recents preview snapshots while Hidden Space is open
    DisposableEffect(activity) {
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            unlocked = false
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    // Relock immediately whenever the app backgrounds or loses foreground focus
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        unlocked = false
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        unlocked = false
    }

    // Automatic inactivity relock timeout (2 minutes)
    LaunchedEffect(unlocked, lastInteractionMs) {
        if (!unlocked) return@LaunchedEffect
        delay(120_000L)
        unlocked = false
    }

    fun triggerAuth() {
        authError = null
        if (activity == null) {
            unlocked = false
            authError = "Authentication host unavailable. Return to the launcher and try again."
            return
        }
        biometricAuthManager.authenticate(
            activity = activity,
            title = "Unlock Hidden Space",
            subtitle = "Verify with biometrics or device PIN/pattern",
            onSuccess = {
                unlocked = true
                authError = null
                lastInteractionMs = System.currentTimeMillis()
            },
            onCancelled = {
                unlocked = false
                authError = "Authentication cancelled."
            },
            onError = { msg ->
                unlocked = false
                authError = msg
            }
        )
    }

    LaunchedEffect(Unit) {
        triggerAuth()
    }

    val hiddenBackdrop = if (tokens.colors.isDark) {
        listOf(
            Color.Black.copy(alpha = 0.24f),
            Color.Black.copy(alpha = 0.36f),
            Color(0xFF141E22).copy(alpha = 0.72f)
        )
    } else {
        listOf(
            tokens.colors.canvas.copy(alpha = 0.80f),
            tokens.colors.canvas.copy(alpha = 0.90f),
            tokens.colors.canvasElevated.copy(alpha = 0.95f)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(hiddenBackdrop))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top bar: Lock icon + Hidden Space on left; + and Lock pill on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button) {
                            unlocked = false
                            onBack()
                        }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Back",
                        tint = tokens.colors.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Hidden Space",
                        color = tokens.colors.textPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.semantics { heading() }
                    )
                }

                if (unlocked) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (onHideApp != null && visibleApps.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    showAddAppDialog = true
                                },
                                modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Hide an app",
                                    tint = tokens.colors.textPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .omniGlassSurface(shape = CircleShape, strong = false, borderWidth = 0.9.dp)
                                .semantics { role = Role.Button }
                                .omniPressScale(0.95f) {
                                    unlocked = false
                                    onBack()
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = tokens.colors.textPrimary.copy(alpha = 0.92f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Lock",
                                color = tokens.colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Full-width frosted security banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(tokens.colors.surfaceGlass)
                    .border(0.6.dp, tokens.colors.outlineSubtle)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Biometric protection active · Excluded from Search & Drawer",
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                if (!unlocked) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        OmniEmptyState(
                            icon = Icons.Rounded.Lock,
                            title = "Hidden Space is Locked",
                            message = "Authenticate with biometrics or your device PIN to view hidden apps.",
                            actionLabel = "Unlock",
                            onAction = ::triggerAuth
                        )
                        authError?.let { err ->
                            OmniErrorBanner(
                                message = err,
                                retryLabel = "Retry",
                                onRetry = ::triggerAuth
                            )
                        }
                    }
                } else if (hiddenApps.isEmpty()) {
                    Box(modifier = Modifier.align(Alignment.Center)) {
                        OmniEmptyState(
                            icon = Icons.Rounded.VisibilityOff,
                            title = "No hidden apps",
                            message = "Tap + above or long-press any app in Loom to hide it here.",
                            actionLabel = if (onHideApp != null && visibleApps.isNotEmpty()) "Hide an App" else null,
                            onAction = { if (onHideApp != null) showAddAppDialog = true }
                        )
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(top = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(hiddenApps, key = { it.appKey }) { app ->
                            val iconBitmap by produceState<ImageBitmap?>(
                                initialValue = null,
                                key1 = app.appKey
                            ) {
                                value = iconCache?.getIcon(app = app)
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .combinedClickable(
                                        onClick = {
                                            lastInteractionMs = System.currentTimeMillis()
                                            onLaunchApp(app)
                                        },
                                        onLongClick = {
                                            lastInteractionMs = System.currentTimeMillis()
                                            pendingUnhideApp = app
                                        }
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(58.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White.copy(alpha = 0.14f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (iconBitmap != null) {
                                        Image(
                                            bitmap = iconBitmap!!,
                                            contentDescription = app.displayLabel,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(16.dp))
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Apps,
                                            contentDescription = app.displayLabel,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = app.displayLabel,
                                    color = Color.White.copy(alpha = 0.94f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Bottom centered fingerprint + Auto-locks on exit
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 26.dp, top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fingerprint,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(34.dp)
                )
                Text(
                    text = "Auto-locks on exit",
                    color = Color.White.copy(alpha = 0.68f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal
                )
            }
        }
    }

    // Unhide confirmation dialog on long-press
    pendingUnhideApp?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingUnhideApp = null },
            containerColor = tokens.colors.surfaceSolid,
            title = { Text("Unhide ${app.displayLabel}?", color = tokens.colors.textPrimary) },
            text = {
                Text(
                    "This app will return to your App Drawer and Universal Search.",
                    color = tokens.colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    lastInteractionMs = System.currentTimeMillis()
                    onUnhideApp(app)
                    pendingUnhideApp = null
                }) { Text("Unhide", color = tokens.colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnhideApp = null }) {
                    Text("Cancel", color = tokens.colors.textSecondary)
                }
            }
        )
    }

    // Add App to Hidden Space dialog
    if (showAddAppDialog && onHideApp != null) {
        AlertDialog(
            onDismissRequest = { showAddAppDialog = false },
            containerColor = tokens.colors.surfaceSolid,
            title = { Text("Hide an App", color = tokens.colors.textPrimary) },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(visibleApps.sortedBy { it.displayLabel.lowercase() }, key = { it.appKey }) { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    lastInteractionMs = System.currentTimeMillis()
                                    onHideApp(app)
                                    showAddAppDialog = false
                                }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = app.displayLabel,
                                color = tokens.colors.textPrimary,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Rounded.VisibilityOff,
                                contentDescription = "Hide",
                                tint = tokens.colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddAppDialog = false }) {
                    Text("Done", color = tokens.colors.accent)
                }
            }
        )
    }
}
