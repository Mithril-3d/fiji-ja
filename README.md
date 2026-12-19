# fiji-ja — Fiji / ImageJ 非破壊日本語化プラグイン

Fiji（ImageJ2 + ImageJ 1.x）のメニューおよび主要ダイアログを**非破壊で日本語化**するプラグインです。  
Fiji 本体の JAR ファイルを改造せず、`plugins/` フォルダに `.jar` を1つ置くだけで動作するため、Fiji の自動アップデートを妨げません。

## 主な特徴

- **ポン置きで自動日本語化**: `Fiji\plugins\imagej-ja.jar` を配置して Fiji を起動するだけで、全トップメニュー（ファイル / 編集 / 画像 / 処理 / 解析 / プラグイン / ウィンドウ / ヘルプ）、Fiji 同梱プラグインメニュー、LUT、主要ダイアログを自動日本語化（1,112語収録）。
- **コマンド・マクロ互換性を維持**: 内部の `ActionCommand` や `CheckboxMenuItem` の `ItemEvent` は元の英語識別子を保持したまま表示ラベルのみを差し替えるため、標準コマンドや既存マクロを壊しません。
- **日英ワンクリック切替・辞書カスタム対応**:
  - `プラグイン > 日本語UI (ImageJ-JA)` から **日本語 / 英語 切り替え**、**辞書再読み込み**、**未訳リスト出力** が可能。
  - `Fiji\plugins\imagej-ja\ja.json` を配置すると、内蔵辞書を上書きして好みの訳語にカスタマイズできます。
- **Windows 向けアンチエイリアス日本語フォント（Meiryo UI）を自動設定**:
  - Windows 環境で Fiji 同梱 JDK の既定フォント（MS Gothic）を初回起動時に自動で **Meiryo UI**（ClearType アンチエイリアス付き）へ切り替えます（別途スクリプト実行は不要です）。

## 導入方法

- **対応環境**: Windows で動作確認済み（プラグイン本体は純粋な Java のため macOS / Linux でも動作する設計ですが、実機未検証です）

1. [Releases](https://github.com/Mithril-3d/fiji-ja/releases) から `imagej-ja.jar` をダウンロードします。
2. `imagej-ja.jar` を Fiji の `plugins` フォルダ（例: `C:\Program Files\Fiji\plugins\`）にコピーします。
3. Fiji を起動します（起動直後から自動で日本語化されます）。
   - ※初回起動時に `Meiryo UI` へのフォント設定も自動適用されます（初回のみ反映のため一度再起動してください）。
   - ※`Program Files` の権限等で自動適用できなかった場合や、元のフォント設定に戻したい場合のみ、付属の `setup_jp_font.ps1` を使用できます。

```powershell
# 手動で適用したい場合（通常は不要）
powershell -ExecutionPolicy Bypass -File .\setup_jp_font.ps1 -FijiDir "C:\Program Files\Fiji"

# 元のフォント設定（MS Gothic）に戻したい場合
powershell -ExecutionPolicy Bypass -File .\setup_jp_font.ps1 -FijiDir "C:\Program Files\Fiji" -Restore
```

## 辞書のカスタマイズ

`Fiji\plugins\imagej-ja\ja.json` を UTF-8 の JSON（`"英語原文": "日本語訳"` のフラットなマップ）で作成すると、内蔵辞書に上書き適用されます。

```json
{
  "Gaussian Blur...": "ガウスぼかし...",
  "Watershed": "分水嶺分割（結合粒子分離）"
}
```

編集後、`プラグイン > 日本語UI (ImageJ-JA) > 辞書を再読み込み (ja.json)` を押すと再起動なしで反映されます。

## ソースからのビルド方法

Fiji 同梱の JDK（`javac` / `jar`）だけでビルドできます（別途 JDK や Maven のインストールは不要です）。

```powershell
# ビルドのみ（build\imagej-ja.jar を生成）
powershell -ExecutionPolicy Bypass -File .\build.ps1 -FijiDir "C:\Program Files\Fiji"

# ビルドして Fiji\plugins\imagej-ja.jar に自動配置
powershell -ExecutionPolicy Bypass -File .\build.ps1 -FijiDir "C:\Program Files\Fiji" -Deploy
```

## ライセンス

[MIT License](LICENSE)
