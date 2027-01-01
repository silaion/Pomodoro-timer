# Android & Kotlin 핵심 개념 노트 (질문 모음집)

> 포모도로 타이머 앱을 직접 만들면서 나온 질문들과 핵심 원리를 **중요도 순(⭐⭐⭐⭐⭐ → ⭐⭐⭐)**으로 정리한 학습 노트입니다.

---

## 1. ⭐⭐⭐⭐⭐ 안드로이드 앱의 4대 컴포넌트와 `Intent` / `IBinder` / `override`

안드로이드 앱은 거대한 하나의 코드가 아니라, 각자 역할이 명확히 나뉜 **4개의 독립 부품(4대 컴포넌트)**을 조립해서 만듭니다.

### 4대 핵심 컴포넌트 비교

| 컴포넌트 | 비유 | 화면(UI) | 핵심 역할 | 우리 앱에서의 예시 |
|---|---|---|---|---|
| **Activity** | 영업점 프론트 데스크 | ⭕ 있음 | 사용자에게 화면을 보여주고 버튼 터치 등 입력 처리 | 메인 타이머 화면 (`MainActivity`) |
| **Service** | 지하실 작업실 | ❌ 없음 | 화면 없이 백그라운드에서 오래 도는 작업 처리 | 백그라운드 타이머 (`PomodoroTimerService`) |
| **BroadcastReceiver** | 사내 방송 수신기 | ❌ 없음 | 시스템/다른 앱의 공지 방송(부팅 완료, 배터리 부족 등) 수신 | (확장 시) 재부팅 후 타이머 복구 등 |
| **ContentProvider** | 문서 공용 대출 창고 | ❌ 없음 | 앱 데이터를 다른 앱에 안전하게 공유하는 보안 창구 | 연락처 앱, 갤러리 앱 (우리 앱은 불필요) |

### 컴포넌트 간 통신 3요소 (`Intent`, `IBinder`, `override`)
- **`Intent` (요청 편지 봉투):** 서로 남남인 4대 컴포넌트끼리 *"누구에게, 무슨 작업을 시키고 싶다"*는 메시지를 실어 나르는 우편물입니다. (예: `ACTION_START`)
  - **명시적 Intent 작성법:** `Intent(this, PomodoroTimerService::class.java)`
    - 첫 번째 값 `this` (`Context`): **"지금 요청을 보내는 출발지"** (현재 `MainActivity` 자신)
    - 두 번째 값 `PomodoroTimerService::class.java`: **"도착지(대상 컴포넌트)의 클래스 설계도"**
    - **`::class.java` 문법 자세히 보기 (`MainActivity::class.java`):**
      - `MainActivity()` (소괄호): 실제 객체(물건)를 새로 만듦 *(Activity/Service는 OS만 생성할 수 있어 직접 호출 금지!)*
      - `MainActivity::class` (`KClass`): 코틀린 방식의 클래스 설계도(메타 정보)
      - `MainActivity::class.java` (`Class<MainActivity>`): 안드로이드의 `Intent` 생성자가 원래 **Java 코드**로 만들어져 있어서, 코틀린 설계도(`::class`)를 Java가 이해할 수 있는 **Java `Class` 객체**로 꺼내어 건네주는 변환 표현
- **`PendingIntent` (나중에 실행할 예약 우편물 / 위임장):**
  - 일반 `Intent`는 **내가 지금 당장 실행**할 때 쓰지만, `PendingIntent`는 **다른 앱이나 안드로이드 시스템(알림바, 위젯, 알람 매니저)에게 미리 맡겨 두었다가 나중에 특정 시점(예: 사용자가 알림을 탭할 때)에 우리 앱 권한으로 대신 실행**하도록 하는 포장 객체입니다.
  - **우리 앱의 작성법 (`PomodoroNotificationHelper.kt`):**
    ```kotlin
    val pendingIntent = PendingIntent.getActivity(
        context,
        0, // requestCode: 여러 PendingIntent를 구별하는 번호
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    ```
    - `getActivity(...)`: Activity 화면을 여는 예약권 *(서비스면 `getService`, 방송이면 `getBroadcast`)*
    - `FLAG_UPDATE_CURRENT`: 같은 번호의 예약권이 이미 있으면 최신 `Intent` 내용으로 갱신
    - `FLAG_IMMUTABLE`: **Android 12+(API 31+) 필수 보안 플래그** — 외부에서 `Intent` 내용을 몰래 변조할 수 없도록 잠금
- **`IBinder` (통신 케이블 플러그):** `Activity`(화면)가 `Service`(일꾼)와 직접 연결(Bind)해서 함수를 부르고 싶을 때, 서비스가 바깥으로 건네주는 접속 단자 규격입니다.
- **`bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)` (서비스에 통신선 꽂기):**
  - 1번째 인자 `intent`: 어느 서비스(`PomodoroTimerService`)에 연결할지 적힌 목적지 봉투
  - 2번째 인자 `serviceConnection`: 연결이 성공(`onServiceConnected`)하거나 끊겼을 때(`onServiceDisconnected`) 결과를 돌려받을 콜백(수신기)
  - 3번째 인자 `Context.BIND_AUTO_CREATE`: 연결하려는 시점에 서비스가 아직 실행 전이라면 **안드로이드가 자동으로 서비스를 생성해 달라**는 옵션 플래그
  - *(주의: `bindService`는 비동기로 동작하므로, 실제 서비스 객체는 바로 반환되지 않고 연결 완료 후 `onServiceConnected()` 콜백을 통해 전달됩니다.)*
- **`override` (부모 규칙 재정의):** 안드로이드 기본 `Service`가 정해둔 기본 동작(예: `onBind`가 기본적으로 `null`을 반환)을 *"내가 만든 전용 플러그(`binder`)를 돌려주도록 덮어쓰겠다!"*고 선언하는 키워드입니다.

