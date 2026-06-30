# Othello AI Experiment Rules

本ドキュメントは、オセロAIプロジェクトでAI同士を比較する際の共通条件、再現性、対戦組み合わせ、集計方法を定義します。

正式な対局進行はJavaが行い、Python分析側は実験設定、Javaプロセスの起動、正式ログの集計を担当します。

---

## 目次

1. [目的](#1-目的)
2. [基本原則](#2-基本原則)
3. [実験単位](#3-実験単位)
4. [参加者の定義](#4-参加者の定義)
5. [開幕局面](#5-開幕局面)
6. [黒白入替のペア対戦](#6-黒白入替のペア対戦)
7. [乱数シード](#7-乱数シード)
8. [時間・計算資源の条件](#8-時間計算資源の条件)
9. [対局数](#9-対局数)
10. [異常対局の扱い](#10-異常対局の扱い)
11. [集計指標](#11-集計指標)
12. [実験手順](#12-実験手順)
13. [禁止する比較](#13-禁止する比較)
14. [MVPの受入条件](#14-mvpの受入条件)

---

## 1. 目的

AIの変更前後を公平に比較し、次を判断できる状態を作ります。

- 本当に勝率が改善したか
- 黒番・白番の偏りではないか
- 特定の開幕局面だけに強いのではないか
- 探索時間や計算量を増やしただけではないか
- 不正手やタイムアウトを増やしていないか
- 同じ条件で再実行できるか

---

## 2. 基本原則

1. 正式な対局進行はJavaで行う
2. 比較対象以外の条件をできる限り揃える
3. 同じ開幕局面で黒白を交換する
4. 実験条件と実行環境を保存する
5. 異常対局を勝率集計から隠さない
6. 同一初期盤面の同一結果を繰り返して、独立した多数の証拠として扱わない
7. 勝率だけでなく、時間・ノード数・異常率も確認する

---

## 3. 実験単位

1回の実験は、1つの`experimentId`で管理します。

実験は次を固定します。

- 比較する2参加者
- 各参加者のAI実装と設定
- 開幕局面セット
- 色交換規則
- 対局数
- 時間制限
- シード生成規則
- プロトコルバージョン
- Gitコミット
- Java・Python・依存ライブラリのバージョン

実験途中で設定を変更した場合は、同じ`experimentId`を使い続けず、新しい実験として扱います。

### 3.1 MVP実験設定ファイル

Python分析側とJava側は、次のJSON構造を共通の入力仕様として使用します。

```json
{
  "experimentId": "exp-2026-001",
  "experimentName": "Minimax depth 4 vs Greedy",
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
  "gameCount": 100,
  "openingSetId": "mvp-openings-v1",
  "openingSelectionRule": "ROUND_ROBIN",
  "swapColors": true,
  "baseRandomSeed": 42,
  "protocolVersion": "1.0",
  "timeControl": {
    "perMoveTimeLimitMs": 1000,
    "javaGraceTimeMs": 100,
    "javaWaitLimitMs": 1100,
    "initializeTimeoutMs": 3000,
    "shutdownTimeoutMs": 1000
  }
}
```

MVPでは次を必須とします。

- `participants`は2件
- 2件の`participantId`は互いに異なる
- `gameCount`は正の偶数
- `swapColors`は`true`
- `openingSelectionRule`は`ROUND_ROBIN`
- `protocolVersion`は`1.0`
- `javaWaitLimitMs = perMoveTimeLimitMs + javaGraceTimeMs`
- 各AI参加者の`config.defaultTimeLimitMs`は`timeControl.perMoveTimeLimitMs`と一致する
- Pythonで事前検証した後、Javaでも同じ条件を再検証する

---

## 4. 参加者の定義

AI名だけではなく、設定を含む参加者IDで比較対象を識別します。

例：

```json
{
  "participantId": "minimax-d4-ab-on-eval-v1",
  "participantType": "AI",
  "displayName": "MinimaxAI",
  "aiName": "MinimaxAI",
  "config": {
    "searchDepth": 4,
    "alphaBetaEnabled": true,
    "defaultTimeLimitMs": 1000,
    "evaluationVersion": "mvp-1"
  }
}
```

次は別参加者として扱います。

- 探索深さが違う
- αβ枝刈りの有効・無効が違う
- 評価関数の重み・バージョンが違う
- 同点時の選択規則が違う
- 制限時間が違う

同じ`participantId`に異なる設定を割り当ててはいけません。1つの実験設定内で`participantId`を重複させることも禁止します。

比較実験の参加者は`participantType = AI`とします。`displayName`は表示用、`aiName`は実装識別用であり、同一視しません。

---

## 5. 開幕局面

### 5.1 標準初期盤面だけを繰り返す問題

GreedyやMinimaxのような決定論的AIは、同じ局面・同じ設定・同じ同点規則なら同じ手を選びます。

そのため、標準初期盤面から同じ2つのAIを100回対戦させても、同じ棋譜を繰り返すだけになる可能性があります。この100局を独立した100局として解釈してはいけません。

### 5.2 MVP開幕局面セット

MVPでは、10局面以上の比較用開幕局面を用意します。

各局面は次を持ちます。

- `openingId`
- 盤面
- 次の手番
- 開幕までの着手数
- 生成シード
- 合法な着手列

### 5.3 生成方法

開幕局面は次の方法で作成します。

1. 標準初期盤面から開始する
2. Javaルールエンジンで合法手を生成する
3. 固定シードを使って4～10手程度進める
4. 途中局面、次の手番、着手列を保存する
5. Javaで着手列を再生し、保存盤面と一致することをテストする

手作業で盤面文字列だけを作らないことを推奨します。到達不能局面や手番の不整合を避けるためです。

### 5.4 開幕局面の公平性

- 終局に近すぎる局面へ偏らせない
- 片側がすでに明確に有利な局面だけにしない
- 同一・対称局面の重複を可能な範囲で避ける
- 開幕局面セットのバージョンを固定する

### 5.5 オープニングブックとの違い

比較用開幕局面は、対局開始位置を分散させる実験データです。

オープニングブックはAIが序盤の手を選ぶ機能であり、MVP対象外です。

### 5.6 開幕局面の割り当て

MVPではペアごとに開幕局面をラウンドロビンで割り当てます。

```text
openingIndex = (pairIndex - 1) mod openingCount
```

`openingIndex`は0から始まる配列添字です。同じ`pairIndex`の2局では同じ`openingId`を使用します。この規則を`openingSelectionRule = ROUND_ROBIN`としてメタデータへ保存します。

---

## 6. 黒白入替のペア対戦

各開幕局面を2局1組で使用します。

```text
第1局：参加者A = BLACK、参加者B = WHITE
第2局：参加者B = BLACK、参加者A = WHITE
```

同じペアでは次を揃えます。

- `openingId`
- 盤面
- 次の手番
- 各参加者の設定
- 時間制限
- 実行環境

黒白交換2局では、同じ参加者に同じ参加者シードを割り当てます。対局ログでは、その対局の色割り当てに応じて`blackAiSeed`、`whiteAiSeed`へ記録します。これにより、Random AIを含む場合も参加者ごとの乱数条件をペア内で揃えられます。

対局数は原則として偶数にします。

---

## 7. 乱数シード

### 7.1 種類

- `baseRandomSeed`：実験全体の基準シード
- `pairSeed`：黒白入替2局のペア単位シード
- `gameSeed`：対局単位のシード
- 参加者シード：ペア内で参加者ごとに固定するAIシード
- `blackAiSeed`：その対局で黒を担当した参加者のAIシード
- `whiteAiSeed`：その対局で白を担当した参加者のAIシード
- `generationSeed`：開幕局面生成時のシード

### 7.2 MVP既定規則

`gameIndex`と`pairIndex`は1から始まります。

```text
pairIndex = ceil(gameIndex / 2)
pairSeed = baseRandomSeed + pairIndex
gameSeed = baseRandomSeed + gameIndex
participant[0]AiSeed = pairSeed * 2
participant[1]AiSeed = pairSeed * 2 + 1
```

参加者0・1は`metadata.json`の`participants`配列順です。黒白交換後も、各参加者には同じ参加者シードを割り当てます。

生成規則は`metadata.json`へ文字列として保存します。

### 7.3 再現性

Random AIは、同じ次の条件で同じ選択を返せる必要があります。

- AIシード
- 局面
- 手番
- 合法手配列の順序
- Python・依存ライブラリのバージョン

合法手配列の順序はJava側で行優先の座標昇順へ正規化してから送信します。

```text
A1, B1, ..., H1, A2, ..., H8
```

---

## 8. 時間・計算資源の条件

### 8.1 公平な比較

時間制限AI同士を比較するときは、原則として同じ`timeLimitMs`を使用します。

深さ固定AI同士を比較するときは、探索深さだけでなく実時間・ノード数も記録します。

### 8.2 保存する時間

- `aiThinkingTimeMs`：Python内部で計測したAI処理時間
- `javaObservedTimeMs`：Javaから見た要求・応答時間
- `totalTimeMs`：最初の手番処理開始から対局結果確定までの時間。Pythonプロセスの起動・初期化・shutdownは含めない
- `perMoveTimeLimitMs`：AIに与える1手の制限時間
- `javaGraceTimeMs`：通信・スケジューリングの猶予
- `javaWaitLimitMs`：Java側の正式な待機上限
- `initializeTimeoutMs`：AI初期化応答の待機上限
- `shutdownTimeoutMs`：終了応答の待機上限

時間制御の全項目を`metadata.json`へ保存します。

### 8.3 実行環境

比較実験は、可能な限り同じPC・同じ負荷条件で連続して実行します。

少なくとも次を保存します。

- OS
- CPU情報（取得可能なら）
- Javaバージョン
- Mavenバージョン
- Pythonバージョン
- 依存ライブラリ
- Gitコミット

他の重い処理が同時に動いていた場合、時間比較の信頼性が下がります。

---

## 9. 対局数

### 9.1 MVP基準

MVP完成条件として、合計100局以上を自動実行できることを求めます。

ただし、100局という数だけでは十分性を保証しません。少なくとも次を満たします。

- 10局面以上の開幕局面を使用する
- 同一局面で黒白を交換する
- 各局面を複数回使用する場合、重複回数をレポートに明記する

### 9.2 解釈上の注意

- 10局面を黒白交換して20局は、20種類の条件です
- 同じ20条件を5回繰り返して100局にした場合、完全に独立した100条件ではありません
- Random AIを含む場合はシード差により結果が変わります
- 決定論的AI同士では、同じ局面・色・設定の再実行は再現性確認には使えますが、サンプル数の水増しには使いません
- `gameCount`は一括実行基盤の処理能力を示す値であり、独立条件数は`uniqueConditionCount`としてレポートへ別に記載します
- MVPの条件キーは`openingId`、`blackParticipantId`、`whiteParticipantId`と、`timeControl`内の5項目すべてを含めます
- 黒または白が`RandomAI`の場合だけ、その側のAIシードを条件キーへ含めます
- MVPのGreedy AIとMinimax AIは決定論的であるため、それらの未使用シードだけが異なる再実行を独立条件として数えません
- `uniqueConditionCount`は条件キーを重複排除した件数です

### 9.3 将来拡張

Post-MVPでは、局面数の増加、信頼区間、Elo、逐次検定などを導入します。

---

## 10. 異常対局の扱い

### 10.1 不正手・タイムアウト・AI異常終了

原因側が明確な場合は反則負けとします。

- `resultType = FORFEIT`
- `winner = 相手色`
- `faultPlayer = 原因側`
- 対応する`endReason`を保存

これらの対局を勝率から除外してはいけません。AIの安定性も性能の一部です。

### 10.2 Java内部エラー・ログ保存失敗

比較対象AIの責任と断定できない場合は中断とします。

- `resultType = ABORTED`
- `winner = NONE`
- 原則として勝率の分母から分離する
- 中断件数と原因を必ずレポートする

### 10.3 再実行

中断対局を再実行する場合：

- 元の対局を削除・上書きしない
- 新しい`gameId`を発行する
- 再実行であることをレポートまたは追加メタデータに記録する

---

## 11. 集計指標

### 11.1 必須指標

- 対局数
- 勝・敗・引き分け数
- 勝率
- 引き分け率
- 平均石数差
- 黒番・白番別勝率
- 開幕局面別結果
- 平均・最大`aiThinkingTimeMs`
- 平均・最大`javaObservedTimeMs`
- 平均探索ノード数
- 不正手率
- タイムアウト率
- プロセス・通信エラー率
- 中断対局数

### 11.2 参加者視点の石数差

対局ログの`discDifference`は常に`blackCount - whiteCount`です。

参加者別集計では色に応じて符号を変えます。

```text
参加者がBLACK：participantDiscDifference = discDifference
参加者がWHITE：participantDiscDifference = -discDifference
```

標準の平均石数差は`resultType = BOARD_RESULT`の対局だけを対象にします。`FORFEIT`は勝敗・異常率へ含めますが、途中盤面の石数差を正常終了局の平均へ混ぜません。

### 11.3 勝率の分母

標準の勝率は、`BOARD_RESULT`と`FORFEIT`を含めて計算します。

```text
winRate = wins / (wins + losses + draws)
```

`ABORTED`は分母から分離し、中断率として報告します。

引き分けを0.5勝として扱うスコアを併記しても構いません。

```text
scoreRate = (wins + 0.5 * draws) / completedGames
```

### 11.4 レポートの必須件数

`summary.json`とMarkdownレポートには、少なくとも次を出力します。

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

```text
executedGameCount = completedGameCount + abortedGameCount
duplicateConditionCount = executedGameCount - uniqueConditionCount
```

`gameCount`は実験設定上の予定局数、`executedGameCount`は実際に対局結果行が作成された局数です。`completedGameCount`は`BOARD_RESULT`と`FORFEIT`の合計、`abortedGameCount`は`ABORTED`の件数です。

### 11.5 ペア単位の確認

同一`openingId`の黒白交換2局を1ペアとして、次も確認します。

- 2勝
- 1勝1分
- 1勝1敗
- 2分
- 1分1敗
- 2敗

分類は集計対象の参加者視点で行います。色の影響を受けずに参加者差を確認する補助指標として使用します。

---

## 12. 実験手順

1. 比較したい変更点を1つに絞る
2. 参加者IDと設定を確定する
3. 開幕局面セットを固定する
4. 対局数と黒白交換を設定する
5. `baseRandomSeed`を決める
6. Gitコミットと環境を記録する
7. PythonからJava一括対戦ランナーを起動する
8. Javaが正式ログを保存する
9. Pythonがスキーマ検証を行う
10. 必須指標を集計する
11. 異常対局を確認する
12. Markdownレポートを生成する
13. 結論と限界を記載する

---

## 13. 禁止する比較

- JavaではなくPython分析コードだけで正式対局を進める
- 黒番・白番の回数が大きく異なる
- 開幕局面が異なるのに単純な勝率だけで比較する
- 制限時間が違うAIを、時間条件を伏せて比較する
- 不正手・タイムアウト対局を削除して勝率を良く見せる
- AI名だけを保存し、設定値を保存しない
- 同じ`participantId`の設定を途中で変更する
- 同じ初期盤面の決定論的な同一棋譜を大量に複製し、独立試行として扱う
- Gitコミットや実行環境を残さずに結果だけ保存する
- 結果を見た後で都合の良い局面だけ選び直し、同じ実験として報告する

---

## 14. MVPの受入条件

- [ ] 実験ごとに一意な`experimentId`を付与できる
- [ ] 2参加者を色に依存しない`participantId`で定義できる
- [ ] 10局面以上の検証済み開幕局面セットを用意できる
- [ ] 同一局面で黒白を交換したペア対戦を実行できる
- [ ] Javaが全対局を正式進行できる
- [ ] 合計100局以上を自動実行できる
- [ ] 基準・対局・AIごとのシードを保存できる
- [ ] 勝率、石数差、時間、ノード数、異常率を集計できる
- [ ] `FORFEIT`を勝率から隠さず集計できる
- [ ] `ABORTED`を完了対局と分けて報告できる
- [ ] 正式な実験設定JSONをPythonとJavaの両方で検証できる
- [ ] 開幕局面を`ROUND_ROBIN`規則で再現できる
- [ ] 同じ設定と環境から再実行できる
- [ ] `gameCount`と`uniqueConditionCount`を定義済みの条件キーで区別できる
- [ ] `summary.json`へ完了・中断・重複条件の件数を出力できる
- [ ] 結論だけでなく実験上の限界をレポートへ記載できる
