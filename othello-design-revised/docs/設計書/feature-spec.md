# Linear Q-learning Feature Specification

本ドキュメントは、MVPの線形近似Q-learningで使用する特徴量を厳密に定義します。


<!-- TOC START -->
## 目次

- [1. バージョン](#1-バージョン)
- [2. 共通定義](#2-共通定義)
  - [rootPlayer](#rootplayer)
  - [opponent](#opponent)
  - [boardAfter](#boardafter)
  - [値の条件](#値の条件)
- [3. Q関数](#3-q関数)
- [4. 特徴量定義](#4-特徴量定義)
  - [4.1 bias](#41-bias)
  - [4.2 discDifferenceAfterMove](#42-discdifferenceaftermove)
  - [4.3 mobilityDifferenceAfterMove](#43-mobilitydifferenceaftermove)
  - [4.4 cornerDifferenceAfterMove](#44-cornerdifferenceaftermove)
  - [4.5 dangerSquareDifferenceAfterMove](#45-dangersquaredifferenceaftermove)
    - [A1が空の場合](#a1が空の場合)
    - [H1が空の場合](#h1が空の場合)
    - [A8が空の場合](#a8が空の場合)
    - [H8が空の場合](#h8が空の場合)
  - [4.6 flippedDiscRatio](#46-flippeddiscratio)
  - [4.7 positionalWeight](#47-positionalweight)
  - [4.8 earlyMobilityInteraction](#48-earlymobilityinteraction)
  - [4.9 lateDiscInteraction](#49-latediscinteraction)
- [5. 特徴量計算順序](#5-特徴量計算順序)
- [6. 学習・推論の共通化](#6-学習推論の共通化)
- [7. テスト要件](#7-テスト要件)
<!-- TOC END -->

## 1. バージョン

```text
featureVersion = q-feature-v2
```

計算式、正規化、固定位置評価表、危険マス定義のいずれかを変更した場合は、`featureVersion`を更新します。

## 2. 共通定義

### rootPlayer

`rootPlayer`は、その対局または学習エピソードでQ-learning AIが担当する色です。

- 黒番なら`BLACK`
- 白番なら`WHITE`

すべての特徴量は`rootPlayer`視点で計算します。黒視点へ固定してはいけません。

### opponent

`rootPlayer`と反対の色です。

### boardAfter

候補行動`a`を現在盤面`s`へ適用した直後の盤面です。

すべての行動特徴量は原則として`boardAfter`から計算します。

### 値の条件

- すべて有限の実数でなければならない
- NaN、Infinityを禁止する
- 原則として`-1.0～1.0`へ収める
- 範囲外の場合は暗黙に切り詰めず、実装エラーとして扱う

## 3. Q関数

```text
Q(s, a) = Σ weight[name] × feature[name](s, a)
```

MVPの必須特徴量は次の9個です。

1. `bias`
2. `discDifferenceAfterMove`
3. `mobilityDifferenceAfterMove`
4. `cornerDifferenceAfterMove`
5. `dangerSquareDifferenceAfterMove`
6. `flippedDiscRatio`
7. `positionalWeight`
8. `earlyMobilityInteraction`
9. `lateDiscInteraction`

## 4. 特徴量定義

### 4.1 bias

```text
bias = 1.0
```

常に同じ値です。

### 4.2 discDifferenceAfterMove

```text
myDiscs  = boardAfter上のrootPlayerの石数
oppDiscs = boardAfter上のopponentの石数

discDifferenceAfterMove = (myDiscs - oppDiscs) / 64.0
```

値域は`-1.0～1.0`です。

### 4.3 mobilityDifferenceAfterMove

`boardAfter`上で、手番に関係なく両色の合法手数を別々に計算します。

```text
myMoves  = legalMoves(boardAfter, rootPlayer)の件数
oppMoves = legalMoves(boardAfter, opponent)の件数
```

```text
myMoves + oppMoves = 0 の場合
mobilityDifferenceAfterMove = 0.0
```

それ以外の場合は次です。

```text
mobilityDifferenceAfterMove
= (myMoves - oppMoves) / (myMoves + oppMoves)
```

値域は`-1.0～1.0`です。

### 4.4 cornerDifferenceAfterMove

角は次の4マスです。

```text
A1, H1, A8, H8
```

```text
myCorners  = rootPlayerが所有する角数
oppCorners = opponentが所有する角数

cornerDifferenceAfterMove = (myCorners - oppCorners) / 4.0
```

### 4.5 dangerSquareDifferenceAfterMove

空いている角に隣接するX打ち・C打ちを危険マスとします。

#### A1が空の場合

```text
B1, A2, B2
```

#### H1が空の場合

```text
G1, H2, G2
```

#### A8が空の場合

```text
A7, B8, B7
```

#### H8が空の場合

```text
H7, G8, G7
```

既に所有者が決まった角に隣接するマスは危険マスとして数えません。

```text
myDanger  = rootPlayerが所有する有効危険マス数
oppDanger = opponentが所有する有効危険マス数

dangerSquareDifferenceAfterMove = (myDanger - oppDanger) / 12.0
```

自分が危険マスを持つほど正の値になります。学習により、この特徴量には負の重みが付くことを想定しますが、符号を固定しません。

### 4.6 flippedDiscRatio

```text
flippedDiscRatio = その着手で裏返した石数 / 64.0
```

0より大きく1以下です。

### 4.7 positionalWeight

着手位置`a`の固定位置評価を次の表から取得します。

```text
      A    B    C   D   E    F    G    H
1   100  -25   10   5   5   10  -25  100
2   -25  -45    1   1   1    1  -45  -25
3    10    1    5   2   2    5    1   10
4     5    1    2   1   1    2    1    5
5     5    1    2   1   1    2    1    5
6    10    1    5   2   2    5    1   10
7   -25  -45    1   1   1    1  -45  -25
8   100  -25   10   5   5   10  -25  100
```

```text
positionalWeight = table[a] / 100.0
```

値域は`-0.45～1.0`です。

### 4.8 earlyMobilityInteraction

```text
emptyRatio = boardAfterの空きマス数 / 64.0

earlyMobilityInteraction
= emptyRatio × mobilityDifferenceAfterMove
```

序盤ほど合法手数差の影響を強く表現します。

### 4.9 lateDiscInteraction

```text
lateRatio = 1.0 - emptyRatio

lateDiscInteraction
= lateRatio × discDifferenceAfterMove
```

終盤ほど石数差の影響を強く表現します。

## 5. 特徴量計算順序

```text
1. 候補手が合法手であることを確認
2. 盤面をコピー
3. 候補手を適用してboardAfterを作成
4. 反転数を取得
5. 両プレイヤーの石数と合法手数を取得
6. 角、危険マス、固定位置評価を計算
7. 空きマス割合を計算
8. 9個の特徴量をlowerCamelCaseの名前で返す
9. 全値が有限か、定義範囲内か検証
```

## 6. 学習・推論の共通化

次の実装を学習時と推論時で共用します。

```text
python/othello_ai/qlearning/features.py
```

学習専用コピーや推論専用コピーを作ってはいけません。

## 7. テスト要件

各特徴量について最低限、次を確認します。

- 初期盤面の4合法手
- 黒視点と白視点で符号が反転する項目
- 角取得
- 空き角の危険マス
- 所有済み角周辺が危険マスから除外されること
- 複数方向反転
- 序盤と終盤の交互作用
- 保存モデルの特徴量名と完全一致すること
- NaN、Infinityが発生しないこと