---

## 2. ⭐⭐⭐⭐⭐ `Context`란 무엇인가? (안드로이드의 만능 출입증 / 환경 정보)

```kotlin
class SettingsRepository(private val context: Context)
class PomodoroNotificationHelper(private val context: Context)
```

### ① 한 줄 정의
**`Context`는 "현재 앱이 안드로이드 운영체제(OS)와 소통하기 위해 반드시 보여줘야 하는 신분증이자 만능 출입증"**입니다.

### ② 왜 일반 클래스(`SettingsRepository`)에 `Context`를 넘겨줘야 할까?
- `Activity`와 `Service`는 안드로이드가 직접 만든 4대 컴포넌트라서 **태어날 때부터 `Context`를 상속**받아 갖고 있습니다. (그래서 `MainActivity` 안에서는 `this` 자체가 `Context`입니다!)
- 반면 `SettingsRepository`나 `PomodoroNotificationHelper`는 우리가 만든 **일반 Kotlin 클래스**라서 스스로는 안드로이드 시스템(내부 저장소, 알림 매니저, `strings.xml` 등)에 접근할 권한이 없습니다.
- 그래서 외부(`MainActivity`나 `PomodoroTimerService`)에서 **`Context` 출입증을 빌려와서** 아래 같은 시스템 기능을 사용합니다:
  - 내부 저장소 파일 열기 (`DataStore`, `Room` DB)
  - 리소스 불러오기 (`context.getString(R.string.phase_focus)`)
  - 시스템 서비스 얻기 (`context.getSystemService(NotificationManager::class.java)`)
  - 화면 띄우기 / 토스트 메시지 / 서비스 시작 (`Intent(context, ...)`)

### ③ `applicationContext` vs `this` (Activity / Service Context)
같은 `Context`라도 **"누구의 수명을 따라가느냐"**에 따라 크게 2가지로 나뉩니다.

| 종류 | 비유 | 수명 | 주 사용처 |
|---|---|---|---|
| **컴포넌트 Context** (`this` in Activity / Service) | **일회용 방문증** | 그 화면(`Activity`)이나 서비스(`Service`)가 닫히면 함께 소멸 | 다이얼로그 띄우기, 화면 테마/UI 그리기 |
| **`applicationContext`** | **앱 전체 대표 신분증 (사원증)** | **앱 프로세스가 켜져 있는 동안 끝까지 딱 1개만 생존** | `SettingsRepository`, `DataStore`, `Room` DB 등 오래 쓰이거나 여러 곳에서 공유하는 저장소 |

### ④ 왜 `SettingsRepository(applicationContext)`라고 넘길까?
1. **메모리 누수(Memory Leak) 원천 차단:** 만약 `Activity`의 `this`(방문증)를 저장소에 넘겨두면, 사용자가 화면을 회전하거나 닫았는데도 저장소가 옛날 화면을 붙잡고 놓아주지 않아 메모리가 쌓이는 누수가 생길 수 있습니다. `applicationContext`는 앱 전체와 수명이 같아서 메모리 누수 걱정이 없습니다!
2. **싱글톤 파일(`DataStore`) 일관성:** `SettingsRepository`는 `MainActivity`에서도 만들고 `PomodoroTimerService`에서도 만들게 됩니다. 어느 쪽에서 호출하든 `applicationContext`는 **항상 같은 앱 본체 1개**를 가리키므로, `"pomodoro_settings"` DataStore 파일을 안전하게 공유할 수 있습니다.
3. **주의할 점:** 반대로 `applicationContext`에는 화면 테마(UI) 정보가 없기 때문에, 팝업(다이얼로그)을 띄울 때는 `applicationContext`가 아니라 반드시 Activity의 `this`를 써야 합니다!

---

## 3. ⭐⭐⭐⭐⭐ `super.onStart()` — `onStart()` 안에서 `onStart()`를 또 부르는 이유

```kotlin
class MainActivity : AppCompatActivity() {
    override fun onStart() {
        super.onStart() // 👈 자기 자신을 부르는 무한 반복이 아니라, 부모 클래스의 onStart() 호출!
        // 여기에 내가 추가하고 싶은 작업(서비스 연결 등) 작성
    }
}
```

### 핵심 원리: 자기 자신(`this`)이 아니라 부모(`super`)를 부르는 것!
- **무한 반복(재귀 호출)이 아닙니다!** 앞에 **`super.`**가 붙어 있기 때문입니다.
- `MainActivity`는 안드로이드가 미리 만들어 둔 부모 클래스 **`AppCompatActivity`**를 상속받습니다.
- **`super`**는 바로 그 **부모 클래스(`AppCompatActivity`)**를 가리키는 키워드입니다.
- 만약 `super.` 없이 그냥 `onStart()`만 쓰면 자기 자신을 끝없이 부르다 앱이 터지지만(`StackOverflowError`), **`super.onStart()`**는 *"부모인 `AppCompatActivity`가 원래 해오던 기본 준비 작업을 먼저 실행해 줘!"*라는 뜻입니다.

### 왜 생략하면 안 될까요? (안드로이드 생명주기 필수 규칙)
- 안드로이드의 `onCreate`, `onStart`, `onStop`, `onDestroy` 같은 생명주기(Lifecycle) 함수 내부에는 부모 클래스가 처리해야 하는 **중요한 시스템 작업**(화면 상태 복구, Fragment 관리, `lifecycleScope` 상태 갱신 등)이 들어 있습니다.
- 그래서 안드로이드에서는 `super.onStart()`를 호출하지 않으면 아예 실행 시 **`SuperNotCalledException` 에러를 내며 앱을 강제 종료**시킵니다.
- **비유:** 프랜차이즈 카페 지점장(`MainActivity`)이 오픈 준비(`onStart`)를 할 때, **"본사 표준 오픈 매뉴얼(`super.onStart()`)을 먼저 다 수행한 뒤, 우리 지점만의 추가 작업(타이머 서비스 연결)을 이어서 하는 것"**과 같습니다.

