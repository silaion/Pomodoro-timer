# Pomodoro-timer アーキテクチャ設計および学習ガイド

> **基準日:** 2026-12-10（v1.0 MVP — フェーズ2 メイン UI および Foreground Service 連携完了時点）  
> **ドキュメントの目的:**
> 1. 現時点（MVP）のアプリ全体の設計・構成を記録し、**アプリ完成後（フェーズ3〜4適用後）にどれだけ改善されたかをビフォー／アフターで比較**するための基準点（Baseline）とする
> 2. 今後、**別の Android アプリを新規開発する際にもそのまま参考にできる汎用的なアーキテクチャ学習資料**として活用する

---

# Part 1. 現時点のアプリ（v1.0 MVP）のアーキテクチャスナップショット

## 1. 技術スタックおよびビルド構成

| 項目 | 現在の構成 | 選定理由 |
|---|---|---|
| **言語 / JVM** | Kotlin / Java 11 | Null 安全性、コルーチン、`data class` などモダン Android の標準 |
| **SDK 範囲** | `minSdk = 33`, `compileSdk = 37`, `targetSdk = 37` | Android 13+ 通知権限および Android 14+ Foreground Service ポリシーに準拠 |
| **ビルドシステム** | AGP `9.5.3` / Gradle `9.6.0` / Version Catalog (`libs.versions.toml`) | 依存関係バージョンの一元管理と Configuration Cache による高速化 |
| **UI 技術** | XML レイアウト + Material Design 3 + `ViewBinding` | 安定した標準 View システムの習得と型安全なビュー参照 |
| **非同期 / 状態管理** | Kotlin Coroutines + `StateFlow` + `repeatOnLifecycle` | ライフサイクルに安全なリアルタイム UI 状態購読 |
| **バックグラウンド実行** | `Service`（Started + Bound ハイブリッド Foreground Service） | 画面消灯時やバックグラウンド遷移時でもタイマーを維持 |

---

## 2. パッケージ階層構成（v1.0 基準）

```text
app/src/main/java/com/example/pomodoro_timer/
├── domain/                          # [頭脳] 純粋なビジネスルール・状態モデル（Android 依存 0%）
│   ├── PomodoroPhase.kt             # セッション種別（FOCUS 25分, SHORT_BREAK 5分, LONG_BREAK 15分）
│   ├── PomodoroTimerState.kt        # タイマー状態スナップショット（data class）と動作状態（TimerStatus）
│   └── PomodoroCycleManager.kt      # セッション時間計算と4回集中後の長い休憩への遷移ルール
│
├── service/                         # [心臓] バックグラウンド実行エンジンと通知管理
│   ├── PomodoroTimerService.kt      # Foreground Service、elapsedRealtime 精密計算、StateFlow 保持
│   └── PomodoroNotificationHelper.kt# 通知チャンネル作成、状態別通知の生成・更新、MM:SS フォーマット
│
├── ui/                              # [顔] 画面表示とユーザー入力の伝達
│   └── MainActivity.kt              # ViewBinding、権限リクエスト、Service バインド、StateFlow 購読・描画
│
└── (data/)                          # [倉庫 - フェーズ3〜4で追加予定] DataStore 設定・Room 統計リポジトリ

app/src/main/res/
├── layout/activity_main.xml         # 円形プログレスバー + 残り時間 + 操作ボタン UI
├── values/strings.xml               # 画面および通知の文字列リソース（ハードコード禁止）
├── values/themes.xml                # Material 3 ライトテーマ
└── values-night/themes.xml          # Material 3 ダークテーマ

app/src/test/java/com/example/pomodoro_timer/
└── domain/PomodoroCycleManagerTest.kt # JUnit4 純粋ユニットテスト（JVM 上で1秒以内に実行可能）
```

---

## 3. レイヤー間の依存構造（Architecture Diagram）

本アプリは **UI → Service → Domain** の一方向のみに依存するクリーンなレイヤード構造を採用しています。  
特に `domain` レイヤーは Android フレームワーク（`android.*`）を一切 import しない **純粋な Kotlin コード** として保たれています。

