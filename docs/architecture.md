# Othello AI Architecture

本ドキュメントは、オセロAIプロジェクト全体のシステム構成、各モジュールの責任、依存関係、処理フローを定義します。

本設計は、以下のドキュメントと整合させます。

- `README.md`
- `MVP_SPEC.md`
- `communication-protocol.md`
- `log-schema.md`
- `experiment-rules.md`
- `POST_MVP_ROADMAP.md`

---

## 目次

1. [目的](#1-目的)
2. [設計方針](#2-設計方針)
3. [システム全体構成](#3-システム全体構成)
4. [責任分担](#4-責任分担)
5. [Java側アーキテクチャ](#5-java側アーキテクチャ)
6. [Python AI側アーキテクチャ](#6-python-ai側アーキテクチャ)
7. [Python分析側アーキテクチャ](#7-python分析側アーキテクチャ)
8. [ディレクトリ構成](#8-ディレクトリ構成)
9. [主要処理フロー](#9-主要処理フロー)
10. [モジュール間の依存関係](#10-モジュール間の依存関係)
11. [データの責任範囲](#11-データの責任範囲)
12. [エラー処理方針](#12-エラー処理方針)
13. [テスト方針](#13-テスト方針)
14. [変更時のルール](#14-変更時のルール)
15. [本仕様の受入条件](#15-本仕様の受入条件)

---

## 1. 目的

本ドキュメントの目的は、次の判断をチーム内で統一することです。

- どの処理をJavaに書くか
- どの処理をPythonに書くか
- AIとデータ分析をどこまで分離するか
- 各クラス・モジュールが何を担当するか
- どのモジュールからどのモジュールを呼び出してよいか
- 正式なゲーム状態をどこで管理するか
- 一括対戦、通信、ログ、エラー処理をどこで管理するか

> 同じ処理を複数箇所に実装したり、担当者ごとに異なる前提で開発したりすることを防ぐ。

---

## 2. 設計方針

### 2.1 Javaを正式なゲーム管理元とする

Java側が、実際の対局における唯一の正式な状態を管理します。

Java側で確定するもの：

- 現在の盤面
- 現在の手番
- 正式な合法手
- 着手結果と反転位置
- パス
- ゲーム終了
- 勝者、終了理由、原因側
- タイムアウト
- 正式なゲームイベントログ
- 正式な対局結果ログ

Python側の盤面は、AI探索のための一時的なコピーです。Pythonの探索結果によってJava側の盤面を直接変更してはいけません。

### 2.2 一括対戦もJavaで進行する

Python分析側は実験設定の作成、Javaプロセスの起動、ログの読み込み、集計を担当します。

正式な対局進行は、通常対戦と一括対戦のどちらもJavaが行います。

```text
Python batch_match.py
    ↓ 実験設定を渡して起動
Java BatchMatchRunner
    ↓ 正式な対局を複数回実行
Java GameEngine
    ↓ 正式ログ
Python log_loader.py / metrics.py
```

Python分析側が独自にオセロの対局を進行してはいけません。

### 2.3 JavaとPythonを疎結合にする

JavaとPythonは、互いの内部クラスや内部関数を直接参照しません。

連携は、`communication-protocol.md`で定義したJSONメッセージだけを使用します。

### 2.4 AIと分析処理を分離する

```text
othello_ai/
    対局中に手を選ぶ

othello_analytics/
    実験を設定・起動し、正式ログを集計する
```

AIが対戦中にpandasやmatplotlibへ依存する構成にはしません。分析処理がAIの着手ロジックへ直接影響してはいけません。

### 2.5 イベント番号と着手番号を分離する

- `eventIndex`：正式に成立したMOVEとPASSごとに1から増える
- `moveNumber`：実際に石を置いたMOVEだけに付与し、PASSでは`null`
- `totalEvents`：正式に成立したMOVEとPASSの総数
- `totalMoves`：正式に成立したMOVEの総数
- AI要求が失敗した場合、その成立予定番号はイベントログへ使用せず、エラーログの`attemptedEventIndex`へ記録する

これにより、パス発生時も正式イベントの順序を一意に追跡できます。

### 2.6 パスと終了条件を固定する

- 盤面が64マス埋まった場合、直ちに終了し、追加のPASSは記録しない
- 合法手がないプレイヤーについては、1件のPASSイベントを正式に記録する
- 2回連続でPASSが成立した時点で終了する
- したがって、盤面が埋まっていない状態で両者が置けない場合は、原則として2件の連続PASSがイベントログへ残る
- 開始局面ですでに両者が置けない場合も、同じ規則を適用する

### 2.7 MVPでは過剰な抽象化を避ける

将来使うか分からない層を大量に作りません。ただし、次の境界は明確に分けます。

- ドメイン値
- ルール判定
- ゲーム進行
- プレイヤー
- CUI
- Python通信
- 実験実行
- ログ
- AI探索
- データ分析

---

## 3. システム全体構成

```text
┌──────────────────────────────────────────────────────────┐
│ Java Application                                         │
│                                                          │
│  Main / BatchMatchMain                                   │
│    ↓                                                     │
│  GameController / BatchMatchRunner                       │
│    ├─ CuiInput / CuiRenderer                             │
│    ├─ OpeningLoader                                      │
│    ├─ GameEngine                                         │
│    │    └─ RuleEngine                                    │
│    ├─ Player                                             │
│    │    ├─ HumanPlayer                                   │
│    │    └─ PythonAiPlayer                                │
│    │         └─ PythonAiClient                           │
│    └─ GameLogWriter                                      │
└───────────────────────┬──────────────────────────────────┘
                        │ JSON Lines / stdin / stdout
                        ▼
┌──────────────────────────────────────────────────────────┐
│ Python AI Process                                        │
│                                                          │
│  ai_runner.py                                            │
│    ├─ Protocol Parser                                    │
│    ├─ AI Factory                                         │
│    └─ BaseAI                                             │
│         ├─ RandomAI                                      │
│         ├─ GreedyAI                                      │
│         └─ MinimaxAI                                     │
│              ├─ BoardSimulator                           │
│              ├─ Search                                   │
│              └─ Evaluator                                │
└──────────────────────────────────────────────────────────┘

Java GameLogWriter
    ↓
data/experiments/{experimentId}/
    ├─ metadata.json
    ├─ game-results.csv
    ├─ game-events.jsonl
    └─ error-logs.jsonl
    ↓
┌──────────────────────────────────────────────────────────┐
│ Python Analytics                                         │
│                                                          │
│  batch_match.py                                          │
│  experiment_config.py                                    │
│  log_loader.py                                           │
│  metrics.py                                              │
│  report_generator.py                                     │
└──────────────────────────────────────────────────────────┘
```

Python AIからPython Analyticsへ直接データを渡しません。探索情報もJavaが正式ログへ統合してから分析します。

---

## 4. 責任分担

| 領域 | 正式な責任者 | 使用言語 |
|---|---|---|
| ゲーム開始・終了 | Java担当 | Java |
| 正式な盤面状態 | Java担当 | Java |
| 正式な合法手・反転判定 | Java担当 | Java |
| CUI表示・入力 | Java担当 | Java |
| 一括対戦の正式進行 | Java担当 | Java |
| 実験設定と一括対戦の起動 | データ担当 | Python |
| 開幕局面のルール検証 | Java担当 | Java |
| 開幕局面セットの選定 | Java担当・データ担当 | Java / Python |
| AIプロセス管理 | Java担当 | Java |
| AIの手の最終検証 | Java担当 | Java |
| AI探索・仮想盤面 | AI担当 | Python |
| 評価関数 | AI担当 | Python |
| ログ項目設計 | Java担当・データ担当 | Java / Python |
| 正式ログ保存 | Java担当 | Java |
| 集計・可視化 | データ担当 | Python |

---

## 5. Java側アーキテクチャ

Java側は次の領域に分けます。

```text
app
domain
engine
player
bridge
cui
experiment
logging
```

### 5.1 `domain`

ゲームに登場する基本的な値や状態を表します。

#### `Board`

責任：

- 8×8盤面状態を保持する
- 指定座標の石を取得する
- 検証済みの着手結果を適用する
- 盤面のコピーを作る
- 黒石・白石・空きマスを数える

持たせない責任：

- 合法手のルール判定
- CUI表示
- Python通信
- ファイル保存

#### `Position`

盤面上の1マスを表します。

```text
column: 0～7
row: 0～7
```

外部通信では`D3`形式を使い、座標変換は共通の変換処理へ集約します。

#### `Move`

正式な1回の着手を表します。

- プレイヤー色
- 着手位置
- 裏返す位置一覧

#### `Disc`

```text
BLACK
WHITE
EMPTY
```

#### `PlayerColor`

```text
BLACK
WHITE
```

`Disc`は盤面上の状態、`PlayerColor`は手番・プレイヤー属性です。

#### `TurnContext`

プレイヤーへ渡す現在局面を表します。

- `gameId`
- `eventIndex`
- 現在盤面
- 手番
- 合法手一覧
- 有効な`timeLimitMs`

### 5.2 `engine`

#### `RuleEngine`

責任：

- 指定位置が合法手か判定する
- 合法手一覧を返す
- 裏返る位置一覧を返す
- パスが必要か判定する
- ゲーム終了条件を判定する

`RuleEngine`は盤面を書き換えず、判定結果を返します。

#### `GameEngine`

責任：

- 正式な盤面と手番を保持する
- `eventIndex`と`moveNumber`を管理する
- `RuleEngine`で着手を検証する
- 正式な着手を適用する
- パスを適用する
- 手番を交代する
- 終了状態を管理する
- `GameResult`を生成する

#### `GameResult`

- 勝者
- 結果種別：`BOARD_RESULT`、`FORFEIT`、`ABORTED`
- 原因側
- 黒石数・白石数
- 石数差
- 終了理由
- `totalMoves`
- `totalEvents`

### 5.3 `player`

#### `Player`

```java
public interface Player {
    Position selectMove(TurnContext context);
    String getParticipantId();
    String getDisplayName();
    PlayerColor getColor();
}
```

#### `HumanPlayer`

- CUIから入力を受け取る
- 入力文字列を座標へ変換する
- 入力形式の誤りを通知する

合法性の正式判定は`GameEngine`が行います。

#### `PythonAiPlayer`

- `PythonAiClient`へ着手要求を渡す
- AI応答をJavaのDTOへ変換する
- 参加者ID、AI名、設定を保持する

### 5.4 `bridge`

#### `PythonAiClient`

- `ProcessBuilder`でPythonを起動する
- 初期化要求を送る
- 着手要求を送る
- JSON応答を受け取る
- Java側の観測時間を計測する
- タイムアウトを監視する
- 標準エラーを別スレッドで読み取る
- Pythonプロセスを正常終了・強制終了する

持たせない責任：

- 合法手判定
- 盤面更新
- AI評価関数
- ログ集計

#### 通信用DTO

- `AiInitializeRequest`
- `AiInitializedResponse`
- `AiMoveRequest`
- `AiMoveResponse`
- `AiErrorResponse`

項目は`communication-protocol.md`と一致させます。

### 5.5 `cui`

#### `CuiRenderer`

- 盤面表示
- 手番・合法手・パス表示
- 結果・終了理由表示
- エラー表示

#### `CuiInput`

- 対戦モード入力
- 座標入力
- 再入力
- 終了操作

### 5.6 `experiment`

#### `ExperimentConfig`

`experiment-rules.md`で定義する入力スキーマをJava側でも同じ項目名・型で検証します。

- 実験ID
- 参加者設定
- 対局数
- 開幕局面セット
- 色交換規則
- 開幕局面割当規則
- 1手あたりのAI制限時間
- Java通信猶予時間と待機上限
- 初期化・終了処理のタイムアウト
- シード規則
- プロトコルバージョン

#### `OpeningPosition`

- `openingId`
- `board`
- `nextPlayer`
- `initialMoveCount`
- `generationSeed`
- `moveSequence`

#### `OpeningLoader`

- 開幕局面ファイルを読み込む
- `openingSetId`と`openingId`の形式・一意性を検証する
- 盤面が8行×8列で、各文字が`B`・`W`・`.`のいずれかであることを検証する
- `moveSequence`を標準初期盤面からJavaルールエンジンで再生する
- 再生後の盤面が`board`と一致することを検証する
- 再生後の手番が`nextPlayer`と一致することを検証する
- `initialMoveCount = moveSequence.length`を検証する
- MVP比較用セットが10局面以上であることを検証する

開幕局面は、原則としてJavaエンジンの合法手列から生成します。

#### `BatchMatchRunner`

- 実験設定を読み込む
- 対局ごとの参加者・色・局面・シードを決定する
- `GameController`または同等の対局ユースケースを複数回呼び出す
- 各対局の正式進行をJavaで行う

### 5.7 `logging`

#### `GameLogWriter`

- `metadata.json`を保存する
- `game-results.csv`を保存する
- `game-events.jsonl`を保存する
- `error-logs.jsonl`を保存する

保存先は`data/experiments/{experimentId}/`に統一します。

#### ログDTO

- `GameResultLog`
- `GameEventLog`
- `ErrorLog`
- `ExperimentMetadata`

`GameEventLog`は`eventType`として`MOVE`または`PASS`を持ちます。

### 5.8 `app`

#### `GameController`

- プレイヤーを受け取る
- 1局の対局ループを実行する
- `GameEngine`、プレイヤー、ログを接続する
- 対局終了後に結果を表示・保存する

合法手判定の具体処理を書いてはいけません。

---

## 6. Python AI側アーキテクチャ

```text
common
players
search
evaluation
```

### 6.1 `ai_runner.py`

- 標準入力を1行ずつ読む
- JSONを解析・検証する
- メッセージ種別を判定する
- AIを生成する
- AIへ着手要求を渡す
- 応答JSONを標準出力へ返す
- デバッグ・例外情報を標準エラーへ出す

AIの探索ロジックは書きません。

### 6.2 `common`

#### `board.py` / `BoardSimulator`

- 盤面状態を保持する
- 探索用合法手を計算する
- 仮想着手を適用する
- パス・終了判定を補助する
- 盤面をコピーする

正式な対局判定ではありません。

#### `move.py`

- `D3`と数値座標を変換する
- 着手を表現する

#### `protocol.py`

- 通信JSONを検証する
- メッセージ型を定義する
- 応答形式を生成する
- プロトコルバージョンを確認する

### 6.3 `players`

#### `BaseAI`

```python
class BaseAI:
    def select_move(self, board, player, legal_moves, time_limit_ms):
        raise NotImplementedError
```

#### `RandomAI`

- 受信した合法手から選ぶ
- 初期化時のAIシードを使用する

#### `GreedyAI`

- 各合法手の反転数を比較する
- 同点時は行優先の座標昇順を使用する
- 順序は`A1, B1, ..., H1, A2, ...`とする

#### `MinimaxAI`

- 探索処理を呼び出す
- 評価関数を呼び出す
- 最善手と`SearchResult`を返す

### 6.4 `search`

#### `minimax.py`

- Minimax探索
- 探索上限深さ管理
- 探索中のパス処理
- 終局処理

#### `alpha_beta.py`

- αβ枝刈り
- 探索ノード数計測

MVPでは1つの探索実装に統合しても構いませんが、設定で枝刈りの有効・無効を切り替えられるようにします。

#### `search_result.py`

- 最善手
- 評価値
- 実際に完了した探索深さ
- 探索ノード数

### 6.5 `evaluation`

#### `evaluator.py`

評価値は常に探索開始時の`rootPlayer`視点で返します。

#### `features.py`

- 石数差
- 合法手数差
- 角所有数差
- 危険マス所有数差

#### `weights.py`

評価関数の重みを1か所で管理します。

---

## 7. Python分析側アーキテクチャ

### `batch_match.py`

- 実験設定を読み込む
- Javaの`BatchMatchRunner`を起動する
- 終了コードを確認する
- 正式ログの存在と基本整合性を確認する

Pythonだけで正式な対局を進行しません。

### `experiment_config.py`

- 参加者
- 開幕局面セット
- 対局数
- 黒白交換
- `baseRandomSeed`
- 時間制限

を検証・管理します。

### `log_loader.py`

- CSV・JSONL・JSONを読み込む
- 型を検証する
- `gameId`、`experimentId`、`participantId`で結合する

### `metrics.py`

- 予定局数・実行済み局数・完了局数・中断局数
- `uniqueConditionCount`・`duplicateConditionCount`
- 勝率・引き分け率
- 平均石数差
- 黒白別・開幕局面別成績
- AI思考時間・Java観測時間
- 探索ノード数
- 原因別エラー率

を計算します。

### `report_generator.py`

- `summary.json`
- 集計表
- グラフ
- Markdownレポート

を生成します。

---

## 8. ディレクトリ構成

```text
othello-ai-project/
├─ README.md
├─ .gitignore
├─ docs/
│  ├─ MVP_SPEC.md
│  ├─ POST_MVP_ROADMAP.md
│  ├─ architecture.md
│  ├─ communication-protocol.md
│  ├─ experiment-rules.md
│  └─ log-schema.md
│
├─ java-engine/
│  ├─ pom.xml
│  └─ src/
│     ├─ main/java/com/example/othello/
│     │  ├─ Main.java
│     │  ├─ BatchMatchMain.java
│     │  ├─ app/
│     │  │  └─ GameController.java
│     │  ├─ domain/
│     │  │  ├─ Board.java
│     │  │  ├─ Disc.java
│     │  │  ├─ Move.java
│     │  │  ├─ PlayerColor.java
│     │  │  ├─ Position.java
│     │  │  └─ TurnContext.java
│     │  ├─ engine/
│     │  │  ├─ GameEngine.java
│     │  │  ├─ GameResult.java
│     │  │  └─ RuleEngine.java
│     │  ├─ player/
│     │  │  ├─ Player.java
│     │  │  ├─ HumanPlayer.java
│     │  │  └─ PythonAiPlayer.java
│     │  ├─ bridge/
│     │  │  ├─ PythonAiClient.java
│     │  │  └─ dto/
│     │  ├─ cui/
│     │  │  ├─ CuiInput.java
│     │  │  └─ CuiRenderer.java
│     │  ├─ experiment/
│     │  │  ├─ BatchMatchRunner.java
│     │  │  ├─ ExperimentConfig.java
│     │  │  ├─ OpeningLoader.java
│     │  │  └─ OpeningPosition.java
│     │  └─ logging/
│     │     ├─ GameLogWriter.java
│     │     └─ dto/
│     └─ test/java/
│
├─ python/
│  ├─ requirements.txt
│  ├─ ai_runner.py
│  ├─ othello_ai/
│  │  ├─ __init__.py
│  │  ├─ common/
│  │  │  ├─ board.py
│  │  │  ├─ move.py
│  │  │  └─ protocol.py
│  │  ├─ players/
│  │  │  ├─ base_ai.py
│  │  │  ├─ random_ai.py
│  │  │  ├─ greedy_ai.py
│  │  │  └─ minimax_ai.py
│  │  ├─ search/
│  │  │  ├─ minimax.py
│  │  │  ├─ alpha_beta.py
│  │  │  └─ search_result.py
│  │  └─ evaluation/
│  │     ├─ evaluator.py
│  │     ├─ features.py
│  │     └─ weights.py
│  ├─ othello_analytics/
│  │  ├─ __init__.py
│  │  ├─ batch_match.py
│  │  ├─ experiment_config.py
│  │  ├─ log_loader.py
│  │  ├─ metrics.py
│  │  └─ report_generator.py
│  └─ tests/
│
├─ data/
│  ├─ openings/
│  │  └─ mvp-openings.json
│  ├─ experiments/
│  │  └─ {experimentId}/
│  │     ├─ metadata.json
│  │     ├─ game-results.csv
│  │     ├─ game-events.jsonl
│  │     └─ error-logs.jsonl
│  └─ reports/
│
├─ scripts/
│  ├─ run_game.sh
│  ├─ run_game.bat
│  ├─ run_batch_match.sh
│  └─ run_batch_match.bat
│
└─ shared-tests/
   ├─ board-cases.json
   └─ expected-results.json
```

生ログを`data/logs/`へ重複保存しません。正式な保存場所は`data/experiments/{experimentId}/`だけです。

---

## 9. 主要処理フロー

### 9.1 人間 vs 人間

```text
Main
  ↓
GameController
  ↓
HumanPlayer / CuiInput
  ↓
GameEngine / RuleEngine
  ↓
GameLogWriter
  ↓
CuiRenderer
```

### 9.2 人間 vs AI

```text
GameController
  ├─ HumanPlayer
  └─ PythonAiPlayer
       └─ PythonAiClient
            └─ Python AI
  ↓
GameEngineで正式検証・適用
  ↓
GameLogWriter
```

### 9.3 AI vs AI

黒AIと白AIは、それぞれ独立したPythonプロセスとして起動します。

```text
Java
 ├─ Black Python Process
 └─ White Python Process
```

### 9.4 正常な着手

```text
1. GameEngineが現在盤面を保持
2. 盤面が64マス埋まっていれば直ちに終了する
3. RuleEngineが合法手一覧を行優先の座標昇順で生成する
4. 合法手がなければ9.5のPASS処理へ進む
5. 合法手があればGameControllerがPlayerを呼ぶ
6. AIの場合、PythonAiClientがselect_moveを送る
7. Pythonがmove_resultを返す
8. JavaがprotocolVersion、requestId、必須項目と型を確認する
9. Javaが返却手を送信済み合法手一覧と照合する
10. GameEngineが正式なMOVEを適用する
11. GameLogWriterがMOVEイベントを保存する
12. 連続PASS回数を0へ戻す
```

### 9.5 パス

```text
1. RuleEngineが合法手なしを判定
2. Pythonへselect_moveを送信しない
3. GameEngineが正式なPASSとしてeventIndexを増やす
4. moveNumberは増やさない
5. boardAfterはboardBeforeと同一にする
6. PASSイベントを保存する
7. 連続PASS回数を1増やす
8. 連続PASSが2回なら正常終了する
9. 1回なら手番を相手へ移す
```

### 9.6 一括対戦

```text
1. Python batch_match.pyが実験設定を検証
2. Java BatchMatchRunnerを起動
3. Javaが開幕局面・色・各シードを決定
4. Javaが各対局を正式進行
5. Javaが実験ディレクトリへログ保存
6. Pythonが正式ログを読み込む
7. Pythonが集計・レポート生成
```

### 9.7 対局終了

```text
1. GameEngineが終了状態を確定
2. BOARD_RESULT / FORFEIT / ABORTEDを決定
3. winner、endReason、faultPlayerを決定
4. GameResultを生成
5. GameLogWriterが対局ログを保存
6. 生存中かつ初期化済みのAIにだけgame_overを送信
7. 生存中のAIにshutdownを送信
8. shutdownTimeoutMsを超えたプロセスを強制終了
9. CUIまたは一括対戦ランナーへ結果を返す
```

タイムアウト・異常終了などですでに停止した原因側プロセスには送信しません。対局結果確定後の`game_over_ack`、`shutdown_ack`、プロセス終了処理の失敗はエラーログへ追加しますが、確定済みの`winner`、`resultType`、`endReason`を変更しません。

---

## 10. モジュール間の依存関係

### 許可する依存

```text
app
 ├─ engine
 ├─ player
 ├─ cui
 └─ logging

engine
 └─ domain

player
 ├─ domain
 └─ bridge

experiment
 ├─ appまたは対局ユースケース
 ├─ domain
 ├─ engine
 └─ logging

bridge
 └─ 通信用DTO

logging
 └─ domain / engine結果 / experiment設定
```

`app`は1局の対局ユースケースに専念し、`experiment`へ依存しません。`experiment`が`app`を複数回呼び出す一方向の依存とし、循環依存を禁止します。

### 禁止する依存

```text
domain → cui
domain → bridge
domain → logging
RuleEngine → PythonAiClient
Board → GameController
Evaluator → othello_analytics
othello_analytics → Java内部クラス
Python AI → 正式ログファイルへの直接書き込み
```

---

## 11. データの責任範囲

| データ | 正式な管理元 |
|---|---|
| 現在盤面 | Java `GameEngine` |
| 正式な合法手 | Java `RuleEngine` |
| `eventIndex`・`moveNumber` | Java `GameEngine` |
| AI探索中の盤面 | Python `BoardSimulator` |
| AI評価値 | Python `Evaluator` |
| 正式な着手・パス | Java `GameEngine` |
| 対局結果 | Java `GameResult` |
| 正式ログ | Java `GameLogWriter` |
| 実験条件 | Pythonで作成、Javaで実行時検証 |
| 分析結果 | Python `othello_analytics` |

---

## 12. エラー処理方針

### AIが不正手を返した場合

- Javaが検出する
- エラーログへ保存する
- 原因側AIの反則負けとする
- `winner`は相手色
- `endReason`は`ILLEGAL_MOVE`
- `faultPlayer`は原因側
- 盤面へは反映しない

### AIがタイムアウトした場合

- Javaの待機上限超過、またはPythonの`TIME_LIMIT_EXCEEDED`応答をJavaが検証して正式判定する
- 原因側AIの反則負けとする
- `endReason`は`TIMEOUT`
- Pythonプロセスを終了する

### Pythonが異常終了した場合

- 終了コードと標準エラーを保存する
- 初期化中・対局中のどちらであっても、原因側AIが明確なら反則負けとする
- `endReason`は`PROCESS_ERROR`とする

### 通信・設定エラーの場合

- `initialized`受信前の不正JSON、`requestId`不一致、項目違反、未対応`protocolVersion`は対局を開始せず`ABORTED`とし、`endReason = INITIALIZATION_ERROR`とする
- 初期化応答が`initializeTimeoutMs`を超えた場合は原因側AIの反則負けとし、`endReason = INITIALIZATION_TIMEOUT`とする
- 対局開始後のAI応答の不正JSON、`requestId`不一致、応答項目違反、未対応`protocolVersion`は原因側AIの反則負けとし、`endReason = COMMUNICATION_ERROR`とする
- Pythonの`AI_INTERNAL_ERROR`は初期化中・対局中のどちらであっても原因側AIの反則負けとし、`endReason = AI_INTERNAL_ERROR`とする
- Javaが不正な要求を生成した場合はAIの責任とせず、`ABORTED`、`endReason = JAVA_INTERNAL_ERROR`とする
- 実験設定や開幕局面の検証失敗は対局を開始せず、`DATA_VALIDATION_ERROR`として実験を中断する。`gameId`発行前ならエラーログだけを保存し、対局結果行は作成しない
- MVPでは通信エラーから同じ対局を再開・再送せず、`recoverable`は常に`false`とする

### 勝者を決定できない異常

Java全体の内部エラー、ログ保存失敗、手動中断などで原因側を特定できない場合：

- `winner`は`NONE`
- `resultType`は`ABORTED`
- `faultPlayer`は`null`

### ログ保存に失敗した場合

正式ログを失った状態で対局を継続しません。可能な範囲で標準エラーへ出力し、実験または対局を中断します。

---

## 13. テスト方針

### Java単体テスト

- 盤面初期化
- 合法手判定
- 8方向の反転
- パス判定
- 終了判定
- 勝敗・反則負け・中断判定
- `eventIndex`と`moveNumber`
- 座標変換
- 開幕局面読み込み

### Python単体テスト

- 盤面解析
- 探索用合法手計算
- 仮想着手
- 探索中のパス
- Random / Greedy / Minimax
- αβ枝刈り切替
- rootPlayer視点の評価関数
- JSONメッセージ検証

### 共通盤面テスト

JavaとPythonの両方で次を確認します。

- 合法手一覧
- 各着手後の盤面
- 裏返る位置
- パス判定
- 終了判定

### 通信統合テスト

- Python起動
- 初期化
- 着手要求
- 正常応答
- 不正JSON
- `requestId`不一致
- 不正手
- タイムアウト
- 異常終了
- shutdown
- 初期化失敗と対局中通信エラーの分類
- 対局結果確定後の終了処理失敗で勝敗が変わらないこと

### ログテスト

- 対局CSVを読み込める
- ゲームイベントJSONLを読み込める
- MOVEとPASSを区別できる
- `eventIndex`が正式イベントだけで局内一意・連番である
- 失敗したAI要求の予定番号が`attemptedEventIndex`へ記録される
- MOVEの`moveNumber`が連番である
- PASSの`moveNumber`が`null`である
- `legalMoveCount`と配列数が一致する
- `flippedCount`と配列数が一致する
- 勝者・終了理由・原因側の組み合わせが正しい

### 実験テスト

- 同一開幕局面が黒白交換された2局で使用される
- 参加者IDが色交換後も維持される
- 各シードが規則どおり生成される
- 同一設定で再実行した場合に再現できる

---

## 14. 変更時のルール

### 盤面・座標表現を変更する場合

- `architecture.md`
- `communication-protocol.md`
- `log-schema.md`
- 開幕局面データ
- 共通盤面テスト

### 通信項目を変更する場合

- `communication-protocol.md`
- Java通信用DTO
- `protocol.py`
- `log-schema.md`の関連項目

### ログ項目を変更する場合

- `log-schema.md`
- JavaログDTO・`GameLogWriter`
- `log_loader.py`
- `metrics.py`

### 実験条件を変更する場合

- `experiment-rules.md`
- `ExperimentConfig`
- `experiment_config.py`
- 実験メタデータ

### 責任範囲を変更する場合

- `README.md`
- `MVP_SPEC.md`
- `architecture.md`
- `POST_MVP_ROADMAP.md`

---

## 15. 本仕様の受入条件

- [ ] Javaが正式な盤面・手番・合法手を管理している
- [ ] 一括対戦でもJavaが正式な対局を進行している
- [ ] PythonがJavaの盤面を直接変更しない
- [ ] AI探索とデータ分析が分離されている
- [ ] Python AIが正式ログへ直接書き込まない
- [ ] `eventIndex`と`moveNumber`が分離されている
- [ ] 盤面充足時と2回連続PASS時の終了規則が固定されている
- [ ] MOVEとPASSを同一イベントスキーマで保存できる
- [ ] 人間とAIを`Player`として扱える
- [ ] 黒AIと白AIを別プロセスで起動できる
- [ ] AIの返した手をJavaが再検証できる
- [ ] 異常時に勝者・終了理由・原因側を区別できる
- [ ] 正式ログの保存場所が実験ディレクトリへ統一されている
- [ ] JavaとPythonの共通盤面テストが通る
- [ ] 通信・ログ・実験の統合テストが通る
- [ ] 各モジュールの依存方向が守られている
