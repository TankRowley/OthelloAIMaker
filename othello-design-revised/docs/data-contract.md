# MVP 共通データ契約

この文書は、担当A・B・CがMVPで共有するID、保存場所、共通データ規則の基準です。個別ファイルの項目は `設計書/log-schema.md`、実験上の扱いは `設計書/experiment-rules.md` に従います。

## 1. ID

| ID | 対象 | 例 |
|---|---|---|
| `trainingRunId` | 1回の学習実行 | `train-2026-001` |
| `modelId` | 1つの保存モデルまたはチェックポイント | `ql-train001-ep100000` |
| `experimentId` | 固定モデルを使う1回の評価実験 | `eval-2026-001` |
| `openingId` | 1つの開幕局面 | `opening-validation-001` |
| `openingPairId` | 同じ開幕で黒白交換する2局の組 | `pair-001` |
| `gameId` | 1局の正式評価対局 | `game-0001` |
| `reportId` | 1つの集計・レポート | `report-eval-2026-001` |

IDにはASCII小文字、数字、ハイフンだけを使い、正規表現 `[a-z0-9]+(?:-[a-z0-9]+)*` に一致させます。同じ種類のIDは再利用せず、発行後に別の内容へ付け替えません。

関係は次のIDを各データ内に保存して追跡します。

```text
trainingRunId
  └─ modelId
       └─ experimentId
            └─ openingPairId
                 ├─ gameId（色配置1）
                 └─ gameId（色配置2）
```

ルールは次のとおりです。

- ディレクトリ名のIDと、ファイル内の対応IDを一致させる。
- 参照先IDは文字列を完全一致で照合する。
- 適用対象外の参照はJSONでは `null`、CSVでは空欄にする。
- 既存IDのディレクトリやモデルを上書きしない。再実行・追加学習・設定変更では新しいIDを発行する。
- IDをファイルパスとして使うときも `/`、`\`、`.` を追加せず、上記形式だけを許可する。

## 2. 保存場所

```text
shared-tests/
├─ rule-cases.schema.json
└─ rule-cases.json
data/
├─ openings/
│  ├─ validation/
│  └─ test/
├─ training/{trainingRunId}/
├─ models/{modelId}/
├─ experiments/{experimentId}/
└─ reports/{reportId}/
```

設定ファイルは用途を混ぜず、学習用を `configs/training/`、評価用を `configs/evaluation/` に保存します。

## 3. 共通データ規則

1. JSON/JSONLの項目名とCSVの列名は `lowerCamelCase` にする。
2. 所要時間と制限時間はミリ秒で保存し、項目名を `Ms` で終える。
3. 日時はタイムゾーン付きISO 8601形式にする（例：`2026-07-15T12:34:56+09:00`）。
4. 適用対象外はJSONでは `null`、CSVでは空欄にする。未知値を `-1` や `9999` で代用しない。
5. 数値は有限値だけを許可し、`NaN`、`Infinity`、`-Infinity` を拒否する。
6. JSONLはUTF-8の1行1JSONとし、既存行を書き換えず追記する。
7. 列挙値、盤面・座標表現、並び順は各Schema・仕様にある表記をそのまま使う。
8. `status.json` は正常完了条件をすべて満たした場合だけ `COMPLETED` にする。

## 4. 共通ルールデータ

盤面・座標・PASS・終局の共通表現は `設計書/shared-test-spec.md`、機械検証可能な形式は `../shared-tests/rule-cases.schema.json`、正式ケースは `../shared-tests/rule-cases.json` を正とします。

