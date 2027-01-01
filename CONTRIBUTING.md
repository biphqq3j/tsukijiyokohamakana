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
| Engine.java | Androidに依存しないキー入力、未確定文字、モード、記号選択、英字連打の期限。期限は呼び出し側の単調増加時計を使う |
| Lexicon.java | 読みの完全一致と短文の簡易変換。小書きは手動のみ。未登録部分を保持し、既知の長い読みを優先 |
| Targets.java | 対象外の入力欄、本文表示の選択と終了直後の再表示防止。全アプリの一覧は取得しない |
| Handset.java | キーコード、機種ごとのクリア判定と端末固有のガイド |
| KanaService.java | Androidの入力セッション、押下と解放の対応、候補欄、本文の編集、確定と削除 |
| Offline.java | APK内の辞書読み込みとOSの入力方法選択 |
| Home / Paper / Guide | 設定の入口、共通の画面部品、配列・操作・権利表示 |
| Practice / Pad | ローカル練習と実際のIMEの試し書き |
| tests/ | 端末を操作しないJavaとPythonの検査、独立した入力先の試験用アプリ |

### 辞書を編集する

UTF-8で「ひらがなの読み 空白 候補 空白 候補…」の形式です。`assets/words.txt` が `assets/joyo.txt` より先に読まれます。重複候補は読みごとに最初のものを残します。広く使う語彙や送り仮名の補正は前者へ加えます。登録するデータの出典と再配布条件を確認してください。

