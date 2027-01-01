# Android & Kotlin コア概念ノート（Q&A まとめ）

> ポモドーロタイマーアプリを自分で手を動かして開発する中で生じた疑問と基本原理を、**重要度順（⭐⭐⭐⭐⭐ → ⭐⭐⭐）** に整理した学習ノートです。

---

## 1. ⭐⭐⭐⭐⭐ Android アプリの4大コンポーネントと `Intent` / `IBinder` / `override`

Android アプリは1つの巨大なプログラムではなく、役割が明確に分かれた **4つの独立した部品（4大コンポーネント）** を組み合わせて構成されます。

### 4大コンポーネント比較

| コンポーネント | 例え | 画面（UI） | 主な役割 | 本アプリでの例 |
|---|---|---|---|---|
| **Activity** | 店舗のフロントデスク | ⭕ あり | ユーザーへ画面を表示し、タップなどの入力を処理 | メインタイマー画面（`MainActivity`） |
| **Service** | 地下の作業室 | ❌ なし | 画面を持たず、バックグラウンドで長時間動く処理を実行 | バックグラウンドタイマー（`PomodoroTimerService`） |
| **BroadcastReceiver** | 社内放送の受信スピーカー | ❌ なし | システムや他アプリの全体通知（端末起動完了、電池残量低下など）を受信 | （拡張時）再起動後のタイマー復元など |
| **ContentProvider** | 書類の共有貸出窓口 | ❌ なし | アプリ内部のデータを他アプリへ安全に共有するための窓口 | 連絡先アプリ、ギャラリーアプリ（本アプリでは不要） |

### コンポーネント間通信の重要要素（`Intent`, `IBinder`, `bindService`, `override`）
- **`Intent`（リクエスト封筒）:** 独立した4大コンポーネント同士で「誰に、何をお願いしたいか」というメッセージを運ぶ郵便物です（例：`ACTION_START`）。
  - **明示的 Intent の書き方:** `Intent(this, PomodoroTimerService::class.java)`
    - 第1引数 `this`（`Context`）：**「依頼を送る出発元」**（現在の `MainActivity` 自身）
    - 第2引数 `PomodoroTimerService::class.java`：**「宛先コンポーネントのクラス設計図」**
    - **`::class.java` 構文の詳細（`MainActivity::class.java`）:**
      - `MainActivity()`（丸括弧）：実際のインスタンスを新規生成する *（Activity/Service は OS が生成するため直接呼び出し禁止！）*
      - `MainActivity::class`（`KClass`）：Kotlin 形式のクラス設計図（メタ情報）
      - `MainActivity::class.java`（`Class<MainActivity>`）：Android の `Intent` コンストラクタは元々 **Java** で実装されているため、Kotlin の設計図（`::class`）を Java が理解できる **Java の `Class` オブジェクト** へ変換して渡す記法
- **`PendingIntent`（後から実行する予約封筒／委任状）:**
  - 通常の `Intent` は **自分が今すぐ実行** するときに使いますが、`PendingIntent` は **他アプリや Android システム（通知バー、ウィジェット、アラームマネージャなど）に預けておき、後から特定のタイミング（例：ユーザーが通知をタップした瞬間）に自アプリの権限で代理実行** させるためのラップオブジェクトです。
  - **本アプリでの書き方（`PomodoroNotificationHelper.kt`）:**
    ```kotlin
    val pendingIntent = PendingIntent.getActivity(
        context,
        0, // requestCode: 複数の PendingIntent を識別する番号
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    ```
    - `getActivity(...)`: Activity 画面を開く予約券 *（Service なら `getService`、Broadcast なら `getBroadcast`）*
    - `FLAG_UPDATE_CURRENT`: 同じ番号の予約券が既にあれば最新の `Intent` 内容へ更新
    - `FLAG_IMMUTABLE`: **Android 12+（API 31+）必須のセキュリティフラグ** — 外部から `Intent` の中身を改ざんされないようロック
- **`IBinder`（通信ケーブルのプラグ）:** `Activity`（画面）が `Service`（作業員）と直接接続（Bind）して関数を呼びたいとき、Service が外部へ差し出す接続端子インターフェースです。
- **`bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)`（Service へ通信線を繋ぐ）:**
  - 第1引数 `intent`：接続先 Service（`PomodoroTimerService`）を指定した封筒
  - 第2引数 `serviceConnection`：接続成功（`onServiceConnected`）または切断（`onServiceDisconnected`）の結果を受け取るコールバック
  - 第3引数 `Context.BIND_AUTO_CREATE`：接続時点で Service がまだ生成されていなければ **Android が自動で生成する** オプションフラグ
  - *（注意：`bindService` は非同期で動作するため、実際の Service インスタンスは即座には返らず、接続完了後に `onServiceConnected()` コールバック経由で受け取ります。）*
