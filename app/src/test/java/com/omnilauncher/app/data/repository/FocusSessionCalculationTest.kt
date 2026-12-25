package com.omnilauncher.app.data.repository

import com.omnilauncher.app.data.local.entity.FocusSessionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class FocusSessionCalculationTest {

    @Test
    fun computesZeroMinutesWhenNoCompletedSessionsExist() {
        assertEquals(0, FocusRepository.computeTotalFocusMinutes(emptyList()))
    }

    @Test
    fun ignoresCancelledAndRunningSessionsInCompletedDailyTotal() {
        val sessions = listOf(
            FocusSessionEntity(
                sessionId = "s1",
                startedAtMs = 1_000L,
                plannedDurationMs = 25 * 60_000L,
                elapsedMs = 25 * 60_000L,
                status = FocusSessionEntity.STATUS_COMPLETED,
                dayKey = "2026-12-24"
            ),
            FocusSessionEntity(
                sessionId = "s2",
                startedAtMs = 2_000L,
                plannedDurationMs = 25 * 60_000L,
                elapsedMs = 10 * 60_000L,
                status = FocusSessionEntity.STATUS_CANCELLED,
                dayKey = "2026-12-24"
            ),
            FocusSessionEntity(
                sessionId = "s3",
                startedAtMs = 3_000L,
                plannedDurationMs = 15 * 60_000L,
                elapsedMs = 15 * 60_000L,
                status = FocusSessionEntity.STATUS_COMPLETED,
                dayKey = "2026-12-24"
            )
        )
        assertEquals(40, FocusRepository.computeTotalFocusMinutes(sessions))
    }

    @Test
    fun computesRemainingSecondsFromPersistedTimestamps() {
        val start = 1_000_000L
        val running = FocusSessionEntity(
            sessionId = "s_run",
            startedAtMs = start,
            plannedDurationMs = 10 * 60_000L,
            elapsedMs = 0L,
            status = FocusSessionEntity.STATUS_RUNNING,
            dayKey = "2026-12-24"
        )
        // 3 minutes elapsed -> 7 minutes (420s) left
        assertEquals(420, FocusRepository.computeRemainingSeconds(running, nowMs = start + 180_000L))
        // Past planned end -> clamped to 0s
        assertEquals(0, FocusRepository.computeRemainingSeconds(running, nowMs = start + 900_000L))
    }

    @Test
    fun pausedSessionFreezesRemainingTimeRegardlessOfWallClockAdvance() {
        val paused = FocusSessionEntity(
            sessionId = "s_pause",
            startedAtMs = 1_000_000L,
            plannedDurationMs = 25 * 60_000L,
            elapsedMs = 5 * 60_000L,
            pausedAtMs = 1_300_000L,
            status = FocusSessionEntity.STATUS_PAUSED,
            dayKey = "2026-12-24"
        )
        // Even 2 hours later, remaining time stays 20 minutes (1200s)
        assertEquals(1200, FocusRepository.computeRemainingSeconds(paused, nowMs = 9_999_999L))
    }
}
