package com.github.biphqq3j.tsukijiyokohamakana;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;
import android.widget.Toast;

public final class Home extends Paper {
    private TextView status, guideRow, displayRow;
    private SharedPreferences settings;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        settings = getSharedPreferences(Handset.PREFS, MODE_PRIVATE);
        title(getString(R.string.app_name));
        status = label("", 14, MUTED, 7);
        content.addView(status);
        TextView practice = row("練習する", v -> startActivity(new Intent(this, Practice.class)));
        practice.setFocusableInTouchMode(true);
        practice.requestFocus();
        row("入力方法を有効にする", v -> {
            try {
                startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS));
            } catch (RuntimeException unavailable) {
                Toast.makeText(this, "設定 → その他の設定 → 言語と入力", Toast.LENGTH_LONG).show();
            }
        });
        row("入力方法を切り替える", v -> Offline.picker(this));
        row("試し書き", v -> startActivity(new Intent(this, Pad.class)));
        displayRow = row("", v -> {
            int next = (display() + 1) % 3;
            settings.edit().putInt(Handset.DISPLAY, next).apply();
            updateGuide();
        });
        guideRow = row("", v -> {
            settings.edit().putBoolean(Handset.BASIC, !basic()).apply();
            updateGuide();
        });
        row("使い方・配列表", v -> startActivity(new Intent(this, Guide.class)));
        content.addView(label("元の入力方法も有効にしておいてください。", 13, MUTED, 10));
    }

    private int display() { return settings.getInt(Handset.DISPLAY, Targets.AUTO); }

    private boolean basic() { return settings.getBoolean(Handset.BASIC, false); }

    private void updateGuide() {
        boolean ok = guide.show(getWindow(), "開く", "", "", "", "IME");
        displayRow.setText("本文表示　" + (display() == Targets.AUTO ? "自動" :
                display() == Targets.EXTRACT ? "編集欄" : "入力先"));
        guideRow.setText("周辺キー　　" + (basic() ? "入力先を優先" : ok ? "端末" : "簡易"));
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) updateStatus();
    }

    @Override protected void onResume() {
        super.onResume();
        updateStatus();
    }

    private void updateStatus() {
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        String current = Settings.Secure.getString(getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
        String text = "未設定　練習から始められます";
        for (InputMethodInfo ime : manager.getEnabledInputMethodList()) {
            if (getPackageName().equals(ime.getPackageName())) {
                text = ime.getId().equals(current) ? "使用中　＃長押しで入力方法を切替" : "有効　入力方法から選択できます";
            }
        }
        status.setText(text);
        updateGuide();
    }

    @Override public boolean onKeyDown(int code, KeyEvent event) {
        if (code == KeyEvent.KEYCODE_F4) {
            if (event.getRepeatCount() == 0) Offline.picker(this);
            return true;
        }
        return super.onKeyDown(code, event);
    }
}
