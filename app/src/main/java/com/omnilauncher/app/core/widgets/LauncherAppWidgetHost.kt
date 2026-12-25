package com.omnilauncher.app.core.widgets

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import kotlin.math.abs

class LauncherAppWidgetHost(
    context: Context,
    hostId: Int = APPWIDGET_HOST_ID
) : AppWidgetHost(context.applicationContext, hostId) {

    var isListening: Boolean = false
        private set

    override fun onCreateView(context: Context, appWidgetId: Int, appWidget: AppWidgetProviderInfo?): AppWidgetHostView {
        return LauncherAppWidgetHostView(context)
    }

    fun startListeningSafely() {
        if (isListening) return
        runCatching { startListening(); isListening = true }
    }

    fun stopListeningSafely() {
        if (!isListening) return
        runCatching { stopListening() }
        isListening = false
    }

    fun deleteWidgetIdSafely(appWidgetId: Int) {
        if (appWidgetId == INVALID_APPWIDGET_ID) return
        runCatching { deleteAppWidgetId(appWidgetId) }
    }

    companion object {
        const val APPWIDGET_HOST_ID = 1024
        const val INVALID_APPWIDGET_ID = -1
    }
}

class LauncherAppWidgetHostView(context: Context) : AppWidgetHostView(context) {
    var onWidgetLongPress: (() -> Unit)? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val longPressTimeout = ViewConfiguration.getLongPressTimeout().toLong()
    private var downX = 0f
    private var downY = 0f
    private var performed = false
    private var tracking = false

    private val longPressRunnable = Runnable {
        if (tracking && !performed && windowAttachCount > 0) {
            performed = true
            performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
            onWidgetLongPress?.invoke()
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (onWidgetLongPress == null) return super.onInterceptTouchEvent(ev)
        if (performed) { performed = false; return true }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x; downY = ev.y; performed = false; tracking = true
                postDelayed(longPressRunnable, longPressTimeout)
            }
            MotionEvent.ACTION_MOVE -> {
                if (abs(ev.x - downX) > touchSlop || abs(ev.y - downY) > touchSlop) cancelCheck()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> cancelCheck()
        }
        return false
    }

    private fun cancelCheck() {
        tracking = false
        removeCallbacks(longPressRunnable)
    }
}
