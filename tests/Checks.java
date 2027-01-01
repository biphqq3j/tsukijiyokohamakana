package com.github.biphqq3j.tsukijiyokohamakana;

import java.io.FileInputStream;
import java.util.Arrays;
import java.util.List;
import android.text.InputType;
import android.view.KeyEvent;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethod;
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
        t.conversion();
        t.marks();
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

    private void conversion() {
        for (boolean small : new boolean[]{true, false}) {
            for (Engine.Key key : new Engine.Key[]{NEXT, PREVIOUS, SPACE}) {
                restart();
                pair(4, 5); pair(1, 3); pair(2, 2); pair(8, 5);
                if (small) ime.press(CHANGE);
                pair(1, 3);
                String original = small ? "とうきょう" : "とうきよう";
                eq(preedit, original);
                check(ime.preview().contains(original));
                eq(ime.preview().contains("東京"), small);
                ime.press(key);
                eq(preedit.equals("東京"), small);
                ime.press(CANCEL); eq(preedit, original);
                ime.press(key); ime.press(RIGHT);
                eq(result.equals("東京"), small);
                ime.press(DELETE);
                check(!ime.active());
            }
        }
        restart();
        pair(2, 1); ime.digit(5, 0);
        check(ime.preview().contains("か"));
        ime.press(DELETE); eq(preedit, "か");
        ime.press(DELETE); eq(preedit, "");
        check(!ime.active());
        deletes = 0;
    }

    private void marks() {
        restart();
        String expected = "、。！？・…ー〜「」（）『』【】：；／＆％＠＃＊＋－＝※☆♪";
        eq(Engine.MARKS, expected);
        for (int i = 0; i < expected.length(); i++) {
            check(ime.press(CHANGE));
            String one = expected.substring(i, i + 1);
            eq(preedit, one);
            check(ime.choosingMark() && ime.active() && !ime.converting());
            check(ime.preview().contains(one));
            eq(result, "");
        }
        eq(ime.expires(), 0L);
        ime.press(NEXT); eq(preedit, "、");
        ime.press(PREVIOUS); eq(preedit, "♪");
        ime.press(SPACE); eq(preedit, "、");
        ime.timeout(5000); eq(preedit, "、");
        ime.press(ACCEPT); eq(result, "、");
        check(!ime.active() && !ime.choosingMark());
        ime.press(CHANGE); ime.press(CHANGE); ime.press(RIGHT);
        eq(result, "、。");
        for (Engine.Key cancel : new Engine.Key[]{LEFT, CANCEL, DELETE}) {
            ime.press(CHANGE); ime.press(NEXT); ime.press(cancel);
            eq(result, "、。"); eq(preedit, ""); eq(deletes, 0);
            check(!ime.active() && !ime.choosingMark());
        }
        restart();
        ime.digit(2, 0); ime.press(CHANGE);
        check(ime.pending() && !ime.choosingMark());
        ime.digit(1, 0); ime.press(CHANGE); eq(preedit, "が");
        ime.press(CHANGE); pair(5, 1);
        ime.press(CHANGE); eq(preedit, "かな");
        ime.press(NEXT); ime.press(CHANGE); eq(preedit, "仮名");
        check(ime.converting() && !ime.choosingMark());
        ime.press(ACCEPT); ime.press(CHANGE);
        eq(ime.rightSoftKey(), "次"); eq(ime.label(), "記号");
        ime.digit(6, 0); check(ime.pending()); eq(result, "仮名、");
        ime.digit(1, 0); ime.press(CHANGE); ime.press(CHANGE); eq(preedit, "ぱ");
        ime.press(ACCEPT); ime.press(CHANGE); ime.press(CHANGE); ime.press(ACCEPT);
        eq(result, "仮名、ぱ。");
        restart();
        ime.press(CHANGE); ime.press(MODE); eq(result, "、");
        ime.press(CHANGE); ime.digit(2, 0); eq(preedit, "A");
        ime.press(MODE); ime.press(CHANGE); eq(result, "、A*");
        restart();
        int before = pickers;
        ime.press(CHANGE); ime.press(SWITCH); eq(result, "、"); eq(pickers, before + 1);
        ime.press(CHANGE); restart(); check(!ime.choosingMark());
        ime.press(CHANGE); eq(preedit, "、");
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
        int multi = text | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
        int done = EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_ENTER_ACTION;
        check(Targets.useExtract(multi | InputType.TYPE_TEXT_FLAG_AUTO_CORRECT, done, Targets.AUTO, 0));
        check(Targets.useExtract(multi, 0, Targets.AUTO, InputMethod.SHOW_FORCED));
        check(!Targets.useExtract(multi, 0, Targets.AUTO, 0));
        check(!Targets.useExtract(multi, done, Targets.INLINE, InputMethod.SHOW_FORCED));
        check(!Targets.useExtract(text, EditorInfo.IME_ACTION_SEARCH, Targets.AUTO, 0));
        Targets.ReturnGuard exit = new Targets.ReturnGuard();
        check(!exit.returned());
        exit.close(note, 8, 50);
        exit.start(note, 8, 100);
        check(exit.returned() && exit.hold(125));
        check(!exit.hold(1300));
        exit.resume();
        check(!exit.returned());
        exit.close(note, 8, 50);
        exit.start(note, 9, 55);
        check(!exit.returned());
        exit.close(note, 8, 50);
        exit.start("different.app", 8, 55);
        check(!exit.returned());
        exit.close(note, 8, 50);
        exit.start(note, 8, 1300);
        check(!exit.returned());
        check(Targets.useExtract(text, 0, Targets.EXTRACT, 0));
        for (int flag : new int[]{EditorInfo.IME_FLAG_NO_EXTRACT_UI, EditorInfo.IME_FLAG_NO_FULLSCREEN}) {
            check(!Targets.useExtract(multi, flag | done, Targets.EXTRACT, InputMethod.SHOW_FORCED));
        }
        check(Targets.allowed("example.document", multi));
        check(Targets.allowed("unsigned.notes", multi));
        check(Targets.allowed("app.search", text | InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT));
        eq(Targets.initial(text | InputType.TYPE_TEXT_VARIATION_URI), Engine.Mode.LATIN);
        eq(Targets.initial(text | InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS), Engine.Mode.LATIN);
        check(Targets.allowed(note, text));
        check(Targets.allowed(note, text | InputType.TYPE_TEXT_FLAG_MULTI_LINE));
        eq(Targets.initial(text | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS), Engine.Mode.LATIN);
        for (int field : new int[]{InputType.TYPE_NULL, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_NUMBER,
                InputType.TYPE_CLASS_DATETIME, text | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                text | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                text | InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD}) {
            check(!Targets.allowed(note, field));
            check(!Targets.useExtract(field, done, Targets.EXTRACT, InputMethod.SHOW_FORCED));
        }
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
            check(!Handset.resumesInput(code));
        }
        check(Handset.resumesInput(KeyEvent.KEYCODE_STAR));
        check(Handset.resumesInput(KeyEvent.KEYCODE_POUND));
        check(Handset.resumesInput(KeyEvent.KEYCODE_2));
        check(!Handset.resumesInput(KeyEvent.KEYCODE_BACK));
        check(!Handset.resumesInput(KeyEvent.KEYCODE_DPAD_CENTER));
        eq(Handset.action(KeyEvent.KEYCODE_STAR, false), CHANGE);
        eq(Handset.action(KeyEvent.KEYCODE_STAR, true), CHANGE);
        check(Handset.action(KeyEvent.KEYCODE_BACK, false) == null);
        eq(Handset.action(KeyEvent.KEYCODE_BACK, true), CANCEL);
        eq(Handset.action(KeyEvent.KEYCODE_CLEAR, false), DELETE);
        eq(Handset.action(KeyEvent.KEYCODE_BACK, false, "KYF33", 355), DELETE);
        eq(Handset.action(KeyEvent.KEYCODE_BACK, true, "KYF33", 355), CANCEL);
        check(Handset.action(KeyEvent.KEYCODE_BACK, false, "KYF33", 0) == null);
        check(Handset.localKeys("KYF33", true, false));
        check(!Handset.localKeys("KYF33", false, false));
        check(!Handset.localKeys("KYF33", true, true));
        check(!Handset.localKeys("other", true, false));
        for (int key : new int[]{KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER}) {
            check(Handset.closeEditor(key, false, true));
            check(!Handset.closeEditor(key, true, true));
            check(!Handset.closeEditor(key, false, false));
        }
        check(!Handset.closeEditor(KeyEvent.KEYCODE_DPAD_RIGHT, false, true));
        check(!Handset.closeEditor(KeyEvent.KEYCODE_CALL, false, true));
        check(Handset.action(KeyEvent.KEYCODE_BACK, false, "KYF33", 158) == null);
        check(Handset.action(KeyEvent.KEYCODE_BACK, false, "generic", 0) == null);
        check(Handset.action(KeyEvent.KEYCODE_BACK, false, "generic", 355) == null);
        check(Handset.action(KeyEvent.KEYCODE_CALL, false, "KYF33", 355) == null);
        check(Handset.action(KeyEvent.KEYCODE_ENDCALL, false, "KYF33", 355) == null);
        eq(Handset.eraseUnits("東京", 2), 1);
        eq(Handset.eraseUnits("𠮟", 2), 2);
        eq(Handset.eraseUnits(null, 0), 0);
        eq(Handset.eraseUnits("", 0), 0);
        eq(Handset.eraseUnits("", 1), 1);
        eq(Handset.eraseUnits(null, 1), 1);
        eq(Handset.eraseUnits(null, -1), 1);
        eq(Handset.action(KeyEvent.KEYCODE_F4, false), SWITCH);
        eq(Handset.action(KeyEvent.KEYCODE_F1, false), MODE);
    }

    private void words() {
        eq(dictionary.candidates("とうきょう").get(0), "東京");
        // A large kana stays large unless the user explicitly changes it.
        for (String[] pair : new String[][]{
                {"とうきよう", "東京"}, {"きようと", "京都"},
                {"にゆうりよく", "入力"}, {"しやしん", "写真"}}) {
            check(!dictionary.suggestion(pair[0]).equals(pair[1]));
            check(!dictionary.candidates(pair[0]).contains(pair[1]));
            check(dictionary.candidates(pair[0]).contains(pair[0]));
        }
        eq(dictionary.candidates("とうきょうと").get(0), "東京都");
        eq(dictionary.candidates("とうきょうえき").get(0), "東京駅");
        eq(dictionary.candidates("とうきょうとしぶやく").get(0), "東京都渋谷区");
        eq(dictionary.candidates("おおさかふ").get(0), "大阪府");
        eq(dictionary.candidates("さっぽろし").get(0), "札幌市");
        eq(dictionary.candidates("かながわけんよこはまし").get(0), "神奈川県横浜市");
        eq(dictionary.candidates("にゅうりょく").get(0), "入力");
        eq(dictionary.candidates("じゅくご").get(0), "熟語");
        eq(dictionary.candidates("けいたいでんわ").get(0), "携帯電話");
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
