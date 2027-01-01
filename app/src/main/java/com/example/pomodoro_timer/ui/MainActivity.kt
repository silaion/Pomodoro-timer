package com.example.pomodoro_timer.ui

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.IBinder
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.pomodoro_timer.R
import com.example.pomodoro_timer.data.PomodoroSettings
import com.example.pomodoro_timer.data.SettingsRepository
import com.example.pomodoro_timer.databinding.ActivityMainBinding
import com.example.pomodoro_timer.databinding.DialogSettingsBinding
import com.example.pomodoro_timer.domain.PomodoroPhase
import com.example.pomodoro_timer.domain.PomodoroTimerState
import com.example.pomodoro_timer.domain.TimerStatus
import com.example.pomodoro_timer.service.PomodoroNotificationHelper
import com.example.pomodoro_timer.service.PomodoroTimerService
import com.example.pomodoro_timer.ui.theme.PomodorotimerTheme
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 포모도로 타이머의 메인 화면을 담당하는 액티비티입니다.
 * 서비스와 연결(Bind)하여 실시간 타이머 상태를 화면에 표시하고, 버튼 입력을 서비스에 전달합니다.
 */
class MainActivity : AppCompatActivity() {
    // ViewBinding: 레거시 XML 경로에서만 지연 초기화합니다.
    private lateinit var binding: ActivityMainBinding
    private lateinit var settingsRepository: SettingsRepository

    // Compose 경로에서 서비스 바인딩 전/후 상태를 반응형으로 보관하는 Flow
    private val composeTimerState = MutableStateFlow(PomodoroTimerState())

    private var timerService: PomodoroTimerService? = null
    private var isBound = false
    private var stateCollectJob: Job? = null