- **`override`（親ルールの再定義）:** Android 標準の `Service` が持つ既定動作（例：`onBind` はデフォルトで `null` を返す）を、「自分が用意した専用プラグ（`binder`）を返すように上書きする」と宣言するキーワードです。

---

## 2. ⭐⭐⭐⭐⭐ `Context` とは何か？（Android の万能入館証・環境情報）

```kotlin
class SettingsRepository(private val context: Context)
class PomodoroNotificationHelper(private val context: Context)
```

### ① 一言でいうと
**`Context` とは、「アプリが Android OS と対話するために必ず提示しなければならない身分証・万能入館証」**です。

### ② なぜ一般クラス（`SettingsRepository` など）に `Context` を渡すのか？
- `Activity` や `Service` は Android 管理の4大コンポーネントであるため、**最初から `Context` を継承して保持**しています（そのため `MainActivity` 内では `this` 自体が `Context` です）。
- 一方、`SettingsRepository` や `PomodoroNotificationHelper` は開発者が作った **一般の Kotlin クラス** であり、そのままでは Android システム（内部ストレージ、通知マネージャ、`strings.xml` など）へアクセスする権限がありません。
- そのため外部（`MainActivity` や `PomodoroTimerService`）から **`Context` 入館証を借りて**、以下のような OS 機能を利用します。
  - 内部ストレージのファイルを開く（`DataStore`, `Room` DB）
  - リソースを取得する（`context.getString(R.string.phase_focus)`）
  - システムサービスを取得する（`context.getSystemService(NotificationManager::class.java)`）
  - 画面遷移・トースト表示・Service 起動（`Intent(context, ...)`）

### ③ `applicationContext` vs `this`（Activity / Service Context）
同じ `Context` でも「誰の寿命に従うか」によって大きく2種類に分かれます。

| 種類 | 例え | 寿命 | 主な用途 |
|---|---|---|---|
| **コンポーネント Context**（Activity / Service の `this`） | **使い捨ての来客証** | その画面（`Activity`）や `Service` が閉じると同時に消滅 | ダイアログ表示、画面テーマ・UI 描画 |
| **`applicationContext`** | **アプリ全体を代表する社員証** | **アプリプロセスが生きている間ずっと1つだけ生存** | `SettingsRepository`, `DataStore`, `Room` DB など長寿命・共有リポジトリ |

### ④ なぜ `SettingsRepository(applicationContext)` と渡すのか？
1. **メモリリーク（Memory Leak）の根本防止:** もし `Activity` の `this`（来客証）をリポジトリに保持させると、画面回転や画面終了後も古い `Activity` が解放されずメモリが溜まり続けるリークが発生します。`applicationContext` はアプリ本体と同じ寿命のためリークの心配がありません。
2. **シングルトンファイル（`DataStore`）の一貫性:** `SettingsRepository` は `MainActivity` と `PomodoroTimerService` の両方から生成されます。どちらから呼んでも `applicationContext` は **常に同じアプリ本体1つ** を指すため、`"pomodoro_settings"` ファイルを安全に共有できます。
3. **注意点:** 逆に `applicationContext` には画面テーマ情報がないため、ダイアログ（ポップアップ）を表示するときは必ず Activity の `this` を使用します。

---

## 3. ⭐⭐⭐⭐⭐ `super.onStart()` — `onStart()` の中で `onStart()` を呼ぶ理由

```kotlin
class MainActivity : AppCompatActivity() {
    override fun onStart() {
        super.onStart() // 👈 自分自身の無限ループではなく、親クラスの onStart() を呼び出している！
        // ここに追加したい処理（Service へのバインドなど）を書く
    }
}
```

### 核心原理：自分（`this`）ではなく親（`super`）を呼んでいる！
- **無限ループ（再帰呼び出し）ではありません！** 先頭に **`super.`** が付いているためです。
- `MainActivity` は Android が用意した親クラス **`AppCompatActivity`** を継承しています。
- **`super`** はその **親クラス（`AppCompatActivity`）** を指すキーワードです。
- `super.` を付けずに `onStart()` と書くと自分自身を呼び続けてクラッシュしますが（`StackOverflowError`）、**`super.onStart()`** は「親である `AppCompatActivity` が本来行う基本準備を先に実行して！」という意味になります。

