# Java-Python Communication Protocol

本ドキュメントは、オセロAIプロジェクトにおけるJava製ゲームエンジンとPython製AIプレイヤー間の通信仕様を定義します。

MVPでは、JavaからPythonを子プロセスとして起動し、標準入力・標準出力を使用してJSON Lines形式で通信します。

---

## 目次

1. [目的](#1-目的)
2. [通信方式](#2-通信方式)
3. [責任範囲](#3-責任範囲)
4. [共通データ表現](#4-共通データ表現)
5. [共通メッセージ項目](#5-共通メッセージ項目)
6. [メッセージ形式](#6-メッセージ形式)
7. [AIプロセスのライフサイクル](#7-aiプロセスのライフサイクル)
8. [正常時の通信フロー](#8-正常時の通信フロー)
9. [エラー処理](#9-エラー処理)
10. [タイムアウト](#10-タイムアウト)
11. [標準出力と標準エラー](#11-標準出力と標準エラー)
12. [バージョン管理](#12-バージョン管理)
13. [実装上の注意](#13-実装上の注意)
14. [本仕様の受入条件](#14-本仕様の受入条件)

---

## 1. 目的

Java担当とPython担当が独立して実装しても、同じ形式で盤面・着手・探索情報を送受信できる状態を作ることが目的です。

特に、次の食い違いを防ぎます。

- 座標表現
- 黒・白の表現
- 盤面表現
- イベント番号
- JSON項目名と型
- 探索深さの意味
- 時間制限の優先順位
- エラー応答
- タイムアウト処理

---

## 2. 通信方式

```text
Java Game Engine
    ↓ ProcessBuilder
Python AI Process
    ↕
JSON Lines
    ↕
標準入力・標準出力
```

### 採用理由

- HTTPサーバーが不要
- ローカルCUI開発に適している
- 実装量が少ない
- JavaとPythonを疎結合にできる

### JSON Lines

1行に1つのJSONオブジェクトを記述します。JSONの途中に改行を入れてはいけません。

```text
{"type":"initialize", ...}
{"type":"select_move", ...}
{"type":"shutdown", ...}
```

文字コードはUTF-8に統一します。

---

## 3. 責任範囲

### Java側

- ゲーム開始・終了
- 正式な盤面と手番の管理
- 正式な合法手・反転・パス判定
- `eventIndex`の管理
- AIプロセスの起動と終了
- AIへの盤面送信
- AIが返した手の合法性確認
- Java観測時間とタイムアウトの正式判定
- 通信エラーと標準エラーの記録

### Python側

- 受信JSONの解析・検証
- AIの初期化
- Javaから受信した合法手から着手を選択
- AI探索用盤面シミュレーション
- 評価値の計算
- 探索ノード数・AI思考時間の計測
- 結果JSONの返却

### 重要事項

- Pythonが返した手を、そのまま盤面へ反映してはいけません
- Java側で必ず合法手か再確認します
- 合法手がない場合、Javaは`select_move`を送りません
- Pythonは正式なパス判定・対局進行を行いません

---

## 4. 共通データ表現

### 4.1 プレイヤー色

| 値 | 意味 |
|---|---|
| `BLACK` | 黒 |
| `WHITE` | 白 |

小文字、省略表記、数値表現は使用しません。

### 4.2 盤面

長さ8の文字列を8個持つ配列として表現します。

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

| 文字 | 意味 |
|---|---|
| `B` | 黒石 |
| `W` | 白石 |
| `.` | 空きマス |

- 配列の先頭が1行目
- 文字列の先頭がA列
- 座標は左上から数える

### 4.3 着手座標

列を英大文字、行を数字で表します。

```text
D3
A1
H8
```

制約：

- 2文字固定
- 1文字目は`A`～`H`
- 2文字目は`1`～`8`
- 英字は大文字

### 4.4 合法手

```json
["D3", "C4", "F5", "E6"]
```

Java側が送信した合法手一覧を、Python側は実際の着手候補として使用します。

合法手配列は、行番号の昇順、同一行では列の昇順に正規化します。

```text
A1, B1, ..., H1, A2, B2, ..., H8
```

Python内部で再計算した合法手一覧と一致しない場合は、AI内部のルール実装不整合として標準エラーへ記録できます。ただし、返却候補はJavaの一覧に限定します。

### 4.5 イベント番号

`eventIndex`は、MOVEとPASSを含むゲームイベントの通し番号です。

- 1から開始
- Javaだけが管理する
- PASSが発生しても増える
- `select_move`には、その着手が成立した場合に使用される予定の`eventIndex`を送る
- 応答失敗や不正手でMOVEが成立しなかった場合、その番号は正式イベントにはならず、エラーログの`attemptedEventIndex`へ記録する

例：

```text
MOVE eventIndex=1
PASS eventIndex=2
MOVE eventIndex=3
```

### 4.6 パス

合法手がない場合、Java側でパスを確定します。

MVPでは合法手がない局面に対して`select_move`を送信しません。そのため、通常の`move_result.move`は必ず文字列です。

`move: null`はMVPの正常応答では使用しません。

---

## 5. 共通メッセージ項目

すべてのメッセージに次の項目を含めます。

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `protocolVersion` | string | 必須 | 通信仕様バージョン |
| `type` | string | 必須 | メッセージ種別 |
| `requestId` | string / null | 原則必須 | 要求と応答を対応付けるID |

MVPでは`protocolVersion`を`1.0`とし、文字列の完全一致だけを許可します。

`requestId`は1つの`gameId`内で一意にし、Javaが黒AI・白AIを含む共通の採番器で発行します。ログ上も`gameId`と`requestId`の組み合わせで一意になります。実験設定内の`participantId`は重複を禁止します。

受信行をJSONとして解析できない場合、または`requestId`が欠落・`null`・型不正で有効なIDを取得できない場合、エラー応答の`requestId`を`null`にできます。

---

## 6. メッセージ形式

### 6.1 初期化要求：`initialize`

JavaからPythonへ、AIプロセス起動後に1回送信します。

```json
{
  "protocolVersion": "1.0",
  "type": "initialize",
  "requestId": "req-001",
  "gameId": "game-001",
  "participantId": "minimax-d4",
  "aiName": "MinimaxAI",
  "player": "BLACK",
  "config": {
    "searchDepth": 4,
    "alphaBetaEnabled": true,
    "defaultTimeLimitMs": 1000,
    "randomSeed": 2084,
    "evaluationVersion": "mvp-1"
  }
}
```

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `gameId` | string | 必須 | 対局ID |
| `participantId` | string | 必須 | 実験内の参加者設定ID |
| `aiName` | string | 必須 | AI実装名 |
| `player` | string | 必須 | この対局で担当する色 |
| `config` | object | 必須 | AI設定 |
| `config.searchDepth` | integer / null | 任意 | 探索上限深さ |
| `config.alphaBetaEnabled` | boolean / null | 任意 | αβ枝刈りの有効・無効 |
| `config.defaultTimeLimitMs` | integer | 必須 | 参加者設定として記録する標準制限時間。MVPでは実験設定の`perMoveTimeLimitMs`と一致させる |
| `config.randomSeed` | integer | 必須 | このAIプロセスの乱数シード |
| `config.evaluationVersion` | string / null | 任意 | 評価関数バージョン |

### 6.2 初期化応答：`initialized`

```json
{
  "protocolVersion": "1.0",
  "type": "initialized",
  "requestId": "req-001",
  "status": "OK",
  "participantId": "minimax-d4",
  "aiName": "MinimaxAI"
}
```

### 6.3 着手要求：`select_move`

```json
{
  "protocolVersion": "1.0",
  "type": "select_move",
  "requestId": "req-002",
  "gameId": "game-001",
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

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `gameId` | string | 必須 | 対局ID |
| `eventIndex` | integer | 必須 | 成立予定のゲームイベント番号 |
| `player` | string | 必須 | 手番 |
| `board` | string[] | 必須 | 現在盤面 |
| `legalMoves` | string[] | 必須 | Javaが判定した1件以上の合法手 |
| `timeLimitMs` | integer | 必須 | この着手で有効なAI制限時間 |

`select_move.timeLimitMs`をその着手の必須かつ正式な制限時間とします。`initialize.config.defaultTimeLimitMs`はフォールバック値ではなく参加者設定の記録値です。MVPの一括比較実験では、両方を`timeControl.perMoveTimeLimitMs`と一致させます。将来、局面ごとに制限時間を変える場合も、各着手では`select_move.timeLimitMs`を正式値とします。

### 6.4 着手応答：`move_result`

```json
{
  "protocolVersion": "1.0",
  "type": "move_result",
  "requestId": "req-002",
  "move": "D3",
  "evaluation": 12.5,
  "actualSearchDepth": 4,
  "searchedNodes": 15020,
  "aiThinkingTimeMs": 120
}
```

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `move` | string | 必須 | AIが選択した着手 |
| `evaluation` | number / null | 必須 | `rootPlayer`視点の評価値。未使用なら`null` |
| `actualSearchDepth` | integer / null | 必須 | 実際に完了した探索深さ。未使用なら`null` |
| `searchedNodes` | integer / null | 必須 | 探索ノード数。未使用なら`null` |
| `aiThinkingTimeMs` | integer | 必須 | Python内部で計測したAI処理時間 |

Random AIやGreedy AIで使用しない項目は`null`にできます。

`actualSearchDepth`は初期化設定の`searchDepth`と意味を分けます。

- `searchDepth`：設定した探索上限
- `actualSearchDepth`：実際に完了した深さ

### 6.5 終了通知：`game_over`

```json
{
  "protocolVersion": "1.0",
  "type": "game_over",
  "requestId": "req-100",
  "gameId": "game-001",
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
  "protocolVersion": "1.0",
  "type": "game_over_ack",
  "requestId": "req-100",
  "status": "OK"
}
```

### 6.6 プロセス終了要求：`shutdown`

```json
{
  "protocolVersion": "1.0",
  "type": "shutdown",
  "requestId": "req-101"
}
```

応答：

```json
{
  "protocolVersion": "1.0",
  "type": "shutdown_ack",
  "requestId": "req-101",
  "status": "OK"
}
```

応答をflushした後、Pythonプロセスは終了コード0で正常終了します。

### 6.7 エラー応答：`error`

```json
{
  "protocolVersion": "1.0",
  "type": "error",
  "requestId": "req-002",
  "errorCode": "INVALID_REQUEST",
  "message": "board must contain exactly 8 rows",
  "recoverable": false
}
```

JSON自体を解析できない場合：

```json
{
  "protocolVersion": "1.0",
  "type": "error",
  "requestId": null,
  "errorCode": "INVALID_JSON",
  "message": "input line is not valid JSON",
  "recoverable": false
}
```

| エラーコード | 意味 |
|---|---|
| `INVALID_JSON` | JSONとして解析できない |
| `INVALID_REQUEST` | 必須項目不足、型不正、空の合法手など |
| `UNSUPPORTED_VERSION` | 対応していない通信バージョン |
| `UNKNOWN_MESSAGE_TYPE` | 未定義のメッセージ種別 |
| `AI_NOT_FOUND` | 指定されたAIが存在しない |
| `AI_NOT_INITIALIZED` | 初期化前に着手要求を受信 |
| `AI_INTERNAL_ERROR` | AI内部で例外が発生 |
| `TIME_LIMIT_EXCEEDED` | Python自身が制限超過を検知した |

`NO_LEGAL_MOVE`は使用しません。空の`legalMoves`を含む`select_move`はJava側のプロトコル違反であり、Pythonは`INVALID_REQUEST`を返します。

MVPではエラー応答を受けた同じ対局を再送・継続しないため、`recoverable`は常に`false`とします。将来リトライを導入する場合にだけ意味を拡張します。

---

## 7. AIプロセスのライフサイクル

1対局につき、AIごとに1プロセスを起動します。次は正常系です。

```text
1. JavaがPythonプロセスを起動
2. initializeを送信
3. initializedを受信
4. select_move / move_resultを複数回送受信
5. game_overを送信
6. game_over_ackを受信
7. shutdownを送信
8. shutdown_ackを受信
9. Pythonプロセス終了
```

AI vs AIでは黒AI・白AIを別プロセスとして起動します。

異常系では、生存中かつ初期化済みのAIにだけ`game_over`を送ります。すでに異常終了したプロセスや強制終了済みのプロセスには送信しません。`shutdownTimeoutMs`を超えたプロセスはJavaが強制終了します。対局結果確定後に`game_over_ack`、`shutdown_ack`、プロセス終了が失敗しても、確定済みの勝敗は変更せず、終了処理エラーとして記録します。

---

## 8. 正常時の通信フロー

```text
Java                        Python
 │                            │
 │──── initialize ───────────>│
 │<─── initialized ───────────│
 │                            │
 │──── select_move ──────────>│
 │<─── move_result ───────────│
 │                            │
 │──── game_over ────────────>│
 │<─── game_over_ack ─────────│
 │                            │
 │──── shutdown ─────────────>│
 │<─── shutdown_ack ──────────│
```

PASS時は通信を行いません。

---

## 9. エラー処理

### 9.1 Pythonが不正な手を返した場合

Java側は次を行います。

1. `move`が送信済み`legalMoves`に含まれるか確認
2. 含まれない場合は不正手として記録
3. 原因側AIを反則負けとする
4. 盤面へ反映しない
5. 対局を終了する

Random AIへの自動切り替えは行いません。

### 9.2 JSONを解析できない場合

PythonがJavaからの要求を解析できない場合：

- 可能であれば`error`を返す
- 継続不能なら応答後に異常終了する

JavaがPython応答を解析できない場合：

- `initialized`の受信完了前なら対局を`ABORTED`にし、`endReason = INITIALIZATION_ERROR`とする
- 対局開始後の`move_result`なら原因側AIを`FORFEIT`にし、`endReason = COMMUNICATION_ERROR`とする

### 9.3 Pythonプロセスが異常終了した場合

Javaは次を記録します。

- 対局ID
- 参加者ID・AI名・色
- 終了コード
- 最後に送信した`requestId`
- 標準エラー末尾
- 発生日時

初期化中・対局中のどちらであっても、原因側AIが明確なプロセス異常終了は原因側AIの`FORFEIT / PROCESS_ERROR`とします。

### 9.4 `requestId`が一致しない場合

応答を無効とし、エラーログでは`errorType = PROTOCOL_ERROR`、`errorCode = REQUEST_ID_MISMATCH`として記録します。初期化完了前なら`ABORTED / INITIALIZATION_ERROR`、対局開始後なら原因側AIの`FORFEIT / COMMUNICATION_ERROR`とします。

### 9.5 `protocolVersion`が一致しない場合

- Pythonは`UNSUPPORTED_VERSION`を返す
- 初期化完了前に不一致を検出した場合、Javaは対局を開始せず`ABORTED / INITIALIZATION_ERROR`として記録する
- 初期化後の応答で不一致を検出した場合、該当AIの通信違反として`FORFEIT / COMMUNICATION_ERROR`にする
- Java自身が誤ったバージョンを送信した場合は`ABORTED / JAVA_INTERNAL_ERROR`にする
- バージョンを暗黙に読み替えない

### 9.6 Pythonエラー応答のJava側変換

| Python `errorCode` | 発生段階 | Javaの結果 | `endReason` | エラーログ |
|---|---|---|---|---|
| `INVALID_JSON` / `INVALID_REQUEST` / `UNKNOWN_MESSAGE_TYPE` / `UNSUPPORTED_VERSION` | `initialized`受信前 | `ABORTED` | `INITIALIZATION_ERROR` | `PROTOCOL_ERROR` |
| `AI_NOT_FOUND` | `initialized`受信前 | `ABORTED` | `INITIALIZATION_ERROR` | `DATA_VALIDATION_ERROR` |
| `AI_INTERNAL_ERROR` | 初期化中 | 原因側AIの`FORFEIT` | `AI_INTERNAL_ERROR` | `AI_INTERNAL_ERROR` |
| `INVALID_JSON` / `INVALID_REQUEST` / `UNKNOWN_MESSAGE_TYPE` / `UNSUPPORTED_VERSION` / `AI_NOT_INITIALIZED` | 対局開始後 | 原因側AIの`FORFEIT` | `COMMUNICATION_ERROR` | `PROTOCOL_ERROR` |
| `AI_INTERNAL_ERROR` | 対局開始後 | 原因側AIの`FORFEIT` | `AI_INTERNAL_ERROR` | `AI_INTERNAL_ERROR` |
| `TIME_LIMIT_EXCEEDED` | 対局開始後 | 原因側AIの`FORFEIT` | `TIMEOUT` | `TIMEOUT` |

Java自身の不正要求が原因と判定できる場合はAIの責任にせず、`ABORTED / JAVA_INTERNAL_ERROR`とします。

---

## 10. タイムアウト

Java側が正式なタイムアウト判定を行います。

- Pythonは`timeLimitMs`より前に探索を終了するよう努力する
- Javaは通信・スケジューリング遅延を考慮した`javaGraceTimeMs`を設定する
- `javaWaitLimitMs = timeLimitMs + javaGraceTimeMs`とする
- Java待機上限を超えた場合、原因側AIを`FORFEIT / TIMEOUT`とする
- Pythonが`TIME_LIMIT_EXCEEDED`を返した場合も、Javaが応答形式を検証した上で原因側AIを`FORFEIT / TIMEOUT`とする
- `initializeTimeoutMs`を超えた場合は原因側AIの`FORFEIT / INITIALIZATION_TIMEOUT`とする
- `shutdownTimeoutMs`は着手時間とは分けて設定し、超過しても確定済みの対局結果を変更しない
- これらの値は実験メタデータへ保存する

例：

```text
AI制限時間：1000ms
通信猶予：100ms
Java待機上限：1100ms
```

時間項目は次の2つを区別します。

- `aiThinkingTimeMs`：Python内部で計測した処理時間
- `javaObservedTimeMs`：Javaが要求送信直前から完全な応答受信まで計測した時間

`javaObservedTimeMs`は通信メッセージではなくJava側のログで生成します。

Pythonから`TIME_LIMIT_EXCEEDED`が返された場合も、正式な勝敗・終了理由はJavaが決定し、MVPでは`FORFEIT / TIMEOUT`へ変換します。

---

## 11. 標準出力と標準エラー

### 標準出力

通信JSONだけを出力します。

```python
print(json.dumps(response, ensure_ascii=False), flush=True)
```

デバッグ文、進捗表示、ライブラリのログを標準出力へ出してはいけません。

### 標準エラー

デバッグ情報と例外情報を出力します。

```python
print("search started", file=sys.stderr, flush=True)
```

Java側は標準エラーを別スレッドで継続的に読み取り、パイプ詰まりを防ぎます。

---

## 12. バージョン管理

MVPでは通信仕様`1.0`を使用し、JavaとPythonの`protocolVersion`が完全一致する場合だけ通信します。

### Post-MVPでのマイナーバージョン変更

後方互換性がある任意項目追加に対して`1.0 → 1.1`のような管理を導入できます。ただし、その際は対応可能なバージョン範囲、未知項目の無視規則、必須項目判定を別途定義します。MVPではマイナーバージョンの自動互換判定を行いません。

### メジャーバージョン変更

後方互換性がない変更。

```text
1.0 → 2.0
```

例：

- 盤面表現の変更
- 座標形式の変更
- 必須項目の変更
- 項目の意味変更
- メッセージ構造の全面変更

項目名を同じまま意味だけ変えることは避けます。

---

## 13. 実装上の注意

### Java側

- `ProcessBuilder`でPython 3.14.4環境を起動する
- 入出力はUTF-8
- 送信後に改行とflushを行う
- 標準出力と標準エラーを別々に読む
- 応答待ちへタイムアウトを設定する
- `requestId`と`protocolVersion`を検証する
- 返却手を再検証する
- `javaObservedTimeMs`をJavaで計測する
- 正常終了と強制終了を実装する

### Python側

- 1行ずつ標準入力を読む
- 行ごとにJSONを解析する
- 応答を1行で返してflushする
- デバッグ出力を標準エラーへ出す
- 未知のメッセージ種別へ`error`を返す
- 例外を握りつぶさない
- `select_move.legalMoves`が空なら`INVALID_REQUEST`を返す
- 着手候補をJavaの`legalMoves`へ限定する

---

## 14. 本仕様の受入条件

- [ ] JavaからPythonプロセスを起動できる
- [ ] `initialize`を送受信できる
- [ ] 参加者IDとAI設定を初期化できる
- [ ] `select_move`を送受信できる
- [ ] `eventIndex`を送信できる
- [ ] PythonがJavaの合法手一覧から着手を返せる
- [ ] Javaが返却手を再検証できる
- [ ] `actualSearchDepth`と設定深さを区別できる
- [ ] AI思考時間とJava観測時間を区別できる
- [ ] PASS時に`select_move`を送信しない
- [ ] `game_over`と`shutdown`を送受信できる
- [ ] JSON以外の出力が標準出力に混入しない
- [ ] Pythonの標準エラーをJavaが記録できる
- [ ] タイムアウト、不正手、異常終了を検出できる
- [ ] `requestId`を`gameId`内で一意に発行し、要求と応答を対応付けられる
- [ ] 不正JSON、要求ID欠落・型不正時に`requestId: null`を扱える
- [ ] MVPでは`protocolVersion`の完全一致だけを許可できる
- [ ] 初期化時の通信・設定不整合を`ABORTED / INITIALIZATION_ERROR`にできる
- [ ] AI初期化タイムアウトを`FORFEIT / INITIALIZATION_TIMEOUT`にできる
- [ ] 対局開始後の通信違反を`COMMUNICATION_ERROR`として`FORFEIT`にできる
- [ ] 対局結果確定後の終了処理失敗で確定済み勝敗を変更しない
