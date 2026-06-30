# Othello Log and Model Schema

本ドキュメントは、MVPの学習ログ、線形Q-learningモデル、正式評価ログ、エラーログ、実験状態の形式を定義します。


<!-- TOC START -->
## 目次

- [1. 分類](#1-分類)
- [2. 保存場所](#2-保存場所)
- [3. 共通ルール](#3-共通ルール)
- [4. 学習メタデータ](#4-学習メタデータ)
- [5. status.json](#5-statusjson)
  - [status](#status)
  - [規則](#規則)
- [6. エピソード結果](#6-エピソード結果)
  - [主な規則](#主な規則)
- [7. 学習集計ログ](#7-学習集計ログ)
- [8. チェックポイント一覧](#8-チェックポイント一覧)
- [9. 線形Q-learningモデル](#9-線形q-learningモデル)
  - [追加学習モデル例](#追加学習モデル例)
  - [モデル検証](#モデル検証)
- [10. モデルカード](#10-モデルカード)
- [11. 正式評価メタデータ](#11-正式評価メタデータ)
- [12. 正式対局結果](#12-正式対局結果)
  - [規則](#規則-1)
- [13. 終了理由](#13-終了理由)
- [14. ゲームイベントログ](#14-ゲームイベントログ)
  - [MOVE](#move)
  - [PASS](#pass)
- [15. 評価エラーログ](#15-評価エラーログ)
- [16. 学習エラーログ](#16-学習エラーログ)
- [17. 開幕局面データ](#17-開幕局面データ)
- [18. レポートsummary.json](#18-レポートsummaryjson)
- [19. Post-MVP Double DQNモデル形式](#19-post-mvp-double-dqnモデル形式)
- [20. データ検証](#20-データ検証)
  - [学習](#学習)
  - [評価](#評価)
- [21. 受入条件](#21-受入条件)
<!-- TOC END -->

## 1. 分類

| 分類 | 内容 | 保存担当 |
|---|---|---|
| 学習メタデータ | 学習条件と環境 | Python Training |
| 学習状態 | 進行中・完了・失敗 | Python Training |
| エピソードログ | 勝敗、報酬、TD誤差 | Python Training |
| モデル | 重み、版、学習履歴 | Python Training |
| 正式評価メタデータ | 参加者、開幕、時間制御 | Java Evaluation |
| 正式評価状態 | 予定局数、完了局数、状態 | Java Evaluation |
| 正式対局ログ | 結果とMOVE・PASS | Java Evaluation |
| エラーログ | 学習・通信・対局異常 | 発生元 |
| レポート | 集計、信頼区間、結論 | Python Analytics |

学習ログを正式評価ログとして扱ってはいけません。

## 2. 保存場所

```text
data/training/{trainingRunId}/
├─ training-metadata.json
├─ status.json
├─ episode-results.csv
├─ training-metrics.csv
├─ training-errors.jsonl
└─ checkpoint-index.json
```

```text
data/models/{modelId}/
├─ model.json
└─ model-card.md
```

```text
data/experiments/{experimentId}/
├─ metadata.json
├─ status.json
├─ game-results.csv
├─ game-events.jsonl
└─ error-logs.jsonl
```

```text
data/reports/{reportId}/
├─ summary.json
├─ report.md
└─ figures/
```

## 3. 共通ルール

- 項目名はlowerCamelCase
- 時間はミリ秒、末尾`Ms`
- 日時はタイムゾーン付きISO 8601
- JSONの適用対象外は`null`
- CSVの適用対象外は空欄
- 不明値を`-1`や`9999`で表さない
- 浮動小数は有限値のみ
- NaN、Infinityを保存しない
- 既存IDを上書きしない
- CSVヘッダーを実行途中で変更しない
- JSONLは1行1JSON、追記専用とする

## 4. 学習メタデータ

ファイル：`training-metadata.json`

```json
{
  "trainingRunId": "train-2026-001",
  "trainingName": "Linear Q-learning vs Random and Greedy",
  "createdAt": "2026-06-30T10:00:00+09:00",
  "algorithm": "APPROXIMATE_Q_LEARNING",
  "algorithmVersion": "ql-linear-v2",
  "featureVersion": "q-feature-v2",
  "rewardVersion": "terminal-wdl-v1",
  "episodeCount": 100000,
  "alpha": 0.01,
  "gamma": 0.99,
  "epsilonSchedule": {
    "type": "LINEAR",
    "start": 1.0,
    "end": 0.05,
    "decayEpisodes": 80000
  },
  "opponents": [
    {"opponentId": "random-v1", "weight": 0.7},
    {"opponentId": "greedy-v1", "weight": 0.3}
  ],
  "learnerColorRule": "ALTERNATE",
  "baseRandomSeed": 42,
  "checkpointIntervalEpisodes": 10000,
  "initialModelId": null,
  "environment": {
    "pythonVersion": "3.14.x",
    "os": "Windows",
    "gitCommit": "abcdef1",
    "requirementsHash": "sha256:..."
  }
}
```

## 5. status.json

学習と評価で共通の基本形式を使います。

```json
{
  "targetId": "train-2026-001",
  "targetType": "TRAINING",
  "status": "IN_PROGRESS",
  "expectedCount": 100000,
  "completedCount": 12500,
  "startedAt": "2026-06-30T10:00:00+09:00",
  "updatedAt": "2026-06-30T10:15:00+09:00",
  "endedAt": null,
  "failureCode": null,
  "failureMessage": null
}
```

### status

```text
IN_PROGRESS
COMPLETED
FAILED
```

### 規則

- 開始前に作成する
- 進捗保存時に`completedCount`と`updatedAt`を更新する
- 全必須成果物の保存成功後にだけ`COMPLETED`へ変更する
- 最終モデル保存失敗、正式ログ保存失敗は`FAILED`
- `COMPLETED`では`completedCount = expectedCount`を原則とする

## 6. エピソード結果

ファイル：`episode-results.csv`

```csv
episodeIndex,trainingRunId,learnerColor,opponentId,epsilon,winner,learnerResult,terminalReward,discDifference,totalMoves,totalLearnerDecisions,totalUpdates,meanAbsTdError,maxAbsTdError,durationMs,checkpointModelId,episodeSeed
1,train-2026-001,BLACK,random-v1,1.0,WHITE,LOSS,-1.0,-12,58,29,29,0.142,0.882,35,,43
```

### 主な規則

- `episodeIndex`は1始まり
- `totalLearnerDecisions`は学習者が合法手を選んだ回数
- `totalUpdates = totalLearnerDecisions`
- 学習者PASSだけでは更新しない
- `terminalReward`は`-1.0, 0.0, 1.0`のいずれか
- `checkpointModelId`はそのエピソード直後に保存した場合だけ値を持つ

## 7. 学習集計ログ

ファイル：`training-metrics.csv`

```csv
trainingRunId,fromEpisode,toEpisode,meanReward,winRate,drawRate,lossRate,meanDiscDifference,meanAbsTdError,maxAbsTdError,epsilon,elapsedMs
train-2026-001,1,1000,-0.22,0.34,0.10,0.56,-5.4,0.108,0.882,0.988,32000
```

表示高速化用の派生データです。正式な再計算元は`episode-results.csv`です。

## 8. チェックポイント一覧

ファイル：`checkpoint-index.json`

```json
{
  "trainingRunId": "train-2026-001",
  "checkpoints": [
    {
      "episodeIndex": 10000,
      "modelId": "ql-train001-ep010000",
      "createdAt": "2026-06-30T10:20:00+09:00"
    },
    {
      "episodeIndex": 20000,
      "modelId": "ql-train001-ep020000",
      "createdAt": "2026-06-30T10:40:00+09:00"
    }
  ],
  "finalModelId": "ql-train001-ep100000"
}
```

モデル本体を学習ディレクトリへ重複保存しません。

## 9. 線形Q-learningモデル

ファイル：`data/models/{modelId}/model.json`

```json
{
  "modelId": "ql-train001-ep100000",
  "modelType": "LINEAR_Q_LEARNING",
  "algorithm": "APPROXIMATE_Q_LEARNING",
  "algorithmVersion": "ql-linear-v2",
  "featureVersion": "q-feature-v2",
  "rewardVersion": "terminal-wdl-v1",
  "createdAt": "2026-06-30T12:00:00+09:00",
  "trainingRunId": "train-2026-001",
  "parentModelId": null,
  "episodesThisRun": 100000,
  "totalTrainedEpisodes": 100000,
  "alpha": 0.01,
  "gamma": 0.99,
  "weights": {
    "bias": 0.012,
    "discDifferenceAfterMove": 0.084,
    "mobilityDifferenceAfterMove": 0.431,
    "cornerDifferenceAfterMove": 1.872,
    "dangerSquareDifferenceAfterMove": -0.923,
    "flippedDiscRatio": 0.027,
    "positionalWeight": 0.312,
    "earlyMobilityInteraction": 0.256,
    "lateDiscInteraction": 0.645
  },
  "source": {
    "gitCommit": "abcdef1",
    "pythonVersion": "3.14.x",
    "requirementsHash": "sha256:..."
  }
}
```

### 追加学習モデル例

```json
{
  "modelId": "ql-train002-ep050000",
  "trainingRunId": "train-2026-002",
  "parentModelId": "ql-train001-ep100000",
  "episodesThisRun": 50000,
  "totalTrainedEpisodes": 150000
}
```

### モデル検証

- ディレクトリ名と`modelId`一致
- 必須版が一致
- `weights`のキーが`q-feature-v2`と完全一致
- 重みが有限値
- `episodesThisRun >= 0`
- `totalTrainedEpisodes >= episodesThisRun`
- `parentModelId`がある場合、そのモデルが存在
- `trainingRunId`が存在

## 10. モデルカード

ファイル：`model-card.md`

最低限、次を記載します。

- モデル概要
- 学習条件
- 親モデル
- validation結果
- test結果
- 想定用途
- 制限事項
- 不正手・タイムアウト実績

## 11. 正式評価メタデータ

ファイル：`metadata.json`

```json
{
  "experimentId": "eval-2026-001",
  "experimentName": "Linear Q-learning vs Greedy final test",
  "evaluationPurpose": "FINAL_TEST",
  "createdAt": "2026-06-30T13:00:00+09:00",
  "gameCount": 100,
  "openingPairCount": 50,
  "swapColors": true,
  "openingSetId": "test-openings-v1",
  "openingSelectionRule": "ROUND_ROBIN_ONCE_PER_COLOR",
  "baseRandomSeed": 5000,
  "protocolVersion": "1.1",
  "participants": [
    {
      "participantId": "ql-train001-ep100000",
      "aiName": "LinearQLearningAI",
      "modelId": "ql-train001-ep100000",
      "modelHash": "sha256:...",
      "trainingRunId": "train-2026-001",
      "algorithmVersion": "ql-linear-v2",
      "featureVersion": "q-feature-v2",
      "epsilon": 0.0
    },
    {
      "participantId": "greedy-v1",
      "aiName": "GreedyAI",
      "modelId": null,
      "modelHash": null,
      "trainingRunId": null,
      "algorithmVersion": null,
      "featureVersion": null,
      "epsilon": null
    }
  ],
  "bootstrap": {
    "enabled": true,
    "resampleUnit": "OPENING_PAIR",
    "iterations": 10000,
    "confidenceLevel": 0.95,
    "randomSeed": 9000
  },
  "timeControl": {
    "perMoveTimeLimitMs": 1000,
    "javaGraceTimeMs": 100,
    "javaWaitLimitMs": 1100,
    "initializeTimeoutMs": 3000,
    "shutdownTimeoutMs": 1000
  },
  "environment": {
    "javaVersion": "21",
    "pythonVersion": "3.14.x",
    "os": "Windows",
    "gitCommit": "abcdef1"
  }
}
```

## 12. 正式対局結果

ファイル：`game-results.csv`

```csv
gameId,experimentId,gameIndex,openingPairId,openingId,startedAt,endedAt,blackParticipantId,whiteParticipantId,blackModelId,whiteModelId,winner,resultType,faultPlayer,blackCount,whiteCount,discDifference,totalMoves,totalEvents,totalTimeMs,endReason,gameSeed,protocolVersion
game-0001,eval-2026-001,1,pair-001,opening-001,2026-06-30T13:00:00+09:00,2026-06-30T13:00:04+09:00,ql-train001-ep100000,greedy-v1,ql-train001-ep100000,,BLACK,BOARD_RESULT,,38,26,12,56,56,4120,NORMAL,5001,1.1
```

### 規則

- `discDifference = blackCount - whiteCount`
- `openingPairId`は黒白交換2局で同じ
- `FORFEIT`は勝敗へ含める
- `ABORTED`は`winner = NONE`

## 13. 終了理由

| endReason | resultType |
|---|---|
| `NORMAL` | `BOARD_RESULT` |
| `ILLEGAL_MOVE` | `FORFEIT` |
| `TIMEOUT` | `FORFEIT` |
| `PROCESS_ERROR` | `FORFEIT` |
| `COMMUNICATION_ERROR` | `FORFEIT` |
| `AI_INTERNAL_ERROR` | `FORFEIT` |
| `MODEL_LOAD_ERROR` | `ABORTED` |
| `MODEL_VERSION_ERROR` | `ABORTED` |
| `INITIALIZATION_ERROR` | `ABORTED` |
| `JAVA_INTERNAL_ERROR` | `ABORTED` |
| `LOG_WRITE_ERROR` | `ABORTED` |
| `MANUAL_STOP` | `ABORTED` |

## 14. ゲームイベントログ

ファイル：`game-events.jsonl`

### MOVE

```json
{
  "gameId": "game-0001",
  "experimentId": "eval-2026-001",
  "openingPairId": "pair-001",
  "eventIndex": 18,
  "moveNumber": 18,
  "eventType": "MOVE",
  "requestId": "req-000020",
  "player": "BLACK",
  "participantId": "ql-train001-ep100000",
  "aiName": "LinearQLearningAI",
  "modelId": "ql-train001-ep100000",
  "algorithmVersion": "ql-linear-v2",
  "featureVersion": "q-feature-v2",
  "move": "D3",
  "boardBefore": ["........","........","........","...WB...","...BW...","........","........","........"],
  "boardAfter": ["........","........","...B....","...BB...","...BW...","........","........","........"],
  "legalMoves": ["D3","C4","F5","E6"],
  "flippedPositions": ["D4"],
  "qValue": 0.1842,
  "selectionMode": "GREEDY",
  "epsilon": 0.0,
  "aiThinkingTimeMs": 4,
  "javaObservedTimeMs": 7,
  "timeLimitMs": 1000,
  "createdAt": "2026-06-30T13:00:02+09:00"
}
```

### PASS

PASS時は次を`null`にします。

- `requestId`
- `qValue`
- `selectionMode`
- `epsilon`
- `aiThinkingTimeMs`
- `javaObservedTimeMs`
- `timeLimitMs`

`move = null`、`legalMoves = []`、`boardAfter = boardBefore`です。

## 15. 評価エラーログ

ファイル：`error-logs.jsonl`

```json
{
  "errorId": "error-001",
  "gameId": "game-0001",
  "experimentId": "eval-2026-001",
  "openingPairId": "pair-001",
  "attemptedEventIndex": 18,
  "requestId": "req-000020",
  "faultPlayer": "BLACK",
  "participantId": "ql-train001-ep100000",
  "aiName": "LinearQLearningAI",
  "modelId": "ql-train001-ep100000",
  "errorType": "MODEL_ERROR",
  "errorCode": "MODEL_VERSION_MISMATCH",
  "message": "featureVersion mismatch",
  "rawLine": null,
  "processExitCode": null,
  "stderrTail": null,
  "javaObservedTimeMs": null,
  "timeLimitMs": null,
  "recoverable": false,
  "createdAt": "2026-06-30T13:00:01+09:00"
}
```

## 16. 学習エラーログ

ファイル：`training-errors.jsonl`

最低限次を保存します。

- `trainingRunId`
- `episodeIndex`
- `errorType`
- `errorCode`
- `message`
- `checkpointModelId`
- `stackTraceTail`
- `continued`
- `createdAt`

最終モデル保存失敗は学習完了として扱いません。

## 17. 開幕局面データ

```json
{
  "openingSetId": "test-openings-v1",
  "setPurpose": "FINAL_TEST",
  "positions": [
    {
      "openingId": "opening-001",
      "board": ["........","........","..WB....","..WBB...","..WWW...","........","........","........"],
      "nextPlayer": "BLACK",
      "initialMoveCount": 4,
      "generationSeed": 101,
      "moveSequence": ["D3","C3","C4","C5"]
    }
  ]
}
```

`setPurpose`は`VALIDATION`または`FINAL_TEST`です。

## 18. レポートsummary.json

```json
{
  "reportId": "report-eval-2026-001",
  "experimentId": "eval-2026-001",
  "completedGames": 100,
  "abortedGames": 0,
  "wins": 58,
  "draws": 4,
  "losses": 38,
  "winRate": 0.58,
  "scoreRate": 0.60,
  "meanDiscDifference": 3.8,
  "scoreRateConfidenceInterval95": {
    "lower": 0.51,
    "upper": 0.69,
    "method": "OPENING_PAIR_BOOTSTRAP",
    "iterations": 10000
  }
}
```

## 19. Post-MVP Double DQNモデル形式

MVP後は次の構成へ拡張します。

```text
data/models/{modelId}/
├─ model.json
├─ weights.pt
└─ model-card.md
```

`model.json`例：

```json
{
  "modelId": "ddqn-v1-step1000000",
  "modelType": "DOUBLE_DQN",
  "algorithmVersion": "double-dqn-v1",
  "stateEncodingVersion": "relative-board-3ch-v1",
  "networkArchitectureVersion": "othello-cnn-v1",
  "rewardVersion": "terminal-wdl-v1",
  "weightFile": "weights.pt",
  "weightHash": "sha256:..."
}
```

線形モデルの`weights`項目とDQNの`weights.pt`を同じ形式へ無理に統合しません。

## 20. データ検証

### 学習

- `totalUpdates = totalLearnerDecisions`
- εは`0.0～1.0`
- TD誤差と重みは有限
- チェックポイントのエピソード数一致
- `status = COMPLETED`なら最終モデルが存在

### 評価

- `eventIndex`はMOVE・PASSの連番
- `moveNumber`はMOVEだけの連番
- MOVEは`move`が`legalMoves`に含まれる
- PASSは合法手が空
- Q-learning MOVEにはモデル・版・Q値が存在
- EVALUATIONは通常`epsilon = 0.0`
- 評価前後のモデルハッシュ一致
- `gameCount = openingPairCount × 2`
- 黒白交換2局が同じ`openingPairId`
- `status = COMPLETED`なら完了局数が予定局数と一致

## 21. 受入条件

- [ ] 学習、モデル、評価、レポートを別保存できる
- [ ] 実験状態を追跡できる
- [ ] チェックポイントを正式モデルとして扱える
- [ ] 親モデルと累計学習量を追跡できる
- [ ] 開幕ペアを追跡できる
- [ ] 評価前後のモデル不変性を確認できる
- [ ] pandasで全CSV・JSONLを読み込める
- [ ] Double DQNモデル形式へ拡張できる
