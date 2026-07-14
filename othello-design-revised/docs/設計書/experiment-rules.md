# Othello Training and Evaluation Rules

本ドキュメントは、線形近似Q-learningの学習条件、固定モデルの評価条件、公平性、再現性、モデル選択方法を定義します。


<!-- TOC START -->
## 目次

- [1. 基本原則](#1-基本原則)
- [2. ID](#2-id)
- [3. MVP学習設定](#3-mvp学習設定)
  - [必須条件](#必須条件)
- [4. 学習遷移](#4-学習遷移)
- [5. 報酬](#5-報酬)
- [6. εスケジュール](#6-εスケジュール)
- [7. 学習相手](#7-学習相手)
  - [MVP](#mvp)
  - [Random AI](#random-ai)
  - [Greedy AI](#greedy-ai)
  - [色](#色)
- [8. 学習中の定期評価](#8-学習中の定期評価)
  - [条件](#条件)
- [9. 開幕局面セットの分離](#9-開幕局面セットの分離)
  - [validation](#validation)
  - [test](#test)
- [10. 開幕局面の生成](#10-開幕局面の生成)
- [11. 黒白交換](#11-黒白交換)
- [12. 対局数](#12-対局数)
  - [動作確認](#動作確認)
  - [正式100局評価](#正式100局評価)
- [13. 正式評価設定](#13-正式評価設定)
  - [必須条件](#必須条件-1)
- [14. 乱数シード](#14-乱数シード)
  - [学習](#学習)
  - [評価](#評価)
- [15. 評価指標](#15-評価指標)
  - [学習](#学習-1)
  - [正式評価](#正式評価)
  - [定義](#定義)
- [16. ブートストラップ信頼区間](#16-ブートストラップ信頼区間)
- [17. モデル選択](#17-モデル選択)
  - [選択指標例](#選択指標例)
- [18. 異常対局](#18-異常対局)
  - [原因側が明確](#原因側が明確)
  - [原因側を特定できない、または開始前](#原因側を特定できないまたは開始前)
- [19. 禁止する比較](#19-禁止する比較)
- [20. 実験状態](#20-実験状態)
- [21. MVP受入条件](#21-mvp受入条件)
<!-- TOC END -->

## 1. 基本原則

1. 学習と評価を分離する
2. 評価中はモデルを更新しない
3. 学習条件と評価条件を別々に保存する
4. 正式評価はJavaで進行する
5. Python学習環境はJavaと共通テストで照合する
6. 同じ開幕局面で黒白を交換する
7. モデルID、特徴量版、報酬版を保存する
8. 不正手、タイムアウト、モデルエラーを隠さない
9. 結果を見てから都合のよい対局だけを削除しない
10. 決定論的な同一対局を繰り返して標本数を水増ししない
11. モデル選択用局面と最終評価用局面を分離する

## 2. ID

| ID | 対象 |
|---|---|
| `trainingRunId` | 1回の学習実行 |
| `modelId` | 1つの保存モデルまたはチェックポイント |
| `experimentId` | 固定モデルを使った1回の評価実験 |
| `gameId` | 1局の正式評価対局 |
| `openingPairId` | 同じ開幕局面を黒白交換した2局の組 |

```text
trainingRunId
  └─ modelId
       └─ experimentId
            └─ openingPairId
                 ├─ gameId（色配置1）
                 └─ gameId（色配置2）
```

## 3. MVP学習設定

```json
{
  "trainingRunId": "train-2026-001",
  "trainingName": "Linear Q-learning vs Random and Greedy",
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
  "initialModelId": null
}
```

### 必須条件

- `episodeCount`は正の整数
- `0 < alpha <= 1`
- `0 <= gamma <= 1`
- εは`0.0～1.0`
- 対戦相手weight合計は1.0
- `featureVersion`とモデルが一致する
- `rewardVersion`を明示する
- 同じ`trainingRunId`で設定を途中変更しない
- 追加学習時は`initialModelId`を指定し、新しい`trainingRunId`を発行する

## 4. 学習遷移

- 学習者が意思決定した時点から、次に学習者が意思決定可能になる時点までを1遷移とする
- 学習者に合法手がなければPASSし、その時点では更新しない
- 相手の行動またはPASSを必要回数処理する
- 終局した場合は次状態最大Q値を0とする
- 学習者の1意思決定につき`gamma`を1回適用する

## 5. 報酬

```text
勝利：+1.0
引き分け：0.0
敗北：-1.0
途中：0.0
```

途中報酬を追加する場合は、別`rewardVersion`と別`trainingRunId`を使用します。

## 6. εスケジュール

- 学習序盤は探索を多くする
- 学習後半はQ値を多く使う
- エピソード開始時のεをログへ保存する
- 評価では原則`epsilon = 0.0`
- `epsilon > 0`の確率的評価は通常評価と別`experimentId`にする

## 7. 学習相手

### MVP

- Random AI
- Greedy AI
- 必要に応じて固定済み線形Qモデル

### Random AI

- 合法手から一様ランダム
- エピソードごとのシードを保存

### Greedy AI

- 反転数最大
- 同点は座標順
- 決定論的

### 色

- 学習者は黒白を交互に担当する
- 中断再開時も、エピソード番号から色を一意に決定する

## 8. 学習中の定期評価

一定エピソードごとにチェックポイントを保存し、検証用開幕局面で評価します。

```text
10,000エピソードごとにモデル保存
↓
validation-openings-v1でRandom・Greedyと評価
```

### 条件

- 重み更新なし
- `epsilon = 0.0`
- 同じ検証用開幕局面を使用
- 黒白交換
- 評価シード固定
- チェックポイントごとに別`experimentId`

定期評価結果はモデル選択に使用できますが、最終性能の報告には使用しません。

## 9. 開幕局面セットの分離

### validation

```text
data/openings/validation/
```

- チェックポイント比較
- ハイパーパラメータ比較
- モデル選択

### test

```text
data/openings/test/
```

- 最終モデル決定後の正式評価
- モデル選択には使用しない
- 原則として同じ研究サイクルで繰り返し見ない

## 10. 開幕局面の生成

1. 標準初期盤面から開始
2. Javaルールエンジンで合法手を生成
3. 固定シードで4～10手進める
4. 盤面、次手番、着手列を保存
5. Javaで着手列を再生して一致確認
6. Python共通テストでも一致確認
7. validationまたはtestへ固定割当する

同じ開幕局面を両セットへ入れてはいけません。

## 11. 黒白交換

同じ開幕局面を2局1組で使用します。

```text
第1局：参加者AがBLACK、参加者BがWHITE
第2局：参加者BがBLACK、参加者AがWHITE
```

2局を`openingPairId`で関連付けます。

## 12. 対局数

### 動作確認

```text
10局面 × 黒白交換 = 20局
```

### 正式100局評価

```text
50局面 × 黒白交換 = 100局
```

決定論的AI同士で、同じ局面・同じ色・同じモデルの対局を複数回繰り返しても、独立した評価データとして扱いません。

Random AIや`epsilon > 0`のAIは同一局面でも乱数により結果が変わりますが、乱数シードを保存し、開幕局面の多様性も確保します。

## 13. 正式評価設定

```json
{
  "experimentId": "eval-2026-001",
  "experimentName": "Linear Q-learning vs Greedy final test",
  "evaluationPurpose": "FINAL_TEST",
  "participants": [
    {
      "participantId": "ql-v2-ep100000",
      "aiName": "LinearQLearningAI",
      "modelId": "ql-v2-ep100000",
      "featureVersion": "q-feature-v2",
      "epsilon": 0.0
    },
    {
      "participantId": "greedy-v1",
      "aiName": "GreedyAI",
      "modelId": null,
      "featureVersion": null,
      "epsilon": null
    }
  ],
  "gameCount": 100,
  "openingSetId": "test-openings-v1",
  "openingSelectionRule": "ROUND_ROBIN_ONCE_PER_COLOR",
  "swapColors": true,
  "baseRandomSeed": 5000,
  "protocolVersion": "1.1",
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
  }
}
```

### 必須条件

- 参加者は2件
- `participantId`重複禁止
- 対局数は正の偶数
- `swapColors = true`
- 通常評価のQ-learningは`epsilon = 0.0`
- モデルハッシュを評価前後で確認
- `gameCount = 開幕局面数 × 2`を基本とする
- `evaluationPurpose`を`VALIDATION`または`FINAL_TEST`で明示する

## 14. 乱数シード

### 学習

- 基準シード
- エピソードシード
- 対戦相手選択
- ε探索
- Random AI

### 評価

- 基準シード
- 対局シード
- Random AI
- 確率的Q-learning
- ブートストラップ

完全再現を保証できない可能性があるため、次も保存します。

- OS
- Javaバージョン
- Pythonバージョン
- 依存関係ハッシュ
- Gitコミット

## 15. 評価指標

### 学習

- エピソード数
- 報酬
- 報酬移動平均
- 勝・敗・引き分け率
- 対戦相手別成績
- 黒白別成績
- ε
- 平均・最大絶対TD誤差
- 重みと変化量
- エピソード時間

### 正式評価

- 勝・敗・引き分け数
- 勝率
- スコア率
- 平均・中央値石数差
- 黒白別成績
- 開幕局面別成績
- 平均・最大・95パーセンタイル推論時間
- 不正手率
- タイムアウト率
- モデル・通信エラー率
- 中断対局数
- 開幕ペア単位の95%信頼区間

### 定義

```text
winRate = wins / completedGames
scoreRate = (wins + 0.5 × draws) / completedGames
```

`ABORTED`はcompletedGamesから除外し、別件数として報告します。

`FORFEIT`は原因側が明確なため、通常の勝敗へ含めます。

## 16. ブートストラップ信頼区間

- 黒白交換した2局を1つの`openingPairId`として扱う
- 1局単位ではなく開幕ペア単位で再標本化する
- 指定回数だけ復元抽出する
- 各標本のスコア率と平均石数差を計算する
- 指定信頼水準のパーセンタイル区間を報告する
- ブートストラップ乱数シードを保存する

信頼区間が重なるだけで「差がない」と断定せず、あくまで不確実性の目安として扱います。

## 17. モデル選択

1. 学習設定を固定する
2. チェックポイントをvalidationで評価する
3. 事前に決めた指標でモデルを選ぶ
4. 選択後にtestで一度正式評価する
5. test結果を見てモデルを選び直した場合、そのtestセットは以後validation扱いとする

### 選択指標例

```text
主指標：Greedyに対するvalidation scoreRate
副指標：Randomに対するscoreRate、異常率、推論時間
```

選択指標は評価前に設定へ保存します。

## 18. 異常対局

### 原因側が明確

- 不正手
- タイムアウト
- 対局中AIプロセス異常
- AI内部エラー

```text
resultType = FORFEIT
winner = 原因側の相手
```

### 原因側を特定できない、または開始前

- モデル読込失敗
- モデル版不一致
- Java内部エラー
- 正式ログ書込失敗
- 手動中断

```text
resultType = ABORTED
winner = NONE
```

## 19. 禁止する比較

- 学習中の変化するモデルを固定モデルと比較する
- 評価中に重みを更新する
- 開幕局面や色条件を隠す
- `epsilon`差を隠す
- モデルIDを変えずに重みを上書きする
- 異なる特徴量版を同一モデルとして扱う
- 不正手やタイムアウトを削除する
- 結果を見て有利な開幕局面だけ残す
- 学習中勝率を正式評価勝率として扱う
- validation結果を最終test結果として扱う
- 同じ決定論的対局の複製を独立標本として数える

## 20. 実験状態

学習と評価は`status.json`を持ちます。

```text
IN_PROGRESS
COMPLETED
FAILED
```

正常完了条件を満たしたときだけ`COMPLETED`へ変更します。

## 21. MVP受入条件

- [ ] 学習設定と評価設定を分離できる
- [ ] IDを追跡できる
- [ ] チェックポイントを正式モデルとして保存できる
- [ ] validationとtestを分離できる
- [ ] 黒白交換を開幕ペアで管理できる
- [ ] 同一決定論的対局を重複評価しない
- [ ] 評価中にモデルを更新しない
- [ ] 信頼区間を開幕ペア単位で計算できる
- [ ] 異常対局を隠さず報告できる
- [ ] 実験完了状態を判定できる
