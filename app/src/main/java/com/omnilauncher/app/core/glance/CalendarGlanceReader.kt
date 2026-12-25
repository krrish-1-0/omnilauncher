package com.omnilauncher.app.core.glance

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Immutable
data class NextCalendarEvent(
    val title: String,
    val timeLabel: String
)

@Singleton
class CalendarGlanceReader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun hasCalendarPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED

    suspend fun getNextEvent(): NextCalendarEvent? = withContext(Dispatchers.IO) {
        if (!hasCalendarPermission()) return@withContext null

        val now = System.currentTimeMillis()
        val windowEnd = now + 24L * 60L * 60L * 1000L

        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().apply {
            ContentUris.appendId(this, now)
            ContentUris.appendId(this, windowEnd)
        }.build()

        val projection = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY
        )

        runCatching {
            context.contentResolver.query(
                uri,
                projection,
                "${CalendarContract.Instances.END} > ?",
                arrayOf(now.toString()),
                "${CalendarContract.Instances.BEGIN} ASC"
            )?.use { cursor ->
                val titleIdx = cursor.getColumnIndex(CalendarContract.Instances.TITLE)
                val beginIdx = cursor.getColumnIndex(CalendarContract.Instances.BEGIN)
                val allDayIdx = cursor.getColumnIndex(CalendarContract.Instances.ALL_DAY)

                while (cursor.moveToNext()) {
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx)?.trim().orEmpty() else ""
                    if (title.isBlank()) continue
                    val beginMs = if (beginIdx >= 0) cursor.getLong(beginIdx) else continue
                    val allDay = if (allDayIdx >= 0) cursor.getInt(allDayIdx) == 1 else false
                    return@use NextCalendarEvent(
                        title = title,
                        timeLabel = formatTimeLabel(beginMs, now, allDay)
                    )
                }
                null
            }
        }.getOrNull()
    }

    private fun formatTimeLabel(beginMs: Long, nowMs: Long, allDay: Boolean): String {
        if (allDay) return "All day"
        if (beginMs <= nowMs) return "Now"
        val diffMin = ((beginMs - nowMs) / 60_000L).toInt()
        if (diffMin < 60) return "in ${diffMin.coerceAtLeast(1)}m"

        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val eventCal = Calendar.getInstance().apply { timeInMillis = beginMs }
        val sameDay = nowCal.get(Calendar.YEAR) == eventCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == eventCal.get(Calendar.DAY_OF_YEAR)

        val timeFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val formatted = timeFormat.format(Date(beginMs))
        return if (sameDay) formatted else "Tmrw $formatted"
    }
}
