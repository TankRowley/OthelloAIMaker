# Javaが担当すること

この文書は`docs/`の仕様から、Java側が実装・保証すべき内容を実装者向けにまとめたものです。

## 1. Javaの役割

Javaは、通常対戦と正式評価における唯一の正しい対局管理者です。Python AIの返答を信用して盤面へ直接反映せず、盤面、手番、合法手、反転、PASS、終局、勝敗、異常時の結果をJavaで確定します。

Javaが担当するものは次のとおりです。

- 8×8盤面とオセロルール
- 人間対戦を含むCUI
- Python AIプロセスの起動、通信、終了
- AIが返した手の再検証
- タイムアウトの正式判定
- 単局および複数局の正式評価
- 正式評価ログと実験状態の保存
- Java単体テストとJava・Python共通ルールテスト

Javaが担当しないものは次のとおりです。

- 特徴量とQ値の計算
- ε-greedy、TD誤差、重み更新
- 学習用対局の大量実行
- モデルの作成、保存、追加学習
- 評価結果の統計分析とレポート生成

`PLAY`と`EVALUATION`ではモデルを更新しません。学習はPython内で完結させます。

## 2. 推奨パッケージと主要クラス

```text
com.example.othello
├─ app
├─ bridge
├─ cui
├─ domain
├─ engine
├─ evaluation
├─ logging
└─ player
```

### domain

- `Board`
  - 8×8の石を保持する
  - 石の取得、コピー、石数・空き数の取得を行う
  - 検証済みの着手だけを適用する
  - 合法手判定、通信、表示、ログ保存は行わない
- `Position`
  - 内部では列・行を`0..7`で保持する
  - 外部の`D3`形式と相互変換する
- `Move`
  - `playerColor`、`position`、`flippedPositions`を持つ
- `Disc`
  - `BLACK`、`WHITE`、`EMPTY`
- `PlayerColor`
  - `BLACK`、`WHITE`
- `TurnContext`
  - `gameId`、`eventIndex`、盤面コピー、現在手番、合法手一覧、制限時間を持つ

### engine

- `RuleEngine`
  - 8方向を調べ、合法手一覧と反転位置を返す
  - PASS可能か、終局候補かを判定する
  - 盤面を直接変更しない
- `GameEngine`
  - 正式盤面、現在手番、連続PASS数、`eventIndex`、`moveNumber`を管理する
  - MOVEとPASSを適用する
  - 盤面充足または2回連続PASSで終了する
  - 石数、勝者、終了理由を確定し、`GameResult`を生成する
- `GameResult`
  - `winner`、`resultType`、`faultPlayer`、黒白石数、石数差、`endReason`、MOVE数、イベント数を持つ

`eventIndex`はMOVEとPASSの両方で増やし、`moveNumber`はMOVEだけで増やします。

### player

```java
public interface Player {
    MoveSelection selectMove(TurnContext context);
    String getParticipantId();
    String getDisplayName();
}
```

プレイヤーに色を固定しません。黒白は対局ごとの参加枠へ割り当てます。

- `MoveSelection`
  - 状態は`SUCCESS`、`TIMEOUT`、`PROCESS_ERROR`、`PROTOCOL_ERROR`、`AI_INTERNAL_ERROR`
  - `SUCCESS`時だけ着手位置を持つ
- `HumanPlayer`
  - CUI入力を座標へ変換し、入力形式を検証する
  - 最終的な合法性は`GameEngine`が判定する
- `PythonAiPlayer`
  - `PythonAiClient`へ着手を要求し、応答を`MoveSelection`へ変換する
  - AI設定と参加者IDを持ち、色は`TurnContext`から得る

### bridge

- `PythonAiClient`
  - `ProcessBuilder`でPython AIを起動する
  - initialize、select_move、game_over、shutdownを送受信する
  - 標準出力をJSON Linesとして読み、標準エラーを別スレッドで読み取る
  - 要求送信から応答完了までの`javaObservedTimeMs`を計測する
  - タイムアウト、異常終了、正常終了、強制終了を処理する
- 通信DTO
  - `AiInitializeRequest` / `AiInitializedResponse`
  - `AiMoveRequest` / `AiMoveResponse`
  - `AiGameOverRequest` / `AiGameOverAckResponse`
  - `AiShutdownRequest` / `AiShutdownAckResponse`
  - `AiErrorResponse`

MVPでは1対局・1AIにつき1プロセスです。複数局でプロセスを再利用しません。

### evaluation / logging

- `EvaluationConfig`
  - 実験ID、参加者2件、対局数、開幕局面セット、黒白交換、時間制御、評価シード、プロトコル版を持つ
- `EvaluationRunner`
  - 設定を検証する
  - `status.json`を`IN_PROGRESS`で作る
  - 開幕局面、色、対局シードを決める
  - Pythonプロセスを起動して対局を進める
  - 各局の正式ログと完了件数を保存する
  - 全必須成果物の保存成功後だけ`COMPLETED`にする
  - 実行または保存の失敗時は`FAILED`にする