---

## 4. ⭐⭐⭐⭐⭐ `val` 우선 원칙과 자료형 생략 (타입 추론)

### ① 자료형을 안 써도 되는 이유: 타입 추론 (Type Inference)
코틀린 컴파일러가 **오른쪽에 들어가는 값을 보고 변수의 자료형을 100% 자동으로 결정**해 줍니다.
```kotlin
val currentState = _timerState.value // 오른쪽이 PomodoroTimerState이므로 자동으로 타입 결정!
val count = 10                       // 자동으로 Int
```
- **직접 적어주어야 하는 경우:**
  1. 변수만 만들고 초기값만 보고 타입이 애매할 때 (`private var targetEndTimeMillis: Long = 0L`)
  2. 외부에 더 안전하고 좁은 타입(인터페이스 등)으로 포장해 노출하고 싶을 때 (`val timerState: StateFlow<...> = _timerState.asStateFlow()`)

### ② `var` 대신 `val`을 쓰는 이유: 불변성 (Immutability)
- **`var` (`variable`의 약자):** 값이 계속 바뀔 수 있는 변수 (재대입 가능)
- **`val` (`value`의 약자):** 한 번 정하면 바꿀 수 없는 고정된 값 그 자체 (읽기 전용, Java의 `final`에 해당)
- **왜 대부분 `val`을 쓸까?**
  1. 실수로 다른 코드가 값을 덮어쓰는 **버그를 원천 차단**합니다.
  2. 백그라운드와 화면(멀티스레드)이 동시에 데이터를 볼 때 **데이터가 꼬이지 않고 안전**합니다.
  3. 코드를 읽는 사람이 *"이 값은 중간에 안 바뀌겠구나"* 하고 안심할 수 있습니다.

---

## 5. ⭐⭐⭐⭐⭐ Null 안전성과 안전 호출 연산자 (`?` 와 `?.`)

```kotlin
private var timerService: PomodoroTimerService? = null

val currentStatus = timerService?.timerState?.value?.status
timerService?.pauseTimer()
```

### ① 타입 뒤의 `?` (Nullable 타입)
- 코틀린에서는 기본적으로 변수에 `null`(빈 값)을 넣을 수 없습니다.
- 서비스 연결(`bindService`)은 비동기라서 연결이 완료되기 전에는 `timerService`가 잠시 비어(`null`) 있을 수 있습니다. 그래서 타입 뒤에 `?`를 붙여 *"이 변수는 비어 있을 수도 있어"*라고 허용해 준 것입니다.

### ② 점 앞의 `?.` (안전 호출 연산자, Safe Call)
- **`A?.B`**의 뜻: **"만약 `A`가 `null`이 아니면 `B`를 꺼내거나 실행하고, 만약 `null`이면 앱을 튕기지 말고 그 자리에서 `null`을 돌려주고 멈춰라!"**
- `timerService?.timerState?.value?.status`처럼 여러 번 이어지면(체이닝), **도중에 어느 하나라도 `null`인 순간 즉시 안전하게 `null`이 반환**되므로 `NullPointerException`(앱 강제 종료)이 절대 나지 않습니다.
  - 참고: `timerState`와 `value`는 실제로 `null`이 아니지만, 앞의 `timerService?`가 `null`이 될 수 있는 순간 뒤의 연결 결과도 `null`이 될 수 있으므로 코틀린 문법상 계속 `?.`로 이어주거나, 안드로이드 스튜디오 자동 완성 시 한 번에 `?.`가 붙게 됩니다.
- `if (currentStatus == TimerStatus.RUNNING)`에서 `currentStatus`가 `null`이면 조건이 거짓(`false`)이 되므로, 안전하게 `else` 쪽으로 흘러가 `requestPermissionAndStartTimer()`가 실행됩니다.

### ③ `lateinit var` (늦은 초기화) — `?` 없이 나중에 값을 채우는 약속
```kotlin
private lateinit var binding: ActivityMainBinding
private lateinit var settingsRepository: SettingsRepository
```
- **어원:** **late**(늦은) + **init**(initialization, 초기화)
- **왜 쓸까?** 코틀린은 원래 변수를 선언할 때 즉시 초기값을 넣어야 합니다. 하지만 `Activity`나 `Service`는 클래스가 막 만들어지는 순간에는 아직 `applicationContext`나 `layoutInflater`를 쓸 수 없고, **`onCreate()`가 불린 뒤에야 초기화**할 수 있습니다!
- **장점:** 매번 `?`와 `?.`를 달고 살지 않고도 *"지금 당장은 비어 있지만, 쓰기 전(`onCreate`)에 내가 100% 확실히 값을 채워 넣을게!"*라고 코틀린에게 약속해서 깔끔하게 `settingsRepository.updateSettings(...)`처럼 바로 꺼내 쓸 수 있습니다.
- **주의사항 3가지:**
  1. 나중에 값을 넣어야 하므로 반드시 **`var`**와 함께 씁니다 (`lateinit val` 불가).
  2. `Int`, `Long`, `Boolean` 같은 기본 자료형에는 쓸 수 없고 클래스 객체에만 씁니다.
  3. 약속을 어기고 `onCreate()`에서 초기화를 빼먹은 채 사용하면 실행 시 **`UninitializedPropertyAccessException`** 에러로 앱이 종료됩니다!

---

## 6. ⭐⭐⭐⭐⭐ `_` (백킹 프로퍼티) 관례와 예전 `private` + `Getter` 방식의 차이

