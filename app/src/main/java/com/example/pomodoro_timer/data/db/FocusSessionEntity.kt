package com.example.pomodoro_timer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 완료된 집중 세션 1건의 기록을 저장하는 Room 테이블(Entity)입니다.
 *
 * @property id 자동 증가하는 고유 번호 (기본키)
 * @property completedAtMillis 세션이 완료된 시각 (System.currentTimeMillis 기준, 밀리초)
 * @property durationMinutes 완료한 집중 시간(분 단위)
 */
@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val completedAtMillis: Long,
    val durationMinutes: Long
)