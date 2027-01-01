package com.github.biphqq3j.tsukijiyokohamakana;

import android.inputmethodservice.InputMethodService;
import android.inputmethodservice.ExtractEditText;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.SparseBooleanArray;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

/** Hardware IME. Own only matching down/up pairs in an eligible text editor. */
public final class KanaService extends InputMethodService implements Engine.Editor {
    private final Handler timer = new Handler();
    private final SparseBooleanArray handled = new SparseBooleanArray();
    private final Handset handset = new Handset();
    private final Targets.ReturnGuard exit = new Targets.ReturnGuard();
    private Engine engine;
    private TextView strip;
    private ExtractEditText edit;
    private int display, showFlags;
    private boolean extractUnavailable, buffered;
    private boolean editorComposing;
    private int closeOnRelease = KeyEvent.KEYCODE_UNKNOWN;
    private boolean localKeys;
    private boolean eligible, switching, rejected, basic;
    private final Runnable checkExtract = () -> {
        if (isFullscreenMode() && edit != null && !edit.isEnabled()) {
            // Some custom editors refuse extraction. Keep the inline candidate strip.
            extractUnavailable = true;
            updateFullscreenMode();
            updateInputViewShown();
        }
        if (ready() && isInputViewShown()) {
            routeKeys(Handset.localKeys(Build.MODEL, isExtractViewShown(), basic));
            if (!engine.active()) showDone();
        }
    };
    private int cursor, anchor;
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

    private boolean expanded() {
        EditorInfo info = getCurrentInputEditorInfo();
        return eligible && !exit.returned() && info != null && !extractUnavailable
                && Targets.useExtract(info.inputType, info.imeOptions, display, showFlags);
    }

    @Override public boolean onShowInputRequested(int flags, boolean configChange) {
        if (!eligible || exit.hold(SystemClock.uptimeMillis())) return false;
        exit.resume();
        showFlags = flags;
        return true;
    }

    @Override public boolean onEvaluateFullscreenMode() { return expanded(); }
    @Override public boolean onEvaluateInputViewShown() { return eligible && !exit.returned(); }

    @Override public View onCreateExtractTextView() {
        // Android supplies updates and selection changes from the active InputConnection.
        // No action/submit button, and no software keypad.
        edit = new ExtractEditText(this);
        edit.setId(android.R.id.inputExtractEditText);
        edit.setTextSize(18);
        edit.setTextColor(0xff111111);
        edit.setBackgroundColor(0xffffffff);
        edit.setGravity(Gravity.TOP | Gravity.START);
        edit.setSaveEnabled(false);
        int inset = Math.round(10 * getResources().getDisplayMetrics().density);
        edit.setPadding(inset, inset, inset, inset);
        return edit;
    }

    @Override public void onStartInputView(EditorInfo info, boolean restarting) {
        super.onStartInputView(info, restarting);
        timer.post(checkExtract);
    }

    // Some editors act on Clear before they forward BACK to the IME. Only
    // during full-screen editing let the IME window receive physical keys.
    // ALT_FOCUSABLE_IM keeps the original app as the input target.
    private void routeKeys(boolean local) {
        if (localKeys == local) return;
        localKeys = local;
        Window window = getWindow().getWindow();
        getWindow().setOnKeyListener(local ? (dialog, code, event) -> {
            if (!localKeys || !ready() || !isExtractViewShown()) return false;
            if (event.getAction() == KeyEvent.ACTION_DOWN) return onKeyDown(code, event);
            if (event.getAction() == KeyEvent.ACTION_UP) return onKeyUp(code, event);
            return false;
        } : null);
        int unfocused = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
        int separate = WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM;
        window.setFlags(local ? separate : unfocused, unfocused | separate);
    }

    private void showDone() {
        if (strip == null || !isInputViewShown() || !isExtractViewShown()) return;
        String marks = engine.mode() == Engine.Mode.KANA ? "　＊ 記号" : "";
        strip.setText(engine.label() + marks + "　決定 終了　クリア 削除");
        strip.setVisibility(View.VISIBLE);
        handset.show(getWindow().getWindow(), "終了", "字種", "空白", "削除", "IME");
    }