### なぜ省略してはいけないのか？（Android ライフサイクルの必須ルール）
- `onCreate`, `onStart`, `onStop`, `onDestroy` などのライフサイクルメソッド内部には、親クラス側で必要な **重要なシステム処理**（画面状態の復元、Fragment 管理、`lifecycleScope` 更新など）が含まれています。
- そのため `super.onStart()` を呼び忘れると、Android は実行時に **`SuperNotCalledException` を投げてアプリを強制終了**します。
- **例え:** フランチャイズカフェの店長（`MainActivity`）が開店準備（`onStart`）をする際、**「まず本部の標準開店マニュアル（`super.onStart()`）をすべて済ませてから、自店舗独自の作業（タイマーサービス接続）を行う」**イメージです。

---

## 4. ⭐⭐⭐⭐⭐ `val` 優先の原則と型推論（型指定の省略）

### ① 型を書かなくても良い理由：型推論（Type Inference）
Kotlin コンパイラが **右辺の値から変数のデータ型を100%自動で決定** してくれます。
```kotlin
val currentState = _timerState.value // 右辺が PomodoroTimerState なので自動で型が決まる！
val count = 10                       // 自動で Int
```
- **明示的に型を書く場面:**
  1. 初期値だけでは意図した型が曖昧なとき（`private var targetEndTimeMillis: Long = 0L`）
  2. 外部へより安全で限定的な型（読み取り専用インターフェースなど）として公開したいとき（`val timerState: StateFlow<...> = _timerState.asStateFlow()`）

### ② `var` ではなく `val` を多用する理由：不変性（Immutability）
- **`var`（`variable` の略）:** 後から値を再代入できる変数
- **`val`（`value` の略）:** 一度決めたら変更できない固定の値そのもの（読み取り専用、Java の `final` に相当）
- **なぜほとんどを `val` にするのか？**
  1. 別の箇所からうっかり値を書き換えてしまう **バグを根本的に防げる**。
  2. バックグラウンドと UI（マルチスレッド）が同時に参照しても **データが壊れず安全**。
  3. コードを読む際「この値は途中で変わらない」と安心して読める。

---

## 5. ⭐⭐⭐⭐⭐ Null 安全性・安全呼び出し演算子（`?` / `?.`）と `lateinit var`

```kotlin
private var timerService: PomodoroTimerService? = null

val currentStatus = timerService?.timerState?.value?.status
timerService?.pauseTimer()
```

### ① 型の後ろの `?`（Nullable 型）
- Kotlin ではデフォルトで変数に `null`（空の値）を入れられません。
- Service 接続（`bindService`）は非同期のため、接続完了前は `timerService` が一時的に `null` になり得ます。そのため型名の末尾に `?` を付けて「空になり得る変数」であることを明示します。

### ② ドットの前の `?.`（安全呼び出し演算子：Safe Call）
- **`A?.B`** の意味：**「もし `A` が `null` でなければ `B` を取得・実行し、`null` ならクラッシュさせずにその場で `null` を返して止める」**
- `timerService?.timerState?.value?.status` のように連鎖（チェーン）させると、**途中で1つでも `null` になった瞬間に安全に `null` を返す** ため、`NullPointerException`（強制終了）が絶対に起きません。
- `if (currentStatus == TimerStatus.RUNNING)` で `currentStatus` が `null` でもエラーにならず `false` と判定され、安全に `else` 側（開始処理）へ進みます。

### ③ `lateinit var`（遅延初期化）— `?` なしで後から値を入れる約束
```kotlin
private lateinit var binding: ActivityMainBinding
private lateinit var settingsRepository: SettingsRepository
```
- **語源:** **late**（遅れた）+ **init**（initialization：初期化）
- **なぜ使うのか？** 本来 Kotlin は変数宣言時に初期値が必須ですが、`Activity` や `Service` はインスタンス生成直後にはまだ `applicationContext` や `layoutInflater` を使えず、**`onCreate()` が呼ばれてから初めて初期化**できます。
- **利点:** 毎回 `?` や `?.` を付け回る手間を省き、「今は空だが、使う前（`onCreate`）に必ず初期化する」とコンパイラに約束することで `settingsRepository.updateSettings(...)` とすっきり書けます。
- **注意点3つ:**
  1. 後から代入するため必ず **`var`** を使う（`lateinit val` は不可）。
  2. `Int`, `Long`, `Boolean` などのプリミティブ型には使えず、オブジェクト型のみ対応。
  3. 約束を破って `onCreate()` で初期化せずに使うと、実行時に **`UninitializedPropertyAccessException`** でクラッシュする。

