# Java-Python Shared Rule Test Specification

本ドキュメントは、Java正式ルールエンジンとPython学習環境が同じ結果を返すことを確認する共通テストを定義します。


<!-- TOC START -->
## 目次

- [1. 目的](#1-目的)
- [2. 保存場所](#2-保存場所)
- [3. 共通表現](#3-共通表現)
  - [盤面](#盤面)
  - [座標順](#座標順)
- [4. ケース形式](#4-ケース形式)
- [5. caseType](#5-casetype)
  - [LEGALMOVES](#legalmoves)
  - [APPLYMOVE](#applymove)
  - [PASS](#pass)
  - [GAMEOVER](#gameover)
  - [OPENINGREPLAY](#openingreplay)
- [6. 必須ケース](#6-必須ケース)
- [7. 実行条件](#7-実行条件)
  - [Java](#java)
  - [Python](#python)
- [8. 受入条件](#8-受入条件)
<!-- TOC END -->

## 1. 目的

JavaとPythonは別々に盤面処理を実装します。そのため、片方だけの単体テストが通っても、学習環境と正式評価環境が一致する保証はありません。

同じJSONテストケースをJavaとPythonの両方が読み込み、期待値と比較します。

## 2. 保存場所

```text
shared-tests/rule-cases.schema.json
shared-tests/rule-cases.json
```

`rule-cases.schema.json` は形式を機械検証するJSON Schema、`rule-cases.json` はJava/Pythonが共通で実行する正式ケースです。

## 3. 共通表現

### 盤面

- 8要素の文字列配列
- `B`：黒
- `W`：白
- `.`：空き
- 先頭要素が1行目
- 文字列先頭がA列

### 座標順

```text
A1, B1, ..., H1, A2, ..., H8
```

合法手と反転位置は、この順序へ並べて比較します。

## 4. ケース形式

```json
{
  "schemaVersion": "1.0",
  "cases": [
    {
      "caseId": "initial-black-legal-moves",
      "caseType": "LEGAL_MOVES",
      "boardBefore": [
        "........",
        "........",
        "........",
        "...WB...",
        "...BW...",
        "........",
        "........",
        "........"
      ],
      "player": "BLACK",
      "move": null,
      "expectedLegalMoves": ["D3", "C4", "F5", "E6"],
      "expectedFlippedPositions": null,
      "expectedBoardAfter": null,
      "expectedNextPlayer": null,
      "expectedPass": false,
      "expectedGameOver": false,
      "expectedBlackCount": 2,
      "expectedWhiteCount": 2
    }
  ]
}
```

## 5. caseType

### LEGAL_MOVES

- 合法手一覧を確認する
- `move`は`null`
- `expectedLegalMoves`は必須

### APPLY_MOVE

- 指定手の合法性
- 反転位置
- 着手後盤面
- 次手番
- 石数
- `expectedMoveLegal`で合法・不正を明示する
- `expectedMoveLegal`が`true`の場合は、`expectedFlippedPositions`、`expectedBoardAfter`、`expectedNextPlayer`を必須とする

### PASS

- 指定色の合法手が空であること
- PASS後の次手番
- 盤面が変化しないこと

### GAME_OVER

- 盤面充足または連続PASSによる終了
- 最終石数と勝者判定に必要な値

### OPENING_REPLAY

- `moveSequence`を標準初期盤面から再生
- 最終盤面、次手番、MOVE数を確認

## 6. 必須ケース

最低限、次を含めます。

- 初期盤面の黒合法手
- 初期盤面の白合法手
- 上方向の反転
- 下方向の反転
- 左方向の反転
- 右方向の反転
- 左上、右上、左下、右下の反転
- 1手で複数方向を反転
- 角への着手
- 辺への着手
- 合法手が1件だけ
- 合法手なしによるPASS
- PASS後に相手が着手可能
- 2回連続PASSによる終了
- 盤面充足による終了
- 引き分け
- 不正手
- 開幕局面の手順再生

## 7. 実行条件

- `schemaVersion`は`1.0`とする
- `caseId`はファイル内で一意にする
- 座標配列は座標順に並べ、重複を許可しない
- 実行前に`rule-cases.schema.json`で形式を検証する

### Java

```text
shared-tests/rule-cases.json
  ↓
JUnit Parameterized Test
  ↓
RuleEngine / GameEngine
```

### Python

```text
shared-tests/rule-cases.json
  ↓
pytest parametrization
  ↓
othello_ai.common.board / training environment
```

## 8. 受入条件

- JavaとPythonが同じテストファイルを読む
- 合法手順序を含めて一致する
- 反転位置を含めて一致する
- PASSと終了判定が一致する
- 開幕局面を再生した盤面と手番が一致する
- 共通テストが通るまでQ-learningの一括学習へ進まない
