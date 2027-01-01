package com.example.pomodoro_timer.ui

import android.app.Application
import android.content.ComponentName
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pomodoro_timer.R
import com.example.pomodoro_timer.domain.PomodoroPhase
import com.example.pomodoro_timer.domain.PomodoroTimerState
import com.example.pomodoro_timer.domain.TimerStatus
import com.example.pomodoro_timer.service.PomodoroNotificationHelper
import com.example.pomodoro_timer.service.PomodoroTimerService
import com.example.pomodoro_timer.ui.theme.PomodorotimerTheme
import com.google.android.material.progressindicator.CircularProgressIndicator
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/**
 * `PomodoroMainScreen` 직접 렌더링/콜백 검증과 `MainActivity`의 피처 플래그 이중 경로
 * (레거시 XML vs Jetpack Compose) 통합 동작을 검증하는 Robolectric 기능 테스트입니다.
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class PomodoroMainScreenFunctionalTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private lateinit var boundService: PomodoroTimerService

    @Before
    fun setUp() {
        // MainActivity.onStart()의 bindService()가 테스트용 서비스 인스턴스에 연결되도록 스텁 등록
        val app = ApplicationProvider.getApplicationContext<Application>()
        boundService = Robolectric.buildService(PomodoroTimerService::class.java).get()
        shadowOf(app).setComponentNameAndServiceForBindService(
            ComponentName(app, PomodoroTimerService::class.java),
            boundService.onBind(null),
        )
    }

    @After
    fun tearDown() {
        PomodoroFeatureFlags.reset()
    }

    @Test
    fun `직접 렌더링 - 집중 대기 상태의 텍스트와 진행률 시맨틱을 표시한다`() {
        val uiState = PomodoroMainUiState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.IDLE,
            remainingMillis = 25 * 60_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 0,
        )

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PomodorotimerTheme {
                        PomodoroMainScreen(
                            uiState = uiState,
                            onStartPauseClick = {},
                            onResetClick = {},
                            onSkipClick = {},
                            onSettingsClick = {},
                        )
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("rootContainer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("집중 시간")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 0회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("25:00")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertIsEnabled().assertTextEquals("시작")
            composeTestRule.onNodeWithTag("btnReset").assertIsDisplayed().assertIsEnabled().assertTextEquals("초기화")
            composeTestRule.onNodeWithTag("btnSkip").assertIsDisplayed().assertIsEnabled().assertTextEquals("건너뛰기")
            composeTestRule.onNodeWithTag("btnSettings").assertIsDisplayed().assertIsEnabled().assertTextEquals("설정")
            assertProgressSemantics(expected = 1f)
        }
    }

    @Test
    fun `직접 렌더링 - 짧은 휴식 일시정지 상태의 텍스트와 진행률 시맨틱을 표시한다`() {
        val uiState = PomodoroMainUiState(
            phase = PomodoroPhase.SHORT_BREAK,
            status = TimerStatus.PAUSED,
            remainingMillis = 3 * 60_000L,
            totalMillis = 5 * 60_000L,
            completedFocusCount = 1,
        )

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PomodorotimerTheme {
                        PomodoroMainScreen(
                            uiState = uiState,
                            onStartPauseClick = {},
                            onResetClick = {},
                            onSkipClick = {},
                            onSettingsClick = {},
                        )
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("짧은 휴식")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 1회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("03:00")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertTextEquals("재개")
            assertProgressSemantics(expected = 0.6f)
        }
    }

    @Test
    fun `직접 렌더링 - 긴 휴식 실행 중 상태의 텍스트와 진행률 시맨틱을 표시한다`() {
        val uiState = PomodoroMainUiState(
            phase = PomodoroPhase.LONG_BREAK,
            status = TimerStatus.RUNNING,
            remainingMillis = 7 * 60_000L + 30_000L,
            totalMillis = 15 * 60_000L,
            completedFocusCount = 4,
        )

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PomodorotimerTheme {
                        PomodoroMainScreen(
                            uiState = uiState,
                            onStartPauseClick = {},
                            onResetClick = {},
                            onSkipClick = {},
                            onSettingsClick = {},
                        )
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("긴 휴식")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 4회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("07:30")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertTextEquals("일시정지")
            assertProgressSemantics(expected = 0.5f)
        }
    }

    @Test
    fun `직접 렌더링 - 종료 상태는 시작 버튼과 0 진행률을 표시한다`() {
        val uiState = PomodoroMainUiState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.FINISHED,
            remainingMillis = 0L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 3,
        )

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PomodorotimerTheme {
                        PomodoroMainScreen(
                            uiState = uiState,
                            onStartPauseClick = {},
                            onResetClick = {},
                            onSkipClick = {},
                            onSettingsClick = {},
                        )
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("집중 시간")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 3회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("00:00")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertTextEquals("시작")
            assertProgressSemantics(expected = 0f)
        }
    }

    @Test
    fun `직접 렌더링 - 모든 버튼 클릭 콜백이 각각 1회씩 호출된다`() {
        var startPauseCount = 0
        var resetCount = 0
        var skipCount = 0
        var settingsCount = 0

        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    PomodorotimerTheme {
                        PomodoroMainScreen(
                            uiState = PomodoroMainUiState(),
                            onStartPauseClick = { startPauseCount++ },
                            onResetClick = { resetCount++ },
                            onSkipClick = { skipCount++ },
                            onSettingsClick = { settingsCount++ },
                        )
                    }
                }
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("btnStartPause").performClick()
            composeTestRule.onNodeWithTag("btnReset").performClick()
            composeTestRule.onNodeWithTag("btnSkip").performClick()
            composeTestRule.onNodeWithTag("btnSettings").performClick()

            assertEquals(1, startPauseCount)
            assertEquals(1, resetCount)
            assertEquals(1, skipCount)
            assertEquals(1, settingsCount)
        }
    }

    @Test
    fun `호스트 통합 - 플래그 비활성 시 레거시 XML만 활성화되고 서비스 상태 변경을 반영한다`() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()

            scenario.onActivity { activity ->
                // 상호 배타 검증: 레거시 뷰는 존재하고 ComposeView는 존재하지 않아야 함
                assertNotNull("레거시 rootContainer가 있어야 합니다.", activity.findViewById<View>(R.id.rootContainer))
                assertNotNull("레거시 tvPhase가 있어야 합니다.", activity.findViewById<TextView>(R.id.tvPhase))
                assertNotNull("레거시 btnStartPause가 있어야 합니다.", activity.findViewById<Button>(R.id.btnStartPause))
                assertNull(
                    "플래그 비활성 시 ComposeView가 없어야 합니다.",
                    findFirstComposeView(activity.window.decorView),
                )
            }

            // 서비스 timerState Flow 갱신 -> 레거시 UI 반영 검증 (짧은 휴식 일시정지)
            val shortBreakPaused = PomodoroTimerState(
                phase = PomodoroPhase.SHORT_BREAK,
                status = TimerStatus.PAUSED,
                remainingMillis = 3 * 60_000L,
                totalMillis = 5 * 60_000L,
                completedFocusCount = 2,
            )
            emitServiceTimerState(shortBreakPaused)
            ShadowLooper.idleMainLooper()

            scenario.onActivity { activity ->
                assertLegacyState(activity, shortBreakPaused, expectedPhase = "짧은 휴식", expectedButton = "재개", expectedProgress = 600)
            }

            // 서비스 timerState Flow 갱신 -> 레거시 UI 반영 검증 (긴 휴식 실행 중)
            val longBreakRunning = PomodoroTimerState(
                phase = PomodoroPhase.LONG_BREAK,
                status = TimerStatus.RUNNING,
                remainingMillis = 7 * 60_000L + 30_000L,
                totalMillis = 15 * 60_000L,
                completedFocusCount = 4,
            )
            emitServiceTimerState(longBreakRunning)
            ShadowLooper.idleMainLooper()

            scenario.onActivity { activity ->
                assertLegacyState(activity, longBreakRunning, expectedPhase = "긴 휴식", expectedButton = "일시정지", expectedProgress = 500)
            }
        }
    }

    @Test
    fun `호스트 통합 - 플래그 활성 시 Compose만 활성화되고 서비스 상태 변경을 반영한다`() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(true)

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            scenario.onActivity { activity ->
                // 상호 배타 검증: 레거시 rootContainer는 없고 ComposeView는 연결되어 표시되어야 함
                assertNull(
                    "플래그 활성 시 레거시 rootContainer가 없어야 합니다.",
                    activity.findViewById<View>(R.id.rootContainer),
                )
                val composeView = findFirstComposeView(activity.window.decorView)
                assertNotNull("플래그 활성 시 ComposeView가 있어야 합니다.", composeView)
                assertTrue("ComposeView가 연결되어 있어야 합니다.", composeView!!.isAttachedToWindow)
                assertEquals("ComposeView가 VISIBLE이어야 합니다.", View.VISIBLE, composeView.visibility)
            }

            composeTestRule.onNodeWithTag("rootContainer").assertIsDisplayed()
            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("집중 시간")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 0회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("25:00")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertTextEquals("시작")
            assertProgressSemantics(expected = 1f)

            // 서비스 timerState Flow 갱신 -> Compose UI 반영 검증 (짧은 휴식 일시정지)
            val shortBreakPaused = PomodoroTimerState(
                phase = PomodoroPhase.SHORT_BREAK,
                status = TimerStatus.PAUSED,
                remainingMillis = 3 * 60_000L,
                totalMillis = 5 * 60_000L,
                completedFocusCount = 2,
            )
            emitServiceTimerState(shortBreakPaused)
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("짧은 휴식")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 2회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("03:00")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertTextEquals("재개")
            assertProgressSemantics(expected = 0.6f)

            // 서비스 timerState Flow 갱신 -> Compose UI 반영 검증 (긴 휴식 실행 중)
            val longBreakRunning = PomodoroTimerState(
                phase = PomodoroPhase.LONG_BREAK,
                status = TimerStatus.RUNNING,
                remainingMillis = 7 * 60_000L + 30_000L,
                totalMillis = 15 * 60_000L,
                completedFocusCount = 4,
            )
            emitServiceTimerState(longBreakRunning)
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals("긴 휴식")
            composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals("완료한 집중: 4회")
            composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals("07:30")
            composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertTextEquals("일시정지")
            assertProgressSemantics(expected = 0.5f)
        }
    }

    private fun assertLegacyState(
        activity: MainActivity,
        state: PomodoroTimerState,
        expectedPhase: String,
        expectedButton: String,
        expectedProgress: Int,
    ) {
        val tvPhase = activity.findViewById<TextView>(R.id.tvPhase)
        val tvCompletedCycles = activity.findViewById<TextView>(R.id.tvCompletedCycles)
        val tvRemainingTime = activity.findViewById<TextView>(R.id.tvRemainingTime)
        val progressTimer = activity.findViewById<CircularProgressIndicator>(R.id.progressTimer)
        val btnStartPause = activity.findViewById<Button>(R.id.btnStartPause)

        assertEquals(expectedPhase, tvPhase.text.toString())
        assertEquals(
            activity.getString(R.string.completed_cycles_format, state.completedFocusCount),
            tvCompletedCycles.text.toString(),
        )
        assertEquals(
            PomodoroNotificationHelper.formatMillis(state.remainingMillis),
            tvRemainingTime.text.toString(),
        )
        assertEquals(expectedProgress, progressTimer.progress)
        assertEquals(expectedButton, btnStartPause.text.toString())
    }

    private fun assertProgressSemantics(expected: Float) {
        val rangeInfo = composeTestRule
            .onNodeWithTag("progressTimer")
            .assertIsDisplayed()
            .fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]

        assertEquals("진행률 시맨틱 값이 예상과 다릅니다.", expected, rangeInfo.current, 0.001f)
        assertEquals(0f, rangeInfo.range.start, 0.0001f)
        assertEquals(1f, rangeInfo.range.endInclusive, 0.0001f)
    }

    @Suppress("UNCHECKED_CAST")
    private fun emitServiceTimerState(state: PomodoroTimerState) {
        val field = PomodoroTimerService::class.java.getDeclaredField("_timerState")
        field.isAccessible = true
        val flow = field.get(boundService) as MutableStateFlow<PomodoroTimerState>
        flow.value = state
    }

    private fun findFirstComposeView(view: View): ComposeView? {
        if (view is ComposeView) return view
        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                val found = findFirstComposeView(view.getChildAt(index))
                if (found != null) return found
            }
        }
        return null
    }
}
