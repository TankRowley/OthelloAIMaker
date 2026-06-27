# Othello AI Project

Java製のオセロゲームエンジンと、Python製のAIプレイヤー・分析基盤を組み合わせたCUIプロジェクトです。

3人チームで開発し、画面機能よりも、AI探索、評価関数、対戦実験、性能比較を重視します。

## 現在の開発段階

現在はMVPの設計・実装段階です。

MVPでは、次の状態を目指します。

- CUIでオセロを最後まで対戦できる
- 人間 vs 人間、人間 vs AI、AI vs AIに対応する
- Random、Greedy、Minimaxの各AIを比較できる
- Java製ゲームエンジン上でAI同士の対局を自動実行できる
- 対局ログを保存し、勝率・石数差・思考時間などを分析できる
- 同じ条件の実験を再現できる

詳細なMVP要件は[`docs/MVP_SPEC.md`](docs/MVP_SPEC.md)を参照してください。

## 技術構成

| 領域 | 技術 |
|---|---|
| ゲーム進行・ルール判定 | Java 21 |
| CUI | Java |
| AIプレイヤー | Python 3.14.4 |
| データ分析 | Python 3.14.4 |
| Javaビルド | Maven 3.9以上 |
| Javaテスト | JUnit |
| Pythonテスト | pytest |
| Java・Python連携 | JSON Lines / 標準入力・標準出力 |
| 対戦ログ | CSV / JSONL / JSON |
| 分析 | pandas / matplotlib |
| バージョン管理 | Git / GitHub |

> チーム全員が同じJava・Pythonバージョンを使用します。実行環境の正確なバージョンは、`pom.xml`、`requirements.txt`、実験メタデータを正式値とします。

## 基本方針

- Javaを正式なゲーム状態・ルール判定・対局結果の管理元とする
- PythonはAI探索用の仮想盤面を扱う
- Python AIが返した手は、Java側で合法手か再検証する
- AIロジックと分析処理を分離する
- Pythonの分析処理はJavaが保存した正式ログを読み込む
- 一括対戦の実行主体はJavaとし、Pythonは実験設定・起動・分析を担当する
- AIの変更は、同じ条件のペア対戦で評価する
- 合法手と同点手の順序は行優先の座標昇順に固定する
- 盤面充足時は即時終了し、それ以外は2回連続PASSで終了する
- MVPではHTTPサーバーやWebSocketを使用しない

詳細な構成は[`docs/architecture.md`](docs/architecture.md)を参照してください。

## 対戦モード

- 人間 vs 人間
- 人間 vs AI
- AI vs AI
- AI同士の自動連続対戦

## チーム構成

| 担当 | 主な領域 | 言語 |
|---|---|---|
| ゲーム設計・ルールエンジン担当 | 盤面、ルール、CUI、対局進行、Python連携、正式ログ | Java |
| AIプレイヤー担当 | Random、Greedy、Minimax、探索、評価関数 | Python |
| データサイエンティスト担当 | 実験設計、一括対戦の起動、ログ集計、性能比較、可視化 | Python |

各担当の詳細な責任範囲は[`docs/MVP_SPEC.md`](docs/MVP_SPEC.md)に記載しています。

## ディレクトリ構成

```text
othello-ai-project/
├─ README.md
├─ .gitignore
├─ docs/
│  ├─ MVP_SPEC.md
│  ├─ POST_MVP_ROADMAP.md
│  ├─ architecture.md
│  ├─ communication-protocol.md
│  ├─ experiment-rules.md
│  └─ log-schema.md
├─ java-engine/
├─ python/
│  ├─ othello_ai/
│  └─ othello_analytics/
├─ data/
│  ├─ openings/
│  ├─ experiments/
│  └─ reports/
├─ scripts/
└─ shared-tests/
```

詳細なクラス・モジュール配置は[`docs/architecture.md`](docs/architecture.md)を参照してください。

## セットアップ

### 必要環境

- Java 21
- Maven 3.9以上
- Python 3.14.4
- Git

### Python環境

```bash
cd python
```

Windows:

```powershell
py -3.14 -m venv .venv
.venv\Scripts\activate
python --version
python -m pip install --upgrade pip
python -m pip install -r requirements.txt
```

macOS / Linux:

```bash
python3.14 -m venv .venv
source .venv/bin/activate
python --version
python -m pip install --upgrade pip
python -m pip install -r requirements.txt
```

`python --version`が`3.14.4`であることを確認します。実行スクリプトとJavaの`ProcessBuilder`は、OS全体の`python`ではなく、この`.venv`内のPython実行ファイルを使用します。

## テスト

### Java

```bash
cd java-engine
mvn test
```

### Python

```bash
cd python
pytest
```

## 実行方法

実装完了後は、次のスクリプトから起動できる構成にします。

### CUIゲーム

Windows:

```powershell
scripts\run_game.bat
```

macOS / Linux:

```bash
./scripts/run_game.sh
```

### AI同士の一括対戦

Windows:

```powershell
scripts\run_batch_match.bat
```

macOS / Linux:

```bash
./scripts/run_batch_match.sh
```

一括対戦スクリプトは`docs/experiment-rules.md`で定義した実験設定JSONを読み込み、Java側の対局ランナーを起動します。設定はPythonとJavaの両方で検証し、正式な対局進行をPythonだけで実行してはいけません。

## ドキュメント

| ファイル | 内容 |
|---|---|
| [`docs/MVP_SPEC.md`](docs/MVP_SPEC.md) | MVPの範囲、機能要件、役割分担、完成条件 |
| [`docs/architecture.md`](docs/architecture.md) | システム構成、モジュール責任、依存関係 |
| [`docs/communication-protocol.md`](docs/communication-protocol.md) | JavaとPython間の通信仕様 |
| [`docs/log-schema.md`](docs/log-schema.md) | 対局・イベント・エラー・実験ログの形式 |
| [`docs/experiment-rules.md`](docs/experiment-rules.md) | AI比較実験の共通条件と再現性ルール |
| [`docs/POST_MVP_ROADMAP.md`](docs/POST_MVP_ROADMAP.md) | MVP完成後の追加機能と開発順序 |

## 開発時のルール

- 通信項目を変更した場合は、通信仕様・Java DTO・Pythonのプロトコル実装を同時に更新する
- ログ項目を変更した場合は、ログ仕様・Java出力処理・Python分析処理を同時に更新する
- JavaとPythonの盤面処理は、共通テストケースで結果を照合する
- AIの強さを判断するときは、開幕局面、黒白、制限時間、Java待機上限、乱数シードを揃える
- 決定論的AIを同じ初期盤面から繰り返すだけの実験を、独立した100局として扱わない
- 詳細仕様をREADMEへ重複記載せず、該当する設計書を更新する

## MVP完成後

MVP完成後は、反復深化、置換表、終盤完全読み、Elo、MCTS、学習型AI、GUI・Web化などを段階的に追加します。

詳細は[`docs/POST_MVP_ROADMAP.md`](docs/POST_MVP_ROADMAP.md)を参照してください。