```mermaid
flowchart TD
    subgraph UI["ui/ レイヤー（画面・入力）"]
        MA["MainActivity\n(ViewBinding + 権限リクエスト)"]
        XML["activity_main.xml\n(Material 3 UI)"]
        MA -->|ViewBinding| XML
    end

    subgraph SERVICE["service/ レイヤー（バックグラウンドエンジン）"]
        PTS["PomodoroTimerService\n(Foreground Service + StateFlow)"]
        PNH["PomodoroNotificationHelper\n(NotificationChannel + Builder)"]
        PTS --> PNH
    end

    subgraph DOMAIN["domain/ レイヤー（純粋 Kotlin ルール）"]
        PCM["PomodoroCycleManager\n(サイクル遷移ルール)"]
        STATE["PomodoroTimerState\n(イミュータブル状態モデル)"]
        PHASE["PomodoroPhase\n(セッション種別 Enum)"]
        PCM --> STATE
        STATE --> PHASE
    end

    MA -- "1. 開始命令 (startForegroundService + Intent)" --> PTS
    MA -- "2. 接続・制御 (bindService + LocalBinder)" --> PTS
    PTS -. "3. リアルタイム状態配信 (StateFlow<PomodoroTimerState>)" .-> MA
    PTS --> PCM
    PTS --> STATE
```

---

## 4. コア動作フロー（単方向データフロー：UDF）

ユーザーがボタンを押した際、データが一方向に循環する流れを示しています。

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant UI as MainActivity (UI)
    participant Svc as PomodoroTimerService (Engine)
    participant Dom as PomodoroCycleManager (Domain)
    participant Noti as NotificationHelper (System UI)

    User->>UI: 「開始」ボタンをタップ
    UI->>UI: POST_NOTIFICATIONS 権限確認・リクエスト
    UI->>Svc: startForegroundService(ACTION_START)
    Svc->>Svc: targetEndTimeMillis = elapsedRealtime() + remainingMillis
    Svc->>Noti: startForeground() + ステータスバー常駐通知を表示

    loop 500ms 周期 (Coroutines)
        Svc->>Svc: remaining = targetEndTimeMillis - elapsedRealtime()
        alt remaining > 0
            Svc->>Svc: _timerState.value = copy(remainingMillis)
            Svc->>Noti: updateNotification(updated)
            Svc-->>UI: StateFlow 自動発行 -> updateUi(state)
        else remaining <= 0 (セッション終了)
            Svc->>Dom: moveToNextPhase(currentState, isCompleted = true)
            Dom-->>Svc: 次セッション状態を返却（4回目なら LONG_BREAK）
            Svc->>Svc: _timerState.value = nextState.copy(FINISHED)
            Svc->>Noti: 通知更新 & stopForeground()
            Svc-->>UI: StateFlow 自動発行 -> updateUi(state)
        end
    end
```

---

## 5. タイマー状態マシン（State Machine）

[`TimerStatus`](app/src/main/java/com/example/pomodoro_timer/domain/PomodoroTimerState.kt) の4つの状態遷移構造です。

```mermaid
stateDiagram-v2
    [*] --> IDLE : アプリ初回起動 / リセット
    IDLE --> RUNNING : 開始ボタン (startTimer)
    RUNNING --> PAUSED : 一時停止ボタン (pauseTimer)
    PAUSED --> RUNNING : 再開ボタン (startTimer)
    RUNNING --> IDLE : リセット (resetTimer) / スキップ (skipPhase)
    PAUSED --> IDLE : リセット (resetTimer) / スキップ (skipPhase)
    RUNNING --> FINISHED : 残り時間 0 到達 (onPhaseCompleted)
    FINISHED --> RUNNING : 開始ボタン (次セッション開始)
    FINISHED --> IDLE : リセット / スキップ
