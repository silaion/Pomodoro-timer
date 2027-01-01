package com.example.pomodoro_timer.ui

import androidx.annotation.VisibleForTesting
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 메인 화면(`activity_main.xml` vs Jetpack Compose) 전환을 제어하는 로컬 피처 플래그 래퍼입니다.
 * 프로덕션 기본값은 Compose 활성화(`true`)이며, 테스트나 롤백 시 레거시 XML 경로(`false`)로 전환할 수 있습니다.
 */
object PomodoroFeatureFlags {
    private const val DEFAULT_COMPOSE_MAIN_SCREEN_ENABLED = true
    private val composeMainScreenEnabled = AtomicBoolean(DEFAULT_COMPOSE_MAIN_SCREEN_ENABLED)

    fun isComposeMainScreenEnabled(): Boolean = composeMainScreenEnabled.get()

    @VisibleForTesting
    fun setComposeMainScreenEnabledForTesting(enabled: Boolean) {
        composeMainScreenEnabled.set(enabled)
    }

    @VisibleForTesting
    fun reset() {
        composeMainScreenEnabled.set(DEFAULT_COMPOSE_MAIN_SCREEN_ENABLED)
    }
}