---

## 6. ⭐⭐⭐⭐⭐ `_`（バッキングプロパティ）慣習と従来の `private` + `Getter` の違い

```kotlin
// 1. 内部専用の秘密変数（書き込み可能：Mutable）
private val _timerState = MutableStateFlow(cycleManager.createInitialState())

// 2. 外部公開用の安全変数（読み取り専用：Read-Only）
val timerState: StateFlow<PomodoroTimerState> = _timerState.asStateFlow()
```

### なぜ2つに分けて先頭に `_` を付けるのか？
- **`_timerState`（銀行金庫の原本台帳）:** `private` のため Service 内部からのみ値を更新できる（`MutableStateFlow`）。
- **`timerState`（ロビーの電光掲示板）:** 外部（`MainActivity`）から変化をリアルタイムに購読（閲覧）できるが、直接値を書き換えることはできない（`StateFlow`）。
- 「先頭にアンダースコア（`_`）があれば内部書き換え用の原本」という Android / Kotlin 界隈の標準慣習（Backing Property）です。

### 従来の `private` + `get...()` 方式との違い
- **従来の方式（単発の値）:** `private var time = 1500` + `fun getTime() = time`  
  → 呼んだその瞬間の **固定値1つ** を取得するだけ。
- **モダン方式（`_` + `StateFlow`）:**  
  → 値が変わるたびに画面へ自動で通知を流し続ける **「リアルタイム配信パイプライン」** です。配信オブジェクト自体が「送信ボタン付きの型（`MutableStateFlow`）」と「視聴専用の型（`StateFlow`）」に分かれているため、`asStateFlow()` で安全にラップして公開します。

---

## 7. ⭐⭐⭐⭐⭐ Android 画面単位の完全整理（`dp`, `sp`, `px`）

スマートフォンは端末ごとに画面サイズ（インチ）と画素密度（DPI）が大きく異なるため、どの端末でもほぼ同じ物理サイズに見えるよう専用単位を使います。

### 主な単位の比較

| 単位 | 正式名称 | 主な用途 | ユーザーの文字サイズ設定の反映 |
|---|---|---|---|
| **`dp`（または `dip`）** | Density-independent Pixels（密度非依存ピクセル） | **ボタンサイズ、余白（`padding`, `margin`）、ビューの幅・高さ** | ❌ 反映しない（一定の物理サイズを維持） |
| **`sp`** | Scale-independent Pixels（スケール非依存ピクセル） | **文字サイズ（`textSize`）専用** | ⭕ **反映する（アクセシビリティ必須対応）** |
| **`px`** | Pixels（物理ピクセル） | ほぼ使用しない（特殊な1px線描画など） | ❌ 解像度によって極端に大小してしまう |

### 黄金ルール
1. **ボタン・余白・枠のサイズ**は必ず **`dp`**（例：`padding="24dp"`, `layout_width="220dp"`）
2. **文字サイズ（`textSize`）**は必ず **`sp`**（例：`textSize="16sp"`, `textSize="52sp"`）
3. `px` は端末ごとのサイズ差が大きすぎるため XML レイアウトでは使わない！

---

## 8. ⭐⭐⭐⭐⭐ コルーチン（Coroutine）とは？（`suspend`, `CoroutineScope`, `Dispatchers`, `SupervisorJob`）

### ① コルーチンの正確な定義
- **語源:** **Co**（協調・共に）+ **Routine**（処理・関数）
- **定義:** **「待機が必要な瞬間にスレッド（作業員）を占有して止めず、処理を一時中断（`suspend`）してスレッドを譲り、準備ができたら中断箇所から再開（`resume`）する超軽量な非同期処理単位」**です。

### ② なぜ Android で必須なのか？（従来の Thread との違い）