- `EvaluationLogWriter`
  - `metadata.json`
  - `status.json`
  - `game-results.csv`
  - `game-events.jsonl`
  - `error-logs.jsonl`

ログ書込失敗を正常完了として扱ってはいけません。

## 3. ルール実装の必須条件

- 標準初期配置と検証済み開幕局面を設定できる
- 黒白の手番を管理できる
- 8方向すべての合法手と反転位置を計算できる
- 合法手と反転位置を座標順`A1, B1, ..., H1, A2, ..., H8`で返せる
- MOVE後に対象石をすべて反転できる
- 合法手がない場合だけPASSできる
- PASSでは盤面を変更せず、相手へ手番を移す
- 盤面充足または2回連続PASSで終局する
- 標準初期盤面から開幕着手列を再生できる
- 不正手を盤面へ適用しない

盤面の外部表現は8本の8文字文字列で、`B`が黒、`W`が白、`.`が空きです。先頭要素が1行目、各文字列の先頭がA列です。

## 4. Java・Python通信

通信は標準入出力上のUTF-8 JSON Linesです。1行につき1 JSONオブジェクトを送り、送信後は必ずflushします。`protocolVersion`はMVPで`1.1`、`requestId`は各Pythonプロセス内で一意にします。

```text
process start
  → initialize / initialized
  → select_move / move_result（合法手がある手番ごと）
  → game_over / game_over_ack
  → shutdown / shutdown_ack
  → process exit
```

合法手がない手番では`select_move`を送らず、Java側でPASSを処理します。

### initializeでJavaが渡すもの

- 共通: `gameId`、`participantId`、AI名、対局ごとの色、`PLAY`または`EVALUATION`
- Random AI: 制限時間、`randomSeed`
- Greedy AI: 制限時間、`tieBreakRule = COORDINATE_ORDER`
- Linear Q-learning AI: 上記に加えて`modelId`、`modelFile`、`algorithmVersion`、`featureVersion`、`epsilon`、`randomSeed`

通常の`EVALUATION`では`epsilon = 0.0`です。

### select_moveでJavaが渡すもの

- `gameId`、`eventIndex`、現在手番
- 正式盤面
- Javaが計算した1件以上の合法手を座標順で列挙したもの
- `timeLimitMs`

### move_resultでJavaが必ず検証するもの

- `protocolVersion`と対応する`requestId`
- 必須項目、型、AI種別ごとの`null`規則
- 返却手が送信済み`legalMoves`に含まれること
- `epsilon`が初期化設定と一致すること
- `modelId`、`algorithmVersion`、`featureVersion`が初期化設定と一致すること
- `qValue`と`epsilon`が有限値であること
- `epsilon`が`0.0..1.0`であること
- `aiThinkingTimeMs`が0以上の整数であること

Pythonが内部で時間超過を返しても、正式なタイムアウト判定にはJavaの観測値を使います。

```text
javaWaitLimitMs = timeLimitMs + javaGraceTimeMs
```

initializeとshutdownには着手とは別のタイムアウトを設けます。

## 5. 異常時の正式結果

対局開始前の失敗は原則`ABORTED`、対局開始後に原因AIが明確な失敗は原則`FORFEIT`です。

| 事象 | endReason | resultType |
|---|---|---|
| 通常終局 | `NORMAL` | `BOARD_RESULT` |
| 合法手外の応答 | `ILLEGAL_MOVE` | `FORFEIT` |
| Java待機上限超過 | `TIMEOUT` | `FORFEIT` |
| 対局中のPython異常終了 | `PROCESS_ERROR` | `FORFEIT` |
| 対局中の不正JSON | `COMMUNICATION_ERROR` | `FORFEIT` |
| 対局中のAI内部異常 | `AI_INTERNAL_ERROR` | `FORFEIT` |
| モデル読込失敗 | `MODEL_LOAD_ERROR` | `ABORTED` |
| モデルID・版不一致 | `MODEL_VERSION_ERROR` | `ABORTED` |
| 初期化失敗 | `INITIALIZATION_ERROR` | `ABORTED` |
| Java内部異常 | `JAVA_INTERNAL_ERROR` | `ABORTED` |
| 正式ログ書込失敗 | `LOG_WRITE_ERROR` | `ABORTED` |
| 手動中断 | `MANUAL_STOP` | `ABORTED` |

`FORFEIT`では原因側の相手を勝者にし、`ABORTED`では`winner = NONE`にします。

## 6. CUI

- 盤面、手番、合法手を表示する
- `D3`形式の入力を受け付ける
- 形式不正または不正手では再入力させる
- PASSを表示する
- 最終結果と終了理由を表示する
- 人間同士、人間対AI、AI同士を選べる
- AI種別とモデルを選べる

## 7. 正式評価

- 参加者を2件に限定し、`participantId`の重複を拒否する
- 対局数を正の偶数にする
- 同じ開幕局面を2局1組とし、参加者の黒白を交換する
- 2局を同じ`openingPairId`で関連付ける
- validation用と最終test用の開幕局面を混ぜない
- 通常評価のQ-learningは`epsilon = 0.0`にする
- 評価前後でモデルハッシュが同一であることを確認する
- 基準シードと対局シード、OS、Java/Python版、Gitコミットを保存する
- 決定論的に同一な対局の複製を独立データとして数えない
- 不正手、タイムアウト、異常対局を削除せず記録する

