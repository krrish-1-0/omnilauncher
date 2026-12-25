package com.omnilauncher.app.core.layout

import com.omnilauncher.app.data.prefs.LauncherSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeGridPolicyTest {

    @Test
    fun clampsPageCountWithinPolicyBounds() {
        assertEquals(HomeGridPolicy.MIN_PAGES, HomeGridPolicy.pageCount(0))
        assertEquals(HomeGridPolicy.MIN_PAGES, HomeGridPolicy.pageCount(-3))
        assertEquals(3, HomeGridPolicy.pageCount(3))
        assertEquals(HomeGridPolicy.MAX_PAGES, HomeGridPolicy.pageCount(12))
    }

    @Test
    fun pagerMappingHandlesFocusPageEnabledAndDisabled() {
        val withFocus = HomeGridPolicy.pagerMapping(
            LauncherSettings(homePageCount = 3, showFocusPage = true)
        )
        assertEquals(4, withFocus.totalPagerPages)
        assertEquals(1, withFocus.firstHomePagerIndex)
        assertTrue(withFocus.isFocusPage(0))
        assertFalse(withFocus.isHomePage(0))
        assertTrue(withFocus.isHomePage(1))
        assertEquals(0, withFocus.homePageForPager(1))
        assertEquals(2, withFocus.homePageForPager(3))
        assertEquals(2, withFocus.pagerForHomePage(1))

        val withoutFocus = HomeGridPolicy.pagerMapping(
            LauncherSettings(homePageCount = 3, showFocusPage = false)
        )
        assertEquals(3, withoutFocus.totalPagerPages)
        assertEquals(0, withoutFocus.firstHomePagerIndex)
        assertFalse(withoutFocus.isFocusPage(0))
        assertTrue(withoutFocus.isHomePage(0))
        assertEquals(0, withoutFocus.homePageForPager(0))
        assertEquals(1, withoutFocus.pagerForHomePage(1))
    }

    @Test
    fun compactAndExpandedBoundsApplyConsistently() {
        assertEquals(HomeGridPolicy.MAX_COLUMNS_COMPACT, HomeGridPolicy.clampColumns(7, isCompact = true))
        assertEquals(HomeGridPolicy.MAX_COLUMNS_EXPANDED, HomeGridPolicy.clampColumns(7, isCompact = false))
        assertEquals(HomeGridPolicy.MAX_DOCK_COMPACT, HomeGridPolicy.clampDockSlots(7, isCompact = true))
        assertEquals(HomeGridPolicy.MAX_DOCK_EXPANDED, HomeGridPolicy.clampDockSlots(7, isCompact = false))
        assertEquals(HomeGridPolicy.MAX_ROWS_COMPACT, HomeGridPolicy.clampRows(10, isCompact = true))
        assertEquals(HomeGridPolicy.MAX_ROWS_EXPANDED, HomeGridPolicy.clampRows(10, isCompact = false))
    }

    @Test
    fun effectiveGridFitsHeightAndMaintainsMinimumTileSize() {
        val tight = HomeGridPolicy.effectiveGrid(
            settings = LauncherSettings(gridColumns = 5, gridRows = 8),
            isCompact = true,
            availableHeightDp = 320f
        )
        assertEquals(5, tight.cols)
        assertTrue(tight.rows in HomeGridPolicy.MIN_ROWS..HomeGridPolicy.MAX_ROWS_COMPACT)
        assertTrue(tight.cellHeightDp >= HomeGridPolicy.MIN_TILE_DP)
        assertEquals(tight.cols * tight.rows, tight.capacity)
    }
}