| 区分 | 従来のスレッド（`Thread`） | コルーチン（`Coroutine`） |
|---|---|---|
| **重さ・コスト** | OS が直接管理 → 多量に作るとメモリ不足・動作低下 | **超軽量** → 1つのスレッド上で数千個でも軽快に動作 |
| **待機方式** | `Thread.sleep(500)` → スレッド自体が0.5秒間 **完全停止（Blocking）** | `delay(500)` → **一時中断（Non-blocking）** し、空き時間で別処理を実行可能 |
| **可読性** | コールバック地獄になりやすい | 上から下へ通常の順次処理のように直感的に書ける |

- **カフェのバリスタの例え ☕:**
  - **スレッド方式（`Thread.sleep`）:** バリスタがエスプレッソ抽出の30秒間、マシンの前で何もせず立ち尽くす（後続の注文がすべて止まる ＝ アプリのフリーズ／ANR）。
  - **コルーチン方式（`suspend` / `delay`）:** 抽出ボタンを押したら一時中断（`suspend`）して別のお客さんの注文を受け、抽出が終わったら戻って仕上げを再開（`resume`）する！

### ③ コアとなる3つのキーワード
1. **`suspend fun`:** 「この関数は途中で一時中断・再開する可能性がある」という目印（例：`SettingsRepository.updateSettings()`, `delay()`）
2. **`launch { ... }`:** 新しいコルーチンを起動する命令
3. **`CoroutineScope`:** 起動したコルーチン群の寿命を一括管理し、終了時に `cancel()` でまとめて片付ける枠組み

### ④ `CoroutineScope(Dispatchers.Default + SupervisorJob())` の分解
```kotlin
private val serviceScope = CoroutineScope(Dispatchers.Default + SupervisorJob())
```
**「バックグラウンド作業員（コルーチン）専用の作業部屋を作り、作業場所（`Dispatchers`）と安全隔壁（`SupervisorJob`）を設定するコード」**です。

| 要素 | 役割 | 例え |
|---|---|---|
| **`CoroutineScope(...)`** | コルーチン群の **寿命をまとめて管理する囲い** | 作業部屋 — `serviceScope.cancel()` 1行で全員を一斉に終了できる |
| **`Dispatchers.Default`** | どのスレッド（作業場）で動かすかを指定 | **CPU 計算専用の作業台**（UI スレッドを止めずにタイマー計算を実行） |
| **`SupervisorJob()`** | 1つの子コルーチンが失敗しても **他の子コルーチンを守る安全ルール** | **仕切り壁**（通常の `Job()` は1人の失敗で部屋全体が停止するが、`SupervisorJob()` は独立して守る） |
| **`+` 演算子** | 数値の足し算ではなく **コルーチン設定要素を結合する演算子** | 「計算作業台」＋「仕切り壁」のオプションを合成 |

> 💡 **Android の3大 `Dispatchers`**
> - `Dispatchers.Main`: UI 描画・ボタン文字更新専用
> - `Dispatchers.IO`: ファイル読み書き（`DataStore`, DB）、ネットワーク通信専用
> - `Dispatchers.Default`: タイマー計算・ソートなど CPU 演算専用

### ⑤ なぜ `timerJob?.cancel()` を先に呼ぶのか？
```kotlin
timerJob?.cancel()
timerJob = serviceScope.launch { ... }
```
- **二重ループ（タイマー増殖）防止:** 前のループが残ったまま新しいループを起動すると、2つのコルーチンが同時に時間を減らして2倍速になるバグが起きます。起動前に必ず前の `timerJob` をキャンセルすることで「常に1本だけ動作」を保証します。
- **`?.`（安全呼び出し）:** 初回は `timerJob` が `null` のため、`null` のときはエラーを出さずスキップします。

### ⑥ `cancel()` してもデータが消えない理由
1. **データとモーターの分離:** 大事なデータ（`targetEndTimeMillis`, `_timerState`）は `timerJob` の中ではなく **`PomodoroTimerService` 本体のプロパティ** に保存されています。`timerJob` は0.5秒ごとに画面を更新する単なるモーターのため、交換してもデータは一切消えません。
2. **二重ロック:** `startTimer()` 先頭の `if (currentState.status == TimerStatus.RUNNING) return` により、正常稼働中のループが誤ってキャンセルされることはありません。

---

## 9. ⭐⭐⭐⭐ Kotlin ラベル（`@`）構文：`this@クラス名` と `return@関数名`

Kotlin における **`@名前`** は、ネスト（入れ子）されたブロック内で **「具体的にどの領域を指すかを名札（Label）で明示する」** 構文です。