```

---

## 6. 現構成（v1.0）の課題と今後の改善比較表

> アプリ全体（フェーズ3〜4）が完成した際、右側の列と照らし合わせて設計がどのように進化したかを比較するための表です。

| 比較項目 | 現在 v1.0（フェーズ2完了時点） | 今後の改善目標（フェーズ3〜4完了後に比較） |
|---|---|---|
| **設定の永続化** | 25/5/15分、4サイクル固定（再起動で初期化） | `DataStore` による永続化 + 設定変更 UI + 次セッション自動開始オプション |
| **セッション終了フィードバック** | 静かに `FINISHED` 状態へ遷移（音・振動なし） | `IMPORTANCE_HIGH` ヘッドアップ通知 + 通知音 + バイブレーション |
| **UI と状態の分離** | `MainActivity` が `PomodoroTimerService` に直接バインド | 必要に応じて `ViewModel` や Repository 層を導入し、画面回転・設定状態を分離 |
| **データ永続性（`data/`）** | `data/` パッケージ未実装（メモリ状態のみ） | `DataStore`（設定）+ `Room`（完了セッション統計・日次／週次記録） |
| **コルーチンスコープ管理** | `CoroutineScope(Dispatchers.Default + Job())` 手動生成（`onDestroy` で `timerJob` のみキャンセル） | `SupervisorJob()` や `serviceScope.cancel()` / `LifecycleService` 適用でリークを根本防止 |
| **テスト範囲** | `PomodoroCycleManagerTest`（ドメインルールのユニットテスト） | 設定・統計 Repository や状態遷移シナリオのテストへ拡張 |

---

# Part 2. 他の Android アプリ開発にも応用できる設計の重要原則

本プロジェクトで実践している設計手法はポモドーロタイマー固有のものではなく、**モダンな Android アプリ開発全般に共通する黄金律**です。

---

## 原則 1. 関心事の分離（Separation of Concerns, SoC）

すべてのコードを1つのファイル（`MainActivity.kt`）に詰め込むと、最初は速く書けても機能が3つ増えただけでスパゲッティコード化し、1か所直すたびに別の箇所が壊れるようになります。

### パッケージの役割分担基準（別アプリにもそのまま適用可能）
1. **`domain/`（ビジネスルール — 頭脳）**
   - **原則:** `import android.*` を極力使わない **純粋な Kotlin コード** で記述する。
   - **利点:** エミュレータを起動せずとも、PC 上の JUnit で1秒以内にロジックのバグを検証できる。
   - **例:** EC アプリの割引計算、家計簿アプリの月次集計ロジック、ポモドーロの4回目長い休憩判定。
2. **`data/`（データ保存・通信 — 倉庫）**
   - **原則:** データの取得元（ローカル `DataStore`、`Room` DB、リモート API）を隠蔽し、シンプルな `Repository` 窓口のみを提供する。
   - **利点:** 保存先を `SharedPreferences` → `DataStore` → サーバー同期へ変更しても、UI 側のコードを書き換える必要がない。
3. **`service/`（バックグラウンド実行 — 心臓）**
   - **原則:** 画面が閉じられても継続すべき処理（タイマー、音楽再生、GPS 追跡、ファイルアップロードなど）のみを分離する。
4. **`ui/`（画面表示・入力 — 顔）**
   - **原則:** 画面側では **計算しない**！受け取った状態を描画するだけ（`updateUi`）に専念し、ボタン押下時は命令を伝達するだけにする。

---

## 原則 2. 単一信頼できる情報源（SSOT）と単方向データフロー（UDF）

> **Single Source of Truth（SSOT）:**  
> 「特定のデータ（例：現在の残り時間）の本物の原本は、アプリ全体で **ただ1か所のみ** に存在するべきである。」

- **悪い設計:** `MainActivity` にも `remainingSeconds` 変数があり、`Service` にも別の `remainingSeconds` 変数があるため、値が食い違うバグが発生する。
- **良い設計（本アプリ）:**
  - 原本は `PomodoroTimerService` の `_timerState` のみ！
  - **状態（State）は下から上へ流れる:** `Service (StateFlow)` → `MainActivity (updateUi)`
  - **イベント（Event）は上から下へ流れる:** `MainActivity（ボタン押下）` → `Service (startTimer / pauseTimer)`
- **イミュータブルデータ（`data class` + `val` + `copy()`）:** 状態を直接書き換えず `currentState.copy(status = ...)` で新しいスナップショットを発行することで、マルチスレッド競合や予期せぬ UI 破綻を防止できる。

---

## 原則 3. バックグラウンド精密タイマーパターン（`elapsedRealtime` vs 単純減算）

時間を計測するアプリ（タイマー、ストップウォッチ、ワークアウトアプリなど）で初心者が最も陥りやすい落とし穴と正解です。

| 方式 | 動作原理 | 問題点 / メリット |
|---|---|---|
| ❌ **単純減算方式**（`1秒ごとに time -= 1`） | `delay(1000)` 後に変数から1ずつ引く | 省電力モード（Doze）や CPU 負荷により1秒が1.2秒・3秒に伸び、**深刻な時間誤差が蓄積**する |
| ❌ **現在時刻基準**（`System.currentTimeMillis()`） | 端末時計の時刻で終了予定時刻を計算 | タイムゾーン変更や手動での時計変更が行われると、**タイマーが突然終了したり数時間延びたりする** |
| ✅ **起動経過時間基準**（`SystemClock.elapsedRealtime()`） | 開始時に `終了時刻 = elapsedRealtime() + 残り時間` を記録し、毎回 `終了時刻 - elapsedRealtime()` で算出 | システム時計の変更や Doze モードに影響されず、**常に誤差ほぼ0の正確な残り時間**を保証！ |

---

## 原則 4. Started Service + Bound Service ハイブリッドパターン

Android の `Service` には2つの起動・接続形態があり、本アプリのように **バックグラウンド生存 ＋ リアルタイム画面連携** の両方が必要な場合は2つを組み合わせます。

1. **`startForegroundService()`（Started モード）:**
   - 役割：画面消灯やアプリ終了後も **Service 自身が生き残り続ける** ようにする（常駐通知が必須）。
2. **`bindService()` / `unbindService()`（Bound モード）:**
   - 役割：画面（`MainActivity`）が表示されている間（`onStart` 〜 `onStop`）、Service の `StateFlow` や制御メソッドへ **直接接続** して画面をリアルタイム更新する。
3. **組み合わせによる効果:**
   - 画面を閉じると `onStop()` で `unbindService()` により UI 購読だけを安全に解除（バッテリー・メモリ節約）しつつ、`startForegroundService()` で起動したタイマー本体はバックグラウンドで正確に動作し続ける。

---

## 原則 5. ライフサイクルに安全な非同期購読

画面が見えていない状態でも UI を描画し続けると、バッテリー浪費やメモリリーク・クラッシュの原因になります。

```kotlin
lifecycleScope.launch {
    repeatOnLifecycle(Lifecycle.State.STARTED) {
        service.timerState.collect { state ->
            updateUi(state)
        }
    }
}
```
- **`lifecycleScope`:** Activity が完全に破棄（`onDestroy`）されると自動でコルーチンをキャンセル。
- **`repeatOnLifecycle(Lifecycle.State.STARTED)`:** 画面が表示された（`onStart`）瞬間に購読を開始し、バックグラウンドへ回った（`onStop`）瞬間に自動で一時停止する。再びアプリに戻ると自動で購読を再開する。

---

## 原則 6. 新規 Android アプリ開発時のアーキテクチャチェックリスト

別の Android アプリをゼロから始める際、以下の順で確認すると堅牢な構成でスタートできます。

- [ ] **1. ビルド環境整備:** `libs.versions.toml` で依存バージョンを一元管理し、`viewBinding`（または Compose）を有効化
- [ ] **2. ドメイン先行設計:** 画面（XML）を描く前に「アプリのコア状態（`State` data class）とルール（`domain/`）は何か？」を定義し、JUnit ユニットテストを作成
- [ ] **3. 文字列・単位リソース原則:** ユーザー表示文言は `strings.xml` へ分離し、寸法は `dp`・文字サイズは `sp` を徹底
- [ ] **4. 状態フロー設計:** 原本状態は `_state`（`MutableStateFlow`, `private`）で隠蔽し、外部へは読み取り専用の `state`（`StateFlow`）のみ公開
- [ ] **5. 権限と最新 OS ポリシー確認:** `minSdk` / `targetSdk` に合わせ、ランタイム権限（`POST_NOTIFICATIONS` など）と `foregroundServiceType` を `AndroidManifest.xml` とコード双方に漏れなく宣言
- [ ] **6. 段階的ビルド・コミット:** 小さな機能単位（Domain → Service/Data → UI）ごとに `assembleDebug` とテスト通過を確認しながら漸進的に拡張
