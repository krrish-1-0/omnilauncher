package com.omnilauncher.app.core.ai

import com.omnilauncher.app.data.model.AppInfo
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.exp
import kotlin.math.ln

data class AiAppPrediction(
    val app: AppInfo,
    val score: Float,
    val reason: String
)

@Serializable
private data class HabitAppStats(
    val timeBuckets: FloatArray = FloatArray(4), // 0=Morning, 1=Afternoon, 2=Evening, 3=Night
    var decayedFreq: Float = 0f,
    var lastLaunchMs: Long = 0L
)

@Serializable
private data class HabitModelState(
    val stats: MutableMap<String, HabitAppStats> = mutableMapOf(),
    val transitions: MutableMap<String, MutableMap<String, Float>> = mutableMapOf(),
    var lastLaunchedKey: String? = null,
    var lastLaunchTimeMs: Long = 0L
)

/**
 * Offline Small-Parameter AI Engine #2: Contextual Habit & Next-App Predictor.
 * Combines:
 *  - Time-of-Day bucket weights (Morning/Afternoon/Evening/Night)
 *  - Exponential recency-frequency decay (72h half-life)
 *  - First-order Markov app-to-app transition weights (30-min session window)
 * 100% offline, <1ms inference, persisted locally via DataStore JSON.
 */
@Singleton
class OfflineHabitPredictorAI @Inject constructor(
    private val json: Json
) {
    private var state = HabitModelState()

    @Synchronized
    fun importJson(raw: String) {
        if (raw.isBlank()) return
        runCatching {
            val loaded = json.decodeFromString<HabitModelState>(raw)
            val sanitized = loaded.stats.mapValues { (_, st) ->
                if (st.timeBuckets.size == 4) st else st.copy(timeBuckets = st.timeBuckets.copyOf(4))
            }.toMutableMap()
            state = loaded.copy(stats = sanitized)
        }
    }

    @Synchronized
    fun exportJson(): String = runCatching { json.encodeToString(state) }.getOrDefault("")

    @Synchronized
    fun recordLaunch(appKey: String, nowMillis: Long = System.currentTimeMillis()) {
        val bucket = timeBucket(nowMillis)
        val entry = state.stats.getOrPut(appKey) { HabitAppStats() }
        val dtHours = if (entry.lastLaunchMs > 0L) ((nowMillis - entry.lastLaunchMs).coerceAtLeast(0L) / 3_600_000.0) else 0.0
        val decay = exp((-ln(2.0) / HALF_LIFE_HOURS) * dtHours).toFloat()
        entry.decayedFreq = entry.decayedFreq * decay + 1.0f
        entry.timeBuckets[bucket] = entry.timeBuckets[bucket] * 0.92f + 1.0f
        entry.lastLaunchMs = nowMillis

        // First-order Markov transition if launched within 30 minutes of previous app
        val prevKey = state.lastLaunchedKey
        if (prevKey != null && prevKey != appKey && (nowMillis - state.lastLaunchTimeMs) in 0L..(30 * 60_000L)) {
            val row = state.transitions.getOrPut(prevKey) { mutableMapOf() }
            row[appKey] = (row[appKey] ?: 0f) + 1.0f
            if (row.size > 12) {
                val minKey = row.minByOrNull { it.value }?.key
                if (minKey != null) row.remove(minKey)
            }
        }
        state.lastLaunchedKey = appKey
        state.lastLaunchTimeMs = nowMillis
    }

    @Synchronized
    fun predictTopApps(
        allApps: List<AppInfo>,
        limit: Int = 5,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AiAppPrediction> {
        if (allApps.isEmpty() || limit <= 0) return emptyList()
        val bucket = timeBucket(nowMillis)
        val prevKey = if ((nowMillis - state.lastLaunchTimeMs) <= 30 * 60_000L) state.lastLaunchedKey else null
        val markovRow = prevKey?.let { state.transitions[it] }
        val markovTotal = markovRow?.values?.sum()?.coerceAtLeast(1f) ?: 1f

        val maxFreq = state.stats.values.maxOfOrNull { st ->
            val dtH = ((nowMillis - st.lastLaunchMs).coerceAtLeast(0L) / 3_600_000.0)
            st.decayedFreq * exp((-ln(2.0) / HALF_LIFE_HOURS) * dtH).toFloat()
        }?.coerceAtLeast(1f) ?: 1f
        val maxBucket = state.stats.values.maxOfOrNull { it.timeBuckets[bucket] }?.coerceAtLeast(1f) ?: 1f

        val scored = allApps.map { app ->
            val st = state.stats[app.appKey]
            val timeScore = if (st != null) (st.timeBuckets[bucket] / maxBucket) else 0f
            val freqScore = if (st != null) {
                val dtHours = ((nowMillis - st.lastLaunchMs).coerceAtLeast(0L) / 3_600_000.0)
                val decayed = st.decayedFreq * exp((-ln(2.0) / HALF_LIFE_HOURS) * dtHours).toFloat()
                (decayed / maxFreq).coerceIn(0f, 1f)
            } else 0f
            val markovScore = ((markovRow?.get(app.appKey) ?: 0f) / markovTotal).coerceIn(0f, 1f)

            val total = 0.35f * timeScore + 0.35f * freqScore + 0.30f * markovScore
            val reason = when {
                markovScore > 0.25f -> "Next in flow"
                timeScore > 0.35f -> bucketLabel(bucket)
                freqScore > 0.25f -> "Frequent"
                else -> "Quick Access"
            }
            AiAppPrediction(app, total, reason)
        }

        val learned = scored.filter { it.score > 0.01f }.sortedByDescending { it.score }.take(limit)
        if (learned.size >= limit) return learned
        val usedKeys = learned.map { it.app.appKey }.toSet()
        val fallback = allApps.filter { it.appKey !in usedKeys }.take(limit - learned.size)
            .map { AiAppPrediction(it, 0.01f, "Ready Now") }
        return learned + fallback
    }

    private fun timeBucket(millis: Long): Int {
        val h = Calendar.getInstance().apply { timeInMillis = millis }.get(Calendar.HOUR_OF_DAY)
        return when (h) {
            in 5..11 -> 0
            in 12..16 -> 1
            in 17..21 -> 2
            else -> 3
        }
    }

    private fun bucketLabel(b: Int): String = when (b) {
        0 -> "Morning pick"
        1 -> "Afternoon pick"
        2 -> "Evening pick"
        else -> "Night pick"
    }

    companion object {
        private const val HALF_LIFE_HOURS = 72.0
    }
}
