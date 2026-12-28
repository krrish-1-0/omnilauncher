package com.omnilauncher.app.ui.drawer

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppCategory
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.LocalOmniTokens
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.home.AppIconTile
import kotlinx.coroutines.launch

/**
 * 03 — NO-SCROLL DRAWER ("Instant category tabs & page dots")
 *
 * - Zero vertical scrolling: displays a fixed 4x3 (12 apps per page) horizontal pager
 *   for the currently selected category.
 * - Centered page indicator dots below the grid.
 * - Bottom-docked instant category tab bar (Work, Social, Media, Utilities, Games, Finance)
 *   with Primary/On-Primary active pill highlight for one-hand thumb reach.
 */
@Composable
fun NoScrollCategoryDrawerView(
    categorizedApps: Map<AppCategory, List<AppInfo>>,
    settings: LauncherSettings,
    iconCache: IconCache,
    onLaunchApp: (AppInfo) -> Unit,
    onLongPressApp: (AppInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    val scope = rememberCoroutineScope()

    val orderedCategories = remember(categorizedApps) {
        val preferredOrder = listOf(
            AppCategory.WORK,
            AppCategory.SOCIAL,
            AppCategory.MEDIA,
            AppCategory.UTILITIES,
            AppCategory.GAMES,
            AppCategory.FINANCE
        )
        preferredOrder.filter { !categorizedApps[it].isNullOrEmpty() }
            .ifEmpty { AppCategory.entries.toList() }
    }

    var selectedCategory by remember(orderedCategories) {
        mutableStateOf(orderedCategories.firstOrNull() ?: AppCategory.WORK)
    }
    if (selectedCategory !in orderedCategories && orderedCategories.isNotEmpty()) {
        selectedCategory = orderedCategories.first()
    }

    val activeApps = remember(categorizedApps, selectedCategory) {
        categorizedApps[selectedCategory].orEmpty()
    }
    val pages = remember(activeApps) {
        activeApps.chunked(12).ifEmpty { listOf(emptyList()) }
    }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size }
    )

    // Reset to page 0 whenever switching category tabs
    LaunchedEffect(selectedCategory) {
        if (pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Active category title
        Text(
            text = selectedCategory.displayName,
            style = tokens.typography.titleMedium.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            ),
            color = tokens.colors.textPrimary,
            modifier = Modifier.padding(top = 2.dp, bottom = 10.dp)
        )

        // Zero-Scroll 4x3 Horizontal Pager Grid
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { pageIdx ->
            val pageItems = pages.getOrElse(pageIdx) { emptyList() }
            if (pageItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No apps in ${selectedCategory.displayName}",
                        style = tokens.typography.bodyMedium,
                        color = tokens.colors.textSecondary
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top)
                ) {
                    val rows = pageItems.chunked(4)
                    rows.forEach { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowApps.forEach { app ->
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    AppIconTile(
                                        app = app,
                                        settings = settings,
                                        iconCache = iconCache,
                                        baseIconSize = 52.dp,
                                        showLabel = true,
                                        onTap = onLaunchApp,
                                        onLongPress = onLongPressApp
                                    )
                                }
                            }
                            repeat((4 - rowApps.size).coerceAtLeast(0)) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Centered Page Indicator Dots
        if (pages.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(pages.size) { idx ->
                    val isCurrent = pagerState.currentPage == idx
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 16.dp else 6.dp,
                        animationSpec = OmniMotion.snappySpring(),
                        label = "categoryPageDot"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) tokens.colors.accent
                                else tokens.colors.textSecondary.copy(alpha = 0.32f)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                    )
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }

        // Bottom-Docked Instant Category Tab Bar
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = tokens.colors.canvasElevated.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, tokens.colors.outlineSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (orderedCategories.size <= 5) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    orderedCategories.forEach { category ->
                        CategoryTabItem(
                            category = category,
                            selected = category == selectedCategory,
                            onClick = { selectedCategory = category },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(orderedCategories, key = { it.name }) { category ->
                        CategoryTabItem(
                            category = category,
                            selected = category == selectedCategory,
                            onClick = { selectedCategory = category },
                            modifier = Modifier.widthIn(min = 64.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryTabItem(
    category: AppCategory,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalOmniTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) tokens.colors.accent else Color.Transparent)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = categoryTabIcon(category),
            contentDescription = category.displayName,
            tint = if (selected) tokens.colors.onAccent else tokens.colors.textSecondary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = category.displayName,
            style = tokens.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) tokens.colors.onAccent else tokens.colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun categoryTabIcon(category: AppCategory): ImageVector = when (category) {
    AppCategory.WORK -> Icons.Rounded.WorkOutline
    AppCategory.SOCIAL -> Icons.Rounded.PeopleOutline
    AppCategory.MEDIA -> Icons.Rounded.PlayCircleOutline
    AppCategory.UTILITIES -> Icons.Rounded.Build
    AppCategory.GAMES -> Icons.Rounded.SportsEsports
    AppCategory.FINANCE -> Icons.Rounded.AccountBalanceWallet
}