```kotlin
// 1. 내부 전용 비밀 변수 (수정 가능: Mutable)
private val _timerState = MutableStateFlow(cycleManager.createInitialState())

// 2. 외부 공개용 변수 (읽기 전용: Read-Only)
val timerState: StateFlow<PomodoroTimerState> = _timerState.asStateFlow()
```

### 왜 변수 2개로 나누고 이름 앞에 `_`를 붙일까?
- **`_timerState` (은행 금고 속 원본 장부):** `private`이라 서비스 내부에서만 값을 바꿀 수 있음 (`MutableStateFlow`).
- **`timerState` (로비의 전광판):** 외부(`MainActivity`)에서 실시간으로 값이 바뀌는 걸 구경(구독)할 수만 있고, 직접 숫자를 바꿀 수는 없음 (`StateFlow`).
- 개발자들끼리 **"이름 앞에 밑줄(`_`)이 있으면 내부 수정용 원본이구나!"**라고 약속한 안드로이드 표준 관례(Backing Property)입니다.

### 예전 `private` + `get...()` 방식과의 차이점
- **예전 방식 (단순 값):** `private var time = 1500` + `fun getTime() = time`  
  → 호출하는 그 순간의 **고정된 값 1개**만 가져올 수 있습니다.
- **최신 방식 (`_` + `StateFlow`):**  
  → 값이 바뀔 때마다 화면에 자동으로 알림을 쏴주는 **"실시간 방송 파이프라인"**입니다. 방송국 객체 자체가 "송출 버튼이 있는 타입(`MutableStateFlow`)"과 "시청만 가능한 타입(`StateFlow`)"으로 아예 나뉘어 있기 때문에, 안전한 타입 변환(`asStateFlow()`)을 위해 두 변수를 짝지어 둡니다.

---

## 7. ⭐⭐⭐⭐⭐ 안드로이드 화면 단위 완전 정복 (`dp`, `sp`, `px` 등)

스마트폰은 기기마다 화면 크기(인치)와 화소 밀도(DPI)가 제각각이므로, 모든 기기에서 비슷한 물리적 크기로 보이도록 특수 단위를 사용합니다.

### 안드로이드 주요 단위 비교

| 단위 | 풀네임 | 주 사용처 | 사용자 글꼴 크기 설정 반영 여부 |
|---|---|---|---|
| **`dp` (또는 `dip`)** | Density-independent Pixels (밀도 독립 픽셀) | **버튼 크기, 여백(`padding`, `margin`), 뷰의 너비/높이** | ❌ 안 함 (일정한 물리 크기 유지) |
| **`sp`** | Scale-independent Pixels (배율 독립 픽셀) | **글자 크기(`textSize`) 전용** | ⭕ **반영함 (접근성 필수 지원)** |
| **`px`** | Pixels (물리 픽셀) | 거의 사용 안 함 (특수 그래픽/선 긋기) | ❌ 화면 해상도에 따라 크기 널뛰기 발생 |

### 핵심 원칙 (황금률)
1. **버튼, 여백, 상자 크기**는 무조건 **`dp`**를 쓴다! (`padding="24dp"`, `layout_width="220dp"`)
2. **글자 크기(`textSize`)**는 무조건 **`sp`**를 쓴다! (`textSize="16sp"`, `textSize="52sp"`)
3. `px`은 기기마다 버튼이 좁쌀만 해지거나 거대해지므로 XML 레이아웃에서 절대 직접 쓰지 않는다!

---

## 8. ⭐⭐⭐⭐⭐ 코루틴(Coroutine)이란 무엇인가? (`suspend`, `CoroutineScope`, `Dispatchers`, `SupervisorJob`)

### ① 코루틴(Coroutine)의 정확한 정의
- **어원:** **Co**(함께, 협력) + **Routine**(실행할 작업/함수)
- **정의:** **"기다려야 하는 순간에 스레드(일꾼)를 붙잡고 멈춰 있지 않고, 잠시 일시 중단(`suspend`)했다가 준비가 되면 이어서 재개(`resume`)하는 초경량 비동기 작업 단위"**입니다.

### ② 왜 안드로이드에서 코루틴이 필수일까? (스레드와의 차이)
| 구분 | 전통적인 스레드 (`Thread`) | 코루틴 (`Coroutine`) |
|---|---|---|
| **무게 / 비용** | 운영체제(OS)가 직접 관리 → 많이 만들면 메모리 부족/느려짐 | **초경량 작업** → 스레드 1개 위에서 코루틴 수천 개도 가볍게 실행 가능 |
| **대기 방식** | `Thread.sleep(500)` → 스레드 자체가 0.5초간 **완전히 멈춤(차단, Blocking)** | `delay(500)` → **일시 중단(Non-blocking)**하고 스레드를 양보 → 그동안 다른 일 처리 가능 |
| **코드 가독성** | 콜백(Callback) 지옥이 생기기 쉬움 | 위에서 아래로 일반 코드처럼 직관적으로 작성 가능 |

- **쉬운 비유 (카페 바리스타 ☕):**
  - **스레드 방식 (`Thread.sleep`):** 바리스타 1명이 에스프레소가 추출되는 30초 동안 아무것도 안 하고 기계 앞에 멍하니 서서 기다림 (뒤 손님 주문 불가 → 앱 화면 프리징/ANR!)
  - **코루틴 방식 (`suspend` / `delay`):** 바리스타가 추출 버튼을 누른 뒤 **잠시 중단(`suspend`)**하고 그 사이에 다른 손님 주문을 받다가, 추출이 끝나면 다시 돌아와 **이어서 마무리(`resume`)**함!