    @Override public void onFinishInputView(boolean finishingInput) {
        timer.removeCallbacks(checkExtract);
        routeKeys(false);
        super.onFinishInputView(finishingInput);
    }

    @Override public View onCreateInputView() {
        strip = new TextView(this);
        strip.setVisibility(View.GONE);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setSingleLine();
        strip.setEllipsize(TextUtils.TruncateAt.START);
        strip.setTextSize(14);
        strip.setTextColor(0xff111111);
        strip.setBackgroundColor(0xffededed);
        int pad = Math.round(6 * getResources().getDisplayMetrics().density);
        strip.setPadding(pad * 2, pad, pad, pad);
        return strip;
    }

    @Override public void onStartInput(EditorInfo info, boolean restarting) {
        super.onStartInput(info, restarting);
        stopSession();
        eligible = info != null && Targets.allowed(info.packageName, info.inputType);
        if (info != null) exit.start(info.packageName, info.fieldId, SystemClock.uptimeMillis());
        if (eligible) {
            cursor = info.initialSelEnd;
            anchor = info.initialSelStart;
            SharedPreferences prefs = getSharedPreferences(Handset.PREFS, MODE_PRIVATE);
            basic = prefs.getBoolean(Handset.BASIC, false);
            display = prefs.getInt(Handset.DISPLAY, Targets.AUTO);
            engine.reset(Targets.initial(info.inputType));
        }
        if (isFullscreenMode() && !expanded()) updateFullscreenMode();
        if (!onEvaluateInputViewShown() && isInputViewShown()) updateInputViewShown();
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
        routeKeys(false);
        closeOnRelease = KeyEvent.KEYCODE_UNKNOWN;
        eligible = switching = rejected = buffered = editorComposing = extractUnavailable = false;
        showFlags = 0;
        timer.removeCallbacks(checkExtract);
        if (edit != null) {
            edit.startInternalChanges();
            try { edit.setText(""); } finally { edit.finishInternalChanges(); }
        }
        handled.clear();
        timer.removeCallbacks(expire);
        if (engine != null) engine.reset(Engine.Mode.KANA);
        conceal();
    }

    private void conceal() {
        timer.removeCallbacks(dismiss);
        handset.hide();
        if (strip != null) {
            strip.setText("");
            strip.setVisibility(View.GONE);
        }
    }

