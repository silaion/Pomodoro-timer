package com.example.pomodoro_timer.data

import com.example.pomodoro_timer.domain.PomodoroCycleManager
import com.example.pomodoro_timer.domain.PomodoroPhase

/**
 * 사용자가 커스터마이징 할 수 있는 포모도로 타이머 설정값을 담는 데이터 클래스입니다.
 *
 * @property focusMinutes 집중 시간 (분)
 * @property shortBreakMinutes 짧은 휴식시간(분)
 * @property longBreakMinutes 긴 휴식시간 (분)
 * @property cyclesBeforeLongBreak 긴 휴식 전까지 반복할 집중 횟수
 * @property autoStartNextSession 세션 종료시 다음 세션을 자동으로 시작할지 여부
 */

data class PomodoroSettings (
    val focusMinutes: Long = PomodoroPhase.FOCUS.defaultMinutes,
    val shortBreakMinutes: Long = PomodoroPhase.SHORT_BREAK.defaultMinutes,
    val longBreakMinutes: Long = PomodoroPhase.LONG_BREAK.defaultMinutes,
    val cyclesBeforeLongBreak: Int = PomodoroCycleManager.DEFAULT_CYCLE_BEFORE_LONG_BREAK,
    val autoStartNextSession: Boolean = false
)