### ③ 우리 앱에서 코루틴을 쓰는 핵심 키워드 3가지
1. **`suspend fun`:** *"이 함수는 도중에 잠시 멈췄다가(일시 중단) 나중에 이어서 실행될 수 있다"*는 표식 (예: `SettingsRepository.updateSettings()`, `delay()`)
2. **`launch { ... }`:** 새로운 코루틴을 하나 시작(출발)시키는 명령어
3. **`CoroutineScope`:** 시작된 코루틴들을 한 울타리로 묶어, 화면/서비스가 끝날 때 한 번에 취소(`cancel()`)해 메모리 누수를 막는 관리 공간

---

### ④ `CoroutineScope(Dispatchers.Default + SupervisorJob())` 완전 분해
```kotlin
private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
```
한마디로 **"백그라운드 일꾼(코루틴)들이 일할 전용 작업실을 하나 만들고, 작업 장소(`Dispatchers`)와 비상 안전 규칙(`SupervisorJob`)을 지정해 두는 코드"**입니다.

| 조각 | 역할 | 쉬운 비유 |
|---|---|---|
| **`CoroutineScope(...)`** | 코루틴들의 **수명(시작~종료)을 한꺼번에 관리하는 울타리** | 일꾼들이 모여서 일하는 **사무실(작업실)** — 나중에 `serviceScope.cancel()` 한 줄로 안의 모든 일꾼을 한 번에 퇴근시킴 |
| **`Dispatchers.Default`** | 코루틴이 **어느 스레드(일터)에서 실행될지** 결정 | **계산 전용 작업대** (화면이 버벅거리지 않게 메인 UI 스레드가 아닌 백그라운드 CPU 스레드에서 시간 계산 실행) |
| **`SupervisorJob()`** | 자식 코루틴 중 하나에 에러가 났을 때 **다른 코루틴을 보호하는 안전장치** | **칸막이 안전벽** (일반 `Job()`은 직원 1명이 사고 내면 사무실 전체가 셧다운되지만, `SupervisorJob()`은 설정 구독이 실패해도 타이머 루프는 안 죽고 계속 돌아감) |
| **`+` 연산자** | 숫자 덧셈이 아니라 **코루틴 설정 옵션들을 하나로 합치는 결합 기호** | "계산 작업대" + "칸막이 안전벽" 옵션을 합쳐서 작업실 생성 |

> 💡 **참고: 안드로이드의 3대 `Dispatchers` (일터 종류)**
> - `Dispatchers.Main`: 화면(UI) 그리기, 버튼 텍스트 변경 전용
> - `Dispatchers.IO`: 파일 읽기/쓰기(`DataStore`, DB), 네트워크 통신 전용
> - `Dispatchers.Default`: 타이머 계산, 정렬 등 CPU 연산 전용

### ⑤ 왜 `timerJob?.cancel()`을 먼저 할까?
```kotlin
timerJob?.cancel()
timerJob = serviceScope.launch { ... }
```
- **타이머 유령(중복 루프) 방지:** 일꾼 1호가 아직 퇴근하지 않은 상태에서 새 일꾼 2호를 출근시키면, 두 일꾼이 동시에 시간을 깎아 타이머가 2배속으로 줄어드는 버그가 생깁니다. 새 루프를 켜기 전에 옛날 작업(`timerJob`)을 확실히 꺼서 **"언제나 딱 1개의 타이머만 동작"**하도록 보장합니다.
- **`?.` (안전 호출, Safe Call):** 처음 시작할 때는 `timerJob`이 `null`(비어있음)이므로, `null`일 때는 에러를 내지 않고 조용히 넘어가라는 안전장치입니다.

### ⑥ `cancel()`을 해도 데이터가 사라지지 않는 이유
1. **데이터와 일꾼의 분리:** 핵심 데이터(`targetEndTimeMillis`, `_timerState`)는 `timerJob` 내부가 아니라 **`PomodoroTimerService` 클래스의 금고(멤버 변수)**에 따로 저장되어 있습니다. `timerJob`은 단지 0.5초마다 차이를 계산해 전광판을 갱신하는 **시계 초침(모터)**일 뿐이라, 모터를 교체해도 데이터는 1도 사라지지 않습니다.
2. **이중 잠금:** `startTimer()` 맨 첫 줄의 `if (currentState.status == TimerStatus.RUNNING) return` 덕분에 이미 정상 작동 중인 루프는 아예 `cancel()`까지 내려가지도 않습니다.

---

## 9. ⭐⭐⭐⭐ 코틀린 라벨(`@`) 문법: `this@클래스명`과 `return@람다명`

코틀린에서 **`@이름`**은 중첩된 블록 안에서 **"정확히 어느 구역을 가리키는지 이름표(Label)를 붙여 지정"**하는 문법입니다.

### ① `this@클래스명` (한정된 `this` & `inner class`)
```kotlin
class PomodoroTimerService : Service() {
    inner class LocalBinder : Binder() {
        fun getService(): PomodoroTimerService = this@PomodoroTimerService
    }
}
```
- **`inner class`:** 바깥 클래스(`PomodoroTimerService`)의 변수와 함수에 접근할 수 있는 "집 안의 방" 같은 내부 클래스입니다.
- **`this@PomodoroTimerService`:** `LocalBinder` 안에서 그냥 `this`라고 적으면 방 자신(`LocalBinder`)을 가리키므로, *"나 말고 바깥쪽 `PomodoroTimerService` 본체를 가리켜!"*라고 라벨(`@`)로 지정합니다.

