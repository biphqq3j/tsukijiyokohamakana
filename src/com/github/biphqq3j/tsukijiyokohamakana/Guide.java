package com.github.biphqq3j.tsukijiyokohamakana;

import android.os.Bundle;
import android.view.KeyEvent;
import android.widget.ScrollView;
import android.widget.TextView;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Local reference. Remains accessible even if the input method is disabled. */
public final class Guide extends Paper {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        title("配列表と使い方", "上下でスクロール　戻るで終了");
        heading("かな　行 → 列");
        note("１打目で行、２打目で列を選びます。右側の５列には英字や記号があります。");
        TextView table = label("", 14, INK, 0xffffffff, 8);
        StringBuilder lines = new StringBuilder("　　１２３４５　６７８９０");
        for (int row = 1; row <= 10; row++) {
            lines.append('\n').append((char)('０' + row % 10)).append("　");
            String codes = Engine.PAIRS[row % 10];
            for (int i = 0; i < codes.length(); i++) {
                if (i == 5) lines.append("　");
                char ch = codes.charAt(i);
                lines.append(ch == '　' ? '空' : ch < 127 ? (char)(ch + 0xfee0) : ch);
            }
        }
        table.setText(lines);
        table.setLineSpacing(dp(2), 1);
        content.addView(table);
        note("表の英数字は半角、空は全角空白。０→４で濁点、０→５で半濁点。＊は直前のかなの小書きや濁点を順に切り替えます。");
        heading("変換・確定");
        note("上下で候補を選び、決定または右で確定。左は１打取消・変換解除・１字削除です。未確定の文字がないとき、十字と決定は入力先に渡ります。");
        heading("＃　かな → 英字 → 数字");
        note("英字は同じキーを連打。右で区切ります。＊で大文字と小文字を切替。数字モードでは１打で確定します。");
        note("２ abc　３ def　４ ghi　５ jkl\n６ mno　７ pqrs　８ tuv　９ wxyz\n１ 記号　０ 空白・記号");
        heading("元に戻す");
        note("通常の文字入力中に＃長押し、またはアプリの「入力方法を切り替える」。使えない場合は端末の「設定 → その他の設定 → 言語と入力 → 現在のキーボード」から元の入力方法へ戻します。");
        heading("このアプリについて");
        note("通信機能も学習履歴もありません。入力中の文字は入力先のアプリにも届きます。試し書きでは現在選択されている入力方法が動作します。");
        note("変換データは独自の語彙と、文化庁掲載の平成22年内閣告示第2号「常用漢字表」本表を加工したものです。");
        heading("MIT License");
        try (BufferedReader r = new BufferedReader(new InputStreamReader(getAssets().open("LICENSE"), "UTF-8"))) {
            StringBuilder body = new StringBuilder();
            for (String line; (line = r.readLine()) != null;) body.append(line).append(line.isEmpty() ? "\n\n" : " ");
            note(body.toString());
        } catch (IOException missing) {
            note("配布元の LICENSE を確認してください。");
        }
    }

    private void note(String text) { content.addView(label(text, 14, INK, CREAM, 10)); }
    private void heading(String text) { content.addView(label(text, 15, RED, 0xfff1e8cd, 6)); }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN) {
            ScrollView view = (ScrollView) content.getParent();
            view.scrollBy(0, dp(code == KeyEvent.KEYCODE_DPAD_DOWN ? 72 : -72));
            return true;
        }
        return super.onKeyDown(code, e);
    }
}
