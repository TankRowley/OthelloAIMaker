# Othello AI Project

Java製のオセロ・ルールエンジンと、Python製のAIプレイヤーおよび分析基盤を組み合わせた、CUIベースのオセロゲーム開発プロジェクトです。

本プロジェクトは3人チームで開発し、通常のゲーム制作よりも、AIの探索・評価・比較実験に重点を置きます。

---

## 目次

1. [プロジェクト概要](#1-プロジェクト概要)
2. [MVPの目的](#2-mvpの目的)
3. [技術構成](#3-技術構成)
4. [システム構成](#4-システム構成)
5. [MVPで実装する機能](#5-mvpで実装する機能)
6. [3人の役割分担](#6-3人の役割分担)
7. [ディレクトリ構成](#7-ディレクトリ構成)
8. [JavaとPythonの連携方式](#8-javaとpythonの連携方式)
9. [AIプレイヤーの設計](#9-aiプレイヤーの設計)
10. [対戦ログと分析](#10-対戦ログと分析)
11. [開発の進め方](#11-開発の進め方)
12. [実行方法](#12-実行方法)
13. [MVPの完成条件](#13-mvpの完成条件)
14. [MVPでは実装しない機能](#14-mvpでは実装しない機能)
15. [MVP完成後の開発](#15-mvp完成後の開発)

---

## 1. プロジェクト概要

### 開発するもの

次の対戦形式に対応する、CUI版オセロゲームを開発します。

- 人間 vs 人間
- 人間 vs AI
- AI vs AI
- AI同士の自動連続対戦

### 開発方針

- オセロの正式なルール判定はJava側で行う
- AIの探索・盤面評価はPython側で行う
- AIの強さを勝率、石数差、思考時間などで比較する
- GUIより先に、AI開発と実験基盤を完成させる
- JavaとPythonは標準入力・標準出力でJSONを送受信する
- MVP段階ではHTTPサーバーやWebSocketを使用しない

---

## 2. MVPの目的

MVPの完成目標は、単にオセロが遊べる状態ではありません。

> Java製ルールエンジン上で、人間と複数のPython製AIが対戦でき、AI同士の対戦結果を保存・比較できる状態を作る。

MVPでは、機械学習や強化学習より先に、次の基盤を整えます。

1. 正しいルールエンジン
2. 複数の比較用AI
3. AI同士の自動対戦
4. 対戦ログの保存
5. AIの性能評価

この基盤がない状態で高度なAIを導入すると、AIが弱い原因がルールの不具合なのか、評価関数なのか、探索アルゴリズムなのか判断できません。

---

## 3. 技術構成

| 項目 | 技術 |
|---|---|
| ゲーム設計・ルール | Java |
| CUI | Java |
| AIプレイヤー | Python |
| データ分析 | Python |
| Javaビルド | Maven |
| Python依存管理 | `requirements.txt` |
| Javaテスト | JUnit |
| Pythonテスト | pytest |
| データ交換 | JSON Lines |
| プロセス連携 | 標準入力・標準出力 |
| 対戦ログ | CSV / JSONL |
| 分析 | pandas / matplotlib |
| バージョン管理 | Git / GitHub |

---

## 4. システム構成

```text
┌──────────────────────────────────────────────┐
│ Java                                         │
│                                              │
│  CUI                                         │
│   ↓                                          │
│  GameController                              │
│   ↓                                          │
│  GameEngine / RuleEngine                     │
│   ↓                                          │
│  PythonAiClient                              │
└───────────────────┬──────────────────────────┘
                    │ JSON Lines
                    │ 標準入力・標準出力
┌───────────────────▼──────────────────────────┐
│ Python                                       │
│                                              │
│  AI Runner                                   │
│   ↓                                          │
│  Random / Greedy / Minimax AI                │
│   ↓                                          │
│  Board Simulator / Evaluator                 │
└───────────────────┬──────────────────────────┘
                    │
                    ▼
              CSV / JSONLログ
                    │
                    ▼
          Python分析・レポート生成
```

### ルール判定の責任範囲

- Java側：実際の対局における正式な判定
- Python側：AI探索中の仮想盤面シミュレーション
- Java側：Python AIが返した最終手の合法性を再確認

Javaを唯一の正式なルール判定元とします。

---

## 5. MVPで実装する機能

### 5.1 Java側のゲーム機能

- 8×8盤面の生成
- 初期配置
- 黒・白の手番管理
- 合法手判定
- 8方向の挟み判定
- 石を裏返す処理
- 不正入力の拒否
- 合法手がない場合のパス
- 両者が置けない場合のゲーム終了
- 黒石・白石の集計
- 勝敗・引き分け判定
- CUI盤面表示
- 人間の手入力
- 人間 vs 人間
- 人間 vs AI
- AI vs AI
- 対戦ログの出力

### 5.2 Python側のAI機能

MVPでは、比較対象として次の3種類を実装します。

#### Random AI

合法手の中からランダムに選択します。

目的は、AI性能を測るための最低基準を作ることです。

#### Greedy AI

その手を置いた直後に、最も多く石を裏返せる手を選択します。

```text
評価値 = その手で裏返せる石の数
```

#### Minimax AI

数手先まで探索し、自分にとって有利な手を選択します。

- Minimax法
- αβ枝刈り
- 探索深さ3〜5
- 探索ノード数の記録
- 思考時間の記録
- 評価関数の差し替え

### 5.3 データ分析機能

- AI同士の連続対戦
- 黒番・白番の交代
- 勝率集計
- 引き分け率集計
- 平均石数差
- 平均思考時間
- 最大思考時間
- 平均探索ノード数
- 黒番・白番別勝率
- エラー件数
- 不正手件数
- CSV集計
- グラフ作成

---

## 6. 3人の役割分担

### 担当A：ゲーム設計・ルールエンジン担当

#### 使用言語

Java

#### 担当範囲

- 盤面データ構造
- ルールエンジン
- 合法手判定
- 石の反転処理
- ターン管理
- パス処理
- 終了判定
- 勝敗判定
- CUI
- 対戦モード
- Pythonプロセスの起動
- PythonとのJSON通信
- AIが返した手の再検証
- Java側の単体テスト

#### 主な成果物

- `Board`
- `Position`
- `Move`
- `Disc`
- `PlayerColor`
- `RuleEngine`
- `GameEngine`
- `GameController`
- `CuiRenderer`
- `HumanPlayer`
- `PythonAiPlayer`
- `PythonAiClient`

---

### 担当B：AIプレイヤー担当

#### 使用言語

Python

#### 担当範囲

- AI共通インターフェース
- Random AI
- Greedy AI
- Minimax AI
- αβ枝刈り
- 盤面評価関数
- 探索深さ制御
- 思考時間計測
- 探索ノード数計測
- AI探索用盤面シミュレーター
- JavaとのJSON通信
- Python側の単体テスト

#### 主な成果物

- `BaseAI`
- `RandomAI`
- `GreedyAI`
- `MinimaxAI`
- `BoardSimulator`
- `Evaluator`
- `SearchResult`
- `ai_runner.py`

---

### 担当C：データサイエンティスト担当

#### 使用言語

Python

#### 担当範囲

- ログ形式の設計
- 実験条件の設計
- AI同士の一括対戦
- 対戦結果の集計
- AI別勝率の比較
- 黒番・白番による偏りの確認
- 評価関数ごとの比較
- 探索深さと強さの比較
- 思考時間と勝率の比較
- 欠損値・異常値の確認
- グラフ作成
- 分析レポート作成
- AI改善案の提案

#### 主な成果物

- `batch_match.py`
- `experiment_config.py`
- `log_loader.py`
- `metrics.py`
- `report_generator.py`
- 分析Notebook
- 実験レポート

### 担当間の境界

| 項目 | 担当 |
|---|---|
| 正式な合法手判定 | 担当A |
| AI探索中の仮想合法手判定 | 担当B |
| AIの手の最終検証 | 担当A |
| AI評価関数 | 担当B |
| 評価指標の設計 | 担当C |
| 対戦ログの項目設計 | 担当A・C |
| 一括対戦の実行 | 担当C |
| AI改善方針 | 担当B・C |

---

## 7. ディレクトリ構成

```text
othello-ai-project/
├─ README.md
├─ .gitignore
├─ docs/
│  ├─ POST_MVP_ROADMAP.md
│  ├─ architecture.md
│  ├─ communication-protocol.md
│  └─ experiment-rules.md
│
├─ java-engine/
│  ├─ pom.xml
│  └─ src/
│     ├─ main/
│     │  └─ java/
│     │     └─ com/
│     │        └─ example/
│     │           └─ othello/
│     │              ├─ Main.java
│     │              ├─ app/
│     │              │  └─ GameController.java
│     │              ├─ domain/
│     │              │  ├─ Board.java
│     │              │  ├─ Disc.java
│     │              │  ├─ Move.java
│     │              │  ├─ PlayerColor.java
│     │              │  └─ Position.java
│     │              ├─ engine/
│     │              │  ├─ GameEngine.java
│     │              │  ├─ GameResult.java
│     │              │  └─ RuleEngine.java
│     │              ├─ player/
│     │              │  ├─ Player.java
│     │              │  ├─ HumanPlayer.java
│     │              │  └─ PythonAiPlayer.java
│     │              ├─ bridge/
│     │              │  ├─ PythonAiClient.java
│     │              │  ├─ AiRequest.java
│     │              │  └─ AiResponse.java
│     │              ├─ cui/
│     │              │  ├─ CuiInput.java
│     │              │  └─ CuiRenderer.java
│     │              └─ logging/
│     │                 ├─ GameLogWriter.java
│     │                 └─ TurnLog.java
│     └─ test/
│        └─ java/
│           └─ com/
│              └─ example/
│                 └─ othello/
│                    ├─ engine/
│                    ├─ bridge/
│                    └─ integration/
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
│  │  │  └─ alpha_beta.py
│  │  └─ evaluation/
│  │     ├─ evaluator.py
│  │     ├─ features.py
│  │     └─ weights.py
│  ├─ analytics/
│  │  ├─ __init__.py
│  │  ├─ batch_match.py
│  │  ├─ experiment_config.py
│  │  ├─ log_loader.py
│  │  ├─ metrics.py
│  │  └─ report_generator.py
│  └─ tests/
│     ├─ ai/
│     ├─ analytics/
│     └─ integration/
│
├─ data/
│  ├─ logs/
│  │  ├─ games/
│  │  └─ turns/
│  ├─ experiments/
│  └─ reports/
│     ├─ figures/
│     └─ summaries/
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

### ディレクトリ設計の意図

#### `java-engine`

正式なゲーム進行とルール判定を担当します。

#### `python/othello_ai`

AIプレイヤー担当が主に編集します。

#### `python/analytics`

データサイエンティスト担当が主に編集します。

#### `data`

対戦ログ、実験結果、グラフ、集計結果を保存します。

#### `shared-tests`

JavaとPythonで同じ盤面を使い、合法手や反転結果が一致するか検証します。

---

## 8. JavaとPythonの連携方式

MVPでは、JavaからPythonを子プロセスとして起動します。

```text
Java
  ↓ ProcessBuilder
Python AIプロセス
```

JavaとPythonは、1行に1つのJSONを記述するJSON Lines形式で通信します。

### JavaからPythonへの入力例

```json
{"type":"select_move","gameId":"game-001","turn":12,"player":"BLACK","board":["........","........","...W....","..BWW...","...BB...","........","........","........"],"legalMoves":["C3","D2","F4"]}
```

### PythonからJavaへの出力例

```json
{"type":"move_result","move":"C3","evaluation":12.5,"searchedNodes":15020,"thinkingTimeMs":120}
```

### 通信上のルール

- Pythonは標準出力にJSON以外を出力しない
- デバッグ出力は標準エラーに出す
- JavaはAIの返答に制限時間を設ける
- Javaは返された手が合法手か再検証する
- 異常終了時はJava側でエラーとして記録する
- Pythonプロセスは1手ごとではなく、対局開始時に1回起動する

---

## 9. AIプレイヤーの設計

### 共通インターフェース

```python
class BaseAI:
    def select_move(self, board, player, legal_moves):
        raise NotImplementedError
```

### 評価関数

MVPでは、次の特徴量を使用します。

```text
評価値 =
    石数差 × 重み
  + 合法手数差 × 重み
  + 角の所有数 × 重み
  - 危険マスの所有数 × 重み
```

### 主な特徴量

- 自分と相手の石数差
- 自分と相手の合法手数差
- 角の所有数
- 角の隣にある危険マス
- 手番

### 注意点

オセロでは、序盤に石を多く取ることが必ずしも有利ではありません。

そのため、石数だけで盤面を評価するGreedy AIは比較対象として使用し、Minimax AIでは合法手数や角の確保を重視します。

---

## 10. 対戦ログと分析

### 1手ごとのログ例

```json
{
  "gameId": "game-001",
  "turn": 18,
  "player": "BLACK",
  "aiName": "MinimaxAI",
  "move": "D3",
  "boardBefore": "盤面文字列",
  "boardAfter": "盤面文字列",
  "legalMoveCount": 7,
  "evaluationScore": 24.5,
  "searchDepth": 4,
  "searchedNodes": 18234,
  "thinkingTimeMs": 143
}
```

### 対局結果ログ例

```json
{
  "gameId": "game-001",
  "blackPlayer": "MinimaxDepth3",
  "whitePlayer": "GreedyAI",
  "winner": "BLACK",
  "blackCount": 41,
  "whiteCount": 23,
  "discDifference": 18,
  "totalTurns": 60,
  "totalTimeMs": 4820
}
```

### AI比較時の評価指標

- 勝率
- 引き分け率
- 平均石数差
- 中央石数差
- 平均思考時間
- 最大思考時間
- 平均探索ノード数
- 黒番勝率
- 白番勝率
- タイムアウト率
- 不正手率
- エラー率

### 実験上の注意

- 黒番と白番を同数担当させる
- 乱数シードを記録する
- AI名だけでなく設定値も保存する
- 探索深さを記録する
- 評価関数の重みを記録する
- 少数対局だけで強さを断定しない

---

## 11. 開発の進め方

### フェーズ1：共通仕様を決める

3人で次を確定します。

- 盤面の表現
- 座標形式
- 黒・白の表現
- JSON通信形式
- ログ項目
- エラー時の扱い
- AI応答の制限時間

### フェーズ2：各担当が独立実装する

#### 担当A

Javaで人間同士の対戦を完成させます。

#### 担当B

Pythonで盤面シミュレーターとRandom AIを完成させます。

#### 担当C

仮のログデータを使って集計処理を完成させます。

### フェーズ3：JavaとPythonを接続する

- JavaからPythonを起動
- JSONを送信
- Pythonが手を返す
- Javaが合法性を検証
- CUIに反映

### フェーズ4：AIを追加する

1. Random AI
2. Greedy AI
3. Minimax AI
4. αβ枝刈り
5. 評価関数改善

### フェーズ5：比較実験を行う

- 各組み合わせで100試合以上
- 黒番・白番を交代
- 結果をCSV / JSONLに保存
- 勝率と処理時間を分析

---

## 12. 実行方法

以下は予定している実行方法です。実装に合わせてコマンドは調整します。

### 必要環境

- Java 21
- Maven 3.9以上
- Python 3.12
- Git

### Python依存ライブラリのインストール

```bash
cd python
python -m venv .venv
```

Windows：

```bash
.venv\Scripts\activate
```

macOS / Linux：

```bash
source .venv/bin/activate
```

```bash
pip install -r requirements.txt
```

### Javaのテスト

```bash
cd java-engine
mvn test
```

### Pythonのテスト

```bash
cd python
pytest
```

### CUIゲームの起動

```bash
cd java-engine
mvn exec:java
```

### 一括対戦

```bash
cd python
python -m analytics.batch_match
```

---

## 13. MVPの完成条件

次の条件をすべて満たした時点で、MVP完成とします。

- [ ] CUIで盤面を表示できる
- [ ] 人間同士で最後まで対戦できる
- [ ] 合法手を正しく判定できる
- [ ] 石を正しく裏返せる
- [ ] パスを処理できる
- [ ] ゲーム終了を判定できる
- [ ] 勝敗を判定できる
- [ ] JavaからPythonを起動できる
- [ ] JSON Linesで通信できる
- [ ] Random AIが動作する
- [ ] Greedy AIが動作する
- [ ] Minimax AIが動作する
- [ ] αβ枝刈りが動作する
- [ ] 人間 vs AIができる
- [ ] AI vs AIができる
- [ ] 100試合以上を自動実行できる
- [ ] 対戦ログを保存できる
- [ ] 勝率を集計できる
- [ ] 平均石数差を集計できる
- [ ] 思考時間を集計できる
- [ ] JavaとPythonの共通ルールテストが通る
- [ ] AIが不正手を返した場合にJavaが拒否できる
- [ ] AIが異常終了した場合にログへ記録できる

---

## 14. MVPでは実装しない機能

次の機能はMVP完成後に検討します。

- GUI
- Web画面
- オンライン対戦
- ユーザー登録
- データベース
- REST API
- WebSocket
- モンテカルロ木探索
- オープニングブック
- 終盤完全読み
- 強化学習
- ニューラルネットワーク
- 棋譜からの教師あり学習
- 分散対戦
- クラウド実行
- Dockerによる実行環境統一

---

## 15. MVP完成後の開発

MVP完成後の開発方針、追加機能、担当分担、拡張後のディレクトリ構成は、次のファイルに記載します。

```text
docs/POST_MVP_ROADMAP.md
```

MVP完成後も、次の基本方針は変更しません。

- Javaが正式なゲームルールを管理する
- PythonがAI探索とデータ分析を担当する
- JavaとPythonの通信仕様は明示的に管理する
- AIの変更は必ず比較実験で評価する
- 勝率だけでなく、処理時間と安定性も評価する
