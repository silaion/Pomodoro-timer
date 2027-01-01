package com.example.pomodoro_timer.ui

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.pomodoro_timer.R
import com.example.pomodoro_timer.domain.PomodoroPhase
import com.example.pomodoro_timer.domain.TimerStatus
import com.example.pomodoro_timer.ui.theme.PomodorotimerTheme
import kotlin.math.PI

private val TimerRingDiameter = 260.dp
private val TimerRingStrokeWidth = 12.dp
private val TimerRingGapSize = 4.dp

/**
 * `activity_main.xml`을 대체하는 포모도로 타이머 메인 화면 Stateless Composable입니다.
 */
@Composable
fun PomodoroMainScreen(
    uiState: PomodoroMainUiState,
    onStartPauseClick: () -> Unit,
    onResetClick: () -> Unit,
    onSkipClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val phaseTextRes = when (uiState.phase) {
        PomodoroPhase.FOCUS -> R.string.phase_focus
        PomodoroPhase.SHORT_BREAK -> R.string.phase_short_break
        PomodoroPhase.LONG_BREAK -> R.string.phase_long_break
    }

    val startPauseTextRes = when (uiState.status) {
        TimerStatus.RUNNING -> R.string.action_pause
        TimerStatus.PAUSED -> R.string.action_resume
        TimerStatus.IDLE, TimerStatus.FINISHED -> R.string.action_start
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .testTag("rootContainer"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // 1. 현재 세션 표시 (집중 시간 / 짧은 휴식 / 긴 휴식)
            Text(
                text = stringResource(phaseTextRes),
                modifier = Modifier.testTag("tvPhase"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 2. 완료한 집중 세션 횟수 표시
            Text(
                text = stringResource(R.string.completed_cycles_format, uiState.completedFocusCount),
                modifier = Modifier.testTag("tvCompletedCycles"),
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(40.dp))

            // 3. 원형 진행률 바 + 가운데 남은 시간 숫자
            Box(
                contentAlignment = Alignment.Center,
            ) {
                val progress = uiState.progress.coerceIn(0f, 1f)
                val activeColor = MaterialTheme.colorScheme.primary
                val trackColor = MaterialTheme.colorScheme.secondaryContainer
                Canvas(
                    modifier = Modifier
                        .size(TimerRingDiameter)
                        .progressSemantics(value = progress)
                        .testTag("progressTimer"),
                ) {
                    val strokeWidthPx = TimerRingStrokeWidth.toPx()
                    val gapPx = TimerRingGapSize.toPx()
                    val arcDiameter = size.minDimension - strokeWidthPx
                    val radiusPx = arcDiameter / 2f
                    val topLeft = Offset(strokeWidthPx / 2f, strokeWidthPx / 2f)
                    val arcSize = Size(arcDiameter, arcDiameter)
                    val stroke = Stroke(width = strokeWidthPx, cap = StrokeCap.Round)

                    when {
                        progress >= 1f -> {
                            drawArc(
                                color = activeColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                            )
                        }
                        progress <= 0f -> {
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                            )
                        }
                        else -> {
                            // material:1.14.0 CircularProgressIndicator는 반원 캡 반경(strokeWidth / 2)만큼
                            // 진행 호의 시작/끝을 안쪽으로 밀어 12시 경계 안쪽에 정렬합니다.
                            val radToDeg = (180.0 / PI).toFloat()
                            val capOffsetDeg = ((strokeWidthPx / 2f) / radiusPx) * radToDeg
                            val gapDeg = (gapPx / radiusPx) * radToDeg
                            val rawStart = -90f
                            val rawSweep = progress * 360f

                            val trackStart = rawStart + rawSweep + gapDeg + capOffsetDeg
                            val trackSweep =
                                (360f - rawSweep - 2f * (gapDeg + capOffsetDeg)).coerceAtLeast(0f)
                            if (trackSweep > 0f) {
                                drawArc(
                                    color = trackColor,
                                    startAngle = trackStart,
                                    sweepAngle = trackSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = stroke,
                                )
                            }

                            val activeStart = if (rawSweep > 2f * capOffsetDeg) {
                                rawStart + capOffsetDeg
                            } else {
                                rawStart + rawSweep / 2f
                            }
                            val activeSweep = (rawSweep - 2f * capOffsetDeg).coerceAtLeast(0.1f)
                            drawArc(
                                color = activeColor,
                                startAngle = activeStart,
                                sweepAngle = activeSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = stroke,
                            )
                        }
                    }
                }

                // 500ms마다 갱신되므로 스크린리더 과다 낭독 방지를 위해 liveRegion을 지정하지 않음
                Text(
                    text = uiState.formattedRemainingTime,
                    modifier = Modifier.testTag("tvRemainingTime"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold,
                    style = LocalTextStyle.current.copy(
                        platformStyle = PlatformTextStyle(includeFontPadding = true),
                    ),
                )
            }

            Spacer(modifier = Modifier.height(44.dp))

            // 4. 메인 버튼 (시작 / 일시정지 / 재개) — MaterialButton 56dp(상하 inset 4dp) = 48dp 표시 높이
            Button(
                onClick = onStartPauseClick,
                modifier = Modifier
                    .size(width = 220.dp, height = 48.dp)
                    .testTag("btnStartPause"),
            ) {
                Text(
                    text = stringResource(startPauseTextRes),
                    fontSize = 16.sp,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 5. 보조 버튼 가로 배치 (초기화 / 건너뛰기)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = onResetClick,
                    modifier = Modifier.testTag("btnReset"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(text = stringResource(R.string.action_reset))
                }

                OutlinedButton(
                    onClick = onSkipClick,
                    modifier = Modifier.testTag("btnSkip"),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Text(text = stringResource(R.string.action_skip))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 6. 설정 팝업 열기 버튼
            TextButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("btnSettings"),
            ) {
                Text(text = stringResource(R.string.action_settings))
            }
        }
    }
}

@Preview(showBackground = true, name = "Light - Focus Idle")
@Composable
private fun PomodoroMainScreenLightPreview() {
    PomodorotimerTheme(darkTheme = false) {
        PomodoroMainScreen(
            uiState = PomodoroMainUiState(),
            onStartPauseClick = {},
            onResetClick = {},
            onSkipClick = {},
            onSettingsClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Light - Focus Running")
@Composable
private fun PomodoroMainScreenRunningPreview() {
    PomodorotimerTheme(darkTheme = false) {
        PomodoroMainScreen(
            uiState = PomodoroMainUiState(
                phase = PomodoroPhase.FOCUS,
                status = TimerStatus.RUNNING,
                remainingMillis = 12 * 60_000L + 30_000L,
                totalMillis = 25 * 60_000L,
                completedFocusCount = 2,
            ),
            onStartPauseClick = {},
            onResetClick = {},
            onSkipClick = {},
            onSettingsClick = {},
        )
    }
}

@Preview(showBackground = true, name = "Light - Short Break Paused")
@Composable
private fun PomodoroMainScreenPausedShortBreakPreview() {
    PomodorotimerTheme(darkTheme = false) {
        PomodoroMainScreen(
            uiState = PomodoroMainUiState(
                phase = PomodoroPhase.SHORT_BREAK,
                status = TimerStatus.PAUSED,
                remainingMillis = 3 * 60_000L,
                totalMillis = 5 * 60_000L,
                completedFocusCount = 1,
            ),
            onStartPauseClick = {},
            onResetClick = {},
            onSkipClick = {},
            onSettingsClick = {},
        )
    }
}

@Preview(
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    name = "Dark - Focus Idle",
)
@Composable
private fun PomodoroMainScreenDarkPreview() {
    PomodorotimerTheme(darkTheme = true) {
        PomodoroMainScreen(
            uiState = PomodoroMainUiState(
                completedFocusCount = 1,
            ),
            onStartPauseClick = {},
            onResetClick = {},
            onSkipClick = {},
            onSettingsClick = {},
        )
    }
}
