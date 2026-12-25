package com.omnilauncher.app.ui.wellbeing

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.omnilauncher.app.core.usage.AppUsageTracker
import com.omnilauncher.app.core.usage.DailyWellbeingSummary
import com.omnilauncher.app.ui.design.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Redesigned Digital Wellbeing screen (Spec Section 5.5).
 * - Separates Usage Access permission onboarding cleanly from the dashboard.
 * - Shows a clear "Last updated" timestamp and explains UsageStats bucket estimation.
 * - Uses accurate launcher-only wording for Focus Mode and Monochrome Icons.
 */
@Composable
fun DigitalWellbeingScreen(
    usageTracker: AppUsageTracker,
    appLabelsByPkg: Map<String, String>,
    focusModeEnabled: Boolean,
    monochromeIcons: Boolean,
    onToggleFocusMode: (Boolean) -> Unit,
    onToggleMonochrome: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val colors = LocalOmniColors.current
    val scope = rememberCoroutineScope()
    var summary by remember { mutableStateOf(DailyWellbeingSummary()) }
    var loading by remember { mutableStateOf(true) }

    fun refresh() {
        scope.launch {
            loading = true
            summary = usageTracker.loadTodayWellbeing(appLabelsByPkg)
            loading = false
        }
    }

    LaunchedEffect(appLabelsByPkg) {
        refresh()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        refresh()
    }

    OmniScaffold(
        topBar = {
            OmniTopBar(
                title = "Digital Wellbeing",
                subtitle = "On-device UsageStats summary & launcher focus aids",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = ::refresh,
                        modifier = Modifier.size(OmniSpacing.minTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh usage",
                            tint = colors.textPrimary
                        )
                    }
                }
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
            if (loading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            }

            if (!summary.hasPermission) {
                item {
                    OmniPermissionCard(
                        icon = Icons.Rounded.QueryStats,
                        title = "Usage Access Needed",
                        explanation = "Grant Usage Access in Android Settings to view today's estimated screen time and top apps. Usage statistics are read locally on your device and never uploaded.",
                        actionLabel = "Open Usage Access Settings",
                        onGrantClick = { usageTracker.openUsageAccessSettings() }
                    )
                }
            } else {
                // Today's Total Screen Time Card
                item {
                    val totalMins = (summary.totalScreenTimeMs / 60_000L).toInt()
                    val hours = totalMins / 60
                    val remMins = totalMins % 60
                    val formattedTotal = if (hours > 0) "${hours}h ${remMins}m" else "${remMins}m"
                    val updatedAt = remember(summary.lastUpdatedMs) {
                        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(summary.lastUpdatedMs))
                    }

                    OmniCard(variant = OmniCardVariant.Elevated) {
                        Text(
                            text = "Today's Estimated Screen Time",
                            color = colors.textSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = formattedTotal,
                            color = colors.textPrimary,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Last updated $updatedAt · Estimated from Android UsageStats buckets; totals may differ slightly from Android's built-in Digital Wellbeing.",
                            color = colors.textTertiary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }

                // Top Apps
                item {
                    OmniSectionHeader(title = "Most Used Today")
                }
                if (summary.topApps.isEmpty()) {
                    item {
                        OmniEmptyState(
                            icon = Icons.Rounded.HourglassEmpty,
                            title = "No usage recorded yet",
                            message = "App usage data for today will appear here as Android records foreground sessions."
                        )
                    }
                } else {
                    items(summary.topApps.take(10), key = { it.packageName }) { entry ->
                        val mins = (entry.totalTimeMs / 60_000L).toInt().coerceAtLeast(1)
                        val hrs = mins / 60
                        val rem = mins % 60
                        val durationText = if (hrs > 0) "${hrs}h ${rem}m" else "${rem}m"
                        val progress = if (summary.totalScreenTimeMs > 0L) {
                            (entry.totalTimeMs.toFloat() / summary.totalScreenTimeMs.toFloat()).coerceIn(0f, 1f)
                        } else 0f

                        OmniCard(
                            variant = OmniCardVariant.Flat,
                            contentPadding = PaddingValues(horizontal = OmniSpacing.md, vertical = OmniSpacing.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = entry.appLabel,
                                    color = colors.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = durationText,
                                    color = colors.accentPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                                color = colors.accentPrimary,
                                trackColor = colors.outline
                            )
                        }
                    }
                }
            }

            // Launcher-only visual focus aids
            item {
                OmniSectionHeader(title = "Launcher Focus Aids")
                OmniCard(variant = OmniCardVariant.Flat, contentPadding = PaddingValues(0.dp)) {
                    OmniPreferenceRow(
                        icon = Icons.Rounded.SelfImprovement,
                        title = "Focus Mode",
                        subtitle = "Dims apps marked distracting and hides their launcher unread badges. Does not block app launches or enforce OS limits.",
                        trailing = {
                            Switch(
                                checked = focusModeEnabled,
                                onCheckedChange = onToggleFocusMode
                            )
                        }
                    )
                    HorizontalDivider(color = colors.divider)
                    OmniPreferenceRow(
                        icon = Icons.Rounded.FilterBAndW,
                        title = "Monochrome App Icons",
                        subtitle = "Render launcher icons in grayscale inside OmniLauncher",
                        trailing = {
                            Switch(
                                checked = monochromeIcons,
                                onCheckedChange = onToggleMonochrome
                            )
                        }
                    )
                }
            }
        }
    }
}
