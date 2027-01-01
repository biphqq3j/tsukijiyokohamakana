package com.github.biphqq3j.tsukijiyokohamakana;

import android.content.Context;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import java.io.IOException;

final class Offline {
    private static volatile Lexicon shared;

    static synchronized Lexicon load(Context context) {
        if (shared == null) {
            Lexicon dict = new Lexicon();
            try {
                dict.read(context.getAssets().open("words.txt"));
                dict.read(context.getAssets().open("joyo.txt"));
            } catch (IOException e) {
                // Kana and literal conversion remain available if the asset is damaged.
                Toast.makeText(context, "辞書を開けません。かな入力を使用します", Toast.LENGTH_LONG).show();
            }
            shared = dict;
        }
        return shared;
    }

    static void picker(Context c) {
        try {
            InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.showInputMethodPicker();
        } catch (RuntimeException unavailable) {
            Toast.makeText(c, "設定の「言語と入力」から切り替えてください", Toast.LENGTH_LONG).show();
        }
    }
}
