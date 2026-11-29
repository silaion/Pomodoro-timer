package com.example.pomodoro_timer.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import com.example.pomodoro_timer.domain.PomodoroCycleManager
import com.example.pomodoro_timer.domain.PomodoroTimerState
import com.example.pomodoro_timer.domain.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 백그라운드에서도 정확한 포모도로 타이머를 실행하고,
 * UI와 상단 알림에 실시간 상태를 전달하는 포그라운드 서비스입니다.
 */
class PomodoroTimerService : Service() {
    private val binder = LocalBinder()
    private val cycleManager = PomodoroCycleManager()
    private lateinit var notificationHelper: PomodoroNotificationHelper

    // 코루틴(백그라운드 비동기 작업) 관리용 스코프와 작업 핸들러
    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var timerJob: Job? = null

    // UI와 알림이 실시간으로 관찰할 타이머 상태 (StateFlow)
    private val _timerState = MutableStateFlow(cycleManager.createInitialState()) // _문법은 비밀 변수 (쓰기 가능: Mutable)
    val timerState: StateFlow<PomodoroTimerState> = _timerState.asStateFlow() // 밑줄이 없는 공개 변수 (읽기 전용: Read-Only)

    // 시간 오차를 방지하기 위한 목표 종료 시각 (기준: 부팅 후 경과 시간)
    private var targetEndTimeMillis: Long = 0L

    inner class LocalBinder : Binder() {
        fun getService(): PomodoroTimerService = this@PomodoroTimerService
    }

    override fun onCreate() {
        super.onCreate()
        notificationHelper = PomodoroNotificationHelper(this).apply {
            createNotificationChannel()
        }
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> startTimer()
            ACTION_PAUSE -> pauseTimer()
            ACTION_RESET -> resetTimer()
            ACTION_SKIP -> skipPhase()
        }
        return START_NOT_STICKY
    }

    /**
     * 타이머를 시작(또는 일시정지 후 재개)합니다.
     */
    fun startTimer() {
        val currentState = _timerState.value
        if (currentState.status == TimerStatus.RUNNING) return

        // 1. 남은 시간을 기준으로 정확한 목표 종료 시각을 계산합니다.
        targetEndTimeMillis = SystemClock.elapsedRealtime() + currentState.remainingMillis

        // 2. 포그라운드 서비스를 시작하고 상단 고정 알림을 띄웁니다.
        val runningState = currentState.copy(status = TimerStatus.RUNNING)
        _timerState.value = runningState
        startForegroundWithNotification(runningState)

        // 3. 500ms(0.5초) 주기로 남은 시간을 갱신하는 코루틴 루프를 실행합니다.
        timerJob?.cancel() // 타이머 중복 루프를 방지하기 위한 코드
        timerJob = serviceScope.launch {
            while(true) {
                delay(TICK_INTERVAL_MILLIS)
                val remaining = targetEndTimeMillis - SystemClock.elapsedRealtime()

                if (remaining <= 0L) {
                    // 세션 시간이 모두 끝났을 때의 처리
                    onPhaseCompleted()
                    break
                } else {
                    // 남은 시간 갱신 및 상단 알림 업데이트
                    val updated = _timerState.value.copy(remainingMillis = remaining)
                    _timerState.value = updated
                    notificationHelper.updateNotification(updated)
                }
            }
        }
    }

    /**
     * 타이머를 일시정지합니다.
     */
    fun pauseTimer() {
        val currentState = _timerState.value
        if (currentState.status != TimerStatus.RUNNING) return

        timerJob?.cancel()
        val pausedRemaining = (targetEndTimeMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        val pausedState = currentState.copy(
            status = TimerStatus.PAUSED,
            remainingMillis = pausedRemaining
        )
        _timerState.value = pausedState
        notificationHelper.updateNotification(pausedState)
    }

    /**
     * 현재 세션을 처음 상태로 초기화합니다.
     */
    fun resetTimer() {
        timerJob?.cancel()
        val initialDuration = cycleManager.getDurationMillis(_timerState.value.phase)
        val resetState = _timerState.value.copy(
            status = TimerStatus.IDLE,
            remainingMillis = initialDuration,
            totalMillis = initialDuration
        )
        _timerState.value = resetState
        notificationHelper.updateNotification(resetState)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    /**
     * 현재 세션을 건너뛰고 다음 세션으로 즉시 넘어갑니다
     */
    fun skipPhase() {
        timerJob?.cancel()
        val nextState = cycleManager.moveToNextPhase(_timerState.value, isCompleted = false)
        _timerState.value = nextState
        notificationHelper.updateNotification(nextState)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    /**
     * 세션 종료 시 다음 세션으로 자동 전환합니다.
     */
    private fun onPhaseCompleted() {
        val nextState = cycleManager.moveToNextPhase(_timerState.value, isCompleted = true)
        _timerState.value = nextState.copy(status = TimerStatus.FINISHED)
        notificationHelper.updateNotification(_timerState.value)
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    /**
     * Android 14+(Target SDK 34+) 규격에 맞춰 포그라운드 서비스를 시작합니다.
     */
    private fun startForegroundWithNotification(state: PomodoroTimerState) {
        val notification = notificationHelper.buildTimerNotification(state)
        val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            0
        }

        ServiceCompat.startForeground(
            this,
            PomodoroNotificationHelper.NOTIFICATION_ID,
            notification,
            foregroundServiceType
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        timerJob?.cancel()
    }

    companion object {
        const val ACTION_START = "com.example.pomodoro_timer.action.START"
        const val ACTION_PAUSE = "com.example.pomodoro_timer.action.PAUSE"
        const val ACTION_RESET = "com.example.pomodoro_timer.action.RESET"
        const val ACTION_SKIP = "com.example.pomodoro_timer.action.SKIP"

        private const val TICK_INTERVAL_MILLIS = 500L
    }
}