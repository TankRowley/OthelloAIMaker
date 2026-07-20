# Othello Reinforcement Learning Architecture

本ドキュメントは、MVPの線形近似Q-learningと、MVP後のDouble DQNへ拡張可能なシステム構成を定義します。


<!-- TOC START -->
## 目次

- [1. 設計原則](#1-設計原則)
  - [1.1 正式対局はJavaが管理する](#11-正式対局はjavaが管理する)
  - [1.2 学習はPython内で完結する](#12-学習はpython内で完結する)
  - [1.3 学習環境と正式環境を一致させる](#13-学習環境と正式環境を一致させる)
  - [1.4 学習と評価を分離する](#14-学習と評価を分離する)
  - [1.5 将来のDouble DQNを見越して境界を保つ](#15-将来のdouble-dqnを見越して境界を保つ)
- [2. システム全体構成](#2-システム全体構成)
- [3. 責任分担](#3-責任分担)
- [4. Javaアーキテクチャ](#4-javaアーキテクチャ)
  - [4.1 domain](#41-domain)
    - [Board](#board)
    - [Position](#position)
    - [Move](#move)
    - [Disc](#disc)
    - [PlayerColor](#playercolor)
    - [TurnContext](#turncontext)
  - [4.2 engine](#42-engine)
    - [RuleEngine](#ruleengine)
    - [GameEngine](#gameengine)
    - [GameResult](#gameresult)
  - [4.3 player](#43-player)
    - [MoveSelection](#moveselection)
    - [HumanPlayer](#humanplayer)
    - [PythonAiPlayer](#pythonaiplayer)
  - [4.4 bridge](#44-bridge)
    - [PythonAiClient](#pythonaiclient)
    - [プロセス寿命](#プロセス寿命)
    - [DTO](#dto)
  - [4.5 evaluation](#45-evaluation)
    - [EvaluationConfig](#evaluationconfig)
    - [EvaluationRunner](#evaluationrunner)
  - [4.6 logging](#46-logging)
    - [EvaluationLogWriter](#evaluationlogwriter)
- [5. Python AI Runtime](#5-python-ai-runtime)
  - [5.1 airunner.py](#51-airunnerpy)
  - [5.2 AI実装](#52-ai実装)
    - [RandomAI](#randomai)
    - [GreedyAI](#greedyai)
    - [LinearQLearningAI](#linearqlearningai)
  - [5.3 features.py](#53-featurespy)
  - [5.4 modelstore.py](#54-modelstorepy)
- [6. Python Training](#6-python-training)
  - [6.1 TrainingEnvironment](#61-trainingenvironment)
  - [6.2 LinearQLearningTrainer](#62-linearqlearningtrainer)
  - [6.3 OpponentFactory](#63-opponentfactory)
  - [6.4 チェックポイント](#64-チェックポイント)
- [7. Python Analytics](#7-python-analytics)
  - [trainingmetrics.py](#trainingmetricspy)
  - [evaluationmetrics.py](#evaluationmetricspy)
  - [bootstrap.py](#bootstrappy)
- [8. ディレクトリ構成](#8-ディレクトリ構成)
- [9. IDとモデルのライフサイクル](#9-idとモデルのライフサイクル)
- [10. エラー変換](#10-エラー変換)
- [11. 依存関係](#11-依存関係)
  - [許可](#許可)
  - [禁止](#禁止)
- [12. テスト方針](#12-テスト方針)
  - [Java](#java)
  - [Python AI](#python-ai)
  - [Python Training](#python-training)
  - [共通](#共通)
- [13. Double DQN拡張点](#13-double-dqn拡張点)
- [14. 受入条件](#14-受入条件)
<!-- TOC END -->

## 1. 設計原則

### 1.1 正式対局はJavaが管理する

Javaが正式に確定します。

- 現在盤面
- 手番
- 合法手
- 反転位置
- MOVEとPASS
- 終了判定
- 勝敗
- 不正手、タイムアウト、通信異常
- 正式評価ログ

Pythonの応答をそのまま盤面へ反映せず、Javaが合法性を再検証します。

### 1.2 学習はPython内で完結する

大量エピソード学習では、Java・Python間通信を毎手使用しません。

Python学習環境が1局を進行し、線形Q-learningの重みを更新します。

### 1.3 学習環境と正式環境を一致させる

- JavaとPythonは同じ盤面表現を使う
- `shared-tests/rule-cases.json`を両方が読み込む
- 共通テストが通るまで一括学習へ進まない
- 正式評価はJavaで実行する

### 1.4 学習と評価を分離する

```text
TRAINING
- Python学習環境
- ε-greedy
- 重み更新あり

PLAY / EVALUATION
- JavaからPython AI Runtimeを起動
- 重み更新なし
- EVALUATIONは原則epsilon = 0.0
```

### 1.5 将来のDouble DQNを見越して境界を保つ

ゲームルール、AI推論、学習アルゴリズム、モデル保存、評価、分析を分離します。

線形Q-learningからDouble DQNへ移行しても、Javaゲームエンジン、通信、正式評価、ログ分析を再利用できる構成にします。

## 2. システム全体構成

```text
┌────────────────────────────────────────────────────┐
│ Java Application                                   │
│                                                    │
│ GameMain / EvaluationMain                          │
│   ├─ GameController / EvaluationRunner             │
│   ├─ GameEngine / RuleEngine                       │
│   ├─ HumanPlayer                                   │
│   ├─ PythonAiPlayer                                │
│   │    └─ PythonAiClient                           │
│   ├─ OpeningLoader                                 │
│   └─ EvaluationLogWriter                           │
└─────────────────────┬──────────────────────────────┘
                      │ JSON Lines
                      ▼
┌────────────────────────────────────────────────────┐
│ Python AI Runtime                                  │
│                                                    │
│ ai_runner.py                                       │
│   ├─ protocol.py                                   │
│   ├─ ai_factory.py                                 │
│   ├─ RandomAI / GreedyAI / LinearQLearningAI       │
│   ├─ features.py                                   │
│   └─ model_store.py                                │
└────────────────────────────────────────────────────┘

┌────────────────────────────────────────────────────┐
│ Python Training                                    │
│                                                    │
│ train_qlearning.py                                 │
│   ├─ TrainingEnvironment                           │
│   ├─ LinearQLearningTrainer                        │
│   ├─ OpponentFactory                               │
│   ├─ EpsilonSchedule                               │
│   ├─ ModelStore                                    │
│   └─ TrainingLogWriter                             │
└────────────────────────────────────────────────────┘

Training Logs / Evaluation Logs / Models
                      │
                      ▼
┌────────────────────────────────────────────────────┐
│ Python Analytics                                   │
│                                                    │
│ log_loader.py / training_metrics.py                │
│ evaluation_metrics.py / report_generator.py        │
└────────────────────────────────────────────────────┘
```

## 3. 責任分担

| 領域 | 正式責任 | 言語 |
|---|---|---|
| 正式盤面・ルール | Java | Java |
| CUI | Java | Java |
| AIプロセス管理 | Java | Java |
| タイムアウト正式判定 | Java | Java |
| 正式評価ログ | Java | Java |
| 学習用対局環境 | Python Training | Python |
| AI推論 | Python AI Runtime | Python |
| 特徴量・Q値 | Python AI共通 | Python |
| 重み更新 | Python Training | Python |
| モデル保存 | Python Training | Python |
| 実験設定・分析 | Python Analytics | Python |
| 共通テストデータ | データ担当 | JSON |

## 4. Javaアーキテクチャ

```text
com.example.othello
├─ app
├─ bridge
├─ cui
├─ domain
├─ engine
├─ evaluation
├─ logging
└─ player
```

### 4.1 domain

#### Board

- 8×8盤面を保持
- 石の取得
- 検証済み着手の適用
- コピー
- 石数・空きマス数

合法手判定、通信、表示、ログ保存は担当しません。

#### Position

```text
column: 0～7
row: 0～7
外部表現: D3
```

#### Move

- `playerColor`
- `position`
- `flippedPositions`

#### Disc

```text
BLACK
WHITE
EMPTY
```

#### PlayerColor

```text
BLACK
WHITE
```

#### TurnContext

- `gameId`
- `eventIndex`
- 盤面コピー
- 現在手番
- 合法手一覧
- 制限時間

### 4.2 engine

#### RuleEngine

- 合法手一覧
- 反転位置
- PASS可能判定
- 終了候補判定

盤面を直接変更しません。

#### GameEngine

- 正式盤面
- 現在手番
- `eventIndex`
- `moveNumber`
- MOVE適用
- PASS適用
- 連続PASS数
- 終了状態
- `GameResult`生成

#### GameResult

- `winner`
- `resultType`
- `faultPlayer`
- 黒石数、白石数、石数差
- `endReason`
- MOVE数、イベント数

### 4.3 player

プレイヤーは色を固定属性として持ちません。黒白は対局ごとの参加枠に割り当てます。

```java
public interface Player {
    MoveSelection selectMove(TurnContext context);
    String getParticipantId();
    String getDisplayName();
}
```

#### MoveSelection

```text
status:
- SUCCESS
- TIMEOUT
- PROCESS_ERROR
- PROTOCOL_ERROR
- AI_INTERNAL_ERROR

position: SUCCESS時のみ
errorCode: 異常時
message: 任意
```

Java内部では、例外を`MoveSelection`へ変換しても構いません。

#### HumanPlayer

- CUI入力を座標へ変換
- 入力形式を検証
- 正式合法性はGameEngineが判定

#### PythonAiPlayer

- `PythonAiClient`へ要求
- 応答を`MoveSelection`へ変換
- AI設定と参加者IDを保持
- 色は`TurnContext`から取得

### 4.4 bridge

#### PythonAiClient

- Pythonプロセス起動
- 初期化要求
- 着手要求
- 応答受信
- Java観測時間計測
- タイムアウト
- 標準エラー別スレッド読取
- 異常終了検出
- 正常・強制終了

#### プロセス寿命

MVPでは、1対局・1AIにつき1つのPythonプロセスを起動します。

```text
process start
  ↓
initialize
  ↓
select_moveを複数回
  ↓
game_over
  ↓
shutdown
  ↓
process exit
```

複数局でのプロセス再利用はMVP対象外です。

#### DTO

- `AiInitializeRequest`
- `AiInitializedResponse`
- `AiMoveRequest`
- `AiMoveResponse`
- `AiGameOverRequest`
- `AiGameOverAckResponse`
- `AiShutdownRequest`
- `AiShutdownAckResponse`
- `AiErrorResponse`

### 4.5 evaluation

#### EvaluationConfig

- `experimentId`
- 参加者2件
- 対局数
- 開幕局面セット
- 黒白交換
- 時間制御
- 評価シード
- プロトコル版
- ブートストラップ設定

#### EvaluationRunner

- 設定検証
- `status.json`を`IN_PROGRESS`で作成
- 開幕局面、色、シード決定
- Pythonプロセス起動
- 対局実行
- 正式ログ保存
- 完了件数更新
- 正常終了時だけ`COMPLETED`
- 異常終了時は`FAILED`

### 4.6 logging

#### EvaluationLogWriter

- `metadata.json`
- `status.json`
- `game-results.csv`
- `game-events.jsonl`
- `error-logs.jsonl`

書込失敗時に、実験を正常完了として扱ってはいけません。

## 5. Python AI Runtime

```text
python/
├─ ai_runner.py
└─ othello_ai/
   ├─ common/
   │  ├─ board.py
   │  ├─ move.py
   │  └─ protocol.py
   ├─ players/
   │  ├─ base_ai.py
   │  ├─ random_ai.py
   │  ├─ greedy_ai.py
   │  └─ linear_qlearning_ai.py
   ├─ qlearning/
   │  ├─ features.py
   │  ├─ q_function.py
   │  └─ policy.py
   └─ model/
      ├─ model_schema.py
      └─ model_store.py
```

### 5.1 ai_runner.py

- 標準入力を1行ずつ読む
- JSONを検証
- AIを初期化
- 着手要求へ応答
- 標準出力には通信JSONだけを出す
- デバッグ情報は標準エラーへ出す
- `PLAY`、`EVALUATION`ではモデルを更新しない

### 5.2 AI実装

#### RandomAI

- 一様ランダム
- 専用乱数生成器

#### GreedyAI

- 反転数最大
- 座標順タイブレーク

#### LinearQLearningAI

- モデル読込
- 特徴量計算
- Q値計算
- 最大Q値選択
- 座標順タイブレーク
- 推論時更新なし

### 5.3 features.py

- `feature-spec.md`に完全準拠
- 学習と推論で共用
- `featureVersion = q-feature-v2`
- 値域と有限性を検証

### 5.4 model_store.py

- JSON読込・保存
- スキーマ検証
- 原子的保存
- ディレクトリ名と`modelId`一致確認
- 特徴量版、報酬版、アルゴリズム版検証
- 既存モデル上書き拒否

## 6. Python Training

```text
othello_training/
├─ train_qlearning.py
├─ config.py
├─ environment.py
├─ trainer.py
├─ opponent_factory.py
├─ epsilon_schedule.py
├─ checkpoint_index.py
└─ training_log_writer.py
```

### 6.1 TrainingEnvironment

- Python盤面で1局進行
- 学習者視点を保持
- 学習者が行動可能になるまで相手処理を進める
- PASSと終局を処理
- `(s, a, r, s', done)`を返す

### 6.2 LinearQLearningTrainer

```text
1. 学習者の合法手を取得
2. 合法手なしならPASS処理
3. ε-greedyで行動選択
4. 環境を次の学習者意思決定まで進める
5. TD誤差を計算
6. 重みを更新
7. 遷移ログを集計
```

### 6.3 OpponentFactory

MVP：

- Random AI
- Greedy AI
- 固定済みLinear Q-learningモデル

固定Qモデルは追加学習や比較用であり、主学習相手はRandomとGreedyです。

### 6.4 チェックポイント

チェックポイントは一時ファイルではなく、正式モデルです。

```text
data/models/{checkpointModelId}/model.json
```

学習ディレクトリには一覧を保存します。

```text
data/training/{trainingRunId}/checkpoint-index.json
```

## 7. Python Analytics

```text
othello_analytics/
├─ log_loader.py
├─ training_metrics.py
├─ evaluation_metrics.py
├─ bootstrap.py
└─ report_generator.py
```

### training_metrics.py

- 報酬移動平均
- 勝敗率
- 対戦相手別成績
- 黒白別成績
- ε推移
- TD誤差
- 重み推移

### evaluation_metrics.py

- 勝率
- スコア率
- 石数差
- 黒白別・開幕別成績
- 推論時間
- 異常率

### bootstrap.py

- 開幕局面の黒白2局を1ペアとして再標本化
- 固定シード
- 95%信頼区間
- 反復回数を評価メタデータへ保存

## 8. ディレクトリ構成

```text
data/
├─ openings/
│  ├─ validation/
│  └─ test/
├─ training/{trainingRunId}/
│  ├─ training-metadata.json
│  ├─ status.json
│  ├─ episode-results.csv
│  ├─ training-metrics.csv
│  ├─ training-errors.jsonl
│  └─ checkpoint-index.json
├─ models/{modelId}/
│  ├─ model.json
│  └─ model-card.md
├─ experiments/{experimentId}/
│  ├─ metadata.json
│  ├─ status.json
│  ├─ game-results.csv
│  ├─ game-events.jsonl
│  └─ error-logs.jsonl
└─ reports/{reportId}/
```

## 9. IDとモデルのライフサイクル

```text
training config
  ↓
trainingRunId
  ↓
checkpoint modelId群
  ↓
選択済みmodelId
  ↓
evaluation config
  ↓
experimentId
  ↓
report
```

追加学習では次の関係を保存します。

```text
parentModelId
  ↓
new trainingRunId
  ↓
new modelId
```

## 10. エラー変換

| PythonまたはJava事象 | Java endReason | resultType |
|---|---|---|
| モデルファイルなし | MODEL_LOAD_ERROR | ABORTED |
| モデルID・版不一致 | MODEL_VERSION_ERROR | ABORTED |
| 初期化JSON不正 | INITIALIZATION_ERROR | ABORTED |
| 対局中の不正JSON | COMMUNICATION_ERROR | FORFEIT |
| 不正手 | ILLEGAL_MOVE | FORFEIT |
| Java待機上限超過 | TIMEOUT | FORFEIT |
| 対局中Python終了 | PROCESS_ERROR | FORFEIT |
| Java内部異常 | JAVA_INTERNAL_ERROR | ABORTED |
| 正式ログ書込失敗 | LOG_WRITE_ERROR | ABORTED |

## 11. 依存関係

### 許可

```text
Java app → engine / player / logging
Java player → bridge / domain
Java evaluation → engine / player / logging
Python training → othello_ai.common / qlearning / model
Python runtime → othello_ai.players / qlearning / model
Python analytics → 保存済みログ
```

### 禁止

```text
Java domain → bridge / logging / cui
Java RuleEngine → PythonAiClient
Python training → Java内部クラス
Python runtime → 正式評価ログへ直接書込
Python analytics → モデル更新
PLAY / EVALUATION → 学習処理
```

## 12. テスト方針

### Java

- Board、RuleEngine、GameEngine
- MoveSelection変換
- 通信DTO
- タイムアウト
- 評価ログ

### Python AI

- Random一様性の基本確認
- Greedy選択
- 特徴量
- Q値
- 同点規則
- モデル読込
- 推論時更新なし

### Python Training

- TD誤差
- 重み更新
- 終局更新
- PASS遷移
- εスケジュール
- 再開学習

### 共通

- `shared-test-spec.md`の全ケース

## 13. Double DQN拡張点

MVP後は、次を差し替え・追加します。

```text
LinearQLearningAI → DoubleDqnAI
LinearQLearningTrainer → DoubleDqnTrainer
model.jsonのみ → model.json + weights.pt
features.py → state_encoder.py
```

次は再利用します。

- Javaゲームエンジン
- Python盤面
- 通信
- 正式評価
- 開幕局面
- ID管理
- ログ・分析基盤

## 14. 受入条件

- [ ] Javaが正式対局を管理する
- [ ] JavaとPythonが共通ルールテストで一致する
- [ ] Playerが異常結果を表現できる
- [ ] 色が対局単位で割り当てられる
- [ ] 学習と推論が分離される
- [ ] 特徴量実装が学習・推論で共通である
- [ ] チェックポイントが正式モデルとして保存される
- [ ] 追加学習の親子関係を追跡できる
- [ ] 実験状態を追跡できる
- [ ] Double DQNへJava側を作り直さず拡張できる
