# 開発と試験

## ビルド

Android SDK Platform 37.0、Build Tools 36.0.0、Android Studio付属JDK 25、Bash、Python 3、zip、OpenSSLで確認しました。Gradleや外部のAndroid依存ライブラリは使用しません。必要なSDKを入手した後はオフラインでビルドできます。

```sh
./test.sh
./build.sh
```

macOSでは標準のAndroid StudioとSDKの場所を自動検出します。他の環境では `ANDROID_HOME` と `JAVA_HOME` を設定してください。コンパイル用の版は `PLATFORM` と `BUILD_TOOLS` で上書きできます。

- `./test.sh` は端末に接続せず、入力規則・対象入力欄・キー・辞書・オフライン方針を確認します。静的検査はコードレビューの補助です。
- Android 5.1のSDKもある場合は `API22_JAR="$ANDROID_HOME/platforms/android-22/android.jar" ./test.sh` で、その公開APIを使ったJavaコンパイルも検査できます。リソースのリンクには現行SDKを使います。
- `./build.sh` は `dist/tsukijiyokohamakana-local.apk` を生成し、署名、整列、要求権限、IDと最低SDKを確認します。開発用の鍵は初回に `signing/` に作ります。既存の公開版とは署名が異なるため上書きできません。
- 自分の鍵で配布するときは `SIGNING_STORE`、`SIGNING_ALIAS`、`SIGNING_PASSWORD` を安全な環境で渡します。鍵とストアのパスワードが同じPKCS#12を想定し、`dist/tsukijiyokohamakana.apk` を生成します。アップデートには同じ鍵と、より大きなversionCodeを使います。パスワードをコマンド履歴やリポジトリに残さないでください。

## コードの読み方

Javaソースは [src/com/github/biphqq3j/tsukijiyokohamakana](src/com/github/biphqq3j/tsukijiyokohamakana) にあります。

| ファイル | 役割 |
| --- | --- |
| Engine.java | Androidに依存しないキー入力、未確定文字、モード、連打の期限。期限は呼び出し側の単調増加時計を使う |
| Lexicon.java | 読みの完全一致と短文の簡易変換。未登録部分を保持し、既知の長い読みを優先 |
| Targets.java | 入力欄とアプリの対象判定。端末の全アプリ一覧は取得しない |
| Handset.java | キーコードと端末固有のガイド。非対応時は一行表示へ切替 |
| KanaService.java | Androidの入力セッション、押下と解放の対応、候補欄、確定と削除 |
| Offline.java | APK内の辞書読み込みとOSの入力方法選択 |
| Home / Paper / Guide | 設定の入口、共通の画面部品、配列・操作・権利表示 |
| Practice / Pad | ローカル練習と実際のIMEの試し書き |
| tests/ | 端末を操作しないJavaとPythonの検査 |

### 辞書を編集する

UTF-8で「ひらがなの読み 空白 候補 空白 候補…」の形式です。`assets/words.txt` が `assets/joyo.txt` より先に読まれます。重複候補は読みごとに最初のものを残します。広く使う語彙や送り仮名の補正は前者へ加えます。登録するデータの出典と再配布条件を確認してください。

告示由来のデータだけを再現する場合、[原本のPDF](https://www.bunka.go.jp/kokugo_nihongo/sisaku/joho/joho/kijun/naikaku/pdf/joyokanjihyo_20101130.pdf)を `build/joyo.pdf` に保存し、pdfplumber 0.11.9 が使える Python 3 で次を実行します。変換ツールは原本のSHA-256と見出し数を確認します。

```sh
python3 tools/joyo.py build/joyo.pdf > build/regenerated.txt
cmp assets/joyo.txt build/regenerated.txt
```

### 移植とフォーク

まず `Handset` のF1〜F4・十字・記号の対応を対象機種で確認してください。ガイドの取得・表示に失敗しても入力を続けられる設計です。機種固有コードはここに集め、発信、終話、電源、音量等のキーは割り当てないでください。対象外の入力欄を広げる場合は `Targets` とテストを一緒に更新します。

別アプリとして配布する場合はJavaのパッケージ名とディレクトリ、Manifest、`res/xml/ime.xml`、`tools/env.sh`、テスト、表示名、配布リンクを変更し、独自の署名鍵を作成します。MITの表示を維持し、第三者の登録商標やメーカー資産を持ち込まないでください。

## 検証範囲

v0.1.0 では次を確認しました。

- 入力規則と対象判定などのJava検査565項目、辞書の形式、要求権限なし、API 22向けJavaコンパイル、APKのv1・v2・v3署名。
- Android API 37、画面480×854、240dpi、SIMなしの専用エミュレーターでアプリ起動、十字・決定による移動、練習帳と試し書きで「かな」→「仮名」、英字の連打と大小文字、時間確定、数字1文字、削除、候補欄の自動非表示、右下キーと＃長押しによるOSの入力方法選択画面表示。物理キーの代わりにエミュレーターのキーイベントを使いました。
- KYF33実機へのインストール、Android 5.1実行時の挙動、実キーの対応、メーカー独自ガイドのIMEウィンドウでの表示、着信時・端末開閉時の共存、各アプリ固有の入力欄は未検証です。

## 実機での安全な確認項目

1. 元のIMEを残し、戻し方を先に確認します。待受画面、電話、連絡先、緊急画面、送信可能な欄では試しません。発信・終話キーをテストに使わず、電話番号を入力しません。
2. 「練習する」で「かな」を作り、下、上、決定、取消を確認します。会話や実データは使いません。
3. 入力方法を手動で変更し、「試し書き」内だけで同じ操作を確認します。画面を覆わずに候補欄が表示されるか、周辺キー表示と実際の操作が合うか確認します。
4. 競合する場合は「周辺キー」を「入力先を優先」にします。＃長押し、アプリの切替項目、OSの設定から元に戻せるか確認します。
5. 自然に着信などがあった場合は試験を中止し、通常操作を優先します。検証のために電話をかけたり番号を入力したりしないでください。

報告には機種、OS、バージョン、期待した動作、実際の動作を書いてください。入力文字、電話番号、署名鍵、実機の個人情報を含むログは不要です。