### ② `return@함수명` (람다에서 조기 종료하기 — Labeled Return)
```kotlin
private fun showSettingsDialog() {          // 🏠 바깥 함수
    ...
    .setPositiveButton(R.string.action_save) { _, _ ->   // 🚪 안쪽 람다 블록
        if (focus == null || focus <= 0L) {
            Toast.makeText(...).show()
            return@setPositiveButton        // 👈 바깥 함수가 아니라 'setPositiveButton' 블록만 종료!
        }
        // 올바른 숫자일 때만 실행되는 저장 코드...
    }
}
```
- **왜 그냥 `return`이라고 못 쓸까?**
  - 코틀린에서 그냥 `return`은 항상 **가장 가까운 `fun` 함수(`showSettingsDialog()`) 전체를 끝내려는 성질**이 있습니다.
  - 그런데 `setPositiveButton { ... }`은 나중에 사용자가 버튼을 클릭할 때 실행되는 콜백 람다라서, 그 안에서 바깥 `fun`을 `return`할 수 없도록 코틀린이 컴파일 에러로 막아둡니다!
- **해결책:** **`return@setPositiveButton`**이라고 라벨을 붙여 **"바깥 함수 말고, 지금 실행 중인 `setPositiveButton` 람다 블록만 여기서 조용히 빠져나가라!"**고 정확히 지정해 줍니다.

---

## 10. ⭐⭐⭐⭐ 안드로이드 버전 호환성 (`Build.VERSION.SDK_INT`와 `*Compat` 클래스)

### ① 직접 버전 분기 (`Build.VERSION.SDK_INT`)
```kotlin
val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
} else {
    0
}
```
- **`Build.VERSION.SDK_INT`:** 현재 앱이 실행 중인 스마트폰의 안드로이드 숫자 버전 (예: Android 13 = `33`, Android 14 = `34`).
- **`UPSIDE_DOWN_CAKE`:** Android 14 (API 34)의 디저트 코드명.
- **왜 나눌까?** Android 14부터는 포그라운드 서비스 실행 시 용도 타입(`SPECIAL_USE`)을 반드시 넘겨야 하고, 반대로 Android 13에서는 그 상수 자체가 없어 옛날 방식(`0`)을 써야 앱이 튕기지 않기 때문입니다.

### ② `NotificationCompat` 등 AndroidX `*Compat` 클래스의 역할
```kotlin
NotificationCompat.Builder(context, COMPLETE_CHANNEL_ID)
    .setSmallIcon(...)
    .setContentTitle(title)
    .setPriority(NotificationCompat.PRIORITY_HIGH)
    .build()
```
- **어원:** **`Compat`** = **Compatibility (호환성)**
- **무슨 일을 할까?** 안드로이드는 버전이 올라갈 때마다 알림(`Notification`), 서비스(`Service`), 권한(`Context`) API가 조금씩 달라집니다. 매번 개발자가 `if (Build.VERSION.SDK_INT >= ...)` 분기를 수십 줄씩 쓰지 않아도 되도록, **안드로이드X 라이브러리가 내부에서 OS 버전 차이를 자동으로 흡수해 주는 "만능 어댑터(통역기)"**입니다!
- **우리 앱에 이미 쓰고 있는 `*Compat` 형제들:**
  - **`NotificationCompat`:** 모든 안드로이드 버전에서 깨지지 않고 안전하게 상단 알림(`Notification`)을 조립해 주는 도우미
  - **`ServiceCompat`:** `ServiceCompat.startForeground(...)` — Android 14+ 타입 지정과 구버전 호출을 자동으로 맞춰줌
  - **`ContextCompat`:** `ContextCompat.checkSelfPermission(...)`, `startForegroundService(...)` — 권한 확인과 서비스 시작을 안전하게 처리
  - **`AppCompatActivity`:** 최신 Material 3 UI와 기능을 다양한 OS 버전에서 일관되게 쓰게 해주는 기본 Activity 부모 클래스

---

## 11. ⭐⭐⭐⭐ Gradle Sync (`Sync Now`)와 라이브러리·플러그인 스스로 찾는 법

`gradle/libs.versions.toml`이나 `app/build.gradle.kts` 같은 빌드 설정 파일을 수정했을 때 Android Studio 상단에 뜨는 **`Sync Now`** 버튼입니다.

### ① `Sync Now` 한 줄 정의
**"내가 방금 수정한 Gradle 설정(새 라이브러리, ViewBinding, SDK 버전 등)을 Android Studio 편집기와 실제 프로젝트에 반영(동기화)하는 버튼"**입니다.

### ② `Sync Now`를 누르면 뒤에서 일어나는 일
1. **라이브러리 다운로드:** `libs.versions.toml`과 `build.gradle.kts`에 새로 적은 라이브러리(예: `DataStore`, `Room`)를 인터넷(`google()`, `mavenCentral()`)에서 자동으로 내려받습니다.
2. **자동 완성 & 빨간 줄 해제:** Android Studio가 새 라이브러리의 클래스 목록을 읽고 색인(Index)해서, 코틀린 코드에서 `import`와 자동 완성이 되도록 연결합니다.
3. **빌드 기능 코드 생성:** `viewBinding = true` 같은 옵션을 켰을 때 `ActivityMainBinding` 같은 자동 생성 클래스들을 준비합니다.

- **기억할 공식:** `build.gradle.kts`나 `libs.versions.toml`을 고쳤다 ➡️ **무조건 `Sync Now` 클릭!** (상단 코끼리 아이콘 `Sync Project with Gradle Files`를 눌러도 똑같습니다.)

### ③ 혼자서 라이브러리·플러그인을 찾고 `libs.versions.toml`에 옮겨 적는 4가지 공식 방법
1. **Android Developers 공식 Jetpack 사이트 (`developer.android.com/jetpack`):**
   - 기능별(DB → Room, 설정 → DataStore, 비동기 → Coroutines, 화면 이동 → Navigation 등)로 구글이 추천하는 공식 라이브러리, 사용 예제, 최신 버전(Release Notes)을 한눈에 볼 수 있습니다.
