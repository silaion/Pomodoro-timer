package com.example.pomodoro_timer.ui

import androidx.compose.runtime.Immutable
import com.example.pomodoro_timer.domain.PomodoroPhase
import com.example.pomodoro_timer.domain.PomodoroTimerState
import com.example.pomodoro_timer.domain.TimerStatus
import com.example.pomodoro_timer.service.PomodoroNotificationHelper

/**
 * 메인 타이머 Compose 화면에 전달되는 불변 UI 상태 모델입니다.
 */
@Immutable
data class PomodoroMainUiState(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val remainingMillis: Long = PomodoroPhase.FOCUS.defaultMinutes * 60_000L,
    val totalMillis: Long = PomodoroPhase.FOCUS.defaultMinutes * 60_000L,
    val completedFocusCount: Int = 0,
) {
    /** 화면 중앙에 표시할 "MM:SS" 형식의 남은 시간 문자열 */
    val formattedRemainingTime: String
        get() = PomodoroNotificationHelper.formatMillis(remainingMillis)

    /** 원형 프로그레스 바 진행률 (0.0f ~ 1.0f, totalMillis가 0 이하이면 0.0f) */
    val progress: Float
        get() = if (totalMillis > 0L) {
            (remainingMillis.toFloat() / totalMillis.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

/**
 * 도메인 상태(`PomodoroTimerState`)를 Compose UI 상태(`PomodoroMainUiState`)로 변환합니다.
 */
fun PomodoroTimerState.toMainUiState(): PomodoroMainUiState = PomodoroMainUiState(
    phase = phase,
    status = status,
    remainingMillis = remainingMillis,
    totalMillis = totalMillis,
    completedFocusCount = completedFocusCount,
)
