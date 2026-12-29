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
import java.util.Locale

/**
 * Loom direct in-app self-updater modal dialog.
 * Supports zero-redownload cached installs, live MB progress, in-app PackageInstaller sessions,
 * and one-tap fallback to Android's system installer.
 */
@Composable
fun UpdateAvailableDialog(
    state: UpdateUiState,
    onDownloadAndInstall: (UpdateManifest) -> Unit,
    onTriggerInstall: (File, UpdateManifest?) -> Unit,
    onTriggerLegacyInstall: (File, UpdateManifest?) -> Unit = onTriggerInstall,
    onOpenInstallPermissionSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    if (state is UpdateUiState.Idle) return

    val tokens = LocalOmniTokens.current
    val dismissable = state !is UpdateUiState.Downloading &&
        state !is UpdateUiState.Checking &&
        state !is UpdateUiState.Installing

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
                                text = "Checking latest Loom release...",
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
                                text = "Loom ${state.currentVersionName} (build ${state.currentVersionCode}) is the latest version.",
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
                    val alreadySaved = state.cachedApkFile != null
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (alreadySaved) Icons.Rounded.InstallMobile else Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = tokens.colors.accent,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = if (alreadySaved) "Update Ready to Install" else "Update Available",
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
                        text = buildString {
                            append(
                                state.manifest.changelog.ifBlank {
                                    "A newer build of Loom is available."
                                }
                            )
                            if (alreadySaved) {
                                append("\n\nAlready downloaded on device — installs directly with zero redownload.")
                            }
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
                            label = if (alreadySaved) "Install Now" else "Update Now",
                            onClick = {
                                val cached = state.cachedApkFile
                                if (cached != null) {
                                    onTriggerInstall(cached, state.manifest)
                                } else {
                                    onDownloadAndInstall(state.manifest)
                                }
                            },
                            icon = if (alreadySaved) Icons.Rounded.InstallMobile else Icons.Rounded.Download,
                            style = OmniButtonStyle.PRIMARY
                        )
                    }
                }

                is UpdateUiState.Downloading -> {
                    val mbLabel = if (state.totalMb > 0f) {
                        String.format(Locale.US, "%.1f / %.1f MB", state.downloadedMb, state.totalMb)
                    } else if (state.downloadedMb > 0f) {
                        String.format(Locale.US, "%.1f MB", state.downloadedMb)
                    } else ""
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
                                text = buildString {
                                    append("Downloading ${state.manifest.displayVersion}")
                                    state.progressPercent?.let { append(" ($it%)") }
                                    if (mbLabel.isNotEmpty()) append(" · $mbLabel")
                                },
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

                is UpdateUiState.Installing -> {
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
                                text = "Installing ${state.manifest.displayVersion}",
                                style = tokens.typography.titleMedium,
                                color = tokens.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Preparing direct in-app update...",
                                style = tokens.typography.bodyMedium,
                                color = tokens.colors.textSecondary
                            )
                        }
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
                                text = "Enable \"Allow from this source\" for Loom. When you return, installation starts automatically (no redownload).",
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
                            label = "Open Settings",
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
                                text = "${state.manifest.displayVersion} is saved on device. Tap Install APK to finish without redownloading.",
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
                            label = "Later",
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
                    val savedApk = state.cachedApkFile?.takeIf { it.exists() }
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
                                text = if (savedApk != null) "Install Needs Confirmation" else "Update Issue",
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
                            label = "Later",
                            onClick = onDismiss,
                            style = OmniButtonStyle.GHOST
                        )
                        if (savedApk != null) {
                            Spacer(Modifier.width(8.dp))
                            OmniButton(
                                label = "System Installer",
                                onClick = { onTriggerLegacyInstall(savedApk, state.manifest) },
                                style = OmniButtonStyle.SECONDARY
                            )
                            Spacer(Modifier.width(8.dp))
                            OmniButton(
                                label = "Install APK",
                                onClick = { onTriggerInstall(savedApk, state.manifest) },
                                icon = Icons.Rounded.InstallMobile,
                                style = OmniButtonStyle.PRIMARY
                            )
                        } else if (state.manifest != null) {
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