2. **공식 라이브러리 창고 (Maven 저장소):**
   - **Google Maven (`maven.google.com`):** `androidx.*`, `com.google.android.material` 등 안드로이드 공식 라이브러리 최신 버전 확인
   - **Maven Central (`central.sonatype.com`) / Gradle Plugin Portal (`plugins.gradle.org`):** `kotlinx-coroutines`, `ksp`, Retrofit, Coil 등 서드파티 라이브러리 및 플러그인 확인
3. **공식 문서 한 줄 → `libs.versions.toml` 변환 공식 (콜론 `:` 3조각 법칙):**
   - 공식 문서에는 보통 `implementation("androidx.room:room-runtime:2.8.5")`처럼 콜론(`:`)으로 이어져 있습니다. 이것을 그대로 3조각(`group` : `name` : `version`)으로 쪼개 넣으면 됩니다!
     ```toml
     [versions]
     room = "2.8.5"
     [libraries]
     androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
     ```
   - `app/build.gradle.kts`에서 꺼내 쓸 때는 **하이픈(`-`)을 점(`.`)으로** 바꾸기만 하면 됩니다: `libs.androidx.room.runtime`
   - 플러그인(`id("com.google.devtools.ksp") version "2.3.16"`)은 `[plugins]`에 `id`와 `version.ref`로 넣고, `alias(libs.plugins.ksp)`로 불러옵니다.
4. **Android Studio 내장 검색 & 업그레이드 알림:**
   - **`File → Project Structure (Ctrl+Alt+Shift+S)` → `Dependencies` / `Suggestions`:** IDE 안에서 직접 라이브러리를 검색하거나, 현재 쓰는 라이브러리의 최신 버전을 바로 확인할 수 있습니다.

---

## 12. ⭐⭐⭐⭐ XML 리소스 표기법: 왜 ID에만 `@+id/...`처럼 `+`가 붙을까?

```xml
android:id="@+id/etFocusMinutes"
android:hint="@string/settings_focus_minutes"
```

### ① 기호 3조각으로 분해하기
| 기호 | 의미 | 설명 |
|---|---|---|
| **`@`** | **"리소스 참조"** | "안드로이드 리소스 번호표(`R` 파일)를 찾겠다"는 시작 신호 |
| **`+`** | **"새로 등록(추가)!"** | **`R.id` 명부에 이 이름이 없으면 지금 새로 만들어 등록해 줘!** 라는 뜻 |
| **`id/etFocusMinutes`** | **종류 / 이름** | `id` 종류의 `etFocusMinutes`라는 고유 이름표 |

### ② `@string/...`에는 `+`가 없는데 왜 `@+id/...`에만 `+`가 붙을까?
- **`@string/settings_focus_minutes`:** 이미 `strings.xml` 파일에 미리 만들어 둔 글자를 **"꺼내 쓰기(참조)"**만 하므로 `+`가 없습니다.
- **`@+id/etFocusMinutes`:** ID는 따로 `ids.xml` 파일을 만들어 등록하지 않고, **레이아웃 XML에서 뷰를 그리는 그 자리에서 즉석으로 이름표를 새로 생성(`+`)**하기 때문입니다!
- **결론:**
  - **`@+id/이름`:** *"이 이름의 ID를 `R.id` 명부에 새로 만들어서(이미 있으면 재사용) 이 뷰에 붙여줘!"* (주로 `android:id` 속성에 사용)
  - **`@id/이름`:** *"이미 다른 뷰에 만들어 둔 ID를 찾아서 참조만 할게!"* (예: 다른 뷰의 위치를 기준으로 배치할 때 `layout_below="@id/tvPhase"`)

---

## 13. ⭐⭐⭐⭐ `inflate(layoutInflater)`란 무엇인가? (XML을 실제 화면 부품으로 부풀리기)

```kotlin
binding = ActivityMainBinding.inflate(layoutInflater)
val dialogBinding = DialogSettingsBinding.inflate(layoutInflater)
```

### ① 단어의 뜻과 비유 🎈
- **inflate (부풀리다):** 바람 빠진 풍선이나 접힌 튜브에 공기를 불어넣어 **입체 실물로 부풀리는 것**을 뜻합니다.
- **XML 파일 (`dialog_settings.xml`):** 아직 화면에 띄울 수 없는 **납작한 종이 설계도(텍스트 파일)**에 불과합니다.
- **`layoutInflater` (공기 주입기):** `Activity`가 기본으로 들고 있는 조립 도구로, XML 텍스트를 읽어서 실제 메모리 속 **`TextInputEditText`, `MaterialSwitch` 같은 진짜 코틀린 View 객체**로 만들어 줍니다.

### ② `DialogSettingsBinding.inflate(layoutInflater)`가 하는 일 3단계
1. `dialog_settings.xml` 설계도를 읽는다.
2. `layoutInflater`를 이용해 안의 입력칸과 스위치들을 실제 화면 부품(View 객체)으로 **부풀려(생성)** 조립한다.
3. 조립된 전체 화면(`dialogBinding.root`)과 각 부품의 지름길(`dialogBinding.etFocusMinutes`, `dialogBinding.switchAutoStart` 등)을 **`dialogBinding` 상자 하나에 담아 돌려준다!**

### ③ 그 다음 단계 (화면에 붙이기)
부풀려 놓기만 하면 메모리 속에만 있고 아직 눈에는 안 보입니다.
- 메인 화면: `setContentView(binding.root)` → 액티비티 화면에 장착!
- 팝업 화면: `.setView(dialogBinding.root)` → 다이얼로그 창에 장착!

---

## 14. ⭐⭐⭐ `.coerceAtLeast(0L)`와 실시간 남은 시간 재계산

