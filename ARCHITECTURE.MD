# Pomodoro-timer 아키텍처 설계 및 학습 가이드

> **기준 시점:** 2026-12-10 (v1.0 MVP — 2단계 메인 UI 및 포그라운드 서비스 연동 완료 시점)  
> **문서 목적:**
> 1. 현재(MVP) 앱의 전체 설계와 구조를 기록해 두고, **앱 완성 후(3~4단계 적용 뒤) 얼마나 개선되었는지 전/후 비교**하기 위한 기준점(Baseline)
> 2. 앞으로 **다른 안드로이드 앱을 새로 만들 때도 그대로 참고할 수 있는 범용 아키텍처 공부 자료**

---

# Part 1. 현재 앱(v1.0 MVP)의 아키텍처 스냅샷

## 1. 기술 스택 및 빌드 구조

| 항목 | 현재 구성 | 선택 이유 |
|---|---|---|
| **언어 / JVM** | Kotlin / Java 11 | Null 안전성, 코루틴, `data class` 등 현대 안드로이드 표준 |
| **SDK 범위** | `minSdk = 33`, `compileSdk = 37`, `targetSdk = 37` | Android 13+ 알림 권한 및 Android 14+ 포그라운드 서비스 정책 준수 |
| **빌드 시스템** | AGP `9.5.3` / Gradle `9.6.0` / Version Catalog (`libs.versions.toml`) | 의존성 버전 중앙 관리 및 Configuration Cache 최적화 |
| **UI 기술** | XML 레이아웃 + Material Design 3 + `ViewBinding` | 안정적인 기본 뷰 시스템 학습 및 타입 안전한 뷰 접근 |
| **비동기 / 상태 관리** | Kotlin Coroutines + `StateFlow` + `repeatOnLifecycle` | 생명주기에 안전한 실시간 UI 상태 구독 |
| **백그라운드 실행** | `Service` (Started + Bound 하이브리드 Foreground Service) | 화면 꺼짐 / 앱 백그라운드 전환 시에도 타이머 유지 |

---

## 2. 패키지 계층 구조 (현재 v1.0 기준)

```text
app/src/main/java/com/example/pomodoro_timer/
├── domain/                          # [두뇌] 순수 비즈니스 규칙 & 상태 모델 (안드로이드 의존성 0%)
│   ├── PomodoroPhase.kt             # 세션 종류 (FOCUS 25분, SHORT_BREAK 5분, LONG_BREAK 15분)
│   ├── PomodoroTimerState.kt        # 타이머 상태 스냅샷 (data class) & 동작 상태 (TimerStatus)
│   └── PomodoroCycleManager.kt      # 세션 길이 계산 & 4회 집중 후 긴 휴식 전환 규칙
│
├── service/                         # [심장] 백그라운드 실행 엔진 & 알림 관리
│   ├── PomodoroTimerService.kt      # 포그라운드 서비스, elapsedRealtime 정밀 계산, StateFlow 보유
│   └── PomodoroNotificationHelper.kt# 알림 채널 생성, 상태별 알림 빌드/업데이트, MM:SS 포맷팅
│
├── ui/                              # [얼굴] 화면 표시 & 사용자 입력 전달
│   └── MainActivity.kt              # ViewBinding, 권한 요청, 서비스 바인딩, StateFlow 구독/렌더링
│
└── (data/)                          # [창고 - 3~4단계 추가 예정] DataStore 설정 & Room 통계 저장소

app/src/main/res/
├── layout/activity_main.xml         # 원형 프로그레스 바 + 남은 시간 + 제어 버튼 UI
├── values/strings.xml               # 화면 및 알림 문자열 리소스 (하드코딩 금지)
├── values/themes.xml                # Material 3 라이트 테마
└── values-night/themes.xml          # Material 3 다크 테마

app/src/test/java/com/example/pomodoro_timer/
└── domain/PomodoroCycleManagerTest.kt # JUnit4 순수 단위 테스트 (JVM에서 1초 만에 실행)
```

---

## 3. 계층 간 의존성 구조 (Architecture Diagram)

현재 앱은 **UI → Service → Domain** 방향으로만 의존하는 깔끔한 계층형 구조를 따릅니다.  
특히 `domain` 계층은 안드로이드 프레임워크(`android.*`)를 전혀 import하지 않는 **순수 Kotlin 코드**로 유지되어 있습니다.

