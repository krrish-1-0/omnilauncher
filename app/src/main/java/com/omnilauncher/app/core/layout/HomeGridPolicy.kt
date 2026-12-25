package com.omnilauncher.app.core.layout

import androidx.compose.runtime.Immutable
import com.omnilauncher.app.data.prefs.LauncherSettings

/**
 * Single authoritative source of truth for Home grid dimensions, page count, dock capacity,
 * and pager-to-home-page index mapping across MainActivity, HomeViewModel, HomeScreen,
 * HomeGridCanvas, HomeLongPressMenuSheet, and Settings.
 */
@Immutable
data class EffectiveGrid(
    val cols: Int,
    val rows: Int,
    val requestedCols: Int,
    val requestedRows: Int,
    val cellHeightDp: Float
) {
    val capacity: Int get() = cols * rows
    val isHeightLimited: Boolean get() = rows < requestedRows
    val isWidthLimited: Boolean get() = cols < requestedCols
}

@Immutable
data class HomePagerMapping(
    val showFocusPage: Boolean,
    val homePageCount: Int
) {
    val focusOffset: Int get() = if (showFocusPage) 1 else 0
    val totalPagerPages: Int get() = focusOffset + homePageCount
    val firstHomePagerIndex: Int get() = focusOffset
    val focusPagerIndex: Int? get() = if (showFocusPage) 0 else null

    fun isFocusPage(pagerIndex: Int): Boolean = showFocusPage && pagerIndex == 0

    fun isHomePage(pagerIndex: Int): Boolean =
        pagerIndex in focusOffset until totalPagerPages

    fun homePageForPager(pagerIndex: Int): Int =
        (pagerIndex - focusOffset).coerceIn(0, (homePageCount - 1).coerceAtLeast(0))

    fun pagerForHomePage(homePageIndex: Int): Int =
        (homePageIndex.coerceIn(0, (homePageCount - 1).coerceAtLeast(0)) + focusOffset)
            .coerceIn(0, (totalPagerPages - 1).coerceAtLeast(0))
}

object HomeGridPolicy {
    const val MIN_PAGES = 1
    const val MAX_PAGES = 6

    const val MIN_COLUMNS = 4
    const val MAX_COLUMNS_COMPACT = 6
    const val MAX_COLUMNS_EXPANDED = 7

    const val MIN_ROWS = 4
    const val MAX_ROWS_COMPACT = 7
    const val MAX_ROWS_EXPANDED = 10

    const val MIN_DOCK = 3
    const val MAX_DOCK_COMPACT = 5
    const val MAX_DOCK_EXPANDED = 7

    const val MIN_TILE_DP = 48f
    const val PREFERRED_TILE_DP = 64f
    const val ROW_GAP_DP = 8f

    fun pageCount(count: Int): Int = count.coerceIn(MIN_PAGES, MAX_PAGES)

    fun pageCount(settings: LauncherSettings): Int = pageCount(settings.homePageCount)

    fun maxColumns(isCompact: Boolean): Int =
        if (isCompact) MAX_COLUMNS_COMPACT else MAX_COLUMNS_EXPANDED

    fun maxRows(isCompact: Boolean): Int =
        if (isCompact) MAX_ROWS_COMPACT else MAX_ROWS_EXPANDED

    fun maxDockSlots(isCompact: Boolean): Int =
        if (isCompact) MAX_DOCK_COMPACT else MAX_DOCK_EXPANDED

    fun clampColumns(columns: Int, isCompact: Boolean = false): Int =
        columns.coerceIn(MIN_COLUMNS, maxColumns(isCompact))

    fun clampRows(rows: Int, isCompact: Boolean = false): Int =
        rows.coerceIn(MIN_ROWS, maxRows(isCompact))

    fun clampDockSlots(dockCount: Int, isCompact: Boolean = false): Int =
        dockCount.coerceIn(MIN_DOCK, maxDockSlots(isCompact))

    fun pagerMapping(settings: LauncherSettings): HomePagerMapping = HomePagerMapping(
        showFocusPage = settings.showFocusPage,
        homePageCount = pageCount(settings)
    )

    fun effectiveGrid(
        settings: LauncherSettings,
        isCompact: Boolean,
        availableHeightDp: Float
    ): EffectiveGrid {
        val requestedCols = settings.gridColumns.coerceIn(MIN_COLUMNS, MAX_COLUMNS_EXPANDED)
        val requestedRows = settings.gridRows.coerceIn(MIN_ROWS, MAX_ROWS_EXPANDED)
        val cols = requestedCols.coerceIn(MIN_COLUMNS, maxColumns(isCompact))
        val cappedRows = requestedRows.coerceIn(MIN_ROWS, maxRows(isCompact))

        val safeHeight = availableHeightDp.coerceAtLeast(MIN_TILE_DP)
        val maxFitRows = ((safeHeight + ROW_GAP_DP) / (MIN_TILE_DP + ROW_GAP_DP))
            .toInt()
            .coerceAtLeast(1)
        val rows = minOf(cappedRows, maxFitRows)
        val totalGaps = (rows - 1).coerceAtLeast(0) * ROW_GAP_DP
        val cellHeight = ((safeHeight - totalGaps) / rows).coerceAtLeast(MIN_TILE_DP)

        return EffectiveGrid(
            cols = cols,
            rows = rows,
            requestedCols = requestedCols,
            requestedRows = requestedRows,
            cellHeightDp = cellHeight
        )
    }
}
