package com.github.biphqq3j.tsukijiyokohamakana;

import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.SparseBooleanArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.TextView;

/** Hardware IME. Own only matching down/up pairs in an eligible text editor. */
public final class KanaService extends InputMethodService implements Engine.Editor {
    private final Handler timer = new Handler();
    private final SparseBooleanArray handled = new SparseBooleanArray();
    private final Handset handset = new Handset();
    private Engine engine;
    private TextView strip;
    private boolean eligible, visible, switching, rejected, selection, basic;
    private final Runnable dismiss = new Runnable() {
        public void run() {
            if (!engine.active()) conceal();
        }
    };

    private final Runnable expire = new Runnable() {
        public void run() {
            if (!ready()) return;
            engine.timeout(SystemClock.uptimeMillis());
            refresh();
        }
    };

    @Override public void onCreate() {
        super.onCreate();
        engine = new Engine(this, Offline.load(this));
    }

    @Override public boolean onEvaluateFullscreenMode() { return false; }
    @Override public boolean onEvaluateInputViewShown() { return false; }

    @Override public View onCreateCandidatesView() {
        strip = new TextView(this);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setSingleLine();
        strip.setEllipsize(TextUtils.TruncateAt.END);
        strip.setTextSize(14);
        strip.setTextColor(0xfffff8e6);
        strip.setBackgroundColor(0xff153e40);
        int pad = Math.round(6 * getResources().getDisplayMetrics().density);
        strip.setPadding(pad * 2, pad, pad, pad);
        return strip;
    }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        super.onStartInput(info, restarting);
        stopSession();
        eligible = info != null && Targets.allowed(info.packageName, info.inputType);
        if (eligible) {
            selection = info.initialSelStart >= 0 && info.initialSelStart != info.initialSelEnd;
            basic = getSharedPreferences(Handset.PREFS, MODE_PRIVATE).getBoolean(Handset.BASIC, false);
            engine.reset(Targets.initial(info.inputType));
        }
    }

    @Override public void onFinishInput() {
        stopSession();
        super.onFinishInput();
    }

    @Override public void onDestroy() {
        stopSession();
        super.onDestroy();
    }

    private void stopSession() {
        eligible = switching = rejected = false;
        handled.clear();
        timer.removeCallbacks(expire);
        if (engine != null) engine.reset(Engine.Mode.KANA);
        conceal();
    }

    private void conceal() {
        timer.removeCallbacks(dismiss);
        handset.hide();
        if (strip != null) strip.setText("");
        if (visible) {
            visible = false;
            setCandidatesViewShown(false);
        }
    }

    @Override public void onWindowHidden() {
        handset.hide();
        visible = false;
        super.onWindowHidden();
    }

    private boolean ready() {
        return eligible && getCurrentInputStarted() && getCurrentInputConnection() != null;
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        if (!ready()) return false;
        if (e.getRepeatCount() > 0) return handled.get(code);
        handled.delete(code);
        if (!Handset.plain(e)) return false;
        if (basic && Handset.corner(code)) return false;
        boolean consumed;
        int digit = Handset.digit(code);
        if (digit >= 0) {
            engine.digit(digit, SystemClock.uptimeMillis());
            consumed = true;
        } else if (code == Handset.HASH) {
            consumed = true; // Short and long press are distinguished on release.
        } else {
            Engine.Key action = Handset.action(code, engine.active());
            consumed = action != null && engine.press(action);
        }
        if (consumed) {
            handled.put(code, true);
            refresh();
        } else if (code == KeyEvent.KEYCODE_BACK) conceal();
        return consumed;
    }

    @Override public boolean onKeyUp(int code, KeyEvent event) {
        if (!handled.get(code)) return false;
        handled.delete(code);
        if (code == Handset.HASH && !event.isCanceled() && ready()) {
            boolean held = event.getEventTime() - event.getDownTime() >= ViewConfiguration.getLongPressTimeout();
            engine.press(held ? Engine.Key.SWITCH : Engine.Key.MODE);
            refresh();
        }
        return true;
    }

    @Override public void onUpdateSelection(int oldStart, int oldEnd, int start, int end,
                                            int composingStart, int composingEnd) {
        super.onUpdateSelection(oldStart, oldEnd, start, end, composingStart, composingEnd);
        selection = start >= 0 && start != end;
        if (!eligible || !engine.active()) return;
        // Never replace a range after the host has moved the caret elsewhere.
        if (start != end || (composingEnd >= 0 && end != composingEnd)) {
            engine.reset(engine.mode());
            timer.removeCallbacks(expire);
            InputConnection c = getCurrentInputConnection();
            if (c != null) c.finishComposingText();
            conceal();
        }
    }

    private void refresh() {
        timer.removeCallbacks(dismiss);
        timer.removeCallbacks(expire);
        if (switching || rejected || !ready()) {
            if (rejected) engine.reset(engine.mode());
            switching = rejected = false;
            conceal();
            return;
        }
        if (engine.expires() > 0) timer.postAtTime(expire, engine.expires());
        if (!engine.active()) timer.postDelayed(dismiss, 2500);
        if (!visible) {
            setCandidatesViewShown(true);
            visible = true;
        }
        if (strip == null) return;
        String center = engine.pending() ? "取消" : engine.active() ? "確定" : "";
        String convert = engine.mode() == Engine.Mode.KANA && engine.active() ? "変換" : "空白";
        boolean nativeGuide = handset.show(getWindow().getWindow(), center, "字種",
                engine.pending() ? "" : convert, "削除", "IME");
        String detail = engine.hint();
        if (!nativeGuide && !engine.active()) {
            detail = engine.mode() == Engine.Mode.LATIN ? "＊ 大小　＃長押し 切替" : "＃ 字種　長押し 切替";
        }
        strip.setText(engine.label() + "  │  " + detail);
    }

    @Override public void compose(String text) {
        InputConnection c = getCurrentInputConnection();
        if (rejected || c == null || !c.setComposingText(text, 1)) rejected = true;
    }

    @Override public void commit(String text) {
        InputConnection c = getCurrentInputConnection();
        if (rejected || c == null || !c.commitText(text, 1)) rejected = true;
    }

    @Override public void deleteOne() {
        InputConnection c = getCurrentInputConnection();
        if (c == null) return;
        if (selection) {
            c.commitText("", 1);
            return;
        }
        CharSequence prefix = c.getTextBeforeCursor(2, 0);
        if (!TextUtils.isEmpty(prefix))
            c.deleteSurroundingText(Character.charCount(Character.codePointBefore(prefix, prefix.length())), 0);
    }

    @Override public void picker() {
        switching = true;
        Offline.picker(this);
    }
}
