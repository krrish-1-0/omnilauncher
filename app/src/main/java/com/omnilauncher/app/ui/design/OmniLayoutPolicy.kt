package com.omnilauncher.app.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.omnilauncher.app.core.layout.HomeGridPolicy

enum class OmniWindowClass {
    COMPACT,  // < 600dp
    MEDIUM,   // 600..839dp
    EXPANDED  // >= 840dp
}

/**
 * Responsive layout policy for phone, tablet, foldable, and landscape form factors.
 */
@Immutable
data class OmniLayoutPolicy(
    val windowClass: OmniWindowClass,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val isLandscape: Boolean,
    val horizontalMargin: Dp,
    val contentMaxWidth: Dp,
    val maxGridColumns: Int,
    val maxGridRows: Int,
    val maxDockIcons: Int,
    val themeGridColumns: Int,
    val controlTileColumns: Int,
    val useTwoPaneSettings: Boolean
) {
    val isCompact: Boolean get() = windowClass == OmniWindowClass.COMPACT
    val isMedium: Boolean get() = windowClass == OmniWindowClass.MEDIUM
    val isExpanded: Boolean get() = windowClass == OmniWindowClass.EXPANDED

    companion object {
        fun fromDimensions(widthDp: Int, heightDp: Int): OmniLayoutPolicy {
            val windowClass = when {
                widthDp >= 840 -> OmniWindowClass.EXPANDED
                widthDp >= 600 -> OmniWindowClass.MEDIUM
                else -> OmniWindowClass.COMPACT
            }
            val isCompact = windowClass == OmniWindowClass.COMPACT
            return OmniLayoutPolicy(
                windowClass = windowClass,
                screenWidthDp = widthDp,
                screenHeightDp = heightDp,
                isLandscape = widthDp > heightDp,
                horizontalMargin = when (windowClass) {
                    OmniWindowClass.COMPACT -> 16.dp
                    OmniWindowClass.MEDIUM -> 24.dp
                    OmniWindowClass.EXPANDED -> 32.dp
                },
                contentMaxWidth = when (windowClass) {
                    OmniWindowClass.COMPACT -> Dp.Unspecified
                    OmniWindowClass.MEDIUM -> 640.dp
                    OmniWindowClass.EXPANDED -> 760.dp
                },
                maxGridColumns = HomeGridPolicy.maxColumns(isCompact),
                maxGridRows = HomeGridPolicy.maxRows(isCompact),
                maxDockIcons = HomeGridPolicy.maxDockSlots(isCompact),
                themeGridColumns = when (windowClass) {
                    OmniWindowClass.COMPACT -> 2
                    OmniWindowClass.MEDIUM -> 3
                    OmniWindowClass.EXPANDED -> 4
                },
                controlTileColumns = if (isCompact) 2 else 3,
                useTwoPaneSettings = windowClass == OmniWindowClass.EXPANDED
            )
        }

        fun compact(): OmniLayoutPolicy = fromDimensions(412, 915)
    }
}

val LocalOmniLayoutPolicy = staticCompositionLocalOf { OmniLayoutPolicy.compact() }

@Composable
fun rememberOmniLayoutPolicy(): OmniLayoutPolicy {
    val config = LocalConfiguration.current
    return remember(config.screenWidthDp, config.screenHeightDp) {
        OmniLayoutPolicy.fromDimensions(config.screenWidthDp, config.screenHeightDp)
    }
}
