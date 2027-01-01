package com.example.pomodoro_timer.ui

import com.example.pomodoro_timer.domain.PomodoroPhase
import com.example.pomodoro_timer.domain.PomodoroTimerState
import com.example.pomodoro_timer.domain.TimerStatus
import com.example.pomodoro_timer.service.PomodoroNotificationHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `PomodoroMainUiState`, 도메인->UI 매핑, 진행률 클램핑, 시간 포맷 및
 * `PomodoroFeatureFlags` 동작을 검증하는 순수 JUnit4 단위 테스트입니다.
 */
class PomodoroMainUiStateTest {

    @After
    fun tearDown() {
        PomodoroFeatureFlags.reset()
    }

    @Test
    fun `기본 UI 상태는 25분 집중 대기 상태와 100퍼센트 진행률이다`() {
        val uiState = PomodoroMainUiState()

        assertEquals(PomodoroPhase.FOCUS, uiState.phase)
        assertEquals(TimerStatus.IDLE, uiState.status)
        assertEquals(25 * 60_000L, uiState.remainingMillis)
        assertEquals(25 * 60_000L, uiState.totalMillis)
        assertEquals(0, uiState.completedFocusCount)
        assertEquals("25:00", uiState.formattedRemainingTime)
        assertEquals(1f, uiState.progress, 0.0001f)
    }

    @Test
    fun `도메인 상태를 모든 phase와 status에 대해 UI 상태로 정확히 변환한다`() {
        val phases = listOf(
            PomodoroPhase.FOCUS,
            PomodoroPhase.SHORT_BREAK,
            PomodoroPhase.LONG_BREAK,
        )
        val statuses = listOf(
            TimerStatus.IDLE,
            TimerStatus.RUNNING,
            TimerStatus.PAUSED,
            TimerStatus.FINISHED,
        )

        var cycle = 0
        for (phase in phases) {
            for (status in statuses) {
                val total = phase.defaultMinutes * 60_000L
                val remaining = (total / 2L).coerceAtLeast(0L)
                val domainState = PomodoroTimerState(
                    phase = phase,
                    status = status,
                    remainingMillis = remaining,
                    totalMillis = total,
                    completedFocusCount = cycle,
                )

                val uiState = domainState.toMainUiState()

                assertEquals(phase, uiState.phase)
                assertEquals(status, uiState.status)
                assertEquals(remaining, uiState.remainingMillis)
                assertEquals(total, uiState.totalMillis)
                assertEquals(cycle, uiState.completedFocusCount)
                cycle++
            }
        }
    }

    @Test
    fun `진행률 계산은 정상 비율과 경계값 클램핑을 정확히 처리한다`() {
        // 50% 진행
        val half = PomodoroMainUiState(remainingMillis = 12_500L, totalMillis = 25_000L)
        assertEquals(0.5f, half.progress, 0.0001f)

        // 0% 진행
        val zero = PomodoroMainUiState(remainingMillis = 0L, totalMillis = 25_000L)
        assertEquals(0f, zero.progress, 0.0001f)

        // 100% 진행
        val full = PomodoroMainUiState(remainingMillis = 25_000L, totalMillis = 25_000L)
        assertEquals(1f, full.progress, 0.0001f)

        // remainingMillis > totalMillis 인 경우 1f로 클램핑
        val overMax = PomodoroMainUiState(remainingMillis = 30_000L, totalMillis = 25_000L)
        assertEquals(1f, overMax.progress, 0.0001f)

        // remainingMillis < 0L 인 경우 0f로 클램핑
        val negativeRemaining = PomodoroMainUiState(remainingMillis = -500L, totalMillis = 25_000L)
        assertEquals(0f, negativeRemaining.progress, 0.0001f)

        // totalMillis == 0L 인 경우 0f 반환 (0으로 나누기 방지)
        val zeroTotal = PomodoroMainUiState(remainingMillis = 10_000L, totalMillis = 0L)
        assertEquals(0f, zeroTotal.progress, 0.0001f)

        // totalMillis < 0L 인 경우 0f 반환
        val negativeTotal = PomodoroMainUiState(remainingMillis = 10_000L, totalMillis = -1_000L)
        assertEquals(0f, negativeTotal.progress, 0.0001f)
    }

    @Test
    fun `남은 시간 포맷은 올림 처리를 포함해 PomodoroNotificationHelper와 일치한다`() {
        val samples = mapOf(
            25 * 60_000L to "25:00",
            12 * 60_000L + 30_000L to "12:30",
            500L to "00:01",
            1_000L to "00:01",
            1_001L to "00:02",
            59_001L to "01:00",
            0L to "00:00",
            -1_000L to "00:00",
        )

        for ((millis, expectedText) in samples) {
            val uiState = PomodoroMainUiState(remainingMillis = millis, totalMillis = 25 * 60_000L)
            assertEquals(
                "formatMillis($millis) 결과와 일치해야 합니다.",
                PomodoroNotificationHelper.formatMillis(millis),
                uiState.formattedRemainingTime,
            )
            assertEquals(
                "예상 포맷 문자열과 일치해야 합니다. millis=$millis",
                expectedText,
                uiState.formattedRemainingTime,
            )
        }
    }

    @Test
    fun `피처 플래그는 기본값이 true이며 테스트 오버라이드와 reset을 지원한다`() {
        PomodoroFeatureFlags.reset()
        assertTrue(PomodoroFeatureFlags.isComposeMainScreenEnabled())

        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)
        assertFalse(PomodoroFeatureFlags.isComposeMainScreenEnabled())

        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(true)
        assertTrue(PomodoroFeatureFlags.isComposeMainScreenEnabled())

        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)
        PomodoroFeatureFlags.reset()
        assertTrue(PomodoroFeatureFlags.isComposeMainScreenEnabled())
    }
}
