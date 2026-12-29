package com.omnilauncher.app.ui.drawer

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.omnilauncher.app.core.launcher.IconCache
import com.omnilauncher.app.data.model.AppCategory
import com.omnilauncher.app.data.model.AppInfo
import com.omnilauncher.app.data.prefs.LauncherSettings
import com.omnilauncher.app.ui.design.OmniMotion
import com.omnilauncher.app.ui.home.AppIconTile
import kotlinx.coroutines.launch

/**
 * Reference-matched No-Scroll Category App Drawer:
 * - Top horizontal category pill strip (Work, Social, Media, Games, Utilities, Finance)
 *   with warm ivory active pill and crisp white inactive labels.
 * - Zero vertical scrolling: 4x5 (20 apps per page) horizontal pager over frosted wallpaper.
 * - Bottom centered pill/dot page indicators.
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
    val scope = rememberCoroutineScope()

    val orderedCategories = remember(categorizedApps) {
        val preferredOrder = listOf(
            AppCategory.WORK,
            AppCategory.SOCIAL,
            AppCategory.MEDIA,
            AppCategory.GAMES,
            AppCategory.UTILITIES,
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
        activeApps.chunked(20).ifEmpty { listOf(emptyList()) }
    }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { pages.size }
    )

    LaunchedEffect(selectedCategory) {
        if (pagerState.currentPage != 0) {
            pagerState.scrollToPage(0)
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Category Pill Strip (Work, Social, Media, Games, Utilities)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(orderedCategories, key = { it.name }) { category ->
                val selected = category == selectedCategory
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) Color(0xFFEAE5DC) else Color.Transparent)
                        .clickable { selectedCategory = category }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = category.displayName,
                        color = if (selected) Color(0xFF1E2427) else Color.White.copy(alpha = 0.88f),
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }

        // Zero-Scroll 4x5 Horizontal Pager Grid
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { pageIdx ->
            val pageApps = pages.getOrElse(pageIdx) { emptyList() }
            if (pageApps.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No apps in ${selectedCategory.displayName}",
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp
                    )
                }
            } else {
                val rows = remember(pageApps) { pageApps.chunked(4) }
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top)
                ) {
                    rows.forEach { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (col in 0 until 4) {
                                val app = rowApps.getOrNull(col)
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    if (app != null) {
                                        AppIconTile(
                                            app = app,
                                            settings = settings,
                                            iconCache = iconCache,
                                            onTap = { onLaunchApp(app) },
                                            onLongPress = { onLongPressApp(app) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Centered Pill/Dot Page Indicators
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val dotCount = pages.size.coerceAtLeast(1)
            for (i in 0 until dotCount) {
                val active = i == pagerState.currentPage
                val width by animateDpAsState(
                    targetValue = if (active) 22.dp else 6.dp,
                    animationSpec = OmniMotion.fluidSpring(),
                    label = "drawerPageDot"
                )
                Box(
                    modifier = Modifier
                        .height(6.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(
                            if (active) Color(0xFFEAE5DC) else Color.White.copy(alpha = 0.36f)
                        )
                        .clickable {
                            scope.launch { pagerState.animateScrollToPage(i) }
                        }
                )
            }
        }
    }
}