    @Override public void onWindowHidden() {
        routeKeys(false);
        conceal();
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
        if (exit.returned()) {
            // Navigation, Clear and application shortcuts belong to the host again.
            if (!Handset.resumesInput(code)) return false;
            exit.resume();
        }
        if (basic && Handset.corner(code)) return false;
        if (Handset.closeEditor(code, engine.active(), isInputViewShown() && isExtractViewShown())) {
            closeOnRelease = code;
            handled.put(code, true);
            return true;
        }
        if (engine.active() && (code == KeyEvent.KEYCODE_TAB ||
                (engine.mode() == Engine.Mode.LATIN &&
                (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_DOWN)))) {
            engine.press(Engine.Key.ACCEPT);
            refresh();
            return false;
        }
        boolean consumed;
        int digit = Handset.digit(code);
        if (digit >= 0) {
            engine.digit(digit, SystemClock.uptimeMillis());
            consumed = true;
        } else if (code == Handset.HASH) {
            consumed = true; // Short and long press are distinguished on release.
        } else {
            Engine.Key action = Handset.action(code, engine.active(), Build.MODEL, e.getScanCode());
            if (action == Engine.Key.DELETE && code == KeyEvent.KEYCODE_BACK) {
                // A physical Clear should navigate only when there is nothing to erase.
                consumed = erase();
                if (!consumed && localKeys) {
                    closeOnRelease = code;
                    handled.put(code, true);
                    return true;
                }
            } else {
                consumed = action != null && engine.press(action);
            }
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
        if (code == closeOnRelease) {
            closeOnRelease = KeyEvent.KEYCODE_UNKNOWN;
            if (!event.isCanceled() && ready()) {
                EditorInfo info = getCurrentInputEditorInfo();
                if (info != null) exit.close(info.packageName, info.fieldId, SystemClock.uptimeMillis());
                conceal();
                requestHideSelf(0);
            }
            return true;
        }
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
        anchor = start;
        cursor = end;
        if (!eligible || !engine.active()) return;
        // Never replace a range after the host has moved the caret elsewhere.
        if (start != end || (composingEnd >= 0 && end != composingEnd)) {
            engine.reset(engine.mode());
            editorComposing = false;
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
            boolean restore = switching && ready() && isExtractViewShown();
            if (rejected) engine.reset(engine.mode());
            switching = rejected = false;
            conceal();
            if (restore) showDone();
            return;
        }
        // Using an input view reserves one line in resize-aware editors. A candidate-only
        // window can overlap bottom fields or stay hidden after an app switch.
        if (!isInputViewShown()) {
            // A window created directly after an IME switch can still be hidden by
            // system insets. Announce the request through the API 22 IME token too.
            InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            manager.showSoftInputFromInputMethod(getWindow().getWindow().getAttributes().token, 0);
            showWindow(true);
        } else if (expanded() && !isFullscreenMode()) updateFullscreenMode();
        if (engine.expires() > 0) timer.postAtTime(expire, engine.expires());
        if (!engine.active()) {
            if (isExtractViewShown()) {
                showDone();
                return;
            }
            timer.postDelayed(dismiss, 2500);
        }
        if (strip == null) return;
        strip.setVisibility(View.VISIBLE);
        String center = engine.pending() ? "取消" : engine.active() ? "確定" : "";
        boolean nativeGuide = handset.show(getWindow().getWindow(), center, "字種",
                engine.rightSoftKey(), "削除", "IME");
        String detail = engine.preview();
        if (!nativeGuide && !engine.active()) {
            detail = engine.mode() == Engine.Mode.KANA ? "＊ 記号　＃ 字種　長押し 切替"
                    : engine.mode() == Engine.Mode.LATIN ? "＊ 大小　＃長押し 切替" : "＃ 字種　長押し 切替";
        }
        strip.setText(engine.label() + "　" + detail);
    }

    @Override public void compose(String text) {
        InputConnection c = getCurrentInputConnection();
        if (buffered || rejected || c == null) return;
        // Keep a selection intact if the user only previews a mark and cancels.
        if (engine.choosingMark() && !editorComposing && hasSelection()) return;
        if (c.setComposingText(text, 1)) {
            editorComposing = true;
        } else {
            // Do not discard the user's reading on editors that only support commitText.
            buffered = true;
        }
    }

    @Override public void commit(String text) {
        InputConnection c = getCurrentInputConnection();
        if (text.isEmpty() && !editorComposing) return;
        if (rejected || c == null || !c.commitText(text, 1)) rejected = true;
        editorComposing = false;
    }

    @Override public void deleteOne() { erase(); }

    private boolean hasSelection() {
        return anchor >= 0 && cursor >= 0 && anchor != cursor;
    }

    private boolean erase() {
        InputConnection c = getCurrentInputConnection();
        if (c == null) return false;
        if (hasSelection()) {
            c.commitText("", 1);
            return true;
        }
        CharSequence prefix = c.getTextBeforeCursor(2, 0);
        // Some editors supply selection/extracted updates but no surrounding text.
        // Never interpret a failed read as a request to leave a non-empty field.
        if (TextUtils.isEmpty(prefix) && isExtractViewShown() && edit != null) {
            int end = edit.getSelectionEnd();
            if (end > 0 && end <= edit.length())
                prefix = edit.getText().subSequence(Math.max(0, end - 2), end);
        }
        int units = Handset.eraseUnits(prefix, cursor);
        if (units == 0) return false;
        c.deleteSurroundingText(units, 0);
        return true;
    }

    @Override public void picker() {
        switching = true;
        Offline.picker(this);
    }
}