### ① `this@クラス名`（修飾付き `this` と `inner class`）
```kotlin
class PomodoroTimerService : Service() {
    inner class LocalBinder : Binder() {
        fun getService(): PomodoroTimerService = this@PomodoroTimerService
    }
}
```
- **`inner class`:** 外側のクラス（`PomodoroTimerService`）のメンバへアクセスできる「家の中の部屋」のような内部クラス。
- **`this@PomodoroTimerService`:** `LocalBinder` 内で単に `this` と書くと自分自身（`LocalBinder`）を指すため、「外側の `PomodoroTimerService` 本体」を指すよう `@` で明示します。

### ② `return@関数名`（ラムダからの早期リターン：Labeled Return）
```kotlin
private fun showSettingsDialog() {                       // 🏠 外側の関数
    ...
    .setPositiveButton(R.string.action_save) { _, _ ->   // 🚪 内側のラムダブロック
        if (focus == null || focus <= 0L) {
            Toast.makeText(...).show()
            return@setPositiveButton                     // 👈 外側関数ではなく setPositiveButton のみ終了！
        }
        // 正しい数値のときだけ実行される保存処理...
    }
}
```
- **なぜ単に `return` と書けないのか？**
  - Kotlin では無印の `return` は常に **一番近い `fun` 関数（`showSettingsDialog()`）全体を抜ける** 仕様です。
  - `setPositiveButton { ... }` は後からクリック時に呼ばれるコールバックラムダのため、外側の `fun` を `return` できずコンパイルエラーになります。
- **解決策:** **`return@setPositiveButton`** と名札を付け、「今実行中の `setPositiveButton` ラムダブロックだけをここで終了する」と明示します。

---

## 10. ⭐⭐⭐⭐ Android バージョン互換性（`Build.VERSION.SDK_INT` と `*Compat` クラス）

### ① 明示的なバージョン分岐（`Build.VERSION.SDK_INT`）
```kotlin
val foregroundServiceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
} else {
    0
}
```
- **`Build.VERSION.SDK_INT`:** 実行中端末の Android API レベル数値（例：Android 13 = `33`, Android 14 = `34`）。
- **`UPSIDE_DOWN_CAKE`:** Android 14（API 34）のコードネーム。
- **分岐の理由:** Android 14 以降は `startForeground()` 呼び出し時に用途タイプ（`SPECIAL_USE`）の指定が必須である一方、Android 13 にはその定数自体が存在しないため、バージョンに応じて安全に切り替えます。

### ② `NotificationCompat` など AndroidX `*Compat` クラスの役割
```kotlin
NotificationCompat.Builder(context, COMPLETE_CHANNEL_ID)
    .setSmallIcon(...)
    .setContentTitle(title)
    .setPriority(NotificationCompat.PRIORITY_HIGH)
    .build()
```
- **語源:** **`Compat`** = **Compatibility（互換性）**
- **何をするものか？** Android は OS バージョンが上がるたびに通知（`Notification`）やサービス（`Service`）、権限（`Context`）の API が少しずつ変化します。開発者が毎回 `if (Build.VERSION.SDK_INT >= ...)` を大量に書かなくても済むよう、**AndroidX ライブラリ側が内部でバージョン差異を自動吸収してくれる「万能アダプター」**です。
- **本アプリで使用している `*Compat` ファミリー:**
  - **`NotificationCompat`:** どの Android バージョンでも安全に通知（`Notification`）を組み立てるヘルパー
  - **`ServiceCompat`:** `ServiceCompat.startForeground(...)` — Android 14+ のタイプ指定と旧バージョン呼び出しを自動で吸収
  - **`ContextCompat`:** `ContextCompat.checkSelfPermission(...)`、`startForegroundService(...)` — 権限確認やサービス起動を安全に実行
  - **`AppCompatActivity`:** 最新の Material 3 UI や機能を複数 OS バージョンで一貫して使うための標準 Activity 親クラス

---

## 11. ⭐⭐⭐⭐ Gradle Sync（`Sync Now`）とライブラリ・プラグインを自力で調べる方法

`gradle/libs.versions.toml` や `app/build.gradle.kts` などのビルド設定ファイルを編集した際、Android Studio 上部に表示される **`Sync Now`** ボタンです。

### ① `Sync Now` を一言でいうと
**「変更した Gradle 設定（追加ライブラリ、ViewBinding、SDK バージョン等）を Android Studio エディタとプロジェクト構成へ実際に反映（同期）するボタン」**です。

