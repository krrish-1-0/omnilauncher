package com.omnilauncher.app.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.backup.BackupPreviewSummary
import com.omnilauncher.app.core.backup.BackupRestoreManager
import com.omnilauncher.app.ui.design.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Redesigned Backup & Restore screen (Spec Section 5.13).
 * - Shows exact included & excluded contents and schema version before exporting.
 * - Validates selected archive in a staging folder BEFORE showing restore confirmation.
 * - Surfaces structured error banners on invalid/unsupported archives while leaving live data intact.
 */
@Composable
fun BackupScreen(
    backupRestoreManager: BackupRestoreManager,
    onBack: () -> Unit
) {
    val colors = LocalOmniColors.current
    val scope = rememberCoroutineScope()

    var currentSummary by remember { mutableStateOf<BackupPreviewSummary?>(null) }
    var busy by remember { mutableStateOf(false) }
    var statusSuccess by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }
    var pendingRestoreSummary by remember { mutableStateOf<BackupPreviewSummary?>(null) }

    LaunchedEffect(Unit) {
        currentSummary = runCatching { backupRestoreManager.getCurrentExportSummary() }.getOrNull()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            errorMessage = null
            statusSuccess = null
            backupRestoreManager.exportBackupToUri(uri).fold(
                onSuccess = { count ->
                    statusSuccess = "Backup exported successfully ($count files packaged)."
                },
                onFailure = { err ->
                    errorMessage = err.message ?: "Backup export failed."
                }
            )
            busy = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            errorMessage = null
            statusSuccess = null
            backupRestoreManager.inspectBackupUri(uri).fold(
                onSuccess = { summary ->
                    pendingRestoreUri = uri
                    pendingRestoreSummary = summary
                },
                onFailure = { err ->
                    errorMessage = "Backup rejected before changing live data: ${err.message ?: "Invalid archive."}"
                }
            )
            busy = false
        }
    }

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Backup & Restore",
                subtitle = "Validated ZIP archive with rollback protection",
                onBack = onBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = OmniSpacing.md),
            contentPadding = PaddingValues(bottom = 48.dp),
            verticalArrangement = Arrangement.spacedBy(OmniSpacing.md)
        ) {
            if (busy) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            errorMessage?.let { err ->
                item {
                    OmniErrorBanner(
                        message = err,
                        onDismiss = { errorMessage = null }
                    )
                }
            }

            statusSuccess?.let { ok ->
                item {
                    OmniCard(variant = OmniCardVariant.Elevated) {
                        Row(horizontalArrangement = Arrangement.spacedBy(OmniSpacing.xs)) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = colors.success)
                            Text(ok, color = colors.textPrimary, fontSize = 14.sp)
                        }
                    }
                }
            }

            // 1. Export Preview Card
            item {
                OmniSectionHeader(title = "Export Current Setup")
                OmniCard(variant = OmniCardVariant.Elevated) {
                    val s = currentSummary
                    Text(
                        text = "What is included",
                        color = colors.textPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (s != null) {
                            "• Launcher settings & theme preferences\n" +
                                "• ${s.homeItemCount} Home screen items & ${s.folderCount} folders\n" +
                                "• ${s.appOverrideCount} custom app overrides & ${s.customIconCount} custom icon PNGs\n" +
                                "• ${s.focusSessionCount} focus sessions & ${s.quickTaskCount} quick tasks\n" +
                                "• Backup schema v${s.schemaVersion} (App ${s.appVersion})"
                        } else {
                            "Loading current launcher summary…"
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(OmniSpacing.sm))
                    Text(
                        text = "Not included: installed Android apps themselves and external app widget internal data.",
                        color = colors.textTertiary,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(Modifier.height(OmniSpacing.md))
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                            exportLauncher.launch("omnilauncher-backup-$stamp.zip")
                        },
                        enabled = !busy,
                        shape = OmniShapes.control,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accentPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = OmniSpacing.minTouchTarget)
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Export Backup ZIP", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // 2. Restore Card
            item {
                OmniSectionHeader(title = "Restore from Archive")
                OmniCard(variant = OmniCardVariant.Flat) {
                    Text(
                        text = "Archives are validated for schema version, file paths, PNG integrity, and size limits before any live data is modified. If a restore fails, your previous setup is rolled back automatically.",
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(OmniSpacing.md))
                    OutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        enabled = !busy,
                        shape = OmniShapes.control,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = OmniSpacing.minTouchTarget)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Select Backup ZIP to Inspect & Restore")
                    }
                }
            }
        }
    }

    val confirmUri = pendingRestoreUri
    val confirmSummary = pendingRestoreSummary
    if (confirmUri != null && confirmSummary != null) {
        val dateText = remember(confirmSummary.exportedAtMillis) {
            SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault()).format(Date(confirmSummary.exportedAtMillis))
        }
        AlertDialog(
            onDismissRequest = {
                pendingRestoreUri = null
                pendingRestoreSummary = null
            },
            title = { Text("Confirm Backup Restore") },
            text = {
                Text(
                    "Archive passed validation (schema v${confirmSummary.schemaVersion}, exported $dateText).\n\n" +
                        "Restoring will replace your current setup with:\n" +
                        "• ${confirmSummary.homeItemCount} Home items\n" +
                        "• ${confirmSummary.folderCount} folders\n" +
                        "• ${confirmSummary.appOverrideCount} app overrides & ${confirmSummary.customIconCount} custom icons\n" +
                        "• ${confirmSummary.focusSessionCount} focus sessions & ${confirmSummary.quickTaskCount} quick tasks"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val uriToRestore = confirmUri
                        pendingRestoreUri = null
                        pendingRestoreSummary = null
                        scope.launch {
                            busy = true
                            errorMessage = null
                            backupRestoreManager.importBackupFromUri(uriToRestore).fold(
                                onSuccess = {
                                    statusSuccess = "Backup restored cleanly."
                                    currentSummary = runCatching { backupRestoreManager.getCurrentExportSummary() }.getOrNull()
                                },
                                onFailure = { err ->
                                    errorMessage = "Restore failed and was rolled back: ${err.message ?: "Unknown error"}"
                                }
                            )
                            busy = false
                        }
                    }
                ) {
                    Text("Replace & Restore", color = colors.accentPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUri = null
                        pendingRestoreSummary = null
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}
