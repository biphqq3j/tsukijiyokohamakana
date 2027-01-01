package com.github.biphqq3j.tsukijiyokohamakana;

import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import android.text.InputType;
import android.view.KeyEvent;
import static com.github.biphqq3j.tsukijiyokohamakana.Engine.Key.*;

/** In-memory only. No connected device, telephony stack or Android event injection. */
public final class Checks implements Engine.Editor {
    private final Lexicon dictionary = new Lexicon();
    private final Engine ime = new Engine(this, dictionary);
    private String preedit = "", result = "";
    private int checks, pickers, deletes;

    public static void main(String[] args) throws Exception {
        Checks t = new Checks();
        t.dictionary.read(new FileInputStream("assets/words.txt"));
        t.dictionary.read(new FileInputStream("assets/joyo.txt"));
        t.kana();
        t.latin();
        t.targets();
        t.keys();
        t.words();
        System.out.println(t.checks + " assertions passed");
    }

    @Override public void compose(String text) { preedit = text; }
    @Override public void commit(String text) { preedit = ""; result += text; }
    @Override public void picker() { pickers++; }
    @Override public void deleteOne() { deletes++; }

    private void check(boolean ok) { if (!ok) throw new AssertionError(); checks++; }
    private void eq(Object actual, Object expected) {
        if (!expected.equals(actual)) throw new AssertionError(actual + " != " + expected);
        checks++;
    }
    private void restart() {
        ime.reset(Engine.Mode.KANA);
        result = preedit = "";
    }
    private void pair(int row, int column) {
        ime.digit(row, 0);
        check(ime.pending());
        ime.digit(column, 0);
        check(!ime.pending());
    }

    private void kana() {
        for (int row = 0; row < 10; row++) {
            eq(Engine.PAIRS[row].length(), 10);
            for (int column = 0; column < 10; column++) {
                restart();
                pair(row, column);
                char expected = Engine.PAIRS[row].charAt((column + 9) % 10);
                ime.press(ACCEPT);
                eq(result, "゛゜".indexOf(expected) >= 0 ? "" : String.valueOf(expected));
            }
        }
        restart();
        pair(2, 1); pair(5, 1);
        eq(preedit, "かな");
        check(ime.press(NEXT)); eq(preedit, "仮名");
        check(ime.press(CANCEL)); eq(preedit, "かな");
        ime.press(SPACE); ime.press(PREVIOUS); eq(preedit, "かな");
        ime.press(PREVIOUS); eq(preedit, "カナ"); ime.press(NEXT); ime.press(NEXT);
        ime.press(ACCEPT); eq(result, "仮名");
        check(!ime.press(ACCEPT)); check(!ime.press(CANCEL));
        check(!ime.press(LEFT)); check(!ime.press(RIGHT));
        check(!ime.press(NEXT)); check(!ime.press(PREVIOUS));
        restart();
        pair(2, 1); pair(0, 4); pair(6, 1); pair(0, 5);
        pair(4, 3); ime.press(CHANGE); pair(8, 1); ime.press(CHANGE);
        pair(0, 3); pair(6, 9);
        eq(preedit, "がぱっゃんー");
        ime.digit(5, 0); ime.press(DELETE); eq(preedit, "がぱっゃんー");
        ime.press(LEFT); eq(preedit, "がぱっゃん");
        ime.press(SWITCH); eq(pickers, 1); eq(result, "がぱっゃん");
        ime.press(DELETE); eq(deletes, 1);
        restart();
        pair(6, 3); ime.press(CHANGE); eq(preedit, "ぶ");
        ime.press(CHANGE); eq(preedit, "ぷ"); ime.press(CHANGE); eq(preedit, "ふ");
        ime.press(CANCEL); check(!ime.active()); eq(preedit, ""); eq(result, "");
        pair(2, 1); pair(5, 1); ime.press(NEXT); pair(2, 1);
        eq(result, "仮名"); eq(preedit, "か");
        ime.press(MODE); eq(result, "仮名か"); eq(ime.mode(), Engine.Mode.LATIN);
        restart();
        for (int n = 0; n < 50; n++) pair(5, 1);
        eq(result.length(), 48); eq(preedit, "なな");
    }

