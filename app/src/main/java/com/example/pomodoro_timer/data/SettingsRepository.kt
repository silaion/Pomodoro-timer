package com.example.pomodoro_timer.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

// 스마트폰 내부에 "pomodoro_settings"라는 이름의 설정 저장소 파일을 딱 하나만 연결합니다.
private val Context.settingsDataStore by preferencesDataStore(name = "pomodoro_settings")

/**
 * Datastore를 이용해 사용자 설정을 영구 저장하고 불러오는 저장소(Repository) 클래스입니다.
 */
class SettingsRepository(private val context: Context) {
    /**
     * 저장도니 설정을 실시간 흐름(Flow)으로 관찰합니다.
     * 저장된 값이 아직 없으면 PomodoroSettings의 기본값을 사용합니다.
     */
    val settingsFlow: Flow<PomodoroSettings> = context.settingsDataStore.data.map { preferences ->
        val default = PomodoroSettings()
        PomodoroSettings(
            focusMinutes = preferences[KEY_FOCUS_MINUTES] ?: default.focusMinutes,
            shortBreakMinutes = preferences[KEY_SHORT_BREAK_MINUTES] ?: default.shortBreakMinutes,
            longBreakMinutes = preferences[KEY_LONG_BREAK_MINUTES] ?: default.longBreakMinutes,
            cyclesBeforeLongBreak = preferences[KEY_CYCLES_BEFORE_LONG_BREAK] ?: default.cyclesBeforeLongBreak,
            autoStartNextSession = preferences[KEY_AUTO_START] ?: default.autoStartNextSession
        )
    }

    /**
     * 변경된 설정값을 Datastore 파일에 안전하게 저장합니다.
     * 파일 쓰기는 시간이 걸릴 수 있어 코루틴 안에서 실행되는 suspend 함수로 만듭니다.
     */
    suspend fun updateSettings(settings: PomodoroSettings) {
        context.settingsDataStore.edit { preferences ->
            preferences[KEY_FOCUS_MINUTES] = settings.focusMinutes
            preferences[KEY_SHORT_BREAK_MINUTES] = settings.shortBreakMinutes
            preferences[KEY_LONG_BREAK_MINUTES] = settings.longBreakMinutes
            preferences[KEY_CYCLES_BEFORE_LONG_BREAK] = settings.cyclesBeforeLongBreak
            preferences[KEY_AUTO_START] = settings.autoStartNextSession
        }
    }

    companion object {
        private val KEY_FOCUS_MINUTES = longPreferencesKey("focus_minutes")
        private val KEY_SHORT_BREAK_MINUTES = longPreferencesKey("short_break_minutes")
        private val KEY_LONG_BREAK_MINUTES = longPreferencesKey("long_break_minutes")
        private val KEY_CYCLES_BEFORE_LONG_BREAK = intPreferencesKey("cycles_before_long_break")
        private val KEY_AUTO_START = booleanPreferencesKey("auto_start_next_session")
    }
}