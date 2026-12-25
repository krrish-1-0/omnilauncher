package com.omnilauncher.app.ui.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.omnilauncher.app.BuildConfig
import com.omnilauncher.app.core.update.UpdateManifest
import com.omnilauncher.app.core.update.UpdateUiState
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.components.OmniButton
import com.omnilauncher.app.ui.design.components.OmniButtonStyle
import com.omnilauncher.app.ui.design.omniGlassSurface
import java.io.File

/**
 * OmniLauncher v7 modal dialog for GitHub Releases self-updates.
 */
@Composable
fun UpdateAvailableDialog(
    state: UpdateUiState,
    onDownloadAndInstall: (UpdateManifest) -> Unit,
    onTriggerInstall: (File, UpdateManifest?) -> Unit,
    onOpenInstallPermissionSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is UpdateUiState.Idle) return

    val tokens = LocalOmniTokens.current
    val dismissable = state !is UpdateUiState.Downloading && state !is UpdateUiState.Checking

    Dialog(
        onDismissRequest = { if (dismissable) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = dismissable,
            dismissOnClickOutside = dismissable
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .omniGlassSurface(
                    shape = tokens.radii.sheet,
                    strong = true
                )
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            when (state) {
                UpdateUiState.Idle -> Unit

                UpdateUiState.Checking -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(26.dp),
                            strokeWidth = 2.5.dp,
                            color = tokens.colors.accent
                        )
                        Column {
                            Text(
                                text = "Checking for Updates",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Fetching latest release info from GitHub...",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                    }
                }

                is UpdateUiState.UpToDate -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "You're Up to Date",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "OmniLauncher ${state.currentVersionName} (build ${state.currentVersionCode}) is the latest version.",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        OmniButton(
                            label = "OK",
                            onClick = onDismiss,
                            style = OmniButtonStyle.PRIMARY
                        )
                    }
                }

                is UpdateUiState.Available -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Update Available",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME} → ${state.manifest.displayVersion} (build ${state.manifest.latestVersion})",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.accent,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    Text(
                        text = state.manifest.changelog.ifBlank {
                            "A newer build of OmniLauncher is available on GitHub Releases."
                        },
                        style = tokens.typography.bodyMedium,
                        color = tokens.colors.textSecondary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OmniButton(
                            label = "Later",
                            onClick = onDismiss,
                            style = OmniButtonStyle.GHOST
                        )
                        Spacer(Modifier.width(8.dp))
                        OmniButton(
                            label = "Update Now",
                            onClick = { onDownloadAndInstall(state.manifest) },
                            icon = Icons.Rounded.Download,
                            style = OmniButtonStyle.PRIMARY
                        )
                    }
                }

                is UpdateUiState.Downloading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "Downloading Update",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = state.progressPercent?.let { "Downloading ${state.manifest.displayVersion} ($it%)" }
                                    ?: "Downloading ${state.manifest.displayVersion}...",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                    }

                    val pct = state.progressPercent
                    if (pct != null) {
                        LinearProgressIndicator(
                            progress = { (pct / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = tokens.colors.accent,
                            trackColor = tokens.colors.outlineSubtle,
                            strokeCap = StrokeCap.Round
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp),
                            color = tokens.colors.accent,
                            trackColor = tokens.colors.outlineSubtle,
                            strokeCap = StrokeCap.Round
                        )
                    }
                }

                is UpdateUiState.NeedsInstallPermission -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Allow App Installs",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Enable \"Allow from this source\" for OmniLauncher, then tap Install APK.",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OmniButton(
                            label = "Settings",
                            onClick = onOpenInstallPermissionSettings,
                            style = OmniButtonStyle.SECONDARY
                        )
                        Spacer(Modifier.width(8.dp))
                        OmniButton(
                            label = "Install APK",
                            onClick = { onTriggerInstall(state.apkFile, state.manifest) },
                            icon = Icons.Rounded.InstallMobile,
                            style = OmniButtonStyle.PRIMARY
                        )
                    }
                }

                is UpdateUiState.ReadyToInstall -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Ready to Install",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${state.manifest.displayVersion} downloaded. Tap Install if Android's installer didn't open.",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OmniButton(
                            label = "Close",
                            onClick = onDismiss,
                            style = OmniButtonStyle.GHOST
                        )
                        Spacer(Modifier.width(8.dp))
                        OmniButton(
                            label = "Install APK",
                            onClick = { onTriggerInstall(state.apkFile, state.manifest) },
                            icon = Icons.Rounded.InstallMobile,
                            style = OmniButtonStyle.PRIMARY
                        )
                    }
                }

                is UpdateUiState.Error -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = tokens.colors.error,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Update Check Failed",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = state.message,
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OmniButton(
                            label = "Close",
                            onClick = onDismiss,
                            style = OmniButtonStyle.GHOST
                        )
                        if (state.manifest != null) {
                            Spacer(Modifier.width(8.dp))
                            OmniButton(
                                label = "Retry",
                                onClick = { onDownloadAndInstall(state.manifest) },
                                style = OmniButtonStyle.PRIMARY
                            )
                        }
                    }
                }
            }
        }
    }
}