    private void latin() {
        restart();
        ime.press(MODE);
        ime.digit(2, 0); eq(preedit, "a");
        ime.digit(2, 20); eq(preedit, "b");
        ime.digit(3, 30); eq(result, "b"); eq(preedit, "d");
        ime.press(RIGHT); ime.digit(3, 50);
        ime.press(CHANGE); eq(preedit, "D");
        ime.timeout(49 + Engine.TAP_MS); eq(result, "bd");
        ime.timeout(50 + Engine.TAP_MS); eq(result, "bdD");
        ime.digit(7, 2000); ime.digit(7, 3000); eq(result, "bdDP");
        ime.press(SPACE); eq(result, "bdDPP ");
        ime.press(MODE); eq(ime.mode(), Engine.Mode.NUMBER);
        ime.digit(5, 0); eq(result, "bdDPP 5");
        ime.press(MODE); eq(ime.mode(), Engine.Mode.KANA);
        ime.press(MODE); ime.digit(4, 0); restart();
        ime.timeout(Engine.TAP_MS); eq(result, ""); check(!ime.active());
        for (int d = 2; d <= 9; d++) {
            restart(); ime.press(MODE);
            String chars = new String[]{"abc","def","ghi","jkl","mno","pqrs","tuv","wxyz"}[d-2];
            for (int i = 0; i < chars.length(); i++) {
                ime.digit(d, i);
                eq(preedit, chars.substring(i, i+1));
            }
        }
    }

    private void targets() {
        int text = InputType.TYPE_CLASS_TEXT;
        String note = "example.notepad";
        check(Targets.allowed(note, text));
        check(Targets.allowed(note, text | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        eq(Targets.initial(text | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS), Engine.Mode.LATIN);
        for (int field : new int[]{InputType.TYPE_NULL, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_NUMBER,
                InputType.TYPE_CLASS_DATETIME, text | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                text | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                text | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD}) check(!Targets.allowed(note, field));
        for (String pkg : Arrays.asList(null, "", "com.android.phone", "com.example.dialer",
                "com.example.incallui", "com.android.server.telecom", "example.EmergencyDialer",
                "com.android.systemui", "com.android.contacts", "android.launcher3"))
            check(!Targets.allowed(pkg, text));
    }

    private void keys() {
        for (int code : new int[]{KeyEvent.KEYCODE_CALL, KeyEvent.KEYCODE_ENDCALL,
                KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_POWER,
                KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_CAMERA,
                KeyEvent.KEYCODE_HEADSETHOOK, KeyEvent.KEYCODE_CONTACTS, KeyEvent.KEYCODE_APP_SWITCH}) {
            check(Handset.action(code, true) == null && Handset.action(code, false) == null);
            check(Handset.digit(code) < 0 && code != Handset.HASH);
        }
        check(Handset.action(KeyEvent.KEYCODE_BACK, false) == null);
        eq(Handset.action(KeyEvent.KEYCODE_BACK, true), CANCEL);
        eq(Handset.action(KeyEvent.KEYCODE_F4, false), SWITCH);
        eq(Handset.action(KeyEvent.KEYCODE_F1, false), MODE);
    }

    private void words() {
        eq(dictionary.candidates("にほんご").get(0), "日本語");
        eq(dictionary.candidates("きょうははれ").get(0), "今日は晴れ");
        eq(dictionary.candidates("つきじよこはまかな").get(0), "築地横浜かな");
        eq(dictionary.candidates("きょうと").get(0), "京都");
        eq(dictionary.candidates("ぬぬ"), Arrays.asList("ヌヌ", "ぬぬ"));
        check(dictionary.candidates("こう").contains("港"));
        List<String> hashi = dictionary.candidates("はし");
        check(hashi.contains("橋") && hashi.contains("箸"));
        check(dictionary.candidates("いっぱん").contains("一般"));
        check(dictionary.candidates("たべる").contains("食べる"));
    }
}
