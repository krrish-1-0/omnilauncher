package com.omnilauncher.app.core.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.omnilauncher.app.themeengine.LocalOmniTheme
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WidgetManagerHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val appWidgetManager: AppWidgetManager? = runCatching { AppWidgetManager.getInstance(context) }.getOrNull()
    val appWidgetHost: LauncherAppWidgetHost = LauncherAppWidgetHost(context)

    fun startListening() = appWidgetHost.startListeningSafely()
    fun stopListening() = appWidgetHost.stopListeningSafely()
    fun allocateAppWidgetId(): Int = runCatching { appWidgetHost.allocateAppWidgetId() }.getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)
    fun deleteAppWidgetId(appWidgetId: Int) = appWidgetHost.deleteWidgetIdSafely(appWidgetId)

    fun getWidgetInfo(appWidgetId: Int): AppWidgetProviderInfo? {
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return null
        return runCatching { appWidgetManager?.getAppWidgetInfo(appWidgetId) }.getOrNull()
    }

    fun bindWidgetIfAllowed(appWidgetId: Int, provider: ComponentName): Boolean =
        runCatching { appWidgetManager?.bindAppWidgetIdIfAllowed(appWidgetId, provider) == true }.getOrDefault(false)

    fun createBindIntent(appWidgetId: Int, provider: ComponentName): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        }

    fun createWidgetPickerIntent(appWidgetId: Int): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_PICK).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putParcelableArrayListExtra(AppWidgetManager.EXTRA_CUSTOM_INFO, ArrayList<AppWidgetProviderInfo>())
            putParcelableArrayListExtra(AppWidgetManager.EXTRA_CUSTOM_EXTRAS, ArrayList<Bundle>())
        }

    fun updateWidgetSize(hostView: LauncherAppWidgetHostView, widthDp: Int, heightDp: Int) {
        val safeW = widthDp.coerceAtLeast(1)
        val safeH = heightDp.coerceAtLeast(1)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(Bundle(), listOf(SizeF(safeW.toFloat(), safeH.toFloat())))
            } else {
                @Suppress("DEPRECATION")
                hostView.updateAppWidgetSize(null, safeW, safeH, safeW, safeH)
            }
        }
    }

    fun createHostView(appWidgetId: Int, activityContext: Context = context): LauncherAppWidgetHostView? {
        val info = getWidgetInfo(appWidgetId) ?: return null
        return runCatching {
            val view = appWidgetHost.createView(activityContext, appWidgetId, info) as? LauncherAppWidgetHostView
                ?: return@runCatching null
            view.setAppWidget(appWidgetId, info)
            view
        }.getOrNull()
    }
}

@Composable
fun WidgetHostViewContainer(
    appWidgetId: Int,
    widgetManagerHelper: WidgetManagerHelper,
    modifier: Modifier = Modifier,
    minWidthDp: Int = 280,
    minHeightDp: Int = 140,
    onLongPress: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val theme = LocalOmniTheme.current
    val info = remember(appWidgetId) { widgetManagerHelper.getWidgetInfo(appWidgetId) }

    if (info == null) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(20.dp))
                .background(theme.surfaceGlassColor)
                .border(1.dp, theme.borderGlowColor, RoundedCornerShape(20.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("Widget unavailable", color = theme.textSecondaryColor, fontSize = 13.sp)
        }
        return
    }

    BoxWithConstraints(modifier = modifier) {
        val widthDp = if (maxWidth.isSpecified && maxWidth != Dp.Infinity && maxWidth.value >= 1f) {
            maxWidth.value.toInt()
        } else {
            minWidthDp
        }
        val heightDp = if (maxHeight.isSpecified && maxHeight != Dp.Infinity && maxHeight.value >= 1f) {
            maxHeight.value.toInt()
        } else {
            minHeightDp
        }

        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                (widgetManagerHelper.createHostView(appWidgetId, context) ?: LauncherAppWidgetHostView(context)).apply {
                    onWidgetLongPress = onLongPress
                    widgetManagerHelper.updateWidgetSize(this, widthDp, heightDp)
                }
            },
            update = { hostView ->
                hostView.onWidgetLongPress = onLongPress
                widgetManagerHelper.updateWidgetSize(hostView, widthDp, heightDp)
            }
        )
    }
}

@Composable
fun WidgetStackPager(
    appWidgetIds: List<Int>,
    widgetManagerHelper: WidgetManagerHelper,
    modifier: Modifier = Modifier,
    stackHeight: Dp = 200.dp,
    onAddWidget: () -> Unit,
    onWidgetLongPress: (Int) -> Unit = {}
) {
    val theme = LocalOmniTheme.current
    if (appWidgetIds.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(stackHeight)
                .clip(RoundedCornerShape(24.dp))
                .background(theme.surfaceGlassColor)
                .border(1.dp, theme.borderGlowColor.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .clickable(onClick = onAddWidget)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(theme.primaryAccentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Widgets, contentDescription = "Add Widget", tint = theme.primaryAccentColor)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Widget Stack",
                    color = theme.textPrimaryColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tap to add native Android widgets and swipe horizontally.",
                    color = theme.textSecondaryColor,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        val pagerState = rememberPagerState(pageCount = { appWidgetIds.size })
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HorizontalPager(
                state = pagerState,
                pageSpacing = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stackHeight)
            ) { page ->
                val widgetId = appWidgetIds[page]
                WidgetHostViewContainer(
                    appWidgetId = widgetId,
                    widgetManagerHelper = widgetManagerHelper,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp))
                        .background(theme.surfaceGlassColor)
                        .border(1.dp, theme.borderGlowColor.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                        .padding(8.dp),
                    onLongPress = { onWidgetLongPress(widgetId) }
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(appWidgetIds.size) { index ->
                        val active = pagerState.currentPage == index
                        val dotWidth by animateDpAsState(
                            targetValue = if (active) 20.dp else 6.dp,
                            animationSpec = tween(durationMillis = 180),
                            label = "widgetDotWidth"
                        )
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (active) theme.primaryAccentColor
                                    else theme.textSecondaryColor.copy(alpha = 0.35f)
                                )
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(theme.primaryAccentColor.copy(alpha = 0.16f))
                        .border(0.75.dp, theme.primaryAccentColor.copy(alpha = 0.38f), CircleShape)
                        .clickable(onClick = onAddWidget)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add Widget",
                        tint = theme.primaryAccentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Add Widget",
                        color = theme.primaryAccentColor,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
