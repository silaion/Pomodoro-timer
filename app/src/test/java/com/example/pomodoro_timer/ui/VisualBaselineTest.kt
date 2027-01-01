package com.example.pomodoro_timer.ui

import android.app.Application
import android.content.ComponentName
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.content.ContextCompat
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.pomodoro_timer.R
import com.example.pomodoro_timer.databinding.ActivityMainBinding
import com.example.pomodoro_timer.domain.PomodoroPhase
import com.example.pomodoro_timer.domain.PomodoroTimerState
import com.example.pomodoro_timer.domain.TimerStatus
import com.example.pomodoro_timer.service.PomodoroNotificationHelper
import com.example.pomodoro_timer.service.PomodoroTimerService
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * 레거시 XML 레이아웃(`activity_main.xml`)과 마이그레이션된 Compose 화면(`PomodoroMainScreen`)의
 * 시각적 동등성 기준 스크린샷을 캡처하는 Robolectric 테스트입니다.
 * 플래그십 해상도(1080x2400 px, xxhdpi 3.0x = w360dp-h800dp) 기준으로 라이트/다크 및 주요 타이머 상태를 검증합니다.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class VisualBaselineTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    companion object {
        private const val SUBDIR_LEGACY = "legacy"
        private const val SUBDIR_COMPOSE = "compose"

        @JvmStatic
        @BeforeClass
        fun clearScreenshotsOnce() {
            // 클래스 단위로 1회만 기존 출력 폴더를 비워 이전 테스트 메서드의 캡처가 삭제되지 않도록 방지
            val baseDir = File("build/outputs/screenshots/${VisualBaselineTest::class.java.simpleName}")
            listOf(baseDir, File(baseDir, SUBDIR_LEGACY), File(baseDir, SUBDIR_COMPOSE)).forEach { dir ->
                if (dir.exists()) {
                    dir.listFiles { file -> file.extension == "png" }?.forEach { it.delete() }
                }
            }
        }
    }

    @Before
    fun setUp() {
        ShadowLog.stream = System.out
        // MainActivity.onStart()의 bindService()가 null IBinder로 NPE를 내지 않도록 더미 LocalBinder 연결
        val app = ApplicationProvider.getApplicationContext<Application>()
        val service = Robolectric.buildService(PomodoroTimerService::class.java).get()
        shadowOf(app).setComponentNameAndServiceForBindService(
            ComponentName(app, PomodoroTimerService::class.java),
            service.onBind(null)
        )
    }

    @After
    fun tearDown() {
        PomodoroFeatureFlags.reset()
    }

    @Test
    fun captureFocusIdleLight() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)
        val state = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.IDLE,
            remainingMillis = 25 * 60_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 0
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val uiMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                assertEquals("라이트 모드여야 합니다.", Configuration.UI_MODE_NIGHT_NO, uiMode)

                val binding = ActivityMainBinding.bind(activity.findViewById(R.id.rootContainer))
                applyTimerState(activity, binding, state)
                assertLegacyLayoutBasics(activity, binding, state)
            }
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                captureRoot(activity, "captureFocusIdleLight_01_initial", isCompose = false)
            }
        }
    }

    @Test
    fun captureFocusIdleLight_compose() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(true)
        val state = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.IDLE,
            remainingMillis = 25 * 60_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 0
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                val uiMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                assertEquals("라이트 모드여야 합니다.", Configuration.UI_MODE_NIGHT_NO, uiMode)
                assertComposeHostActive(activity)
                setComposeTimerState(activity, state)
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                assertComposeLayoutBasics(activity, state)
                captureRoot(activity, "captureFocusIdleLight_01_initial", isCompose = true)
            }
        }
    }

    @Test
    fun captureTimerStateTransitionsLight() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)
        val runningState = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.RUNNING,
            remainingMillis = 12 * 60_000L + 30_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 2
        )
        val shortBreakPausedState = PomodoroTimerState(
            phase = PomodoroPhase.SHORT_BREAK,
            status = TimerStatus.PAUSED,
            remainingMillis = 3 * 60_000L,
            totalMillis = 5 * 60_000L,
            completedFocusCount = 1
        )
        val longBreakFinishedState = PomodoroTimerState(
            phase = PomodoroPhase.LONG_BREAK,
            status = TimerStatus.FINISHED,
            remainingMillis = 0L,
            totalMillis = 15 * 60_000L,
            completedFocusCount = 4
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            // 1. 집중 실행 중 (50% 진행)
            scenario.onActivity { activity ->
                val binding = ActivityMainBinding.bind(activity.findViewById(R.id.rootContainer))
                applyTimerState(activity, binding, runningState)
                assertLegacyLayoutBasics(activity, binding, runningState)
            }
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                captureRoot(activity, "captureTimerStateTransitionsLight_01_runningHalf", isCompose = false)
            }

            // 2. 짧은 휴식 일시정지 (60% 진행)
            scenario.onActivity { activity ->
                val binding = ActivityMainBinding.bind(activity.findViewById(R.id.rootContainer))
                applyTimerState(activity, binding, shortBreakPausedState)
                assertLegacyLayoutBasics(activity, binding, shortBreakPausedState)
            }
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                captureRoot(activity, "captureTimerStateTransitionsLight_02_shortBreakPaused", isCompose = false)
            }

            // 3. 긴 휴식 종료 (0% 진행)
            scenario.onActivity { activity ->
                val binding = ActivityMainBinding.bind(activity.findViewById(R.id.rootContainer))
                applyTimerState(activity, binding, longBreakFinishedState)
                assertLegacyLayoutBasics(activity, binding, longBreakFinishedState)
            }
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                captureRoot(activity, "captureTimerStateTransitionsLight_03_longBreakFinished", isCompose = false)
            }
        }
    }

    @Test
    fun captureTimerStateTransitionsLight_compose() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(true)
        val runningState = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.RUNNING,
            remainingMillis = 12 * 60_000L + 30_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 2
        )
        val shortBreakPausedState = PomodoroTimerState(
            phase = PomodoroPhase.SHORT_BREAK,
            status = TimerStatus.PAUSED,
            remainingMillis = 3 * 60_000L,
            totalMillis = 5 * 60_000L,
            completedFocusCount = 1
        )
        val longBreakFinishedState = PomodoroTimerState(
            phase = PomodoroPhase.LONG_BREAK,
            status = TimerStatus.FINISHED,
            remainingMillis = 0L,
            totalMillis = 15 * 60_000L,
            completedFocusCount = 4
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            // 1. 집중 실행 중 (50% 진행)
            scenario.onActivity { activity ->
                assertComposeHostActive(activity)
                setComposeTimerState(activity, runningState)
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                assertComposeLayoutBasics(activity, runningState)
                captureRoot(activity, "captureTimerStateTransitionsLight_01_runningHalf", isCompose = true)
            }

            // 2. 짧은 휴식 일시정지 (60% 진행)
            scenario.onActivity { activity ->
                setComposeTimerState(activity, shortBreakPausedState)
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                assertComposeLayoutBasics(activity, shortBreakPausedState)
                captureRoot(activity, "captureTimerStateTransitionsLight_02_shortBreakPaused", isCompose = true)
            }

            // 3. 긴 휴식 종료 (0% 진행)
            scenario.onActivity { activity ->
                setComposeTimerState(activity, longBreakFinishedState)
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                assertComposeLayoutBasics(activity, longBreakFinishedState)
                captureRoot(activity, "captureTimerStateTransitionsLight_03_longBreakFinished", isCompose = true)
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun captureFocusIdleDark() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)
        val state = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.IDLE,
            remainingMillis = 25 * 60_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 0
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val uiMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                assertEquals("다크 모드여야 합니다.", Configuration.UI_MODE_NIGHT_YES, uiMode)

                val binding = ActivityMainBinding.bind(activity.findViewById(R.id.rootContainer))
                applyTimerState(activity, binding, state)
                assertLegacyLayoutBasics(activity, binding, state)
            }
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                captureRoot(activity, "captureFocusIdleDark_01_initial", isCompose = false)
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun captureFocusIdleDark_compose() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(true)
        val state = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.IDLE,
            remainingMillis = 25 * 60_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 0
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                val uiMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                assertEquals("다크 모드여야 합니다.", Configuration.UI_MODE_NIGHT_YES, uiMode)
                assertComposeHostActive(activity)
                setComposeTimerState(activity, state)
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                assertComposeLayoutBasics(activity, state)
                captureRoot(activity, "captureFocusIdleDark_01_initial", isCompose = true)
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun captureFocusRunningDark() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(false)
        val state = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.RUNNING,
            remainingMillis = 12 * 60_000L + 30_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 2
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                val uiMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                assertEquals("다크 모드여야 합니다.", Configuration.UI_MODE_NIGHT_YES, uiMode)

                val binding = ActivityMainBinding.bind(activity.findViewById(R.id.rootContainer))
                applyTimerState(activity, binding, state)
                assertLegacyLayoutBasics(activity, binding, state)
            }
            ShadowLooper.idleMainLooper()
            scenario.onActivity { activity ->
                captureRoot(activity, "captureFocusRunningDark_01_runningHalf", isCompose = false)
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-night-xxhdpi")
    fun captureFocusRunningDark_compose() {
        PomodoroFeatureFlags.setComposeMainScreenEnabledForTesting(true)
        val state = PomodoroTimerState(
            phase = PomodoroPhase.FOCUS,
            status = TimerStatus.RUNNING,
            remainingMillis = 12 * 60_000L + 30_000L,
            totalMillis = 25 * 60_000L,
            completedFocusCount = 2
        )

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                val uiMode = activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                assertEquals("다크 모드여야 합니다.", Configuration.UI_MODE_NIGHT_YES, uiMode)
                assertComposeHostActive(activity)
                setComposeTimerState(activity, state)
            }
            ShadowLooper.idleMainLooper()
            composeTestRule.waitForIdle()
            scenario.onActivity { activity ->
                assertComposeLayoutBasics(activity, state)
                captureRoot(activity, "captureFocusRunningDark_01_runningHalf", isCompose = true)
            }
        }
    }

    /**
     * `MainActivity.updateUi`와 동일한 규칙으로 레거시 XML 뷰에 상태를 바인딩합니다.
     */
    private fun applyTimerState(
        activity: MainActivity,
        binding: ActivityMainBinding,
        state: PomodoroTimerState
    ) {
        binding.tvPhase.text = when (state.phase) {
            PomodoroPhase.FOCUS -> activity.getString(R.string.phase_focus)
            PomodoroPhase.SHORT_BREAK -> activity.getString(R.string.phase_short_break)
            PomodoroPhase.LONG_BREAK -> activity.getString(R.string.phase_long_break)
        }
        binding.tvCompletedCycles.text =
            activity.getString(R.string.completed_cycles_format, state.completedFocusCount)
        binding.tvRemainingTime.text = PomodoroNotificationHelper.formatMillis(state.remainingMillis)

        val progress = if (state.totalMillis > 0L) {
            ((state.remainingMillis * 1000L) / state.totalMillis).toInt().coerceIn(0, 1000)
        } else {
            0
        }
        // 애니메이션 지연 없이 즉시 정확한 진행률로 렌더링하기 위해 setProgressCompat(progress, false) 사용
        binding.progressTimer.setProgressCompat(progress, false)

        binding.btnStartPause.text = when (state.status) {
            TimerStatus.RUNNING -> activity.getString(R.string.action_pause)
            TimerStatus.PAUSED -> activity.getString(R.string.action_resume)
            TimerStatus.IDLE, TimerStatus.FINISHED -> activity.getString(R.string.action_start)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun setComposeTimerState(activity: MainActivity, state: PomodoroTimerState) {
        val field = MainActivity::class.java.getDeclaredField("composeTimerState")
        field.isAccessible = true
        val stateFlow = field.get(activity) as MutableStateFlow<PomodoroTimerState>
        stateFlow.value = state
    }

    private fun assertComposeHostActive(activity: MainActivity) {
        assertNull(
            "Compose 경로에서는 레거시 XML rootContainer가 인플레이트되면 안 됩니다.",
            activity.findViewById<View>(R.id.rootContainer)
        )
        val composeView = findVisibleComposeView(activity.window.decorView.rootView)
        assertNotNull("ComposeView가 연결되어 화면에 표시되어야 합니다.", composeView)
        assertTrue("ComposeView가 윈도우에 연결되어 있어야 합니다.", composeView!!.isAttachedToWindow)
    }

    private fun findVisibleComposeView(view: View?): ComposeView? {
        if (view == null) return null
        if (view is ComposeView && view.visibility == View.VISIBLE) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                val found = findVisibleComposeView(view.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun assertLegacyLayoutBasics(
        activity: MainActivity,
        binding: ActivityMainBinding,
        state: PomodoroTimerState
    ) {
        assertEquals(View.VISIBLE, binding.tvPhase.visibility)
        assertEquals(View.VISIBLE, binding.tvCompletedCycles.visibility)
        assertEquals(View.VISIBLE, binding.progressTimer.visibility)
        assertEquals(View.VISIBLE, binding.tvRemainingTime.visibility)
        assertEquals(View.VISIBLE, binding.btnStartPause.visibility)
        assertEquals(View.VISIBLE, binding.btnReset.visibility)
        assertEquals(View.VISIBLE, binding.btnSkip.visibility)
        assertEquals(View.VISIBLE, binding.btnSettings.visibility)

        assertTrue(binding.btnStartPause.isEnabled)
        assertTrue(binding.btnReset.isEnabled)
        assertTrue(binding.btnSkip.isEnabled)
        assertTrue(binding.btnSettings.isEnabled)

        val expectedPhase = when (state.phase) {
            PomodoroPhase.FOCUS -> activity.getString(R.string.phase_focus)
            PomodoroPhase.SHORT_BREAK -> activity.getString(R.string.phase_short_break)
            PomodoroPhase.LONG_BREAK -> activity.getString(R.string.phase_long_break)
        }
        val expectedAction = when (state.status) {
            TimerStatus.RUNNING -> activity.getString(R.string.action_pause)
            TimerStatus.PAUSED -> activity.getString(R.string.action_resume)
            TimerStatus.IDLE, TimerStatus.FINISHED -> activity.getString(R.string.action_start)
        }
        val expectedProgress = if (state.totalMillis > 0L) {
            ((state.remainingMillis * 1000L) / state.totalMillis).toInt().coerceIn(0, 1000)
        } else {
            0
        }

        assertEquals(expectedPhase, binding.tvPhase.text.toString())
        assertEquals(
            activity.getString(R.string.completed_cycles_format, state.completedFocusCount),
            binding.tvCompletedCycles.text.toString()
        )
        assertEquals(
            PomodoroNotificationHelper.formatMillis(state.remainingMillis),
            binding.tvRemainingTime.text.toString()
        )
        assertEquals(expectedProgress, binding.progressTimer.progress)
        assertEquals(expectedAction, binding.btnStartPause.text.toString())
        assertEquals(activity.getString(R.string.action_reset), binding.btnReset.text.toString())
        assertEquals(activity.getString(R.string.action_skip), binding.btnSkip.text.toString())
        assertEquals(activity.getString(R.string.action_settings), binding.btnSettings.text.toString())
    }

    private fun assertComposeLayoutBasics(
        activity: MainActivity,
        state: PomodoroTimerState
    ) {
        val expectedPhase = when (state.phase) {
            PomodoroPhase.FOCUS -> activity.getString(R.string.phase_focus)
            PomodoroPhase.SHORT_BREAK -> activity.getString(R.string.phase_short_break)
            PomodoroPhase.LONG_BREAK -> activity.getString(R.string.phase_long_break)
        }
        val expectedAction = when (state.status) {
            TimerStatus.RUNNING -> activity.getString(R.string.action_pause)
            TimerStatus.PAUSED -> activity.getString(R.string.action_resume)
            TimerStatus.IDLE, TimerStatus.FINISHED -> activity.getString(R.string.action_start)
        }

        composeTestRule.onNodeWithTag("rootContainer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tvPhase").assertIsDisplayed().assertTextEquals(expectedPhase)
        composeTestRule.onNodeWithTag("tvCompletedCycles").assertIsDisplayed().assertTextEquals(
            activity.getString(R.string.completed_cycles_format, state.completedFocusCount)
        )
        composeTestRule.onNodeWithTag("progressTimer").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tvRemainingTime").assertIsDisplayed().assertTextEquals(
            PomodoroNotificationHelper.formatMillis(state.remainingMillis)
        )
        composeTestRule.onNodeWithTag("btnStartPause").assertIsDisplayed().assertIsEnabled().assertTextEquals(expectedAction)
        composeTestRule.onNodeWithTag("btnReset").assertIsDisplayed().assertIsEnabled().assertTextEquals(activity.getString(R.string.action_reset))
        composeTestRule.onNodeWithTag("btnSkip").assertIsDisplayed().assertIsEnabled().assertTextEquals(activity.getString(R.string.action_skip))
        composeTestRule.onNodeWithTag("btnSettings").assertIsDisplayed().assertIsEnabled().assertTextEquals(activity.getString(R.string.action_settings))
    }

    private fun captureRoot(activity: MainActivity, fileName: String, isCompose: Boolean) {
        val root = activity.window.decorView.rootView
        assertTrue("루트 뷰 너비가 0보다 커야 합니다.", root.width > 0)
        assertTrue("루트 뷰 높이가 0보다 커야 합니다.", root.height > 0)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        // 투명 ARGB 비트맵 방지를 위해 테마의 colorBackground로 불투명 배경을 채움
        canvas.drawColor(resolveThemeBackgroundColor(activity))
        root.draw(canvas)
        val subDir = if (isCompose) SUBDIR_COMPOSE else SUBDIR_LEGACY
        println("CAPTURED_IMAGE[$subDir]: $fileName (${bitmap.width}x${bitmap.height})")
        saveScreenshot(bitmap, fileName, subDir)
    }

    private fun resolveThemeBackgroundColor(activity: MainActivity): Int {
        val typedValue = TypedValue()
        val resolved = activity.theme.resolveAttribute(android.R.attr.colorBackground, typedValue, true)
        return if (resolved) {
            if (typedValue.resourceId != 0) {
                ContextCompat.getColor(activity, typedValue.resourceId)
            } else {
                typedValue.data
            }
        } else {
            Color.WHITE
        }
    }

    private fun saveScreenshot(bitmap: Bitmap, fileName: String, subDir: String) {
        val localDir = File("build/outputs/screenshots/${this::class.java.simpleName}/$subDir")
        if (!localDir.exists()) {
            localDir.mkdirs()
        }
        val file = File(localDir, "$fileName.png")
        try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            println("SCREENSHOT_DIR: ${localDir.absolutePath}")
        } catch (e: IOException) {
            e.printStackTrace()
        }
    }
}