```mermaid
flowchart TD
    subgraph UI["ui/ 계층 (화면 & 입력)"]
        MA["MainActivity\n(ViewBinding + 권한 요청)"]
        XML["activity_main.xml\n(Material 3 UI)"]
        MA -->|ViewBinding| XML
    end

    subgraph SERVICE["service/ 계층 (백그라운드 엔진)"]
        PTS["PomodoroTimerService\n(Foreground Service + StateFlow)"]
        PNH["PomodoroNotificationHelper\n(NotificationChannel + Builder)"]
        PTS --> PNH
    end

    subgraph DOMAIN["domain/ 계층 (순수 Kotlin 규칙)"]
        PCM["PomodoroCycleManager\n(사이클 전환 규칙)"]
        STATE["PomodoroTimerState\n(불변 상태 모델)"]
        PHASE["PomodoroPhase\n(세션 종류 Enum)"]
        PCM --> STATE
        STATE --> PHASE
    end

    MA -- "1. 시작 명령 (startForegroundService + Intent)" --> PTS
    MA -- "2. 연결 및 제어 (bindService + LocalBinder)" --> PTS
    PTS -. "3. 실시간 상태 방송 (StateFlow<PomodoroTimerState>)" .-> MA
    PTS --> PCM
    PTS --> STATE
```

---

## 4. 핵심 동작 흐름 (단방향 데이터 흐름, UDF)

사용자가 버튼을 눌렀을 때 데이터가 어떻게 한 방향으로 순환하는지 보여줍니다.

```mermaid
sequenceDiagram
    actor User as 사용자
    participant UI as MainActivity (UI)
    participant Svc as PomodoroTimerService (Engine)
    participant Dom as PomodoroCycleManager (Domain)
    participant Noti as NotificationHelper (System UI)

    User->>UI: "시작" 버튼 터치
    UI->>UI: POST_NOTIFICATIONS 권한 확인/요청
    UI->>Svc: startForegroundService(ACTION_START)
    Svc->>Svc: targetEndTimeMillis = elapsedRealtime() + remainingMillis
    Svc->>Noti: startForeground() + 상단 고정 알림 표시

    loop 500ms 주기 (Coroutines)
        Svc->>Svc: remaining = targetEndTimeMillis - elapsedRealtime()
        alt remaining > 0
            Svc->>Svc: _timerState.value = copy(remainingMillis)
            Svc->>Noti: updateNotification(updated)
            Svc-->>UI: StateFlow 자동 발행 -> updateUi(state)
        else remaining <= 0 (세션 종료)
            Svc->>Dom: moveToNextPhase(currentState, isCompleted = true)
            Dom-->>Svc: 다음 세션 상태 반환 (4회차면 LONG_BREAK)
            Svc->>Svc: _timerState.value = nextState.copy(FINISHED)
            Svc->>Noti: 알림 갱신 & stopForeground()
            Svc-->>UI: StateFlow 자동 발행 -> updateUi(state)
        end
    end
```

---

## 5. 타이머 상태 머신 (State Machine)

[`TimerStatus`](app/src/main/java/com/example/pomodoro_timer/domain/PomodoroTimerState.kt)의 4가지 상태 전이 구조입니다.

```mermaid
stateDiagram-v2
    [*] --> IDLE : 앱 최초 실행 / 초기화
    IDLE --> RUNNING : 시작 버튼 (startTimer)
    RUNNING --> PAUSED : 일시정지 버튼 (pauseTimer)
    PAUSED --> RUNNING : 재개 버튼 (startTimer)
    RUNNING --> IDLE : 초기화 (resetTimer) / 건너뛰기 (skipPhase)
    PAUSED --> IDLE : 초기화 (resetTimer) / 건너뛰기 (skipPhase)
    RUNNING --> FINISHED : 남은 시간 0 도달 (onPhaseCompleted)
    FINISHED --> RUNNING : 시작 버튼 (다음 세션 시작)
    FINISHED --> IDLE : 초기화 / 건너뛰기
```

---

## 6. 현재 구조(v1.0)의 한계점 & 향후 개선 비교표

> 앱을 모두 완성(3~4단계 완료)한 뒤, 오른쪽 **"최종 완성본(v2.0)"** 열을 채워 넣으며 설계가 어떻게 진화했는지 비교해 보세요!