基本の評価数は、動作確認が10局面×黒白交換の20局、正式評価が50局面×黒白交換の100局です。

開幕局面を生成する場合は、Javaのルールエンジンで標準初期盤面から固定シードで4～10手進め、盤面、次手番、着手列を保存します。その着手列をJavaで再生して一致確認し、さらにPythonの共通テストでも照合します。

## 8. ログ規則

- フィールド名はlowerCamelCase
- 時間はミリ秒で、名前を`Ms`で終える
- 日時はタイムゾーン付きISO 8601
- 適用対象外はJSONで`null`、CSVで空欄
- 不明値を`-1`などの番兵値で表さない
- NaNとInfinityを保存しない
- JSONLは1行1 JSONで追記専用
- 既存IDを上書きしない
- 実行途中でCSVヘッダーを変えない

MOVEイベントには盤面前後、合法手、反転位置、AIの応答値、Java観測時間を残します。PASSイベントでは`move = null`、`legalMoves = []`、`boardAfter = boardBefore`とし、要求IDや思考時間は`null`にします。

`status.json`は開始前に`IN_PROGRESS`で作り、進捗ごとに完了数と更新日時を保存します。全予定局と必須成果物が揃った後だけ`COMPLETED`へ変更します。

## 9. テスト

### Java単体・結合テスト

- `Board`の取得、コピー、適用、石数
- `RuleEngine`の8方向、複数方向、角、辺、不正手
- `GameEngine`のMOVE、PASS、連続PASS、盤面充足、勝敗
- `Position`の座標変換と座標順
- `MoveSelection`への例外・異常変換
- 全通信DTOのシリアライズと検証
- requestId、モデル版、有限数、合法手の検証
- 着手、初期化、終了の各タイムアウト
- プロセス異常終了と標準エラー回収
- 正式ログの形式、追記、失敗時の状態
- 黒白交換、開幕ペア、評価状態遷移

### Java・Python共通テスト

`shared-tests/rule-cases.json`をJUnit Parameterized Testで読み、`RuleEngine`と`GameEngine`へ適用します。

最低限、初期盤面の黒白合法手、8方向の反転、複数方向反転、角・辺、合法手1件、PASS、PASS後の着手、2回連続PASS、盤面充足、引き分け、不正手、開幕手順再生を確認します。合法手の順序、反転位置、盤面、次手番、石数までPythonと一致する必要があります。

共通テストが通るまでは、Python側のQ-learning一括学習へ進みません。

## 10. 実装順

### MVP-0: ルール一致

1. `domain`を作る
2. `RuleEngine`と`GameEngine`を作る
3. Java単体テストを通す
4. 共通JSONテストをJUnitから実行し、Pythonと一致させる

### MVP-1: Java単独対局

1. `Player`、`HumanPlayer`、`MoveSelection`を作る
2. CUIで人間同士の1局を完了させる
3. MOVE、PASS、終局、異常結果を一貫して扱えるようにする

### MVP-2: Python AI接続

1. 通信DTOとJSON Lines処理を作る
2. `PythonAiClient`と`PythonAiPlayer`を作る
3. タイムアウトとエラー変換を作る
4. Random、Greedy、Linear Q-learningの各AIでJava上の1局を完了させる

### MVP-3: 正式評価

1. 開幕局面ローダーと設定検証を作る
2. 黒白交換を行う`EvaluationRunner`を作る
3. 正式ログと`status.json`を作る
4. モデルハッシュの前後確認を加える
5. 20局の動作確認後、100局の正式評価を実行できるようにする

## 11. Java側の完成条件

- [ ] Javaが盤面、手番、合法手、PASS、終局、勝敗を正式に確定する
- [ ] JavaとPythonが全共通ルールテストで一致する
- [ ] 人間同士、人間対AI、AI対AIの1局を完了できる
- [ ] Random、Greedy、Linear Q-learningをJavaから起動できる
- [ ] AIの返却手、モデル情報、数値を再検証できる
- [ ] タイムアウトと通信・プロセス・モデル異常を区別できる
- [ ] 黒白交換を含む複数局評価を実行できる
- [ ] 正式評価ログと異常対局を欠落なく保存できる
- [ ] 評価中にモデルが変化していないことを確認できる
- [ ] 正常時だけ実験を`COMPLETED`にできる
- [ ] AI実装をDouble DQNへ交換しても、Javaのゲームエンジン、通信、評価、ログを再利用できる

## 参照仕様

- `docs/MVP_SPEC.md`
- `docs/architecture.md`
- `docs/communication-protocol.md`
- `docs/experiment-rules.md`
- `docs/log-schema.md`
- `docs/shared-test-spec.md`
- `docs/feature-spec.md`
- `docs/POST_MVP_ROADMAP.md`
