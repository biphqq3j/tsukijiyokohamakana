package com.github.biphqq3j.tsukijiyokohamakana;

import android.os.Bundle;
import android.os.Handler;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.TextView;

/** Uses a local TextView, never a system input connection. */
public final class Practice extends Paper implements Engine.Editor {
    private final StringBuilder sample = new StringBuilder();
    private final Handler timer = new Handler();
    private final Runnable expiry = () -> tick();
    private TextView paper, strip;
    private Engine input;
    private boolean hash;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        input = new Engine(this, Offline.load(this));
        title("練習帳");
        paper = label("", 21, INK, 10);
        paper.setMinLines(2);
        content.addView(paper);
        divider();
        strip = label("", 15, INK, 6);
        content.addView(strip);
        divider();
        content.addView(label("２ → １  か　　５ → １  な\n上下で変換　決定で確定\n＊ 小書き・濁点・大小\n＃ かな・英字・数字\nクリアで削除", 14, MUTED, 10));
    }

    @Override protected void onResume() { super.onResume(); tick(); }
    @Override protected void onPause() {
        timer.removeCallbacks(expiry);
        hash = false;
        super.onPause();
    }

    private void tick() {
        timer.removeCallbacks(expiry);
        input.timeout(SystemClock.uptimeMillis());
        if (input.expires() > 0) timer.postAtTime(expiry, input.expires());
        paper.setText(sample.length() == 0 && input.current().isEmpty() ? "ここで練習" :
                sample.toString() + (input.current().isEmpty() ? "" : "〔" + input.current() + "〕"));
        paper.setTextColor(sample.length() == 0 && input.current().isEmpty() ? MUTED : INK);
        strip.setText(input.label() + "　" + input.hint());
        guide.show(getWindow(), input.pending() ? "取消" : input.active() ? "確定" : "",
                "字種", input.pending() ? "" : input.active() && input.mode() == Engine.Mode.KANA
                ? "変換" : "空白", "削除", "IME");
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (!Handset.plain(e)) return super.onKeyDown(code, e);
        int d = Handset.digit(code);
        Engine.Key action = Handset.action(code, input.active(), android.os.Build.MODEL, e.getScanCode());
        if (d < 0 && action == null && code != Handset.HASH) return super.onKeyDown(code, e);
        if (code == KeyEvent.KEYCODE_BACK && !input.active() && sample.length() == 0)
            return super.onKeyDown(code, e);
        if (e.getRepeatCount() > 0) return true;
        if (d >= 0) input.digit(d, SystemClock.uptimeMillis());
        else if (code == Handset.HASH) hash = true;
        else if (!input.press(action)) return super.onKeyDown(code, e);
        tick();
        return true;
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) {
        if (code == Handset.HASH && hash) {
            hash = false;
            if (!e.isCanceled()) {
                input.press(e.getEventTime() - e.getDownTime() >= ViewConfiguration.getLongPressTimeout()
                        ? Engine.Key.SWITCH : Engine.Key.MODE);
                tick();
            }
            return true;
        }
        if (code == KeyEvent.KEYCODE_BACK && !e.isTracking()) return true;
        return super.onKeyUp(code, e);
    }

    @Override public void compose(String value) { /* tick draws the current preedit */ }
    @Override public void commit(String value) {
        sample.append(value);
        while (sample.length() > 18) sample.delete(0, Character.charCount(sample.codePointAt(0)));
    }
    @Override public void deleteOne() {
        if (sample.length() > 0) sample.setLength(sample.offsetByCodePoints(sample.length(), -1));
    }
    @Override public void picker() { Offline.picker(this); }
}
