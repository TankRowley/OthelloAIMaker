# Java Othello Engine

`docs/Java.md` が定義する Java 側の責務を実装した、Java 21 / Maven モジュールです。
Python の学習・推論アルゴリズムはこのモジュールに含めません。

## 実行

```powershell
mvn test
mvn exec:java
```

`mvn exec:java` を実行すると、次の対戦形式を選べます。

- 人間 vs 人間
- 人間 vs Python AI
- Python AI vs Python AI

AI戦では Python 実行ファイルと `ai_runner.py` のパスを入力します。Python プロセスは
1対局・1AIごとに起動され、`initialize`、`select_move`、`game_over`、`shutdown` の順で通信します。

## コードを読む順序

1. `domain/Position.java` と `domain/Board.java` — 座標と不変盤面
2. `engine/RuleEngine.java` — 盤面を変更しない合法手計算
3. `engine/GameEngine.java` — MOVE、PASS、終局、勝敗の正式状態
4. `player/Player.java` と `evaluation/GameRunner.java` — プレイヤー実装とルールの分離
5. `bridge/PythonAiClient.java` — UTF-8 JSON Lines、タイムアウト、プロセス管理
6. `evaluation/EvaluationRunner.java` — 黒白交換、モデルハッシュ、評価状態
7. `logging/EvaluationLogWriter.java` — CSV / JSON / JSONL の正式成果物

盤面は値オブジェクトとして扱い、着手後は新しい `Board` を返します。ルール計算は
`RuleEngine`、正式な状態変更は `GameEngine` に限定しているため、Python AI の応答が
Javaの検証を通らず盤面へ反映されることはありません。
