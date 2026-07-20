# Java-Python AI Communication Protocol

本ドキュメントは、Java製ゲームエンジンとPython製AI推論プロセス間の通信仕様を定義します。

線形Q-learningの学習はPython学習環境内で行います。この通信は通常対戦と正式評価に使用します。


<!-- TOC START -->
## 目次

- [1. 通信方式](#1-通信方式)
- [2. プロセス寿命](#2-プロセス寿命)
- [3. 責任範囲](#3-責任範囲)
  - [Java](#java)
  - [Python](#python)
  - [禁止事項](#禁止事項)
- [4. 共通表現](#4-共通表現)
  - [色](#色)
  - [盤面](#盤面)
  - [座標](#座標)
  - [座標順](#座標順)
  - [モード](#モード)
- [5. 共通メッセージ項目](#5-共通メッセージ項目)
- [6. initialize](#6-initialize)
  - [6.1 共通例](#61-共通例)
  - [6.2 AI別必須項目](#62-ai別必須項目)
    - [RandomAI](#randomai)
    - [GreedyAI](#greedyai)
    - [LinearQLearningAI](#linearqlearningai)
  - [6.3 制約](#63-制約)
- [7. initialized](#7-initialized)
- [8. selectmove](#8-selectmove)
  - [制約](#制約)
- [9. moveresult](#9-moveresult)
  - [Q-learning例](#q-learning例)
  - [Random AI例](#random-ai例)
  - [selectionMode](#selectionmode)
  - [数値制約](#数値制約)
- [10. gameover](#10-gameover)
- [11. shutdown](#11-shutdown)
- [12. error](#12-error)
  - [エラーコード](#エラーコード)
- [13. Java側検証](#13-java側検証)
- [14. タイムアウト](#14-タイムアウト)
- [15. エラーから対局結果への変換](#15-エラーから対局結果への変換)
- [16. DTO対応](#16-dto対応)
- [17. 受入条件](#17-受入条件)
<!-- TOC END -->

## 1. 通信方式

```text
Java Game Engine
    ↓ ProcessBuilder
Python AI Process
    ↕
JSON Lines / UTF-8
    ↕
標準入力・標準出力
```

- 1行に1つのJSONオブジェクト
- 送信後は必ずflush
- 標準出力には通信JSON以外を出さない
- デバッグ情報と例外は標準エラーへ出す

## 2. プロセス寿命

MVPでは1対局・1AIにつき1プロセスです。

```text
process start
initialize
select_move × 複数回
game_over
shutdown
process exit
```

同一プロセスを複数局で再利用しません。

## 3. 責任範囲

### Java

- 正式盤面、手番、合法手、PASS、勝敗
- AIプロセス起動・終了
- AI返却手の合法性確認
- タイムアウト正式判定
- Java観測時間
- 正式ログ

### Python

- AI初期化
- モデル読込と検証
- 特徴量またはAI規則による着手選択
- Python内部推論時間
- 応答JSON生成

### 禁止事項

- PythonがJavaの盤面を変更する
- `PLAY`または`EVALUATION`でモデルを更新する
- 標準出力へログを出す
- Javaが渡していない合法手を返す
- NaNまたはInfinityをJSONへ出す

## 4. 共通表現

### 色

```text
BLACK
WHITE
```

### 盤面

```json
[
  "........",
  "........",
  "........",
  "...WB...",
  "...BW...",
  "........",
  "........",
  "........"
]
```

### 座標

```text
D3
A1
H8
```

### 座標順

```text
A1, B1, ..., H1, A2, ..., H8
```

### モード

| 値 | 意味 |
|---|---|
| `PLAY` | 通常対戦。モデル更新なし。設定されたεを使用可能 |
| `EVALUATION` | 正式評価。モデル更新なし。原則`epsilon = 0.0` |

`TRAINING`はこのプロトコルで使用しません。

## 5. 共通メッセージ項目

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `protocolVersion` | string | 必須 | MVPは`1.1` |
| `type` | string | 必須 | メッセージ種別 |
| `requestId` | string | 原則必須 | 要求と応答を対応付けるID |

`requestId`は1つのPythonプロセス内で一意にします。

## 6. initialize

### 6.1 共通例

```json
{
  "protocolVersion": "1.1",
  "type": "initialize",
  "requestId": "req-000001",
  "gameId": "game-0001",
  "participantId": "ql-v2-ep100000",
  "aiName": "LinearQLearningAI",
  "player": "BLACK",
  "mode": "EVALUATION",
  "config": {
    "defaultTimeLimitMs": 1000,
    "tieBreakRule": "COORDINATE_ORDER",
    "modelId": "ql-v2-ep100000",
    "modelFile": "data/models/ql-v2-ep100000/model.json",
    "algorithmVersion": "ql-linear-v2",
    "featureVersion": "q-feature-v2",
    "epsilon": 0.0,
    "randomSeed": 5001
  }
}
```

### 6.2 AI別必須項目

#### RandomAI

| 項目 | 必須 |
|---|---:|
| `defaultTimeLimitMs` | 必須 |
| `randomSeed` | 必須 |
| `tieBreakRule` | 不要 |
| `modelId` | 不要 |
| `epsilon` | 不要 |

#### GreedyAI

| 項目 | 必須 |
|---|---:|
| `defaultTimeLimitMs` | 必須 |
| `tieBreakRule = COORDINATE_ORDER` | 必須 |
| `randomSeed` | 不要 |
| `modelId` | 不要 |
| `epsilon` | 不要 |

#### LinearQLearningAI

| 項目 | 必須 |
|---|---:|
| `defaultTimeLimitMs` | 必須 |
| `tieBreakRule = COORDINATE_ORDER` | 必須 |
| `modelId` | 必須 |
| `modelFile` | 必須 |
| `algorithmVersion` | 必須 |
| `featureVersion` | 必須 |
| `epsilon` | 必須 |
| `randomSeed` | 必須 |

### 6.3 制約

- `0.0 <= epsilon <= 1.0`
- `EVALUATION`は原則`epsilon = 0.0`
- `PLAY`で`epsilon > 0`を使っても重みは更新しない
- モデル内と要求内のID・版が一致すること
- `player`は対局ごとの割当であり、AIの固定属性ではない

## 7. initialized

```json
{
  "protocolVersion": "1.1",
  "type": "initialized",
  "requestId": "req-000001",
  "status": "OK",
  "participantId": "ql-v2-ep100000",
  "aiName": "LinearQLearningAI",
  "mode": "EVALUATION",
  "modelId": "ql-v2-ep100000",
  "algorithmVersion": "ql-linear-v2",
  "featureVersion": "q-feature-v2"
}
```

Random AIとGreedy AIはモデル関連項目を`null`にします。

## 8. select_move

```json
{
  "protocolVersion": "1.1",
  "type": "select_move",
  "requestId": "req-000002",
  "gameId": "game-0001",
  "eventIndex": 12,
  "player": "BLACK",
  "board": [
    "........",
    "........",
    "........",
    "...WB...",
    "...BW...",
    "........",
    "........",
    "........"
  ],
  "legalMoves": ["D3", "C4", "F5", "E6"],
  "timeLimitMs": 1000
}
```

### 制約

- `legalMoves`は1件以上
- 合法手がない場合、Javaは`select_move`を送らない
- `legalMoves`は座標順
- 盤面と`player`からJavaが計算した合法手と一致していることをJava側で保証する

## 9. move_result

### Q-learning例

```json
{
  "protocolVersion": "1.1",
  "type": "move_result",
  "requestId": "req-000002",
  "move": "D3",
  "qValue": 0.1842,
  "selectionMode": "GREEDY",
  "epsilon": 0.0,
  "modelId": "ql-v2-ep100000",
  "algorithmVersion": "ql-linear-v2",
  "featureVersion": "q-feature-v2",
  "aiThinkingTimeMs": 4
}
```

### Random AI例

```json
{
  "protocolVersion": "1.1",
  "type": "move_result",
  "requestId": "req-000002",
  "move": "C4",
  "qValue": null,
  "selectionMode": "RANDOM",
  "epsilon": null,
  "modelId": null,
  "algorithmVersion": null,
  "featureVersion": null,
  "aiThinkingTimeMs": 1
}
```

### selectionMode

| 値 | 意味 |
|---|---|
| `GREEDY` | Q値最大またはGreedy規則 |
| `RANDOM` | Random AIまたはε探索 |

### 数値制約

- `qValue`は有限値または`null`
- `epsilon`は有限値、範囲`0.0～1.0`、または`null`
- `aiThinkingTimeMs`は0以上の整数

## 10. game_over

```json
{
  "protocolVersion": "1.1",
  "type": "game_over",
  "requestId": "req-000100",
  "gameId": "game-0001",
  "winner": "BLACK",
  "resultType": "BOARD_RESULT",
  "endReason": "NORMAL",
  "blackCount": 41,
  "whiteCount": 23
}
```

応答：

```json
{
  "protocolVersion": "1.1",
  "type": "game_over_ack",
  "requestId": "req-000100",
  "status": "OK"
}
```

`game_over`を受信してもモデルを更新しません。

## 11. shutdown

```json
{
  "protocolVersion": "1.1",
  "type": "shutdown",
  "requestId": "req-000101"
}
```

```json
{
  "protocolVersion": "1.1",
  "type": "shutdown_ack",
  "requestId": "req-000101",
  "status": "OK"
}
```

## 12. error

```json
{
  "protocolVersion": "1.1",
  "type": "error",
  "requestId": "req-000001",
  "errorCode": "MODEL_VERSION_MISMATCH",
  "message": "expected q-feature-v2 but model uses q-feature-v1",
  "recoverable": false
}
```

### エラーコード

| コード | 意味 |
|---|---|
| `INVALID_JSON` | JSON解析失敗 |
| `INVALID_REQUEST` | 必須項目不足・型不正 |
| `UNSUPPORTED_VERSION` | プロトコル版不一致 |
| `UNKNOWN_MESSAGE_TYPE` | 未定義メッセージ |
| `AI_NOT_FOUND` | AI実装なし |
| `AI_NOT_INITIALIZED` | 初期化前の要求 |
| `MODEL_FILE_NOT_FOUND` | モデルファイルなし |
| `MODEL_LOAD_ERROR` | モデル読込失敗 |
| `MODEL_ID_MISMATCH` | モデルID不一致 |
| `MODEL_VERSION_MISMATCH` | アルゴリズム・特徴量版不一致 |
| `INVALID_MODEL` | 重み不足、NaN、Infinity等 |
| `AI_INTERNAL_ERROR` | AI内部例外 |
| `TIME_LIMIT_EXCEEDED` | Python内部で制限超過を検出 |

MVPでは`recoverable = false`です。

## 13. Java側検証

Javaは`move_result`について次を検証します。

- `protocolVersion`
- `requestId`
- 必須項目と型
- `move`が送信済み`legalMoves`に含まれる
- AI種別に応じた`null`規則
- `epsilon`が初期化設定と一致
- `modelId`、`algorithmVersion`、`featureVersion`が一致
- 数値が有限
- `aiThinkingTimeMs >= 0`

## 14. タイムアウト

```text
timeLimitMs
javaGraceTimeMs
javaWaitLimitMs = timeLimitMs + javaGraceTimeMs
initializeTimeoutMs
shutdownTimeoutMs
```

- `aiThinkingTimeMs`：Python内部計測
- `javaObservedTimeMs`：Javaの要求送信から応答完了まで
- 正式判定は`javaObservedTimeMs`と`javaWaitLimitMs`で行う

Pythonが`TIME_LIMIT_EXCEEDED`を返しても、Java側の観測時間を正式値として保存します。

## 15. エラーから対局結果への変換

| 事象 | endReason | resultType |
|---|---|---|
| `MODEL_FILE_NOT_FOUND` | `MODEL_LOAD_ERROR` | `ABORTED` |
| `MODEL_LOAD_ERROR` | `MODEL_LOAD_ERROR` | `ABORTED` |
| `MODEL_ID_MISMATCH` | `MODEL_VERSION_ERROR` | `ABORTED` |
| `MODEL_VERSION_MISMATCH` | `MODEL_VERSION_ERROR` | `ABORTED` |
| 初期化時の不正JSON | `INITIALIZATION_ERROR` | `ABORTED` |
| 対局中の不正JSON | `COMMUNICATION_ERROR` | `FORFEIT` |
| 合法手外の応答 | `ILLEGAL_MOVE` | `FORFEIT` |
| Java待機上限超過 | `TIMEOUT` | `FORFEIT` |
| 対局中のPython異常終了 | `PROCESS_ERROR` | `FORFEIT` |
| 対局中の`AI_INTERNAL_ERROR` | `AI_INTERNAL_ERROR` | `FORFEIT` |

対局開始前の失敗は原則`ABORTED`、対局開始後に原因AIが明確な失敗は原則`FORFEIT`です。

## 16. DTO対応

| type | Java DTO | Python処理 |
|---|---|---|
| `initialize` | `AiInitializeRequest` | `protocol.py` / `ai_runner.py` |
| `initialized` | `AiInitializedResponse` | `protocol.py` |
| `select_move` | `AiMoveRequest` | `ai_runner.py` |
| `move_result` | `AiMoveResponse` | AI実装 / `protocol.py` |
| `game_over` | `AiGameOverRequest` | `ai_runner.py` |
| `game_over_ack` | `AiGameOverAckResponse` | `protocol.py` |
| `shutdown` | `AiShutdownRequest` | `ai_runner.py` |
| `shutdown_ack` | `AiShutdownAckResponse` | `protocol.py` |
| `error` | `AiErrorResponse` | `protocol.py` |

## 17. 受入条件

- [ ] AI別の初期化項目を検証できる
- [ ] 1対局1AIプロセスで終了できる
- [ ] PLAYとEVALUATIONでモデルを更新しない
- [ ] Q-learningのモデルIDと版を検証できる
- [ ] Javaが返却手を再検証できる
- [ ] PASS時に通信しない
- [ ] NaNとInfinityを拒否できる
- [ ] エラーをJava終了理由へ一意に変換できる
- [ ] 標準出力へ通信JSON以外が混ざらない
