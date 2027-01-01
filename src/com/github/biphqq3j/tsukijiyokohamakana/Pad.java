package com.github.biphqq3j.tsukijiyokohamakana;

import android.os.Bundle;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.EditText;

public final class Pad extends Paper {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        title("試し書き", "現在の入力方法を使います");
        content.addView(label("戻ると消えます。保存・送信はできません。", 14, MUTED, CREAM, 12));
        EditText text = new EditText(this);
        text.setHint("ここで入力");
        text.setMinLines(3);
        text.setTextColor(INK);
        text.setSaveEnabled(false);
        text.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        text.setPadding(dp(14), dp(8), dp(14), dp(8));
        content.addView(text);
        text.requestFocus();
    }
}
