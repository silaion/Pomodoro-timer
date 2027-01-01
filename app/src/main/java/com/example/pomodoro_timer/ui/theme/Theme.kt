package com.example.pomodoro_timer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// values/themes.xml에 명시된 라이트 테마 속성 매핑 (동적 색상 미사용)
private val LightColorScheme = lightColorScheme(
    primary = Purple500,
    onPrimary = White,
    secondary = Teal200,
    onSecondary = Black,
)

// values-night/themes.xml에 명시된 다크 테마 속성 매핑 (동적 색상 미사용)
private val DarkColorScheme = darkColorScheme(
    primary = Purple200,
    onPrimary = Black,
    secondary = Teal200,
    onSecondary = Black,
)

/**
 * Pomodoro-timer 앱의 Material 3 Compose 테마입니다.
 * 기존 XML `Theme.Pomodorotimer` (`Theme.Material3.DayNight.NoActionBar`)와 동일한 정적 색상 체계를 제공합니다.
 */
@Composable
fun PomodorotimerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content,
    )
}