### ② `Sync Now` を押すと裏側で行われること
1. **ライブラリのダウンロード:** 追加記述したライブラリ（例：`DataStore`, `Room`）をリモートリポジトリ（`google()`, `mavenCentral()`）から自動取得。
2. **補完機能・赤線解消:** エディタが新ライブラリのクラス一覧をインデックス化し、`import` やコード補完が効くように接続。
3. **自動生成コードの準備:** `viewBinding = true` 有効化に伴う `ActivityMainBinding` 等のバインディングクラスを生成。

- **基本ルール:** `build.gradle.kts` または `libs.versions.toml` を編集したら ➡️ **必ず `Sync Now` を実行！**

### ③ ライブラリ・プラグインを自分で探して `libs.versions.toml` に書く4つの方法
1. **Android Developers 公式 Jetpack ガイド（`developer.android.com/jetpack`）:**
   - 用途別（DB → Room、設定保存 → DataStore、非同期 → Coroutines など）に Google 推奨の公式ライブラリ・使い方・最新安定版（Release Notes）を一覧で確認できます。
2. **公式リポジトリ（Maven 倉庫）:**
   - **Google Maven（`maven.google.com`）:** `androidx.*`、`com.google.android.material` などの公式最新バージョン確認
   - **Maven Central（`central.sonatype.com`） / Gradle Plugin Portal（`plugins.gradle.org`）:** `kotlinx-coroutines`、`ksp`、Retrofit などのサードパーティ製ライブラリ・プラグイン確認
3. **公式ドキュメントの1行 → `libs.versions.toml` 変換ルール（コロン `:` 3分割）:**
   - 公式ドキュメントの `implementation("androidx.room:room-runtime:2.8.5")` は、そのまま `group : name : version` の3つに分けて記述します。
     ```toml
     [versions]
     room = "2.8.5"
     [libraries]
     androidx-room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
     ```
   - `app/build.gradle.kts` で参照するときは **ハイフン（`-`）をドット（`.`）に変換** します（`libs.androidx.room.runtime`）。
   - プラグイン（`id("com.google.devtools.ksp") version "2.3.16"`）は `[plugins]` に定義し、`alias(libs.plugins.ksp)` で適用します。
4. **Android Studio 内蔵ツール:**
   - **`File → Project Structure` → `Dependencies` / `Suggestions`:** IDE 内で直接ライブラリを検索したり、利用中ライブラリの最新バージョン提案を確認できます。

---

## 12. ⭐⭐⭐⭐ XML リソース記法：なぜ ID だけ `@+id/...` と `+` が付くのか？

```xml
android:id="@+id/etFocusMinutes"
android:hint="@string/settings_focus_minutes"
```

### ① 3パーツへの分解
| 記号 | 意味 | 説明 |
|---|---|---|
| **`@`** | **リソース参照** | 「Android リソース名簿（`R` クラス）を参照する」合図 |
| **`+`** | **新規登録（追加）** | **「`R.id` 名簿にこの名前が未登録なら、今ここで新しく登録して！」** の意味 |
| **`id/etFocusMinutes`** | **種別 / 名前** | `id` 種別の `etFocusMinutes` という固有 ID |

### ② `@string/...` との違い
- **`@string/...`（`+` なし）:** すでに `strings.xml` に定義済みの文字列を **参照するだけ** のため `+` は不要。
- **`@+id/...`（`+` あり）:** レイアウト XML 上でビューを配置する **その場で新規 ID を発行・登録** するため `+` を付ける。
- **`@id/...`（`+` なし）:** 別ビューで既に登録済みの ID を **参照するだけ** の場面（例：相対位置の指定など）で使用する。

---

## 13. ⭐⭐⭐⭐ `inflate(layoutInflater)` とは？（XML 設計図を実体ビューへ膨らませる）

```kotlin
binding = ActivityMainBinding.inflate(layoutInflater)
val dialogBinding = DialogSettingsBinding.inflate(layoutInflater)
```

### ① 単語の意味とイメージ 🎈
- **inflate（膨らませる）:** しぼんだ風船に空気を入れて立体的な実物にする意味。
- **XML ファイル（`dialog_settings.xml`）:** そのままでは操作できない **紙の設計図（テキストファイル）**。
- **`layoutInflater`（空気入れ・組立ツール）:** `Activity` が標準装備する仕組みで、XML タグを読み取ってメモリ上に **本物の View オブジェクト（入力欄やスイッチ）** を生成・組み立てる。

