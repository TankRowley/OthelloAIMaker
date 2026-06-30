# Othello Reinforcement Learning Project

Java製の正式対局エンジンと、Python製の強化学習・AI推論・分析基盤を組み合わせるCUIオセロプロジェクトです。

MVPでは**線形近似Q-learning**を使って、ルール、学習、モデル保存、Java上での正式評価までの一連の基盤を完成させます。MVP完了後は、この基盤を再利用して**Double DQN**へ移行します。


<!-- TOC START -->
## 目次

- [1. プロジェクトの目的](#1-プロジェクトの目的)
- [2. 採用方針](#2-採用方針)
  - [MVP](#mvp)
  - [MVP完了後](#mvp完了後)
- [3. 基本原則](#3-基本原則)
- [4. MVPのAI仕様](#4-mvpのai仕様)
  - [Random AI](#random-ai)
  - [Greedy AI](#greedy-ai)
  - [Linear Q-learning AI](#linear-q-learning-ai)
- [5. 開発段階](#5-開発段階)
  - [MVP-0：ルール一致](#mvp-0ルール一致)
  - [MVP-1：最小学習](#mvp-1最小学習)
  - [MVP-2：Java・Python接続](#mvp-2javapython接続)
  - [MVP-3：実験基盤](#mvp-3実験基盤)
- [6. 技術構成](#6-技術構成)
- [7. ディレクトリ構成](#7-ディレクトリ構成)
- [8. IDの関係](#8-idの関係)
- [9. 学習と評価の流れ](#9-学習と評価の流れ)
- [10. 実行方法](#10-実行方法)
- [11. ドキュメント](#11-ドキュメント)
- [12. 変更時のルール](#12-変更時のルール)
- [13. MVP後の主目標](#13-mvp後の主目標)
<!-- TOC END -->

## 1. プロジェクトの目的

このプロジェクトの主目的は、単にオセロを遊べるようにすることではありません。

- JavaとPythonの責任を分離する
- 学習と評価を分離する
- 同じ条件で複数モデルを比較する
- 実験条件、モデル、結果を追跡可能にする
- 線形モデルとDouble DQNの性能差を説明できるようにする

## 2. 採用方針

### MVP

- Java 21による正式なルール判定と対局進行
- Pythonによる高速な学習用オセロ環境
- Random AI
- Greedy AI
- 線形近似Q-learning AI
- モデル保存・読込
- Java・Python間のJSON Lines通信
- 学習ログ、評価ログ、エラーログ
- 開幕局面を使った黒白交換評価

### MVP完了後

- 線形Q-learningの健全性確認
- Double DQN
- Experience Replay
- Target Network
- 合法手マスク
- 固定AIとの学習
- 過去モデルを使った安全な自己対戦

通常のDQNを長期間運用する段階は設けず、ニューラルネットワーク版の最初の標準実装をDouble DQNとします。

## 3. 基本原則

- Javaを正式な盤面、合法手、PASS、勝敗、異常対局の管理元とする
- Python学習環境は高速シミュレーターとして使う
- JavaとPythonのルール結果を共通テストで一致させる
- 学習時と評価時で同じ特徴量実装を使用する
- 評価中はモデルを更新しない
- 通常評価では`epsilon = 0.0`とする
- Python AIが返した手はJavaが再検証する
- モデル、学習実行、評価実験を別IDで管理する
- 同じ開幕局面で黒白を交換する
- 決定論的AIの同一対局を重複させて、データ数を水増ししない
- 検証用開幕局面と最終評価用開幕局面を分離する

## 4. MVPのAI仕様

### Random AI

- Javaから渡された合法手から一様ランダムに選ぶ
- `randomSeed`で初期化した専用乱数生成器を使う
- Q値は持たない

### Greedy AI

- その着手で裏返す石数が最大になる手を選ぶ
- 同数の場合は座標順`A1, B1, ..., H8`で最初の手を選ぶ
- ランダム処理は使わない

### Linear Q-learning AI

- 合法手ごとに特徴量を計算する
- 線形結合でQ値を計算する
- 学習時はε-greedyを使用する
- 評価時は最大Q値の手を選ぶ
- 最大Q値が同じ場合は座標順で最初の手を選ぶ
- 評価時は重みを更新しない

特徴量の正確な式は[`docs/feature-spec.md`](docs/feature-spec.md)に定義します。

## 5. 開発段階

### MVP-0：ルール一致

- Javaルールエンジン
- Python学習用ルールエンジン
- Random AI
- 共通盤面テスト

### MVP-1：最小学習

- Greedy AI
- 線形近似Q-learning
- 1エピソード学習
- PASSを含む遷移
- モデル保存・読込
- 学習ログ

### MVP-2：Java・Python接続

- JavaからPython AIを起動
- 1局のAI対戦
- タイムアウト、通信エラー、モデルエラー
- 最小限の正式評価ログ

### MVP-3：実験基盤

- 複数局評価
- 開幕局面と黒白交換
- チェックポイント比較
- 学習曲線
- 評価レポート
- 実験完了状態の管理

## 6. 技術構成

| 領域 | 技術 |
|---|---|
| 正式対局・ルール判定 | Java 21 |
| CUI | Java |
| AI推論 | Python 3.14系 |
| Q-learning学習 | Python 3.14系 |
| データ分析 | Python 3.14系 |
| Javaビルド | Maven 3.9以上 |
| Javaテスト | JUnit |
| Pythonテスト | pytest |
| 通信 | JSON Lines / 標準入力・標準出力 |
| ログ | CSV / JSON / JSONL |
| 分析 | pandas / matplotlib |
| DQN実装 | PyTorch（Post-MVP） |
| バージョン管理 | Git / GitHub |

Pythonのパッチバージョンと依存ライブラリは、チーム内で固定し、実験メタデータへ保存します。

## 7. ディレクトリ構成

```text
othello-reinforcement-learning/
├─ README.md
├─ CHANGE_SUMMARY.md
├─ docs/
│  ├─ MVP_SPEC.md
│  ├─ POST_MVP_ROADMAP.md
│  ├─ architecture.md
│  ├─ communication-protocol.md
│  ├─ experiment-rules.md
│  ├─ log-schema.md
│  ├─ feature-spec.md
│  └─ shared-test-spec.md
├─ java-engine/
├─ python/
│  ├─ ai_runner.py
│  ├─ othello_ai/
│  ├─ othello_training/
│  └─ othello_analytics/
├─ configs/
│  ├─ training/
│  └─ evaluation/
├─ data/
│  ├─ openings/
│  ├─ training/
│  ├─ models/
│  ├─ experiments/
│  └─ reports/
├─ shared-tests/
│  └─ rule-cases.json
└─ scripts/
```

## 8. IDの関係

```text
trainingRunId
  └─ modelId
       └─ experimentId
            └─ gameId
```

- `trainingRunId`：1回の学習実行
- `modelId`：保存された1つのモデルまたはチェックポイント
- `experimentId`：固定モデルを使った1回の評価実験
- `gameId`：1局の正式評価対局

既存IDを再利用して内容を上書きしてはいけません。

## 9. 学習と評価の流れ

```text
Python Training
  ↓
線形近似Q-learningの重み更新
  ↓
data/models/{modelId}/model.json
  ↓
Java Evaluation Runner
  ↓ JSON Lines
Python AI Runtime（重み固定）
  ↓
正式評価ログ
  ↓
Python Analytics
  ↓
勝率、スコア率、石数差、推論時間、異常率
```

## 10. 実行方法

実装完了後は、次の形式で実行できる構成にします。

```powershell
scripts\run_game.bat
```

```powershell
scripts\run_training.bat configs\training\qlearning-mvp.json
```

```powershell
scripts\run_evaluation.bat configs\evaluation\qlearning-vs-greedy.json
```

## 11. ドキュメント

| ファイル | 内容 |
|---|---|
| `docs/MVP_SPEC.md` | MVPの範囲、要件、段階、完成条件 |
| `docs/architecture.md` | Java、Python、学習、評価の構造と責任 |
| `docs/feature-spec.md` | 特徴量の計算式、正規化、視点 |
| `docs/shared-test-spec.md` | Java・Python共通テストのデータ形式 |
| `docs/communication-protocol.md` | Java・Python間通信 |
| `docs/log-schema.md` | 学習ログ、モデル、評価ログ |
| `docs/experiment-rules.md` | 公平性、再現性、開幕局面、評価手順 |
| `docs/POST_MVP_ROADMAP.md` | Double DQN以降の開発計画 |

## 12. 変更時のルール

- 特徴量変更時は`featureVersion`を更新する
- 報酬変更時は`rewardVersion`と`trainingRunId`を更新する
- 通信変更時は通信仕様、Java DTO、Pythonプロトコル、ログを同時に更新する
- モデル形式変更時はモデル仕様、保存、読込、分析を同時に更新する
- 共通ルール変更時はJava、Python、共通テストを同時に更新する
- 評価結果を確認してから不利な対局だけ削除してはいけない

## 13. MVP後の主目標

MVP完了後は、線形Q-learningを過剰に強化せず、基盤の健全性を確認した上でDouble DQNへ移行します。

```text
Linear Approximate Q-learning
  ↓
学習・保存・正式評価基盤の検証
  ↓
Double DQN
  ↓
固定AI・過去モデルとの学習
  ↓
安全な自己対戦
  ↓
Dueling DQN / n-step / MCTS等
```