```kotlin
val pausedRemaining = (targetEndTimeMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
```
- **재계산 이유:** 루프가 0.5초(500ms)마다 돌기 때문에, 사용자가 그 중간 애매한 타이밍에 일시정지를 눌러도 **목표 종료 시각 - 현재 시각**을 즉시 계산하면 밀리초 단위의 오차도 없이 정확한 남은 시간을 저장할 수 있습니다.
- **`.coerceAtLeast(0L)`:** "최소한 0 이상으로 강제 제한한다"는 코틀린 함수입니다. 타이머가 0에 닿기 직전 미세한 차이로 음수(예: `-5L`)가 계산되더라도 안전하게 `0L`로 보정해 줍니다.

---

## 15. ⭐⭐⭐ 문자열 포맷팅 기호 (`%1$d`, `%1$s`)의 의미와 사용 이유

```xml
<string name="completed_cycles_format">완료한 집중: %1$d회</string>
<string name="notification_timer_running">%1$s 남음</string>
```

### ① 기호의 분해
- **`%`**: "여기에 나중에 변수 값을 끼워 넣을 거야"라는 시작 표시.
- **`1$`**: "넘겨준 재료 중 **1번째 재료**를 여기에 넣어줘"라는 순번(Index).
- **`d` (Decimal / 정수)**: 10진수 숫자(`Int`, `Long`)가 들어올 자리.
- **`s` (String / 문자열)**: 글자(문자열)가 들어올 자리.

### ② 어디에 쓸까?
코틀린 코드에서 안드로이드 리소스를 불러올 때 두 번째 인자로 값을 넘겨줍니다:
```kotlin
// state.completedFocusCount가 3이라면 -> "완료한 집중: 3회"로 완성됨!
getString(R.string.completed_cycles_format, state.completedFocusCount)
```

### ③ 왜 문자열에 숫자를 하드코딩하거나 `+`로 이어붙이지 않고 포맷 기호를 쓸까?
1. **다국어 번역(현지화, Localization) 시 어순 변경 대응:**
   - 한국어: `"집중 3회 완료"` (`%1$d`가 앞)
   - 영어: `"Completed 3 cycles"` (`%1$d`가 중간)
   - `%1$d`처럼 번호가 붙어 있으면 각 나라의 언어 파일(`values-en/strings.xml` 등)에서 개발자 코드를 손대지 않고도 숫자의 위치를 자유롭게 바꿀 수 있습니다.
2. **화면과 데이터의 분리:** 문장의 틀은 `strings.xml`에 모아두고, 코드에서는 순수한 데이터 숫자만 주입하므로 유지보수가 아주 쉬워집니다.

---

## 16. ⭐⭐⭐ 람다에서 쓰지 않는 매개변수 무시 기호 (`{ _, _ -> }`)

```kotlin
// 원래 모습 (안드로이드가 2개의 값을 넘겨줌)
.setPositiveButton(R.string.action_save) { dialog, which ->
    // 여기서 dialog와 which 변수를 한 번도 안 씀!
}

// 안 쓰는 값을 밑줄(_)로 처리한 코틀린 표준 문법
.setPositiveButton(R.string.action_save) { _, _ ->
    // 필요한 저장 코드만 깔끔하게 작성!
}
```

### ① 왜 `_`가 2개(`_, _`)일까?
- `.setPositiveButton`의 클릭 콜백은 안드로이드가 원래 **재료 2개**(`dialog: DialogInterface` 팝업 객체, `which: Int` 몇 번째 버튼인지 번호)를 무조건 넘겨주도록 설계되어 있습니다.
- 그런데 우리는 "저장" 버튼 클릭 시 `dialog`나 `which` 변수를 쓸 일이 없고 `dialogBinding`의 입력값만 읽으면 됩니다.
- 코틀린에서는 **람다(`{ ... -> ... }`)에서 넘겨받지만 코드 안에서 사용하지 않을 매개변수 이름을 `_`로 대체**할 수 있습니다.
- 이렇게 쓰면 Android Studio의 *"사용하지 않는 변수(Unused parameter)"* 경고가 사라지고, 다른 사람이 읽을 때도 **"아, 이 2개 재료는 안 쓰는구나!"**라고 한눈에 파악할 수 있습니다.

### ② 주의: 지난번 `_timerState`의 `_`와는 다른 용도!
- **`_timerState` (이름 앞 밑줄):** 개발자들끼리의 약속(관례) — *"내부 전용 수정 가능 원본 변수"*
- **`{ _, _ -> }` (이름 대신 밑줄 단독):** 코틀린 언어의 공식 문법 — *"안 쓰는 매개변수 무시하기"*

---

## 17. ⭐⭐⭐ 코틀린 `to` 중위 함수와 `Pair` 구조 분해 (`val (title, body) = ...`)

```kotlin
val (title, body) = if (completedPhase == PomodoroPhase.FOCUS) {
    context.getString(R.string.notification_focus_completed_title) to
        context.getString(R.string.notification_focus_completed_body, nextPhaseName)
} else {
    context.getString(R.string.notification_break_completed_title) to
        context.getString(R.string.notification_break_completed_body)
}
```

### ① `to`의 정체: 값 2개를 묶어 `Pair`로 만드는 중위(Infix) 함수
- `A to B`는 `Pair(A, B)`와 **100% 똑같은 코드**입니다.
- 코틀린에서는 **`infix` 함수**라서 점(`.`)과 괄호(`()`)를 생략하고 마치 영어 문장처럼 `A to B`로 읽기 쉽게 쓸 수 있습니다. (원래는 `A.to(B)`와 동일)

### ② 자주 쓰이는 2가지 대표 사용처
1. **`if` / `when`에서 값 2개를 한꺼번에 돌려받고 풀 때 (구조 분해 선언):**
   - `val (title, body) = "제목" to "내용"` → `title`에는 `"제목"`, `body`에는 `"내용"`이 자동으로 들어갑니다.
2. **`Map`(키-값 사전)을 만들 때:**
   - `val scores = mapOf("국어" to 90, "수학" to 100)`


