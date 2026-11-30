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
- **`IBinder` (통신 케이블 플러그):** `Activity`(화면)가 `Service`(일꾼)와 직접 연결(Bind)해서 함수를 부르고 싶을 때, 서비스가 바깥으로 건네주는 접속 단자 규격입니다.
- **`override` (부모 규칙 재정의):** 안드로이드 기본 `Service`가 정해둔 기본 동작(예: `onBind`가 기본적으로 `null`을 반환)을 *"내가 만든 전용 플러그(`binder`)를 돌려주도록 덮어쓰겠다!"*고 선언하는 키워드입니다.

---

## 2. ⭐⭐⭐⭐⭐ `val` 우선 원칙과 자료형 생략 (타입 추론)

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
- **`var`:** 값이 계속 바뀔 수 있는 변수 (재대입 가능)
- **`val`:** 한 번 값을 넣으면 절대 바꿀 수 없는 변수 (읽기 전용)
- **왜 대부분 `val`을 쓸까?**
  1. 실수로 다른 코드가 값을 덮어쓰는 **버그를 원천 차단**합니다.
  2. 백그라운드와 화면(멀티스레드)이 동시에 데이터를 볼 때 **데이터가 꼬이지 않고 안전**합니다.
  3. 코드를 읽는 사람이 *"이 값은 중간에 안 바뀌겠구나"* 하고 안심할 수 있습니다.

---

## 3. ⭐⭐⭐⭐⭐ `_` (백킹 프로퍼티) 관례와 예전 `private` + `Getter` 방식의 차이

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

## 4. ⭐⭐⭐⭐ 코루틴 `timerJob?.cancel()`의 이유와 데이터 안전성

```kotlin
timerJob?.cancel()
timerJob = serviceScope.launch { ... }
```

### ① 왜 `cancel()`을 먼저 할까?
- **타이머 유령(중복 루프) 방지:** 일꾼 1호가 아직 퇴근하지 않은 상태에서 새 일꾼 2호를 출근시키면, 두 일꾼이 동시에 시간을 깎아 타이머가 2배속으로 줄어드는 버그가 생깁니다. 새 루프를 켜기 전에 옛날 작업(`timerJob`)을 확실히 꺼서 **"언제나 딱 1개의 타이머만 동작"**하도록 보장합니다.
- **`?.` (안전 호출, Safe Call):** 처음 시작할 때는 `timerJob`이 `null`(비어있음)이므로, `null`일 때는 에러를 내지 않고 조용히 넘어가라는 안전장치입니다.

### ② `cancel()`을 해도 데이터가 사라지지 않는 이유
1. **데이터와 일꾼의 분리:** 핵심 데이터(`targetEndTimeMillis`, `_timerState`)는 `timerJob` 내부가 아니라 **`PomodoroTimerService` 클래스의 금고(멤버 변수)**에 따로 저장되어 있습니다. `timerJob`은 단지 0.5초마다 차이를 계산해 전광판을 갱신하는 **시계 초침(모터)**일 뿐이라, 모터를 교체해도 데이터는 1도 사라지지 않습니다.
2. **이중 잠금:** `startTimer()` 맨 첫 줄의 `if (currentState.status == TimerStatus.RUNNING) return` 덕분에 이미 정상 작동 중인 루프는 아예 `cancel()`까지 내려가지도 않습니다.

---

## 5. ⭐⭐⭐⭐ 한정된 `this` 문법 (`this@PomodoroTimerService`)과 `inner class`

```kotlin
class PomodoroTimerService : Service() {
    inner class LocalBinder : Binder() {
        fun getService(): PomodoroTimerService = this@PomodoroTimerService
    }
}
```
- **`inner class`:** 바깥 클래스(`PomodoroTimerService`)의 변수와 함수에 접근할 수 있는 "집 안의 방" 같은 내부 클래스입니다.
- **`this@클래스명` (Qualified `this`):**
  - `LocalBinder` 안에서 그냥 `this`라고만 적으면 **방 자신(`LocalBinder`)**을 가리킵니다.
  - 우리가 돌려줘야 할 것은 방이 아니라 **집 본체(`PomodoroTimerService`)**이므로, *"바깥쪽에 있는 `PomodoroTimerService`의 `this`를 가져와!"*라고 라벨(`@`)을 붙여 정확히 지정해 주는 문법입니다.

---

## 6. ⭐⭐⭐⭐ 안드로이드 버전 분기 (`Build.VERSION.SDK_INT`)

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

---

## 7. ⭐⭐⭐ `.coerceAtLeast(0L)`와 실시간 남은 시간 재계산

```kotlin
val pausedRemaining = (targetEndTimeMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
```
- **재계산 이유:** 루프가 0.5초(500ms)마다 돌기 때문에, 사용자가 그 중간 애매한 타이밍에 일시정지를 눌러도 **목표 종료 시각 - 현재 시각**을 즉시 계산하면 밀리초 단위의 오차도 없이 정확한 남은 시간을 저장할 수 있습니다.
- **`.coerceAtLeast(0L)`:** "최소한 0 이상으로 강제 제한한다"는 코틀린 함수입니다. 타이머가 0에 닿기 직전 미세한 차이로 음수(예: `-5L`)가 계산되더라도 안전하게 `0L`로 보정해 줍니다.

---

## 8. ⭐⭐⭐ 문자열 포맷팅 기호 (`%1$d`, `%1$s`)의 의미와 사용 이유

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

## 9. ⭐⭐⭐⭐⭐ 안드로이드 화면 단위 완전 정복 (`dp`, `sp`, `px` 등)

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