    // 알림 권한 요청 팝업 결과를 받아 처리하는 런처 (Android 13 / minSdk 33 이상 필수)
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            Toast.makeText(
                this,
                R.string.permission_notification_rationale,
                Toast.LENGTH_LONG
            ).show()
        }
        // 권한 안내 후에도 타이머 자체는 정상 시작할 수 있도록 실행
        startTimerService()
    }

    // 서비스와 연결이 성사되거나 끊겼을 때 호출되는 콜백 객체
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name : ComponentName?, service: IBinder?) {
            val binder = service as PomodoroTimerService.LocalBinder
            timerService = binder.getService()
            isBound = true
            observeTimerState()
        }

        override fun onServiceDisconnected(p0: ComponentName?) {
            timerService = null
            isBound = false
            stateCollectJob?.cancel()
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = SettingsRepository(applicationContext)

        // 피처 플래그에 따라 Compose와 레거시 XML 중 정확히 한 경로만 활성화합니다.
        if (PomodoroFeatureFlags.isComposeMainScreenEnabled()) {
            setContent {
                PomodorotimerTheme {
                    val timerState by composeTimerState.collectAsStateWithLifecycle()
                    PomodoroMainScreen(
                        uiState = timerState.toMainUiState(),
                        onStartPauseClick = ::onStartPauseClicked,
                        onResetClick = { timerService?.resetTimer() },
                        onSkipClick = { timerService?.skipPhase() },
                        onSettingsClick = ::showSettingsDialog,
                    )
                }
            }
        } else {
            // 1. XML화면을 객체로 조립(inflate)하여 화면에 띄웁니다
            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)

            // 2. 버튼 클릭 이벤트 연결
            setupButtons()
        }
    }

    override fun onStart() {
        super.onStart()
        // 화면이 보일 때 타이머 서비스에 연결(Bind)합니다.
        val intent = Intent(this, PomodoroTimerService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onStop() {
        super.onStop()
        // 화면이 가려지면 불필요한 화면 갱신 구독을 끊고 연결을 해제합니다.
        // (이미 startForegroundService 로 시작된 타이머는 백라운드에서 계속 동작합니다!)
        stateCollectJob?.cancel()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }

    private fun setupButtons() {
        binding.btnStartPause.setOnClickListener {
            onStartPauseClicked()
        }

        binding.btnReset.setOnClickListener {
            timerService?.resetTimer()
        }

        binding.btnSkip.setOnClickListener {
            timerService?.skipPhase()
        }

        binding.btnSettings.setOnClickListener {
            showSettingsDialog()
        }
    }

    private fun onStartPauseClicked() {
        val currentStatus = timerService?.timerState?.value?.status
        if (currentStatus == TimerStatus.RUNNING) {
            timerService?.pauseTimer()
        } else {
            requestPermissionAndStartTimer()
        }
    }

    private fun requestPermissionAndStartTimer() {
        val hasPermission = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            startTimerService()
        } else {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun startTimerService() {
        // 포그라운드 서비스로 명시적 시작 명령ㅇ르 보내야 화면이 꺼저도 서비스가 살아남습니다.
        val startIntent = Intent(this, PomodoroTimerService::class.java).apply {
            action = PomodoroTimerService.ACTION_START
        }
        ContextCompat.startForegroundService(this, startIntent)
    }

    private fun observeTimerState() {
        val service = timerService ?: return
        stateCollectJob?.cancel()
        stateCollectJob = lifecycleScope.launch {
            // 화면이 사용자에게 보이는(STARTED) 동안만 안전하게 상태를 구독합니다.
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                service.timerState.collect { state ->
                    if (::binding.isInitialized) {
                        updateUi(state)
                    } else {
                        composeTimerState.value = state
                    }
                }
            }
        }
    }

    /**
     * 서비스에서 전달받은 최신 상태(PomodoroTimerState)를 화면UI에 그려줍니다.
     */
    private fun updateUi(state: PomodoroTimerState) {
        // 1. 세션 이름
        binding.tvPhase.text = when (state.phase) {
            PomodoroPhase.FOCUS -> getString(R.string.phase_focus)
            PomodoroPhase.SHORT_BREAK -> getString(R.string.phase_short_break)
            PomodoroPhase.LONG_BREAK -> getString(R.string.phase_long_break)
        }

        // 2. 완료한 집중 횟수 (방금 질문하신 %1$d 활용!)
        binding.tvCompletedCycles.text = getString(R.string.completed_cycles_format, state.completedFocusCount)

        // 3. 남은 시간 문자열 ("25:00")
        binding.tvRemainingTime.text = PomodoroNotificationHelper.formatMillis(state.remainingMillis)

        // 4. 원형 프로그레스 바 진행율 (0 ~ 1000 사이의 비율로 계산)
        val progress = if (state.totalMillis > 0L) {
            ((state.remainingMillis * 1000L) / state.totalMillis).toInt().coerceIn(0, 1000)
        } else {
            0
        }
        binding.progressTimer.progress = progress

        // 5. 상태에 따라 메인 버튼 글자 변경 (시간 / 일시정지 / 재개)
        binding.btnStartPause.text = when (state.status) {
            TimerStatus.RUNNING -> getString(R.string.action_pause)
            TimerStatus.PAUSED -> getString(R.string.action_resume)
            TimerStatus.IDLE, TimerStatus.FINISHED -> getString(R.string.action_start)
        }
    }

    /**
     * 현재 저장된 설정값을 불러와 Material 3 설정 팝업(다이얼로그)을 띄웁니다.
     */
    private fun showSettingsDialog() {
        lifecycleScope.launch {
            // Datastore의 Flow에서 현재 저장된 설정 스냅샷을 딱 1번 꺼내옵ㄴ디ㅏ.
            val current = settingsRepository.settingsFlow.first()
            val dialogBinding = DialogSettingsBinding.inflate(layoutInflater)

            // 기존 설정값을 입력칸과 스위치에 미리 채워둡니다.
            dialogBinding.etFocusMinutes.setText(current.focusMinutes.toString())
            dialogBinding.etShortBreakMinutes.setText(current.shortBreakMinutes.toString())
            dialogBinding.etLongBreakMinutes.setText(current.longBreakMinutes.toString())
            dialogBinding.etCyclesBeforeLongBreak.setText(current.cyclesBeforeLongBreak.toString())
            dialogBinding.switchAutoStart.isChecked = current.autoStartNextSession

            // 팝업(UI)은 화면 테마가 필요하므로 applicationContext가 아닌 Activity의 'this'를 사용합니다.
            MaterialAlertDialogBuilder(this@MainActivity)
                .setTitle(R.string.settings_title)
                .setView(dialogBinding.root)
                .setNegativeButton(R.string.action_cancel, null)
                .setPositiveButton(R.string.action_save) { _, _ ->
                    val focus = dialogBinding.etFocusMinutes.text?.toString()?.toLongOrNull()
                    val shortBreak = dialogBinding.etShortBreakMinutes.text?.toString()?.toLongOrNull()
                    val longBreak = dialogBinding.etLongBreakMinutes.text?.toString()?.toLongOrNull()
                    val cycles = dialogBinding.etCyclesBeforeLongBreak.text?.toString()?.toIntOrNull()

                    if (focus ==  null || focus <= 0L ||
                        shortBreak == null || shortBreak <= 0L ||
                        longBreak == null || longBreak <= 0L ||
                        cycles == null || cycles <= 0
                        ) {
                        Toast.makeText(
                            this@MainActivity,
                            R.string.settings_invalid_input,
                            Toast.LENGTH_SHORT
                        ).show()
                        return@setPositiveButton
                    }

                    val updated = PomodoroSettings(
                        focusMinutes = focus,
                        shortBreakMinutes = shortBreak,
                        longBreakMinutes = longBreak,
                        cyclesBeforeLongBreak = cycles,
                        autoStartNextSession = dialogBinding.switchAutoStart.isChecked
                    )

                    lifecycleScope.launch {
                        settingsRepository.updateSettings(updated)
                        Toast.makeText(
                            this@MainActivity,
                            R.string.settings_saved_message,
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }.show()
        }
    }
}