### ② `inflate` 完了後に画面へ表示する手順
`inflate` した直後はメモリ上にあるだけで画面にはまだ表示されません。
- メイン画面：`setContentView(binding.root)` で Activity に装着
- ポップアップ：`.setView(dialogBinding.root)` でダイアログへ装着

---

## 14. ⭐⭐⭐ `.coerceAtLeast(0L)` と一時停止時の精密な残り時間再計算

```kotlin
val pausedRemaining = (targetEndTimeMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
```
- **再計算の理由:** ループは 500ms 間隔で更新されるため、その中間のタイミングで一時停止されても「目標終了時刻 − 現在時刻」を即座に計算することでミリ秒単位の誤差なく残り時間を凍結できる。
- **`.coerceAtLeast(0L)`:** 「どんなに小さくても最小値 `0L` 以上に制限する」Kotlin 標準関数。終了直前のわずかなズレで負数（例：`-5L`）になっても安全に `0L` へ補正する。

---

## 15. ⭐⭐⭐ 文字列フォーマット指定子（`%1$d`, `%1$s`）の意味と理由

```xml
<string name="completed_cycles_format">완료한 집중: %1$d회</string>
<string name="notification_timer_running">%1$s 남음</string>
```

### ① 記号の分解
- **`%`**: 変数を埋め込むプレースホルダーの開始記号
- **`1$`**: 渡された引数のうち **1番目** を挿入する指定
- **`d`（Decimal）**: 整数（`Int`, `Long`）用
- **`s`（String）**: 文字列用

### ② なぜ `+` で文字列連結せずフォーマット指定子を使うのか？
1. **多言語対応（ローカライズ）時の語順変更への柔軟な対応:** 日本語・韓国語・英語で数値の位置（語順）が変わっても、Kotlin コードを修正せず `strings.xml` の `%1$d` の位置を動かすだけで完結する。
2. **表示テンプレートとデータの分離:** 文言の雛形をリソース側へ集約し、保守性を高める。

---

## 16. ⭐⭐⭐ ラムダで未使用パラメータを無視する記号（`{ _, _ -> }`）

```kotlin
// 元の形（Android から2つの引数が渡される）
.setPositiveButton(R.string.action_save) { dialog, which ->
    // ここで dialog も which も一度も使わない！
}

// 未使用パラメータをアンダースコア（_）で省略した Kotlin 標準記法
.setPositiveButton(R.string.action_save) { _, _ ->
    // 必要な保存処理だけをすっきり記述
}
```

### ① なぜ `_` が2つ（`_, _`) なのか？
- `.setPositiveButton` のクリックリスナーには `dialog`（ダイアログ本体）と `which`（押されたボタン番号）の **2つの引数** が必ず渡されます。
- どちらも処理内で使わない場合、変数名の代わりに `_` を置くことで「未使用パラメータ」警告を消し、読み手にも「この2引数は不要」と一目で伝えられます。

### ② 注意：`_timerState` の `_` とは別用途！
- **`_timerState`（変数名の先頭）:** 開発者間の慣習 — 「内部変更用の原本プロパティ」
- **`{ _, _ -> }`（単独の `_`）:** Kotlin 言語の公式構文 — 「使わないラムダ引数の無視」

---

## 17. ⭐⭐⭐ Kotlin の `to` 中置関数と `Pair` の分割代入（`val (title, body) = ...`）

```kotlin
val (title, body) = if (completedPhase == PomodoroPhase.FOCUS) {
    context.getString(R.string.notification_focus_completed_title) to
        context.getString(R.string.notification_focus_completed_body, nextPhaseName)
} else {
    context.getString(R.string.notification_break_completed_title) to
        context.getString(R.string.notification_break_completed_body)
}
```

### ① `to` の正体：値2つを `Pair` にまとめる中置（infix）関数
- `A to B` は `Pair(A, B)` と **100% 同じ処理** です。
- Kotlin の **`infix` 関数** のため、ドット（`.`）と括弧（`()`）を省略して英語のように `A to B` と読みやすく書けます（本来は `A.to(B)`）。

### ② よく使う代表的な2つの場面
1. **`if` / `when` から値2つを同時に受け取って展開するとき（分割代入：Destructuring）:**
   - `val (title, body) = "タイトル" to "本文"` → `title` に `"タイトル"`、`body` に `"本文"` が自動で入ります。
2. **`Map`（キーと値の辞書）を作るとき:**
   - `val scores = mapOf("国語" to 90, "数学" to 100)`

