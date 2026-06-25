# Othello AI Project - Post-MVP Roadmap

本ドキュメントは、`README.md`で定義したMVP完成後に実装する機能と、3人の役割分担を定義します。

READMEとの整合性を保つため、以下の基本方針を引き継ぎます。

- 正式なオセロルールはJava側で管理する
- AI探索とデータ分析はPython側で行う
- JavaとPythonは明示的な通信仕様で連携する
- AIの改善は対戦実験によって評価する
- CUI版と実験基盤を維持したまま機能を拡張する

---

## 目次

1. [MVP完成後の目的](#1-mvp完成後の目的)
2. [開発方針](#2-開発方針)
3. [開発ロードマップ](#3-開発ロードマップ)
4. [MVP完成後に追加する機能](#4-mvp完成後に追加する機能)
5. [3人の役割分担](#5-3人の役割分担)
6. [拡張後のディレクトリ構成](#6-拡張後のディレクトリ構成)
7. [AI開発の発展方針](#7-ai開発の発展方針)
8. [データサイエンスの発展方針](#8-データサイエンスの発展方針)
9. [Java側の発展方針](#9-java側の発展方針)
10. [通信方式の発展](#10-通信方式の発展)
11. [実験管理](#11-実験管理)
12. [品質保証](#12-品質保証)
13. [優先順位](#13-優先順位)
14. [各フェーズの完成条件](#14-各フェーズの完成条件)
15. [READMEとの整合性ルール](#15-readmeとの整合性ルール)

---

## 1. MVP完成後の目的

MVP完成後は、次の3点を中心に発展させます。

1. AIをより強くする
2. AIの強さを再現可能な方法で評価する
3. 他の利用者がAIを対戦・比較できる形にする

目標は、単に高度なアルゴリズムを実装することではありません。

> AIの変更、実験、評価、改善を繰り返せる開発基盤を作る。

---

## 2. 開発方針

### 維持する設計

MVPから次の責任分担を維持します。

| 項目 | 担当技術 |
|---|---|
| 正式なゲーム進行 | Java |
| 正式な合法手判定 | Java |
| CUI | Java |
| AI探索 | Python |
| AI用盤面シミュレーション | Python |
| 対戦ログ分析 | Python |
| AIの最終手検証 | Java |

### 変更可能な設計

次の項目は、必要に応じて段階的に拡張します。

- 標準入出力通信からREST APIへの移行
- CSV / JSONLからSQLiteやPostgreSQLへの移行
- CUIに加えてGUIまたはWeb UIを追加
- ローカル対戦からクラウド上の連続対戦へ拡張
- ルールベースAIから学習型AIへ拡張

### 避けるべき進め方

- 評価基盤を作らずに強化学習へ進む
- 既存AIとの比較なしに「強くなった」と判断する
- JavaとPythonで異なるルールを使う
- 実験条件を記録せずに結果だけ保存する
- 黒番と白番の偏りを無視する
- 探索時間が異なるAIを勝率だけで比較する

---

## 3. 開発ロードマップ

### Phase 1：探索AIの強化

- 評価関数の改善
- 反復深化
- 制限時間付き探索
- 置換表
- 手の並べ替え
- 終盤完全読み
- オープニングブック
- Negamax化

### Phase 2：実験基盤の強化

- 実験IDの導入
- 設定ファイル管理
- 乱数シード管理
- 対戦結果のデータベース保存
- 自動レポート生成
- 統計的な信頼区間
- Eloレーティング
- 回帰テスト

### Phase 3：高度なAI

- モンテカルロ木探索
- 教師あり学習
- 棋譜データ利用
- 強化学習
- ニューラルネットワーク評価関数
- 自己対戦

### Phase 4：利用環境の拡張

- GUIまたはWeb UI
- REST API
- WebSocket
- Docker
- CI/CD
- クラウド実行
- 対戦結果ダッシュボード

---

## 4. MVP完成後に追加する機能

### 4.1 探索アルゴリズム

#### Negamax

Minimaxの処理を簡潔に表現し、探索実装を保守しやすくします。

#### 反復深化

深さ1、2、3と順に探索し、制限時間内に完了した最も深い探索結果を使用します。

#### 置換表

同じ盤面を再探索しないように、盤面ハッシュと評価結果をキャッシュします。

#### 手の並べ替え

有望な手から探索し、αβ枝刈りの効果を高めます。

#### 終盤完全読み

空きマスが少なくなった場合、評価関数ではなく終局まで探索します。

#### オープニングブック

序盤の定石を保存し、既知の盤面では探索せずに手を選択します。

---

### 4.2 評価関数

MVPの評価関数に、次の特徴量を追加します。

- 確定石
- 辺の安定度
- フロンティアディスク
- 潜在的合法手
- パリティ
- 盤面フェーズ
- X打ち
- C打ち
- 角への到達可能性
- 相手の選択肢制限

盤面フェーズによって重みを変えます。

```text
序盤：
合法手数と角周辺の安全性を重視

中盤：
可動性、辺、安定石を重視

終盤：
石数差とパリティを重視
```

---

### 4.3 対戦・分析

- Eloレーティング
- 勝率の信頼区間
- AI同士の総当たり戦
- 同一AIの設定違い比較
- 乱数シード固定実験
- 黒番・白番のペア対戦
- 時間制限別比較
- 探索深さ別比較
- 特徴量アブレーション
- エラー対局の自動抽出
- 重要局面の可視化
- レポート自動生成

---

### 4.4 保存・管理

MVPではCSV / JSONLを使用します。

データ量が増えた段階で、次の順序で拡張します。

1. SQLite
2. 必要に応じてPostgreSQL
3. 大量自己対戦時のみクラウドストレージを検討

保存対象：

- 対局結果
- 1手ごとのログ
- AI設定
- 評価関数の重み
- GitコミットID
- 実験ID
- 乱数シード
- 実行環境
- 処理時間
- エラー内容

---

### 4.5 UI

AI開発基盤が安定した後に追加します。

候補：

- JavaFXによるデスクトップGUI
- Spring BootによるREST API
- ReactによるWeb UI
- AI分析ダッシュボード

UIはAI強化より優先しません。

---

## 5. 3人の役割分担

## 担当A：ゲーム設計・ルールエンジン担当

### 継続担当

- Javaルールエンジン
- CUI
- AIの手の最終検証
- JavaとPythonの通信
- Java側テスト

### MVP完成後の追加担当

- ゲーム状態のシリアライズ
- 対局再生機能
- タイムコントロール
- AI異常時のフォールバック
- REST API化
- JavaFXまたはSpring Boot
- データベース接続
- Docker対応
- CIでのJavaテスト

### 成果物

- 対局再生機能
- API仕様
- タイムアウト処理
- 永続化処理
- GUIまたはWebバックエンド
- Java統合テスト

---

## 担当B：AIプレイヤー担当

### 継続担当

- AI共通インターフェース
- 探索アルゴリズム
- 評価関数
- AI用盤面シミュレーター
- Python側テスト

### MVP完成後の追加担当

- Negamax
- 反復深化
- 置換表
- Zobrist Hash
- 手の並べ替え
- 終盤完全読み
- オープニングブック
- モンテカルロ木探索
- 学習済み評価関数
- 強化学習AI
- 推論速度改善

### 成果物

- 高速探索AI
- 時間制限対応AI
- 評価関数バージョン
- 学習モデル
- ベンチマーク結果
- AI設計書

---

## 担当C：データサイエンティスト担当

### 継続担当

- 実験設計
- 対戦結果集計
- AI比較
- 可視化
- 改善提案

### MVP完成後の追加担当

- Eloレーティング
- 信頼区間
- 統計的有意差の検討
- 特徴量アブレーション
- ハイパーパラメータ探索
- 評価関数の重み最適化
- 棋譜データの前処理
- 教師データ作成
- 学習・検証データ分割
- モデル評価
- 実験追跡
- 分析ダッシュボード

### 成果物

- 実験設定
- 分析レポート
- Eloランキング
- 特徴量分析
- 学習用データセット
- モデル評価結果
- ダッシュボード

---

## 共同作業

### 担当Aと担当B

- JavaとPythonの通信仕様
- タイムアウト仕様
- AI異常終了時の処理
- 共通盤面テスト
- API化

### 担当Bと担当C

- 評価関数の特徴量選定
- 重みの最適化
- AI比較実験
- 学習データ作成
- モデル評価

### 担当Aと担当C

- ログ項目
- データベース設計
- 対局再生
- 分析画面用API

---

## 6. 拡張後のディレクトリ構成

MVP時の構成を維持しつつ、必要な機能を追加します。

```text
othello-ai-project/
├─ README.md
├─ .gitignore
├─ docker-compose.yml
├─ docs/
│  ├─ POST_MVP_ROADMAP.md
│  ├─ architecture.md
│  ├─ communication-protocol.md
│  ├─ experiment-rules.md
│  ├─ api-specification.md
│  ├─ database-design.md
│  ├─ ai-design.md
│  └─ model-card.md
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
│     │              ├─ domain/
│     │              ├─ engine/
│     │              ├─ player/
│     │              ├─ bridge/
│     │              ├─ cui/
│     │              ├─ logging/
│     │              ├─ replay/
│     │              │  ├─ GameReplayService.java
│     │              │  └─ ReplayLoader.java
│     │              ├─ persistence/
│     │              │  ├─ GameRepository.java
│     │              │  └─ ExperimentRepository.java
│     │              ├─ api/
│     │              │  ├─ GameController.java
│     │              │  ├─ AiController.java
│     │              │  └─ dto/
│     │              └─ config/
│     └─ test/
│        └─ java/
│
├─ python/
│  ├─ requirements.txt
│  ├─ ai_runner.py
│  ├─ othello_ai/
│  │  ├─ common/
│  │  ├─ players/
│  │  │  ├─ base_ai.py
│  │  │  ├─ random_ai.py
│  │  │  ├─ greedy_ai.py
│  │  │  ├─ minimax_ai.py
│  │  │  ├─ negamax_ai.py
│  │  │  ├─ mcts_ai.py
│  │  │  └─ learned_ai.py
│  │  ├─ search/
│  │  │  ├─ minimax.py
│  │  │  ├─ alpha_beta.py
│  │  │  ├─ negamax.py
│  │  │  ├─ iterative_deepening.py
│  │  │  ├─ transposition_table.py
│  │  │  ├─ move_ordering.py
│  │  │  ├─ zobrist_hash.py
│  │  │  ├─ endgame_solver.py
│  │  │  └─ mcts.py
│  │  ├─ evaluation/
│  │  │  ├─ evaluator.py
│  │  │  ├─ features.py
│  │  │  ├─ phase_evaluator.py
│  │  │  └─ weights/
│  │  ├─ opening/
│  │  │  ├─ opening_book.py
│  │  │  └─ books/
│  │  └─ learning/
│  │     ├─ dataset.py
│  │     ├─ train.py
│  │     ├─ evaluate.py
│  │     ├─ inference.py
│  │     └─ models/
│  │
│  ├─ analytics/
│  │  ├─ batch_match.py
│  │  ├─ tournament.py
│  │  ├─ experiment_config.py
│  │  ├─ experiment_tracker.py
│  │  ├─ log_loader.py
│  │  ├─ metrics.py
│  │  ├─ elo.py
│  │  ├─ confidence_interval.py
│  │  ├─ ablation.py
│  │  ├─ hyperparameter_search.py
│  │  ├─ report_generator.py
│  │  └─ dashboard/
│  │
│  └─ tests/
│     ├─ ai/
│     ├─ analytics/
│     ├─ learning/
│     └─ integration/
│
├─ frontend/
│  ├─ package.json
│  └─ src/
│     ├─ components/
│     ├─ pages/
│     ├─ api/
│     └─ charts/
│
├─ database/
│  ├─ migrations/
│  └─ schema.sql
│
├─ data/
│  ├─ logs/
│  ├─ experiments/
│  ├─ datasets/
│  │  ├─ raw/
│  │  ├─ processed/
│  │  └─ splits/
│  ├─ models/
│  ├─ opening-books/
│  └─ reports/
│     ├─ figures/
│     ├─ summaries/
│     └─ dashboards/
│
├─ scripts/
│  ├─ run_game.sh
│  ├─ run_batch_match.sh
│  ├─ run_tournament.sh
│  ├─ train_model.sh
│  └─ build_opening_book.sh
│
├─ shared-tests/
│  ├─ board-cases.json
│  ├─ expected-results.json
│  └─ regression-cases/
│
└─ .github/
   └─ workflows/
      ├─ java-test.yml
      ├─ python-test.yml
      └─ integration-test.yml
```

### MVPから追加される主なディレクトリ

| ディレクトリ | 目的 |
|---|---|
| `java-engine/.../replay` | 対局再生 |
| `java-engine/.../persistence` | DB保存 |
| `java-engine/.../api` | REST API |
| `python/othello_ai/opening` | オープニングブック |
| `python/othello_ai/learning` | 学習型AI |
| `python/analytics/dashboard` | 分析画面 |
| `frontend` | Web UI |
| `database` | DBスキーマ |
| `data/datasets` | 学習データ |
| `data/models` | 学習済みモデル |
| `.github/workflows` | CI |

---

## 7. AI開発の発展方針

### Step 1：探索速度を改善する

最初に、同じ制限時間でより深く読める状態を作ります。

優先順：

1. Negamax
2. 手の並べ替え
3. 置換表
4. Zobrist Hash
5. 反復深化
6. 枝刈り改善

### Step 2：盤面評価を改善する

- 角
- 可動性
- 安定石
- フロンティア
- 辺
- パリティ
- 盤面フェーズ

特徴量を一度に増やしすぎず、1つずつ比較します。

### Step 3：序盤と終盤を専用化する

- 序盤：オープニングブック
- 中盤：探索＋評価関数
- 終盤：完全読み

### Step 4：別系統のAIを作る

- MCTS
- 教師あり学習AI
- 強化学習AI

探索AIを基準として、学習型AIを比較します。

---

## 8. データサイエンスの発展方針

### 実験単位

1回の実験には、次を必ず保存します。

```json
{
  "experimentId": "exp-2026-001",
  "gitCommit": "abcdef1",
  "blackAi": "MinimaxAI",
  "whiteAi": "GreedyAI",
  "blackConfig": {
    "depth": 5,
    "timeLimitMs": 1000
  },
  "whiteConfig": {},
  "games": 1000,
  "seed": 42
}
```

### 分析内容

- 勝率
- 信頼区間
- Elo
- 平均石数差
- 手番別成績
- 盤面フェーズ別評価
- タイムアウト率
- 探索深さ
- ノード数
- 1秒あたり探索ノード数
- 特徴量ごとの寄与
- 失敗局面の共通点

### アブレーション

評価関数の特徴量を1つずつ外して比較します。

例：

```text
基準AI
基準AI - 角評価
基準AI - 可動性評価
基準AI - 安定石評価
```

これにより、各特徴量が本当に勝率へ寄与しているか検証します。

---

## 9. Java側の発展方針

### 対局再生

保存された棋譜を読み込み、CUIまたはGUIで1手ずつ再生します。

### タイムコントロール

- 1手あたり制限時間
- 1局あたり持ち時間
- タイムアウト時の敗北
- 安全なプロセス停止

### API化

必要になった段階で、Spring Bootを使用します。

想定API：

```text
POST /api/games
POST /api/games/{gameId}/moves
GET  /api/games/{gameId}
GET  /api/experiments/{experimentId}
GET  /api/rankings
```

### 永続化

- 対局結果
- 棋譜
- AI設定
- 実験設定
- ランキング

---

## 10. 通信方式の発展

### MVP

```text
Java ProcessBuilder
  ↕
標準入力・標準出力
  ↕
Python AI
```

### 拡張後

次の条件が発生した場合にREST API化を検討します。

- JavaとPythonを別PCで実行する
- Python AIを複数並列実行する
- Web UIから操作する
- クラウドへ配置する
- AIサービスを独立してデプロイする

### REST API化後

```text
Java Game Server
  ↓ HTTP
Python AI Server
```

リアルタイムの対局観戦が必要な場合のみWebSocketを追加します。

標準入出力で十分な段階では、サーバー化しません。

---

## 11. 実験管理

### 実験設定ファイル

```yaml
experiment_id: exp-2026-001
games: 1000
seed: 42

black:
  ai: minimax
  depth: 5
  time_limit_ms: 1000

white:
  ai: greedy
```

### 実験結果

```text
data/experiments/exp-2026-001/
├─ config.yaml
├─ game_results.csv
├─ turn_logs.jsonl
├─ summary.json
└─ report.md
```

### 再現性

同じ実験を再実行できるように、次を保存します。

- GitコミットID
- Javaバージョン
- Pythonバージョン
- 依存ライブラリ
- AI設定
- 乱数シード
- 実行日時
- 実行環境

---

## 12. 品質保証

### 共通盤面テスト

JavaとPythonに同一盤面を入力し、次が一致することを確認します。

- 合法手一覧
- 石を置いた後の盤面
- 裏返る石
- パス判定
- 終了判定
- 勝敗判定

### 回帰テスト

AI改善後も、既知の局面で異常な手を選ばないか確認します。

### 性能テスト

- 1秒あたり探索ノード数
- 深さ別処理時間
- メモリ使用量
- 対戦1000局の所要時間
- タイムアウト率

### CI

Pull Requestごとに次を実行します。

- Java単体テスト
- Python単体テスト
- Java・Python統合テスト
- 共通盤面テスト
- 静的解析

---

## 13. 優先順位

### 優先度A：最初に行う

- 反復深化
- 時間制限
- 手の並べ替え
- 置換表
- 評価関数の改善
- 実験ID
- Elo
- 自動レポート
- 回帰テスト

### 優先度B：基盤安定後

- 終盤完全読み
- オープニングブック
- SQLite
- 対局再生
- GUIまたはWeb UI
- Docker
- CI/CD

### 優先度C：研究開発

- MCTS
- 教師あり学習
- 強化学習
- ニューラルネットワーク
- クラウド分散対戦

---

## 14. 各フェーズの完成条件

### Phase 1：探索AI強化

- [ ] 制限時間内に手を返せる
- [ ] 反復深化が動作する
- [ ] 置換表が動作する
- [ ] 探索ノード数が減少する
- [ ] MVP版Minimaxより勝率が向上する
- [ ] タイムアウト率が許容範囲内である

### Phase 2：実験基盤強化

- [ ] 実験IDを付与できる
- [ ] 実験設定をファイルで保存できる
- [ ] 1000局以上を自動実行できる
- [ ] Eloを算出できる
- [ ] 信頼区間を算出できる
- [ ] レポートを自動生成できる
- [ ] 同じ条件で再実行できる

### Phase 3：高度なAI

- [ ] MCTSまたは学習型AIが動作する
- [ ] 既存探索AIと同条件で比較できる
- [ ] 学習データと検証データを分離できる
- [ ] モデルのバージョンを管理できる
- [ ] 推論時間を測定できる

### Phase 4：利用環境拡張

- [ ] GUIまたはWeb UIから対戦できる
- [ ] 対局履歴を閲覧できる
- [ ] AIランキングを表示できる
- [ ] Dockerで環境を再現できる
- [ ] CIでテストを自動実行できる

---

## 15. READMEとの整合性ルール

READMEと本ドキュメントの矛盾を防ぐため、次のルールを設けます。

### 用語

| 正式名称 | 使用方法 |
|---|---|
| ゲーム設計・ルールエンジン担当 | Java担当者 |
| AIプレイヤー担当 | PythonでAIを作る担当者 |
| データサイエンティスト担当 | Pythonで実験・分析を行う担当者 |
| 正式なルール判定 | Java側 |
| AI探索用シミュレーション | Python側 |
| MVP通信 | JSON Linesによる標準入出力 |
| 拡張通信 | 必要になった段階でREST API |

### ディレクトリ

MVP時のディレクトリは削除せず、拡張ディレクトリを追加します。

特に次の配置を維持します。

```text
java-engine/
python/othello_ai/
python/analytics/
data/
shared-tests/
```

### 設計変更時

次の変更を行う場合は、READMEと本ファイルを同時に更新します。

- 使用言語
- 通信方式
- ディレクトリ構成
- 役割分担
- ログ形式
- MVP完成条件
- AI評価指標
- データ保存方式

### 優先順位

MVP完成後も、次の順序を守ります。

1. 正しいルール
2. 再現可能な実験
3. AIの強化
4. UIと公開機能