| 비교 항목 | 현재 v1.0 (2단계 완료 기준) | 향후 개선 목표 (3~4단계 완료 후 비교) |
|---|---|---|
| **설정 유지** | 25/5/15분, 4사이클 고정값 (앱 재시작 시 초기화) | `DataStore` 영구 저장 + 설정 변경 UI + 다음 세션 자동 시작 옵션 |
| **세션 종료 피드백** | 조용히 `FINISHED` 상태로 전환 (소리/진동 없음) | `IMPORTANCE_HIGH` 헤드업 알림 + 알람음 + 진동 피드백 |
| **UI와 상태 분리** | `MainActivity`가 `PomodoroTimerService`에 직접 바인딩 | 필요 시 `ViewModel` 도입 또는 Repository 계층 추가하여 화면 회전/설정 상태 분리 |
| **데이터 영속성 (`data/`)** | `data/` 패키지 없음 (메모리 상태만 존재) | `DataStore`(설정) + `Room`(완료 세션 통계/일간·주간 집중 기록) |
| **코루틴 스코프 관리** | `CoroutineScope(Dispatchers.Default + Job())` 수동 생성 (`onDestroy`에서 `timerJob`만 취소) | `SupervisorJob()` 또는 `LifecycleService` (`lifecycleScope`) 적용으로 누수 원천 차단 |
| **테스트 범위** | `PomodoroCycleManagerTest` (도메인 규칙 단위 테스트) | 설정/통계 Repository 및 상태 전환 시나리오 테스트 확장 |

---

# Part 2. 다른 안드로이드 앱을 만들 때도 써먹는 핵심 설계 공부 자료

이 프로젝트에 적용된 설계 기법들은 포모도로 타이머에만 쓰이는 것이 아니라, **거의 모든 현대 안드로이드 앱에 공통으로 적용되는 황금 원칙**입니다.

---

## 원칙 1. 관심사의 분리 (Separation of Concerns, SoC)

코드를 한 파일(`MainActivity.kt`)에 전부 몰아넣으면 처음엔 빠르지만, 기능이 3개만 늘어나도 스파게티 코드가 되어 수정할 때마다 다른 곳이 고장 납니다.

### 패키지 역할 나누기 기준 (다른 앱에도 그대로 적용!)
1. **`domain/` (비즈니스 규칙 — 두뇌)**
   - **원칙:** `import android.*`를 가급적 쓰지 않는 **순수 Kotlin 코드**로 만든다.
   - **장점:** 에뮬레이터를 켜지 않고도 PC에서 JUnit으로 1초 만에 로직 버그를 검증할 수 있다.
   - **예시:** 쇼핑 앱의 할인율 계산기, 가계부 앱의 월별 예산 집계 로직, 포모도로의 4회차 긴 휴식 판별기.
2. **`data/` (데이터 저장 및 통신 — 창고)**
   - **원칙:** 데이터가 *어디서 오는지*(로컬 `DataStore`, `Room` DB, 원격 서버 API)를 숨기고 깔끔한 `Repository` 창구만 제공한다.
   - **장점:** 나중에 저장 방식을 `SharedPreferences` → `DataStore` → 서버 동기화로 바꿔도 UI 코드는 수정할 필요가 없다.
3. **`service/` (백그라운드 실행 — 심장)**
   - **원칙:** 화면이 사라져도 계속 돌아야 하는 작업(타이머, 음악 재생, GPS 추적, 파일 업로드)만 분리한다.
4. **`ui/` (화면 표시 및 입력 — 얼굴)**
   - **원칙:** 화면은 **계산하지 않는다!** 상태를 받아서 화면에 그리기만(`updateUi`) 하고, 버튼이 눌리면 명령만 전달한다.

---

## 원칙 2. 단일 진실 공급원 (SSOT) & 단방향 데이터 흐름 (UDF)

> **Single Source of Truth (단일 진실 공급원):**  
> "특정 데이터(예: 현재 남은 시간)의 진짜 원본은 앱 전체에서 **오직 단 한 곳**에만 존재해야 한다."

- **나쁜 설계:** `MainActivity`에도 `remainingSeconds` 변수가 있고, `Service`에도 `remainingSeconds` 변수가 따로 있어서 서로 값이 달라지는 버그 발생.
- **좋은 설계 (우리 앱):**
  - 진짜 원본은 오직 `PomodoroTimerService`의 `_timerState` 딱 하나뿐!
  - **상태(State)는 아래에서 위로 흐름:** `Service (StateFlow)` → `MainActivity (updateUi)`
  - **이벤트(Event)는 위에서 아래로 흐름:** `MainActivity (버튼 클릭)` → `Service (startTimer / pauseTimer)`
- **불변 데이터(`data class` + `val` + `copy()`):** 상태를 직접 수정하지 않고 `currentState.copy(status = ...)`로 새 스냅샷을 만들어 발행하면 멀티스레드 충돌과 예상치 못한 UI 꼬임을 막을 수 있다.

---

## 원칙 3. 백그라운드 정밀 타이머 패턴 (`elapsedRealtime` vs 단순 감소)

시간을 재는 앱(타이머, 스톱워치, 운동 앱 등)을 만들 때 초보자가 가장 많이 하는 실수와 정답입니다.

