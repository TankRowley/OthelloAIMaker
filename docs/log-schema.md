# Othello AI Log Schema

本ドキュメントは、オセロAIプロジェクトで保存するログの項目名、型、必須条件、保存形式を定義します。

`communication-protocol.md`で定義したJava-Python間の通信項目、`experiment-rules.md`で定義した実験条件と整合させます。

---

## 目次

1. [目的](#1-目的)
2. [基本方針](#2-基本方針)
3. [保存形式と保存場所](#3-保存形式と保存場所)
4. [共通ルール](#4-共通ルール)
5. [対局ログ](#5-対局ログ)
6. [ゲームイベントログ](#6-ゲームイベントログ)
7. [エラーログ](#7-エラーログ)
8. [実験メタデータ](#8-実験メタデータ)
9. [開幕局面データ](#9-開幕局面データ)
10. [盤面表現](#10-盤面表現)
11. [欠損値の扱い](#11-欠損値の扱い)
12. [ログ出力のタイミング](#12-ログ出力のタイミング)
13. [データ検証ルール](#13-データ検証ルール)
14. [本仕様の受入条件](#14-本仕様の受入条件)

---

## 1. 目的

ログの目的は次のとおりです。

- AI同士の強さを比較する
- 勝率、石数差、思考時間、探索速度を集計する
- 黒白・開幕局面による偏りを確認する
- AIの不正手、タイムアウト、異常終了を調査する
- 同じ条件で実験を再現する
- JavaとPython間の不具合を追跡する
- 設定違いの同名AIを区別する

---

## 2. 基本方針

### 2.1 ログの種類

MVPでは、ログを次の4種類に分けます。

| ログ | 内容 |
|---|---|
| 対局ログ | 1局ごとの最終結果 |
| ゲームイベントログ | MOVEとPASSの時系列 |
| エラーログ | 不正手、タイムアウト、通信・プロセス・内部エラー |
| 実験メタデータ | 参加者設定、開幕局面セット、シード、実行環境 |

### 2.2 正式な保存元

| 処理 | 主担当 |
|---|---|
| 対局結果の確定 | Java |
| MOVE・PASSの正式確定 | Java |
| AI探索情報の生成 | Python AI |
| AI探索情報と正式イベントの統合 | Java |
| ログファイルへの保存 | Java |
| 集計・分析 | Python Analytics |
| ログ形式の管理 | Java担当・データ担当 |

Python AIは正式ログファイルへ直接書き込みません。

### 2.3 イベントの定義

- `eventIndex`：MOVEとPASSを含め、1から増える局内通し番号
- `moveNumber`：MOVEだけに付く1からの着手番号。PASSでは`null`
- `totalEvents`：MOVEとPASSの総数
- `totalMoves`：MOVEの総数

---

## 3. 保存形式と保存場所

### 3.1 保存形式

| データ | 形式 |
|---|---|
| 対局ログ | CSV |
| ゲームイベントログ | JSON Lines |
| エラーログ | JSON Lines |
| 実験メタデータ | JSON |
| 開幕局面セット | JSON |

### 3.2 正式な保存場所

実験単位の生ログは、次の1か所だけに保存します。

```text
data/experiments/{experimentId}/
├─ metadata.json
├─ game-results.csv
├─ game-events.jsonl
└─ error-logs.jsonl
```

`data/logs/`などへ同じ生ログを複製しません。

集計・グラフ・レポートは生成物として分離します。

```text
data/reports/{experimentId}/
├─ summary.json
├─ report.md
└─ figures/
```

`summary.json`には最低限、次の件数を保存します。

```json
{
  "gameCount": 100,
  "executedGameCount": 100,
  "completedGameCount": 100,
  "abortedGameCount": 0,
  "uniqueConditionCount": 20,
  "duplicateConditionCount": 80
}
```

MVPの`uniqueConditionCount`は、`openingId`、`blackParticipantId`、`whiteParticipantId`、`perMoveTimeLimitMs`、`javaGraceTimeMs`、`javaWaitLimitMs`、`initializeTimeoutMs`、`shutdownTimeoutMs`を条件キーとし、該当側が`RandomAI`の場合だけそのAIシードを加えて重複排除します。`executedGameCount = completedGameCount + abortedGameCount`、`duplicateConditionCount = executedGameCount - uniqueConditionCount`とします。

---

## 4. 共通ルール

### 4.1 命名規則

JSONとCSVの項目名はlowerCamelCaseに統一します。

### 4.2 時間単位

時間はミリ秒で保存し、項目名の末尾を`Ms`にします。

### 4.3 ID

| ID | 例 |
|---|---|
| 実験ID | `exp-2026-001` |
| 対局ID | `game-0001` |
| 参加者ID | `minimax-d4-ab-on` |
| 開幕局面ID | `opening-001` |
| 要求ID | `req-001` |
| エラーID | `error-001` |

IDは文字列として扱います。

### 4.4 日時

ISO 8601形式でタイムゾーンを含めます。

```text
2026-06-26T10:15:30+09:00
```

### 4.5 色

```text
BLACK
WHITE
```

### 4.6 勝者

| 値 | 意味 |
|---|---|
| `BLACK` | 黒の勝利 |
| `WHITE` | 白の勝利 |
| `DRAW` | 引き分け |
| `NONE` | 勝者を確定できない中断 |

### 4.7 結果種別

| 値 | 意味 |
|---|---|
| `BOARD_RESULT` | 正常終了し、石数で決着 |
| `FORFEIT` | 不正手・タイムアウト・AI異常などによる反則負け |
| `ABORTED` | 原因側または勝者を確定できず中断 |

### 4.8 終了理由

| 値 | 結果種別 | 意味 |
|---|---|---|
| `NORMAL` | `BOARD_RESULT` | 両者が置けない、または盤面が埋まった |
| `ILLEGAL_MOVE` | `FORFEIT` | AIが不正手を返した |
| `TIMEOUT` | `FORFEIT` | AI応答がJava待機上限を超えた、またはPythonが`TIME_LIMIT_EXCEEDED`を返した |
| `PROCESS_ERROR` | `FORFEIT` | 原因側AIのPythonプロセスが初期化中または対局中に異常終了した |
| `COMMUNICATION_ERROR` | `FORFEIT` | 初期化後のAI応答JSON、要求対応付け、項目仕様に違反した |
| `AI_INTERNAL_ERROR` | `FORFEIT` | Python AI内部で継続不能なエラーが発生した |
| `INITIALIZATION_ERROR` | `ABORTED` | `initialized`受信前のJSON、項目、要求ID、バージョン、AI選択などの初期化処理に失敗した |
| `INITIALIZATION_TIMEOUT` | `FORFEIT` | 原因側AIの初期化応答が`initializeTimeoutMs`を超えた |
| `MANUAL_STOP` | `ABORTED` | 人間が中断した |
| `JAVA_INTERNAL_ERROR` | `ABORTED` | Java内部で継続不能になった、またはJavaが不正な通信要求を生成した |
| `DATA_VALIDATION_ERROR` | `ABORTED` | 実験設定・開幕局面・入力データの検証に失敗した |
| `LOG_WRITE_ERROR` | `ABORTED` | 正式ログの保存に失敗した |

初期化完了前のプロトコル・設定不一致は、発行済みの`gameId`に対する`ABORTED / INITIALIZATION_ERROR`として記録します。原因側AIの初期化応答の待機上限超過は`FORFEIT / INITIALIZATION_TIMEOUT`です。初期化後にAI応答側で発生したプロトコル違反は`FORFEIT / COMMUNICATION_ERROR`とします。実験設定の検証失敗が対局ID発行前に発生した場合は、`gameId = null`のエラーログだけを保存し、`game-results.csv`へ対局行を追加しません。対局結果確定後の`game_over`・`shutdown`失敗はエラーログへ追加しますが、確定済みの対局ログを上書きしません。

---

## 5. 対局ログ

対局ログは1局につき1行保存します。

### 5.1 保存例

```csv
gameId,experimentId,gameIndex,pairIndex,openingId,startedAt,endedAt,blackParticipantId,whiteParticipantId,blackPlayerName,whitePlayerName,winner,resultType,faultPlayer,blackCount,whiteCount,discDifference,totalMoves,totalEvents,totalTimeMs,endReason,gameSeed,blackAiSeed,whiteAiSeed,protocolVersion
game-0001,exp-2026-001,1,1,opening-001,2026-06-26T10:00:00+09:00,2026-06-26T10:00:08+09:00,minimax-d4,greedy-v1,MinimaxAI,GreedyAI,BLACK,BOARD_RESULT,,41,23,18,56,57,8120,NORMAL,43,86,87,1.0
```

### 5.2 項目定義

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `gameId` | string | 必須 | 対局ID |
| `experimentId` | string | 必須 | 実験ID。手動対戦も自動生成した実験IDを持つ |
| `gameIndex` | integer | 必須 | 実験内の1から始まる対局番号 |
| `pairIndex` | integer / null | 必須 | 黒白入替2局をまとめる1から始まるペア番号。単発・手動対戦は空欄 |
| `openingId` | string | 必須 | 使用した開幕局面ID。標準初期盤面は`standard-initial` |
| `startedAt` | string | 必須 | 開始日時 |
| `endedAt` | string | 必須 | 終了日時 |
| `blackParticipantId` | string | 必須 | 黒側参加者設定ID |
| `whiteParticipantId` | string | 必須 | 白側参加者設定ID |
| `blackPlayerName` | string | 必須 | 黒側参加者の`displayName` |
| `whitePlayerName` | string | 必須 | 白側参加者の`displayName` |
| `winner` | string | 必須 | `BLACK`、`WHITE`、`DRAW`、`NONE` |
| `resultType` | string | 必須 | `BOARD_RESULT`、`FORFEIT`、`ABORTED` |
| `faultPlayer` | string / null | 必須 | 原因側の色。該当なし・不明は`null` |
| `blackCount` | integer | 必須 | 終了時点の黒石数 |
| `whiteCount` | integer | 必須 | 終了時点の白石数 |
| `discDifference` | integer | 必須 | `blackCount - whiteCount` |
| `totalMoves` | integer | 必須 | この対局中に正式適用したMOVE数 |
| `totalEvents` | integer | 必須 | この対局中のMOVE・PASS総数 |
| `totalTimeMs` | integer | 必須 | 最初の手番処理開始から対局結果確定までの時間。Python起動・初期化・shutdownは含めない |
| `endReason` | string | 必須 | 終了理由 |
| `gameSeed` | integer / null | 必須 | 対局単位のシード。再現実験でない単発・手動対戦は空欄 |
| `blackAiSeed` | integer / null | 必須 | 黒がAIの場合のAIシード。人間なら空欄 |
| `whiteAiSeed` | integer / null | 必須 | 白がAIの場合のAIシード。人間なら空欄 |
| `protocolVersion` | string / null | 必須 | 使用した通信仕様バージョン。人間同士でPython通信を使わない場合は空欄 |

### 5.3 異常終了時の勝者

原因側が明確な`FORFEIT`では、反対側を勝者にします。初期化タイムアウト、AI内部エラー、プロセス異常終了も原因側AIが明確ならこの規則を適用します。

最初の手番処理前に終了した場合は、`totalMoves = 0`、`totalEvents = 0`、`totalTimeMs = 0`とし、`blackCount`と`whiteCount`には開幕局面の石数を保存します。`ABORTED / INITIALIZATION_ERROR`では`winner = NONE`、`faultPlayer = null`とし、原因となった参加者情報はエラーログへ保存します。

例：黒AIがタイムアウトした場合

```json
{
  "winner": "WHITE",
  "resultType": "FORFEIT",
  "faultPlayer": "BLACK",
  "endReason": "TIMEOUT"
}
```

勝者を決められない場合だけ`winner: NONE`を使用します。

---

## 6. ゲームイベントログ

ゲームイベントログは、MOVEまたはPASSが正式に確定するたびに1件保存します。

ファイル名：

```text
game-events.jsonl
```

### 6.1 MOVEの保存例

```json
{
  "gameId": "game-0001",
  "experimentId": "exp-2026-001",
  "eventIndex": 18,
  "moveNumber": 18,
  "eventType": "MOVE",
  "requestId": "req-020",
  "player": "BLACK",
  "participantId": "minimax-d4",
  "playerName": "MinimaxAI",
  "move": "D3",
  "boardBefore": [
    "........",
    "........",
    "........",
    "...WB...",
    "...BW...",
    "........",
    "........",
    "........"
  ],
  "boardAfter": [
    "........",
    "........",
    "...B....",
    "...BB...",
    "...BW...",
    "........",
    "........",
    "........"
  ],
  "legalMoves": ["D3", "C4", "F5", "E6"],
  "legalMoveCount": 4,
  "flippedPositions": ["D4"],
  "flippedCount": 1,
  "evaluation": 12.5,
  "configuredSearchDepth": 4,
  "actualSearchDepth": 4,
  "searchedNodes": 15020,
  "aiThinkingTimeMs": 120,
  "javaObservedTimeMs": 127,
  "timeLimitMs": 1000,
  "createdAt": "2026-06-26T10:00:03+09:00"
}
```

> `flippedPositions`には着手位置自身を含めません。例では実際に裏返した位置を記述してください。

### 6.2 PASSの保存例

```json
{
  "gameId": "game-0001",
  "experimentId": "exp-2026-001",
  "eventIndex": 28,
  "moveNumber": null,
  "eventType": "PASS",
  "requestId": null,
  "player": "WHITE",
  "participantId": "greedy-v1",
  "playerName": "GreedyAI",
  "move": null,
  "boardBefore": [
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBW.",
    "BBBBBB.."
  ],
  "boardAfter": [
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBBB",
    "BBBBBBW.",
    "BBBBBB.."
  ],
  "legalMoves": [],
  "legalMoveCount": 0,
  "flippedPositions": [],
  "flippedCount": 0,
  "evaluation": null,
  "configuredSearchDepth": null,
  "actualSearchDepth": null,
  "searchedNodes": null,
  "aiThinkingTimeMs": null,
  "javaObservedTimeMs": null,
  "timeLimitMs": null,
  "createdAt": "2026-06-26T10:00:05+09:00"
}
```

PASSではPythonへ着手要求を送らないため、AI関連項目は`null`です。

### 6.3 共通項目定義

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `gameId` | string | 必須 | 対局ID |
| `experimentId` | string | 必須 | 実験ID |
| `eventIndex` | integer | 必須 | MOVE・PASSを含む局内連番 |
| `moveNumber` | integer / null | 必須 | MOVEの着手番号。PASSは`null` |
| `eventType` | string | 必須 | `MOVE`または`PASS` |
| `requestId` | string / null | 必須 | AIへ要求した場合のID |
| `player` | string | 必須 | イベントの手番色 |
| `participantId` | string | 必須 | 参加者設定ID |
| `playerName` | string | 必須 | 参加者の`displayName` |
| `move` | string / null | 必須 | MOVEの座標。PASSは`null` |
| `boardBefore` | string[] | 必須 | イベント前盤面 |
| `boardAfter` | string[] | 必須 | イベント後盤面。PASSは前と同一 |
| `legalMoves` | string[] | 必須 | イベント前の正式な合法手 |
| `legalMoveCount` | integer | 必須 | 合法手数 |
| `flippedPositions` | string[] | 必須 | 裏返した位置。PASSは空配列 |
| `flippedCount` | integer | 必須 | 裏返した石数 |
| `evaluation` | number / null | 必須 | AI評価値。人間・PASS・未使用AIは`null` |
| `configuredSearchDepth` | integer / null | 必須 | 初期化設定の探索上限 |
| `actualSearchDepth` | integer / null | 必須 | AI応答の実完了深さ |
| `searchedNodes` | integer / null | 必須 | 探索ノード数 |
| `aiThinkingTimeMs` | integer / null | 必須 | Python内部のAI処理時間 |
| `javaObservedTimeMs` | integer / null | 必須 | Javaが観測した要求・応答時間 |
| `timeLimitMs` | integer / null | 必須 | AI着手の制限時間 |
| `createdAt` | string | 必須 | ログ作成日時 |

`isLegal`と`isTimeout`は保存しません。正式MOVEは必ず合法であり、タイムアウト時はMOVEイベントが成立せず、エラーログと対局ログへ記録されるためです。

### 6.4 人間プレイヤー

人間のMOVEでは次を`null`にします。

- `requestId`
- `evaluation`
- `configuredSearchDepth`
- `actualSearchDepth`
- `searchedNodes`
- `aiThinkingTimeMs`
- `javaObservedTimeMs`
- `timeLimitMs`

---

## 7. エラーログ

異常が発生するたびに1件保存します。

### 7.1 保存例

```json
{
  "errorId": "error-001",
  "gameId": "game-0001",
  "experimentId": "exp-2026-001",
  "attemptedEventIndex": 18,
  "requestId": "req-020",
  "faultPlayer": "BLACK",
  "participantId": "minimax-d4",
  "aiName": "MinimaxAI",
  "errorType": "ILLEGAL_MOVE",
  "errorCode": "MOVE_NOT_IN_LEGAL_MOVES",
  "message": "AI returned H8, but legal moves were C3,D3,F4",
  "receivedData": {
    "move": "H8"
  },
  "rawLine": null,
  "processExitCode": null,
  "stderrTail": null,
  "aiThinkingTimeMs": null,
  "javaObservedTimeMs": 127,
  "timeLimitMs": 1000,
  "javaWaitLimitMs": 1100,
  "recoverable": false,
  "createdAt": "2026-06-26T10:00:03+09:00"
}
```

### 7.2 項目定義

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `errorId` | string | 必須 | エラーID |
| `gameId` | string / null | 必須 | 対局開始前なら`null`可 |
| `experimentId` | string | 必須 | 実験ID |
| `attemptedEventIndex` | integer / null | 必須 | 成立すれば使用する予定だったイベント番号。正式イベント番号ではない |
| `requestId` | string / null | 必須 | 関連要求ID。JSON解析不能、欠落、`null`、型不正などで有効なIDを取得できない場合は`null` |
| `faultPlayer` | string / null | 必須 | 原因側の色 |
| `participantId` | string / null | 必須 | 原因参加者ID |
| `aiName` | string / null | 必須 | 原因AI名 |
| `errorType` | string | 必須 | エラー分類 |
| `errorCode` | string | 必須 | 詳細コード |
| `message` | string | 必須 | 説明 |
| `receivedData` | object / null | 必須 | 問題のある解析済みデータ |
| `rawLine` | string / null | 必須 | JSON解析不能時などの生データ。長さ制限を設ける |
| `processExitCode` | integer / null | 必須 | Python終了コード |
| `stderrTail` | string / null | 必須 | 標準エラー末尾。長さ制限を設ける |
| `aiThinkingTimeMs` | integer / null | 必須 | Pythonが応答内で報告できた処理時間。応答不能なら`null` |
| `javaObservedTimeMs` | integer / null | 必須 | Javaが要求送信からエラー確定まで観測した時間 |
| `timeLimitMs` | integer / null | 必須 | 対象着手に設定したAI制限時間 |
| `javaWaitLimitMs` | integer / null | 必須 | 対象要求に対するJavaの正式待機上限 |
| `recoverable` | boolean | 必須 | 同じ対局を継続可能か。MVPでは常に`false` |
| `createdAt` | string | 必須 | 発生日時 |

### 7.3 エラー分類

| 値 | 意味 |
|---|---|
| `ILLEGAL_MOVE` | AIが合法手外を返した |
| `TIMEOUT` | Java待機上限超過、Pythonの`TIME_LIMIT_EXCEEDED`、初期化待機上限超過 |
| `INVALID_JSON` | JSON解析失敗 |
| `PROTOCOL_ERROR` | バージョン・要求ID・項目仕様違反 |
| `PROCESS_ERROR` | Pythonプロセス異常 |
| `AI_INTERNAL_ERROR` | Python AI内部エラー |
| `JAVA_INTERNAL_ERROR` | Java内部エラー |
| `LOG_WRITE_ERROR` | 正式ログ保存失敗 |
| `DATA_VALIDATION_ERROR` | 設定・開幕局面・ログ検証失敗 |
| `POST_GAME_CLEANUP_ERROR` | 対局結果確定後の`game_over`、`shutdown`、プロセス終了処理の失敗 |

### 7.4 エラーと対局結果の対応

| 発生状況 | `resultType` | `endReason` | `errorType`の例 |
|---|---|---|---|
| 初期化中の不正JSON・項目・要求ID・バージョン違反 | `ABORTED` | `INITIALIZATION_ERROR` | `PROTOCOL_ERROR` |
| 初期化中のAI未登録・設定不整合 | `ABORTED` | `INITIALIZATION_ERROR` | `DATA_VALIDATION_ERROR` |
| 初期化中のAI内部例外 | `FORFEIT` | `AI_INTERNAL_ERROR` | `AI_INTERNAL_ERROR` |
| 初期化中のプロセス異常終了 | `FORFEIT` | `PROCESS_ERROR` | `PROCESS_ERROR` |
| 初期化応答の待機上限超過 | `FORFEIT` | `INITIALIZATION_TIMEOUT` | `TIMEOUT` |
| 対局開始後の不正JSON・要求ID・項目・バージョン違反 | `FORFEIT` | `COMMUNICATION_ERROR` | `PROTOCOL_ERROR` |
| 対局開始後のプロセス異常終了 | `FORFEIT` | `PROCESS_ERROR` | `PROCESS_ERROR` |
| AI内部の継続不能エラー | `FORFEIT` | `AI_INTERNAL_ERROR` | `AI_INTERNAL_ERROR` |
| Java待機上限超過または`TIME_LIMIT_EXCEEDED` | `FORFEIT` | `TIMEOUT` | `TIMEOUT` |
| 対局結果確定後の終了処理失敗 | 変更しない | 変更しない | `POST_GAME_CLEANUP_ERROR` |

`PROTOCOL_ERROR`はエラーログの分類、`COMMUNICATION_ERROR`は対局ログの終了理由です。両者を同じ列挙として扱いません。

---

## 8. 実験メタデータ

実験開始時に`metadata.json`を1件保存します。

### 8.1 保存例

```json
{
  "experimentId": "exp-2026-001",
  "experimentName": "Minimax depth 4 vs Greedy",
  "description": "MVP版MinimaxとGreedyのペア比較",
  "createdAt": "2026-06-26T09:55:00+09:00",
  "gameCount": 100,
  "swapColors": true,
  "protocolVersion": "1.0",
  "baseRandomSeed": 42,
  "openingSetId": "mvp-openings-v1",
  "openingSelectionRule": "ROUND_ROBIN",
  "timeControl": {
    "perMoveTimeLimitMs": 1000,
    "javaGraceTimeMs": 100,
    "javaWaitLimitMs": 1100,
    "initializeTimeoutMs": 3000,
    "shutdownTimeoutMs": 1000
  },
  "seedRule": {
    "pairSeed": "baseRandomSeed + pairIndex",
    "gameSeed": "baseRandomSeed + gameIndex",
    "participant0AiSeed": "pairSeed * 2",
    "participant1AiSeed": "pairSeed * 2 + 1",
    "colorMapping": "blackAiSeed and whiteAiSeed receive the seed of the participant assigned to that color"
  },
  "participants": [
    {
      "participantId": "minimax-d4",
      "participantType": "AI",
      "displayName": "MinimaxAI",
      "aiName": "MinimaxAI",
      "config": {
        "searchDepth": 4,
        "alphaBetaEnabled": true,
        "defaultTimeLimitMs": 1000,
        "evaluationVersion": "mvp-1"
      }
    },
    {
      "participantId": "greedy-v1",
      "participantType": "AI",
      "displayName": "GreedyAI",
      "aiName": "GreedyAI",
      "config": {
        "searchDepth": null,
        "alphaBetaEnabled": null,
        "defaultTimeLimitMs": 1000,
        "evaluationVersion": "greedy-1"
      }
    }
  ],
  "environment": {
    "javaVersion": "21",
    "mavenVersion": "3.9.x",
    "pythonVersion": "3.14.4",
    "os": "Windows",
    "gitCommit": "abcdef1",
    "requirementsHash": "sha256:..."
  }
}
```

### 8.2 項目定義

| 項目 | 型 | 必須 | 説明 |
|---|---|---:|---|
| `experimentId` | string | 必須 | 実験ID |
| `experimentName` | string | 必須 | 実験名 |
| `description` | string / null | 必須 | 説明 |
| `createdAt` | string | 必須 | 開始日時 |
| `gameCount` | integer | 必須 | 実行予定局数。ペア対戦では偶数 |
| `swapColors` | boolean | 必須 | 同一局面で色を交換するか |
| `protocolVersion` | string / null | 必須 | 使用した通信仕様。Python通信を使わない場合は`null` |
| `baseRandomSeed` | integer / null | 必須 | 実験全体の基準シード。再現実験でない手動対戦は`null` |
| `openingSetId` | string | 必須 | 開幕局面セットID |
| `openingSelectionRule` | string | 必須 | 比較実験は`ROUND_ROBIN`、単発・手動対戦は`SINGLE` |
| `timeControl` | object / null | 必須 | AI制限時間、Java猶予・待機上限、初期化・終了タイムアウト。AI不使用なら`null` |
| `seedRule` | object / null | 必須 | 対局・AIシードの生成規則。再現実験でない手動対戦は`null` |
| `participants` | object[] | 必須 | 参加者設定。MVP比較実験では2件 |
| `environment` | object | 必須 | 実行環境 |

`blackConfig`と`whiteConfig`は使用しません。色交換後も参加者設定を追跡できるように、色に依存しない`participants`で管理します。

各参加者は次を持ちます。

- `participantId`：設定を含む一意なID。1つの実験内で重複禁止
- `participantType`：`AI`または`HUMAN`
- `displayName`：表示名
- `aiName`：AIの場合の実装名。人間は`null`
- `config`：AI設定。人間は`null`

比較実験では、各AI参加者の`config.defaultTimeLimitMs`を`timeControl.perMoveTimeLimitMs`と一致させ、`javaWaitLimitMs = perMoveTimeLimitMs + javaGraceTimeMs`を満たします。

手動対戦も自動生成した`experimentId`と`metadata.json`を持ちます。手動対戦では次を使用します。

- `gameCount = 1`
- `swapColors = false`
- `openingSetId = standard-initial`または実際に使用した単一局面セット
- `openingSelectionRule = SINGLE`
- 再現実験でなければ`baseRandomSeed`と`seedRule`は`null`
- AIを使用しなければ`protocolVersion`と`timeControl`は`null`
- `pairIndex`、`gameSeed`、AI未使用側のシードは空欄

---

## 9. 開幕局面データ

保存先：

```text
data/openings/mvp-openings.json
```

### 9.1 保存例

```json
{
  "openingSetId": "mvp-openings-v1",
  "description": "Javaルールエンジンで生成したMVP比較用局面",
  "positions": [
    {
      "openingId": "opening-001",
      "board": [
        "........",
        "........",
        "..WB....",
        "..WBB...",
        "..WWW...",
        "........",
        "........",
        "........"
      ],
      "nextPlayer": "BLACK",
      "initialMoveCount": 4,
      "generationSeed": 101,
      "moveSequence": ["D3", "C3", "C4", "C5"]
    }
  ]
}
```

### 9.2 ルール

- `openingSetId`は空でない文字列とする
- `openingId`は同一セット内で一意とする
- `board`は8行×8列で、文字は`B`・`W`・`.`だけとする
- 開幕局面はJavaルールエンジンによる合法手列から生成する
- `moveSequence`を標準初期盤面から再生した結果と`board`が一致することをテストする
- `nextPlayer`が再生後の手番と一致することを確認する
- `initialMoveCount = moveSequence.length`とする
- MVP比較用セットは10局面以上とする
- 同一局面を両参加者の黒白を交換して使用する
- オープニングブックとは別物である

---

## 10. 盤面表現

通信仕様と同じ形式を使用します。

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

対局CSVには盤面を保存しません。盤面はイベントJSONLと開幕局面JSONに保存します。

---

## 11. 欠損値の扱い

### JSON

適用対象外または取得不能な値は`null`を使用します。

### CSV

値が存在しない場合は空欄とします。

### 使用禁止

意味不明な代替値を使用しません。

```text
-1
9999
N/A
```

正式な列挙値である`NONE`は、勝者を確定できない場合だけ使用できます。

---

## 12. ログ出力のタイミング

### 実験開始前

1. `experimentId`と保存先パスを最低限検証する
2. 実験ディレクトリを作成する
3. 実験設定と開幕局面を完全検証する
4. 検証失敗時は`gameId = null`の`DATA_VALIDATION_ERROR`を可能な範囲で`error-logs.jsonl`へ保存し、対局ログは作成しない
5. 検証成功後に`metadata.json`を原子的に保存する
6. メタデータ保存失敗時は実験を開始しない

`experimentId`自体が保存先として不正でディレクトリを作れない場合は正式ログを作成できないため、標準エラーへ出力して終了します。

### 対局開始時

- 対局IDを発行する
- 開幕局面、参加者の色、各シードを確定する
- 開始日時を保持する

### MOVE時

1. 着手前盤面と合法手を保持
2. AIの場合は要求送信・応答受信
3. Javaで応答と合法性を検証
4. 正式な着手を適用
5. 着手後盤面を保持
6. MOVEイベントを即時追記する

### PASS時

1. Javaが合法手なしを判定する
2. Pythonへ要求を送らない
3. PASSを正式適用する
4. PASSイベントを即時追記する
5. 連続PASSが2回になった場合は正常終了する

盤面が64マス埋まった場合はPASSを追加せず直ちに終了します。盤面が埋まっていない状態で両者が置けない場合は、原則として2件の連続PASSが記録されます。

### エラー発生時

1. エラーログを可能な限り即時保存する
2. 対局結果を確定する
3. 対局ログへ終了理由を保存する
4. 継続不能なら対局または実験を終了する

### 対局終了時

対局結果をCSVへ1行追記します。

---

## 13. データ検証ルール

### 13.1 対局結果

```text
0 <= blackCount <= 64
0 <= whiteCount <= 64
blackCount + whiteCount <= 64
```

### 13.2 石数差

```text
discDifference = blackCount - whiteCount
```

### 13.3 正常終了時の勝者

`resultType = BOARD_RESULT`かつ`endReason = NORMAL`の場合：

```text
blackCount > whiteCount → BLACK
blackCount < whiteCount → WHITE
blackCount = whiteCount → DRAW
faultPlayer = null
```

### 13.4 反則負け

`resultType = FORFEIT`の場合：

```text
faultPlayer = BLACK → winner = WHITE
faultPlayer = WHITE → winner = BLACK
```

### 13.5 中断

`resultType = ABORTED`の場合、原則として：

```text
winner = NONE
```

### 13.6 イベント番号

対局内の正式なMOVE・PASSだけを対象に：

```text
eventIndex = 1, 2, 3, ... totalEvents
```

重複・欠番を許可しません。成立しなかったAI要求の予定番号はイベントログへ書かず、エラーログの`attemptedEventIndex`へ記録します。

### 13.7 着手番号

MOVEだけを抽出したとき：

```text
moveNumber = 1, 2, 3, ... totalMoves
```

PASSでは`moveNumber = null`です。

開幕局面から開始した場合でも、イベントログの`moveNumber`はその対局で新たに適用したMOVEを1から数えます。開幕までの着手数は`OpeningPosition.initialMoveCount`で管理します。

### 13.8 MOVEイベント

- `move != null`
- `legalMoveCount >= 1`
- `move`が`legalMoves`に含まれる
- `flippedCount >= 1`
- `flippedCount = flippedPositions.length`
- `boardAfter != boardBefore`

### 13.9 PASSイベント

- `move = null`
- `moveNumber = null`
- `requestId = null`
- `legalMoves = []`
- `legalMoveCount = 0`
- `flippedPositions = []`
- `flippedCount = 0`
- `boardAfter = boardBefore`
- AI探索項目は`null`
- 盤面充足による終了では追加PASSを記録しない
- 盤面未充足で両者が置けない場合は2件の連続PASSで終了する

### 13.10 探索深さ

両方が非`null`なら：

```text
0 <= actualSearchDepth <= configuredSearchDepth
```

### 13.11 時間

```text
aiThinkingTimeMs >= 0
javaObservedTimeMs >= 0
```

通常は`javaObservedTimeMs >= aiThinkingTimeMs`が期待されますが、計測粒度・時計差・実装誤差を考慮し、絶対条件にはしません。

### 13.12 手動・単発対戦

- `experimentId`と`gameIndex`は必須
- `pairIndex`と`gameSeed`は`null`可
- 人間側のAIシードは`null`
- 人間同士でPython通信を使わない場合、`protocolVersion`と`timeControl`は`null`
- 再現実験でない場合、`baseRandomSeed`と`seedRule`は`null`
- `openingSelectionRule = SINGLE`とする
- `participantType = HUMAN`の参加者は`aiName`と`config`を`null`にする

### 13.13 シード

MVPの既定規則：

```text
pairIndex = ceil(gameIndex / 2)
pairSeed = baseRandomSeed + pairIndex
gameSeed = baseRandomSeed + gameIndex
participant[0]AiSeed = pairSeed * 2
participant[1]AiSeed = pairSeed * 2 + 1
```

黒白を交換した2局でも、同じ参加者には同じ参加者シードを割り当てます。対局ログの`blackAiSeed`と`whiteAiSeed`には、その対局で各色を担当した参加者のシードを記録します。

メタデータの`seedRule`と実際の対局ログが一致することを確認します。

---

## 14. 本仕様の受入条件

- [ ] 対局ログをCSVで保存できる
- [ ] MOVE・PASSを`game-events.jsonl`へ保存できる
- [ ] エラーログをJSONLで保存できる
- [ ] 実験メタデータをJSONで保存できる
- [ ] 生ログの正式な保存場所が1か所に統一されている
- [ ] `gameId`で対局ログとイベントログを結合できる
- [ ] `experimentId`で実験データを集約できる
- [ ] `participantId`で色交換後も同じ設定を追跡できる
- [ ] `eventIndex`と`moveNumber`を区別できる
- [ ] MOVEとPASSを同じ項目構造で読み込める
- [ ] 異常時に勝者・結果種別・原因側・終了理由を分けて保存できる
- [ ] 初期化時の通信・設定不整合を`ABORTED / INITIALIZATION_ERROR`へ分類できる
- [ ] AI初期化タイムアウトを`FORFEIT / INITIALIZATION_TIMEOUT`へ分類できる
- [ ] 対局開始後の通信エラーを`COMMUNICATION_ERROR`として`FORFEIT`へ分類できる
- [ ] 対局結果確定後の終了処理失敗を勝敗変更なしで記録できる
- [ ] エラー要求の予定番号を`attemptedEventIndex`として保存できる
- [ ] タイムアウト時の制限時間とJava観測時間を保存できる
- [ ] `configuredSearchDepth`と`actualSearchDepth`を区別できる
- [ ] AI思考時間とJava観測時間を区別できる
- [ ] 実験・対局・AIごとのシードを保存できる
- [ ] 開幕局面IDを保存できる
- [ ] Python 3.14.4を実行環境として記録できる
- [ ] `summary.json`へ`gameCount`と`uniqueConditionCount`を別々に保存できる
- [ ] pandasで全ログを読み込み、検証できる