告示由来のデータだけを再現する場合、[原本のPDF](https://www.bunka.go.jp/kokugo_nihongo/sisaku/joho/joho/kijun/naikaku/pdf/joyokanjihyo_20101130.pdf)を `build/joyo.pdf` に保存し、pdfplumber 0.11.9 が使える Python 3 で次を実行します。変換ツールは原本のSHA-256と見出し数を確認します。

```sh
python3 tools/joyo.py build/joyo.pdf > build/regenerated.txt
cmp assets/joyo.txt build/regenerated.txt
```

### 移植とフォーク

まず `Handset` のF1〜F4・十字・記号の対応を対象機種で確認してください。ガイドの取得・表示に失敗しても入力を続けられる設計です。機種固有コードはここに集め、発信、終話、電源、音量等のキーは割り当てないでください。対象外の入力欄を広げる場合は `Targets` とテストを一緒に更新します。

本文表示はアプリの名前に依存しません。`Targets.useExtract` は複数行で完了操作または強制表示を指定された入力欄を自動で選びます。`IME_FLAG_NO_FULLSCREEN` と `IME_FLAG_NO_EXTRACT_UI` は「編集欄」設定でも優先します。抽出できない場合、元の画面と候補行を使います。

KYF33のクリアは `KEYCODE_BACK` とスキャンコード355の組です。入力先が先に処理する場合に備え、KYF33の全画面編集時のみ、[IMEのウィンドウにフォーカスを移し、入力対象を元のアプリに保ちます](https://developer.android.com/reference/android/view/WindowManager.LayoutParams#FLAG_ALT_FOCUSABLE_IM)。「周辺キー」を「入力先を優先」にするとこの経路を無効化できます。機種追加時は戻るキーの誤削除や、ウィンドウを閉じた後にフォーカスが戻るかも確認してください。

全画面で未確定文字がないときの決定はキーを離した時点で [requestHideSelf](https://developer.android.com/reference/android/inputmethodservice/InputMethodService#requestHideSelf(int)) を呼びます。入力先の完了・保存・送信処理は呼びません。フォーカスが戻った直後に同じアプリの同じ欄が再表示を求めた場合、1.2秒間はその要求を抑えます。数字キー・＊・＃で直ちに再開できます。

＊は `Handset.action` で `Engine.Key.CHANGE` に対応付けます。かなの入力待ちでは `Engine.MARKS` の先頭から1文字ずつ選び、読みの入力中は `modify` で末尾のかなを変更します。1打目だけの状態や変換候補の選択中は＊で状態を変えません。記号選択にタイマーは使いません。配列を変更する際は、1記号がUTF-16の1単位に収まることを確認し、READMEと `tests/Checks.java` も更新してください。

別アプリとして配布する場合はJavaのパッケージ名とディレクトリ、Manifest、`res/xml/ime.xml`、`tools/env.sh`、テスト、表示名、配布リンクを変更し、独自の署名鍵を作成します。MITの表示を維持し、第三者の登録商標やメーカー資産を持ち込まないでください。

## 検証範囲

### v0.3.0

- Javaの検査959項目、辞書形式、オフライン方針、API 22向けコンパイル、配布APKのv1・v2・v3署名と要求権限なしを確認しました。30種類の記号の順序、前後への移動、取消、確定、次の文字への移行、除外キーを検査します。
- 機内モードでWi-Fiを切ったAndroid API 37エミュレーターで、試験用アプリの全画面、通常、未確定文字を受け付けない欄、英字開始の欄を確認しました。「仮名。」と「が、ぱ。」の入力、記号の取消、確定後の終了と＊による再開を試しました。
- KYF33で上書きインストール、入力方法の維持、配布用APKとの一致を確認しました。実機への自動キー送信は行いません。

### v0.2.0

- Javaの検査750項目、辞書形式、権限とオフライン方針、API 22向けコンパイル、APKのv1・v2・v3署名を確認しました。
- KYF33（Android 5.1）で上書きインストール、入力方法の選択と元のIMEの維持、メモ帳での未確定・確定後の本文表示と物理クリアキーによる確定後の削除、確定後の決定で元の画面に戻って全画面が再表示されないことを確認しました。
- SIMなしのAndroid API 37エミュレーター（480×854、240dpi）で、複数行、抽出不可、検索、Web用属性、メールアドレス・URL用属性、確定時のみ文字を受け付ける欄、別の欄への移動を試しました。設定アプリとファイル選択画面の検索欄でも文字入力と変換を試しました。実際のネットワークへの送信は行いません。
- 実機でのすべてのアプリ・着信時の動作・端末開閉・他機種のキー配置は未検証です。

### エミュレーターでの入力先の再現

`./build.sh` で開発用の鍵を作成した後、`./tests/editor/build.sh` で試験専用の別アプリを `build/editor.apk` に生成できます。配布APKには含まれません。SIMなしの専用エミュレーターを1台だけ起動し、開発用IMEを選択して使います。

```sh
adb -e install -r build/editor.apk
adb -e shell am start -W -n local.offline.editor/.Field --es kind document
```

`kind` には `document`（複数行、完了）、`reopen`（フォーカス復帰時に再表示要求）、`inline`（抽出不可）、`multi`、`single`、`search`、`web`、`email`、`url`、`commitOnly`、`transfer` を指定できます。試験用の欄で「とうきょう」→「東京」→「東」の順に変換・確定・削除を確認します。全画面ではもう一度決定し、元の入力先の文字を確認します。

## 実機での安全な確認項目

1. 元のIMEを残し、戻し方を先に確認します。待受画面、電話、連絡先、緊急画面、送信可能な欄では試しません。発信・終話キーをテストに使わず、電話番号を入力しません。
2. 「練習する」で「かな」を作り、下、上、決定、取消を確認します。会話や実データは使いません。
3. 入力方法を手動で変更し、「試し書き」内だけで同じ操作を確認します。画面を覆わずに候補欄が表示されるか、周辺キー表示と実際の操作が合うか確認します。
4. 競合する場合は「周辺キー」を「入力先を優先」にします。＃長押し、アプリの切替項目、OSの設定から元に戻せるか確認します。
5. 自然に着信などがあった場合は試験を中止し、通常操作を優先します。検証のために電話をかけたり番号を入力したりしないでください。

報告には機種、OS、バージョン、期待した動作、実際の動作を書いてください。入力文字、電話番号、署名鍵、実機の個人情報を含むログは不要です。
