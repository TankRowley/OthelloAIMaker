# Othello Post-MVP Roadmap: Double DQN

本ドキュメントは、線形近似Q-learningのMVP完成後に、Double DQNへ移行する開発順序を定義します。


<!-- TOC START -->
## 目次

- [1. 基本方針](#1-基本方針)
- [2. 維持する設計](#2-維持する設計)
- [3. Double DQNへ進む条件](#3-double-dqnへ進む条件)
- [4. Phase 1：線形Q-learningの健全性確認](#4-phase-1線形q-learningの健全性確認)
  - [目的](#目的)
  - [実施項目](#実施項目)
  - [打切り基準](#打切り基準)
- [5. Phase 2：Double DQN最小実装](#5-phase-2double-dqn最小実装)
  - [5.1 採用要素](#51-採用要素)
  - [5.2 学習対象](#52-学習対象)
- [6. 状態表現](#6-状態表現)
  - [6.1 相対視点](#61-相対視点)
  - [6.2 値](#62-値)
  - [6.3 バージョン](#63-バージョン)
- [7. ネットワーク出力](#7-ネットワーク出力)
  - [合法手マスク](#合法手マスク)
- [8. Double DQN更新](#8-double-dqn更新)
- [9. Replay Buffer](#9-replay-buffer)
  - [遷移](#遷移)
  - [MVPとの整合](#mvpとの整合)
  - [保存方針](#保存方針)
- [10. ネットワーク構成](#10-ネットワーク構成)
- [11. DQNモデル形式](#11-dqnモデル形式)
  - [model.json](#modeljson)
- [12. DQN学習設定](#12-dqn学習設定)
- [13. Phase 3：DQN安定化](#13-phase-3dqn安定化)
  - [優先順](#優先順)
  - [監視項目](#監視項目)
- [14. 盤面対称性によるデータ拡張](#14-盤面対称性によるデータ拡張)
- [15. Phase 4：安全な自己対戦](#15-phase-4安全な自己対戦)
  - [問題](#問題)
  - [推奨対戦相手プール](#推奨対戦相手プール)
  - [禁止](#禁止)
- [16. モデルリーグ](#16-モデルリーグ)
- [17. Phase 5：発展機能](#17-phase-5発展機能)
- [18. 報酬設計](#18-報酬設計)
- [19. 評価](#19-評価)
  - [同一条件](#同一条件)
- [20. モデル昇格条件](#20-モデル昇格条件)
- [21. データベース移行](#21-データベース移行)
  - [SQLite](#sqlite)
  - [PostgreSQL](#postgresql)
- [22. 複数PC学習](#22-複数pc学習)
- [23. 優先順位](#23-優先順位)
  - [優先度A](#優先度a)
  - [優先度B](#優先度b)
  - [優先度C](#優先度c)
- [24. 受入条件](#24-受入条件)
  - [Double DQN最小版](#double-dqn最小版)
<!-- TOC END -->

## 1. 基本方針

MVP後は、線形Q-learningを長期間強化し続けるのではなく、学習・保存・評価基盤の健全性を確認した上でDouble DQNへ進みます。

```text
Linear Approximate Q-learning
  ↓
基盤と実験の健全性確認
  ↓
Double DQN
  ↓
学習安定化
  ↓
過去モデルを使った安全な自己対戦
  ↓
Dueling DQN / n-step / MCTS等
```

通常DQNだけを独立した長期フェーズとして運用しません。ニューラルネットワーク版の最初の標準実装をDouble DQNとします。

## 2. 維持する設計

- 正式評価はJavaが管理する
- Python学習環境はJavaと共通テストで照合する
- 学習と評価を分離する
- 評価中はモデルを固定する
- `trainingRunId`、`modelId`、`experimentId`を分離する
- validationとtestを分離する
- 異常対局を隠さない
- Random AIとGreedy AIを比較基準として残す
- 開幕局面を黒白交換する
- 同一決定論的対局を重複標本として扱わない

## 3. Double DQNへ進む条件

次を満たすまでDQN実装へ進みません。

- JavaとPythonの共通ルールテストがすべて通る
- PASSを含む線形Q-learning遷移が仕様どおり動く
- TD誤差と重み更新の単体テストが通る
- モデル保存前後で同じQ値を返す
- 評価中にモデルハッシュが変化しない
- JavaでRandom、Greedy、線形Qを自動評価できる
- validationとtestを分離できる
- NaN、Infinity、異常終了を検出できる
- 学習前後の行動または成績に変化を確認できる

Random AIにも全く改善しない場合は、DQNへ進む前にルール、遷移、報酬、実装を再確認します。

## 4. Phase 1：線形Q-learningの健全性確認

### 目的

線形モデルを最強化するのではなく、基盤が信頼できることを確認します。

### 実施項目

- Random AIとのvalidation評価
- Greedy AIとのvalidation評価
- 学習前後のQ値比較
- 重み推移
- TD誤差推移
- 黒白別成績
- 未使用test局面での最終評価
- 特徴量アブレーションを1～2件

### 打切り基準

次を満たしたらDouble DQNへ進みます。

- 学習ループが安定している
- モデル保存・復元が正しい
- Random AIに対して改善傾向がある
- 線形モデルの性能または表現力に限界が見える

Greedy AIへの勝利は必須条件ではありません。

## 5. Phase 2：Double DQN最小実装

### 5.1 採用要素

- PyTorch
- Online Network
- Target Network
- Double DQNターゲット
- Experience Replay
- ε-greedy
- 合法手マスク
- Huber Loss
- 勾配クリッピング
- モデルチェックポイント
- 学習異常検出

### 5.2 学習対象

最初は片側のDQNだけを学習させます。

```text
学習者：Double DQN
相手：Random / Greedy / 固定線形Q
```

最新DQN同士だけの自己対戦は行いません。

## 6. 状態表現

### 6.1 相対視点

盤面は常に現在の学習者視点へ変換します。

- チャンネル1：自分の石
- チャンネル2：相手の石
- チャンネル3：合法手

```text
入力形状 = 3 × 8 × 8
```

### 6.2 値

```text
石または合法手がある：1.0
それ以外：0.0
```

### 6.3 バージョン

```text
stateEncodingVersion = relative-board-3ch-v1
```

入力チャンネル、視点、値表現を変更した場合は版を更新します。

## 7. ネットワーク出力

出力は64マス分のQ値です。

```text
Q(A1), Q(B1), ..., Q(H8)
```

### 合法手マスク

合法手以外を選択対象から除外します。

合法手マスクは次の両方へ適用します。

1. 現在状態の行動選択
2. 次状態のTDターゲット計算

PASSは独立した65番目の行動にはしません。合法手がない場合は環境がPASSを処理し、学習者が次に行動可能になるまで進めます。

## 8. Double DQN更新

次状態で行動を選ぶネットワークと、その行動を評価するネットワークを分けます。

```text
a* = argmax_a Q_online(s', a)

y = r + γ × Q_target(s', a*)
```

終局時：

```text
y = r
```

`argmax`とTarget Network評価の両方で合法手だけを使用します。

## 9. Replay Buffer

### 遷移

```text
state
legalActionMask
action
reward
nextState
nextLegalActionMask
done
```

### MVPとの整合

最初のDQNでは、線形Q-learningと同じく、学習者の意思決定から次の学習者意思決定までを1遷移とします。

- 学習者が合法手を選ぶ
- 相手処理を必要回数進める
- 次の学習者状態または終局を保存する

### 保存方針

MVP後の最初の版ではReplay Bufferを永続化必須にしません。

学習再開で完全な連続性が必要になった段階で、Replay Buffer保存形式を追加します。

## 10. ネットワーク構成

最初は小規模なCNNとします。

例：

```text
Input: 3×8×8
Conv 3×3
ReLU
Conv 3×3
ReLU
Flatten
Fully Connected
Output: 64
```

次を避けます。

- 最初から大規模ネットワーク
- 不要なAttention
- 事前検証なしの複雑な残差構造

ネットワーク構造は`networkArchitectureVersion`で管理します。

## 11. DQNモデル形式

```text
data/models/{modelId}/
├─ model.json
├─ weights.pt
└─ model-card.md
```

### model.json

```json
{
  "modelId": "ddqn-v1-step1000000",
  "modelType": "DOUBLE_DQN",
  "algorithmVersion": "double-dqn-v1",
  "stateEncodingVersion": "relative-board-3ch-v1",
  "networkArchitectureVersion": "othello-cnn-v1",
  "rewardVersion": "terminal-wdl-v1",
  "trainingRunId": "ddqn-train-001",
  "parentModelId": null,
  "trainingStepsThisRun": 1000000,
  "totalTrainingSteps": 1000000,
  "weightFile": "weights.pt",
  "weightHash": "sha256:...",
  "createdAt": "2026-07-01T12:00:00+09:00"
}
```

線形モデルの重みJSONとDQN重みファイルを同じ形式へ統合しません。

## 12. DQN学習設定

最低限、次を管理します。

- 学習ステップ数
- Replay Buffer容量
- 学習開始までの最低経験数
- バッチサイズ
- 学習率
- 割引率
- εスケジュール
- Target Network更新方式
- Target更新間隔またはPolyak係数
- 勾配クリップ値
- 対戦相手配分
- checkpoint間隔
- 状態表現版
- ネットワーク版
- 報酬版
- 乱数シード

## 13. Phase 3：DQN安定化

一度に複数要素を変更しません。

### 優先順

1. 学習率
2. Replay Buffer容量
3. バッチサイズ
4. Target更新間隔
5. εスケジュール
6. 勾配クリップ
7. ネットワーク幅
8. 報酬設計

### 監視項目

- Loss
- TD誤差
- 平均Q値、最大Q値
- 勾配ノルム
- Replay Buffer充足率
- ε
- 対戦相手別成績
- 黒白別成績
- NaN、Infinity
- 推論時間

## 14. 盤面対称性によるデータ拡張

オセロ盤面には回転・反転対称性があります。

候補：

- 90度、180度、270度回転
- 上下反転
- 左右反転
- 対角線反転

状態、合法手マスク、行動、次状態を同じ変換で変換します。

最初のDouble DQNが正しく学習することを確認してから導入します。

## 15. Phase 4：安全な自己対戦

### 問題

最新モデル同士だけで学習すると、相手方策も同時に変化し、学習が不安定になります。

### 推奨対戦相手プール

```text
Random AI
Greedy AI
固定線形Qモデル
過去DQNチェックポイント
```

各相手の選択確率を設定へ保存します。

### 禁止

- 最新モデルだけを常に相手にする
- 相手モデルIDを保存しない
- 過去モデルを上書きする
- 自己対戦導入と報酬変更を同時に行う

## 16. モデルリーグ

自己対戦安定後に導入します。

- 過去モデルプール
- チェックポイント総当たり
- EloまたはGlicko
- 特定相手への過適合監視
- 破滅的忘却監視

Eloはモデル選択の補助であり、正式な開幕交換評価を置き換えません。

## 17. Phase 5：発展機能

優先候補：

- Dueling DQN
- n-step Double DQN
- Prioritized Experience Replay
- Distributional DQN
- MCTSとの組合せ
- Policy / Value Network
- AlphaZero型自己対戦

一度に導入せず、既存Double DQNを対照群として比較します。

## 18. 報酬設計

最初のDouble DQNはMVPと同じ報酬を使います。

```text
勝利：+1
引き分け：0
敗北：-1
途中：0
```

これにより、線形Q-learningとDQNのモデル表現力を比較できます。

報酬整形は別実験で行います。

候補：

- 最終石数差
- 角取得の小報酬
- 相手合法手削減
- 終盤石数差

DQN導入と報酬変更を同じ実験で同時に行いません。

## 19. 評価

Double DQNもJavaで正式評価します。

比較対象：

- Random AI
- Greedy AI
- 最終線形Qモデル
- 過去DQN
- 現行標準DQN

### 同一条件

- 同じtest開幕局面
- 黒白交換
- `epsilon = 0.0`
- モデル固定
- 同じ時間制御
- 同じ異常判定

## 20. モデル昇格条件

新モデルを標準モデルへ昇格する前に次を確認します。

- 現行標準モデルと同一条件で評価
- RandomとGreedyへの性能確認
- 線形Qへの性能確認
- 黒白両方で確認
- 不正手・タイムアウト増加なし
- 推論時間が制限内
- モデルカード保存
- validationで選択し、testで最終確認

## 21. データベース移行

### SQLite

- 実験横断検索が頻繁
- CSV結合が継続的な負担
- 数十万～数百万行を頻繁に検索

### PostgreSQL

- 複数PC・複数プロセスから同時書込
- Webサービスから常時参照
- 権限、バックアップ、可用性が必要

学習中はローカルにバッファし、一定単位でまとめて保存する方式を優先します。

## 22. 複数PC学習

- ワーカーごとに一意な`workerId`
- `trainingRunId`と`modelId`をワーカー間で共有しない
- 経験生成ワーカーと学習プロセスの責任を分離
- 同一モデルファイルへの同時書込を禁止
- モデル更新担当を1プロセスに限定するか、同期方式を設計する

MVP直後には実装せず、単一PC版が安定した後に検討します。

## 23. 優先順位

### 優先度A

- 線形Q基盤の健全性確認
- Double DQN最小実装
- 合法手マスク
- Replay Buffer
- Target Network
- 固定AIとの学習
- Java正式評価

### 優先度B

- DQN安定化
- 盤面対称性
- 過去モデルプール
- 安全な自己対戦
- Elo/Glicko

### 優先度C

- Dueling DQN
- n-step
- Prioritized Replay
- MCTS
- 分散学習
- Web UI
- PostgreSQL

## 24. 受入条件

### Double DQN最小版

- [ ] 3×8×8の相対盤面を生成できる
- [ ] 64マスのQ値を出力できる
- [ ] 行動選択に合法手マスクを使う
- [ ] TDターゲットにも合法手マスクを使う
- [ ] Online NetworkとTarget Networkを分離できる
- [ ] Replay Bufferからバッチ学習できる
- [ ] モデルを保存・読込できる
- [ ] Javaで正式評価できる
- [ ] 線形Qモデルと同じtest条件で比較できる
- [ ] 最新モデル同士だけの自己対戦に依存しない
