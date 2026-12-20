# Pomodoro-timer 🍅

포모도로 기법(Pomodoro Technique)을 기반으로 설계된 네이티브 안드로이드 시간 관리 애플리케이션입니다.  
백그라운드 환경 및 기기 절전 모드(Doze)에서도 시간 오차 없이 안정적으로 동작하는 것을 핵심 목표로 합니다.

---

## 📌 주요 기능

### 핵심 기능 (MVP)
- **표준 포모도로 사이클:** 25분 집중(Focus) → 5분 짧은 휴식(Short Break)을 4회 반복 후 → 15~30분 긴 휴식(Long Break) 자동/수동 전환
- **타이머 제어:** 시작, 일시정지, 초기화(정지), 현재 세션 건너뛰기 지원
- **백그라운드 타이머 유지:** `Foreground Service` 및 `SystemClock.elapsedRealtime()` 기반 시간 계산으로 앱 종료(백그라운드 전환) 및 화면 꺼짐 상태에서도 정확한 카운트다운 보장
- **알림 및 피드백:** 세션 종료 시 상단 헤드업 알림(Push Notification), 알람음, 진동 피드백 제공

### 확장 및 고도화 기능 (예정)
- **사용자 커스터마이징:** 집중 시간, 짧은/긴 휴식 시간, 긴 휴식 주기 설정 및 자동 전환 옵션 (`DataStore` 영구 저장)
- **할 일(To-Do) 및 통계:** 작업별 소모 세션 기록 및 일간/주간 집중 시간 리포트 제공

---

## 🛠 기술 스택 및 빌드 환경

### SDK 및 언어
- **Language:** Kotlin / Java 11 (`JavaVersion.VERSION_11`)
- **Min SDK:** 33 (Android 13 / Tiramisu 이상)
- **Target / Compile SDK:** 37

### 빌드 도구
- **Android Gradle Plugin (AGP):** 9.5.2
- **Gradle Wrapper:** 9.6.0
- **Dependency Management:** Gradle Version Catalog (`gradle/libs.versions.toml`)
- **Build Optimization:** Gradle Configuration Cache 활성화 (`org.gradle.configuration-cache=true`)

### 주요 라이브러리
- `androidx.core:core-ktx:1.19.1`
- `androidx.appcompat:appcompat:1.8.0`
- `com.google.android.material:material:1.14.0` (Material Design 3 컴포넌트)
- **Test:** `junit:junit:4.13.2`, `androidx.test.ext:junit:1.3.0`, `androidx.test.espresso:espresso-core:3.7.0`

---

## 📂 패키지 구조

```text
com.example.pomodoro_timer
├── ui/          # Activity, Fragment, ViewModel, 커스텀 뷰 (ViewBinding 기반)
├── service/     # PomodoroTimerService (Foreground Service) 및 알림(Notification) 헬퍼
├── domain/      # 타이머 상태 머신(Idle, Running, Paused, Finished) 및 사이클 계산 로직
└── data/        # 사용자 설정(DataStore) 및 세션 기록(Room) 저장소
```

---

# Pomodoro-timer 🍅 (日本語)

ポモドーロ・テクニック（Pomodoro Technique）に基づいて設計されたネイティブ Android 時間管理アプリケーションです。  
バックグラウンド環境や端末の省電力モード（Doze）下でも時間誤差なく安定して動作することを主な目標としています。

---

## 📌 主な機能

### コア機能（MVP）
- **標準ポモドーロサイクル:** 25分集中（Focus）→ 5分短い休憩（Short Break）を4回繰り返した後 → 15〜30分長い休憩（Long Break）へ自動／手動切替
- **タイマー操作:** 開始、一時停止、リセット（停止）、現在のセッションをスキップ
- **バックグラウンドでの正確なカウント:** `Foreground Service` と `SystemClock.elapsedRealtime()` に基づく時間計算により、バックグラウンド遷移時や画面消灯時でも誤差のないカウントダウンを保証
- **通知およびフィードバック:** セッション終了時にヘッドアップ通知（Push Notification）、通知音、バイブレーションによるフィードバックを提供

### 拡張・高度化機能（予定／進行中）
- **ユーザーカスタマイズ:** 集中時間、短い／長い休憩時間、長い休憩までのサイクル数、次セッション自動開始オプション（`DataStore` による永続化）
- **To-Do および統計機能:** タスク別の消費セッション記録および日次／週次の集中時間レポート表示

---

## 🛠 技術スタックおよびビルド環境

### SDK・言語
- **Language:** Kotlin / Java 11 (`JavaVersion.VERSION_11`)
- **Min SDK:** 33（Android 13 / Tiramisu 以上）
- **Target / Compile SDK:** 37

### ビルドツール
- **Android Gradle Plugin (AGP):** 9.5.3
- **Gradle Wrapper:** 9.6.0
- **Dependency Management:** Gradle Version Catalog (`gradle/libs.versions.toml`)
- **Build Optimization:** Gradle Configuration Cache 有効化 (`org.gradle.configuration-cache=true`)

### 主なライブラリ
- `androidx.core:core-ktx`
- `androidx.appcompat:appcompat:1.8.0`
- `com.google.android.material:material:1.14.0`（Material Design 3 コンポーネント）
- `androidx.lifecycle:lifecycle-service`, `androidx.lifecycle:lifecycle-viewmodel-ktx`
- `org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0`
- `androidx.datastore:datastore-preferences:1.3.0`
- **Test:** `junit:junit:4.13.2`, `androidx.test.ext:junit:1.3.0`, `androidx.test.espresso:espresso-core:3.7.0`

---

## 📂 パッケージ構成

```text
com.example.pomodoro_timer
├── ui/          # Activity、Fragment、ViewModel、カスタムビュー（ViewBinding ベース）
├── service/     # PomodoroTimerService（Foreground Service）および通知ヘルパー
├── domain/      # タイマー状態マシン（Idle, Running, Paused, Finished）およびサイクル計算ロジック
└── data/        # ユーザー設定（DataStore）およびセッション履歴（Room）リポジトリ
```

---

## 📚 関連ドキュメント（日本語）
- アーキテクチャ設計・学習ガイド: [`ARCHITECTURE-ja.MD`](./ARCHITECTURE-ja.MD)
- Android & Kotlin コア概念ノート: [`android-kotlin-study-notes-ja.md`](./android-kotlin-study-notes-ja.md)