| 방식 | 동작 원리 | 문제점 / 장점 |
|---|---|---|
| ❌ **단순 감소 방식** (`1초마다 time -= 1`) | `delay(1000)` 후 변수에서 1씩 뺌 | 기기가 절전 모드(Doze)에 들어가거나 CPU가 바쁘면 1초가 1.2초, 3초로 늘어나 **심각한 오차 누적** |
| ❌ **현재 시각 기준** (`System.currentTimeMillis()`) | 시계 시각으로 종료 시각 계산 | 사용자가 해외 이동(시간대 변경)이나 수동 시계 변경을 하면 **타이머가 갑자기 끝나거나 수 시간 늘어남** |
| ✅ **부팅 경과 시간 기준** (`SystemClock.elapsedRealtime()`) | 시작 시 `종료시각 = elapsedRealtime() + 남은시간` 저장 후, 매번 `종료시각 - elapsedRealtime()` 계산 | 시스템 시계 변경이나 절전 모드와 무관하게 **항상 오차 0에 가까운 정확한 시간** 보장! |

---

## 원칙 4. Started Service + Bound Service 하이브리드 패턴

안드로이드 `Service`를 다루는 방법은 2가지가 있으며, 우리 앱처럼 **백그라운드 생존 + 실시간 화면 연동**이 모두 필요할 때는 두 가지를 결합해 사용합니다.

1. **`startForegroundService()` (Started 모드):**
   - 역할: 사용자가 화면을 끄거나 앱을 나가도 **서비스가 스스로 살아남도록** 함 (상단 알림 필수).
2. **`bindService()` / `unbindService()` (Bound 모드):**
   - 역할: 화면(`MainActivity`)이 켜져 있는 동안(`onStart` ~ `onStop`) 서비스의 `StateFlow`와 제어 메서드에 **직접 연결**하여 실시간으로 화면을 갱신함.
3. **결합 효과:**
   - 화면을 끄면 `onStop()`에서 `unbindService()`로 화면 구독만 깔끔하게 해제(배터리/메모리 절약)하고, `startForegroundService()`로 켜둔 타이머 본체는 백그라운드에서 계속 정확히 동작한다!

---

## 원칙 5. 생명주기(Lifecycle) 안전한 비동기 구독

화면이 꺼져 보이지 않는데도 계속 UI를 그리려고 하면 배터리 낭비와 메모리 누수/크래시가 발생합니다.

```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        service.timerState.collect { state ->
            updateUi(state)
        }
    }
}
```
- **`lifecycleScope`:** Activity가 완전히 파괴(`onDestroy`)될 때 코루틴을 자동 취소.
- **`repeatOnLifecycle(Lifecycle.State.STARTED)`:** 화면이 사용자에게 보이는(`onStart`) 순간 구독을 시작하고, 홈 화면으로 나가 가려지는(`onStop`) 순간 자동으로 구독을 일시 중단한다. 다시 앱으로 돌아오면 자동으로 구독을 재개한다.

---

## 원칙 6. 새 안드로이드 앱 시작 시 아키텍처 체크리스트

앞으로 다른 안드로이드 앱을 새로 만들 때 아래 순서대로 점검하면 탄탄한 구조로 시작할 수 있습니다.

- [ ] **1. 빌드 환경 설정:** `libs.versions.toml`로 라이브러리 버전 통합 관리, `viewBinding` (또는 Compose) 활성화
- [ ] **2. 도메인 먼저 설계:** 화면(XML)을 그리기 전에 *"우리 앱의 핵심 상태(`State` data class)와 규칙(`domain/`)이 무엇인가?"*부터 정의하고 JUnit 단위 테스트 작성
- [ ] **3. 문자열/단위 리소스 원칙:** 사용자 노출 문구는 `strings.xml` 분리, 크기는 `dp` / 글자는 `sp` 준수
- [ ] **4. 상태 흐름 설계:** 원본 상태는 `_state` (`MutableStateFlow`, `private`)로 숨기고, 외부에는 `state` (`StateFlow`, 읽기 전용)로만 공개
- [ ] **5. 권한 및 최신 OS 정책 확인:** `minSdk` / `targetSdk`에 맞춰 런타임 권한(`POST_NOTIFICATIONS` 등)과 포그라운드 서비스 타입(`foregroundServiceType`)을 `AndroidManifest.xml`과 코드 양쪽에 빠짐없이 선언
- [ ] **6. 단계별 빌드 & 커밋:** 작은 기능 단위(도메인 → 서비스/데이터 → UI)로 나누어 `assembleDebug` 및 테스트 통과를 확인하며 점진적으로 확장
