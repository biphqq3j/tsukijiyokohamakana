package com.github.biphqq3j.tsukijiyokohamakana;

import java.util.List;
import java.util.Locale;

/** Platform independent. Only the current preedit is retained, never a history. */
final class Engine {
    enum Mode { KANA, LATIN, NUMBER }
    enum Key { MODE, CHANGE, NEXT, PREVIOUS, SPACE, ACCEPT, CANCEL, DELETE, LEFT, RIGHT, SWITCH }
    interface Editor {
        void compose(String text);
        void commit(String text);
        void deleteOne();
        void picker();
    }

    static final long TAP_MS = 850;
    private static final int LIMIT = 48;
    // Selected by explicit key presses only. Each entry is a single BMP character.
    static final String MARKS = "、。！？・…ー〜「」（）『』【】：；／＆％＠＃＊＋－＝※☆♪";
    // Index by first key, then by second key in the order 1..9,0.
    static final String[] PAIRS = {
        "わをん゛゜67890", "あいうえおABCDE", "かきくけこFGHIJ",
        "さしすせそKLMNO", "たちつてとPQRST", "なにぬねのUVWXY",
        "はひふへほZ？！ー／", "まみむめも、。・「」", "や（ゆ）よ＊＃〜：　",
        "らりるれろ12345"
    };
    private static final String[] TAPS = {
        " 0+-=*/()[]{}<>^", ".,?!@_*+-:;/'\"&%$#~|\\`1", "abc2", "def3", "ghi4",
        "jkl5", "mno6", "pqrs7", "tuv8", "wxyz9"
    };
    private static final String[] GROUPS = {
        "あぁ","いぃ","うぅゔ","えぇ","おぉ","やゃ","ゆゅ","よょ","わゎ",
        "かが","きぎ","くぐ","けげ","こご","さざ","しじ","すず","せぜ","そぞ",
        "ただ","ちぢ","つっづ","てで","とど","はばぱ","ひびぴ","ふぶぷ","へべぺ","ほぼぽ"
    };

    private final Editor out;
    private final Lexicon dict;
    private Mode mode = Mode.KANA;
    private int first = -1, tap = -1, count, choice;
    private int mark = -1;
    private long deadline;
    private boolean upper;
    private String reading = "";
    private List<String> options;

    Engine(Editor out, Lexicon dict) {
        this.out = out;
        this.dict = dict;
    }

    Mode mode() { return mode; }
    boolean active() { return first >= 0 || !reading.isEmpty(); }
    boolean converting() { return options != null; }
    boolean choosingMark() { return mark >= 0; }
    boolean pending() { return first >= 0; }
    long expires() { return tap < 0 ? 0 : deadline; }
    String current() { return converting() ? options.get(choice) : reading; }
    String label() {
        if (choosingMark()) return "記号";
        return mode == Mode.KANA ? "かな" : mode == Mode.NUMBER ? "数字" : upper ? "ABC" : "abc";
    }

    String rightSoftKey() {
        if (pending()) return "";
        if (choosingMark()) return "次";
        return mode == Mode.KANA && active() ? "変換" : "空白";
    }

    String preview() {
        if (choosingMark()) return hint();
        if (converting()) return (choice + 1) + "/" + options.size() + "　" + current();
        if (first >= 0) return reading + "  " + first + "→" + PAIRS[first].substring(0, 5);
        if (mode != Mode.KANA || reading.isEmpty()) return hint();
        String candidate = reading.length() == 1 ? "" : dict.suggestion(reading);
        return candidate.isEmpty() ? reading + "　↓変換" : reading + "　↓" + candidate;
    }

    String hint() {
        if (choosingMark()) return current() + "　＊↓ 次　↑ 前　決定 確定";
        if (first >= 0) return first + " → " + PAIRS[first];
        if (converting()) return "↕ " + (choice + 1) + "/" + options.size();
        if (mode == Mode.LATIN && tap >= 0) return current() + "   " + TAPS[tap];
        return mode == Mode.KANA ? (active() ? "↑↓ 変換　決定で確定" : "２打　＊ 記号　＃ 字種")
                : mode == Mode.LATIN ? "連打　＊ 大小　→ 次" : "１打　＃ かな";
    }

    void reset(Mode initial) {
        clear();
        mode = initial;
        upper = false;
    }

    private void clear() {
        first = tap = mark = -1;
        reading = "";
        options = null;
        deadline = 0;
    }

    private void finish() {
        String value = current();
        clear();
        if (!value.isEmpty()) out.commit(value);
    }

    void timeout(long now) {
        if (tap >= 0 && now >= deadline) finish();
    }

    void digit(int d, long now) {
        if (d < 0 || d > 9) throw new IllegalArgumentException();
        timeout(now);
        if (mode == Mode.NUMBER) {
            out.commit(Integer.toString(d));
        } else if (mode == Mode.LATIN) {
            if (tap != d) {
                finish();
                tap = d;
                count = 0;
            } else {
                count = (count + 1) % TAPS[d].length();
            }
            deadline = now + TAP_MS;
            reading = TAPS[d].substring(count, count + 1);
            if (upper) reading = reading.toUpperCase(Locale.ROOT);
            out.compose(reading);
        } else {
            if (converting() || choosingMark()) finish();
            if (first < 0) {
                first = d;
                return;
            }
            char ch = PAIRS[first].charAt((d + 9) % 10);
            first = -1;
            if (ch == '゛' || ch == '゜') {
                modify(ch);
            } else if (ch >= 'ぁ' && ch <= 'ゖ' || ch == 'ー') {
                if (reading.length() >= LIMIT) finish();
                reading += ch;
                out.compose(reading);
            } else {
                finish();
                out.commit(String.valueOf(ch));
            }
        }
    }

    private void modify(char mark) {
        if (reading.isEmpty()) return;
        int last = reading.length() - 1;
        char tail = reading.charAt(last);
        for (String group : GROUPS) {
            int at = group.indexOf(tail);
            if (at < 0) continue;
            int target = (at + 1) % group.length();
            if (mark == '゛') {
                if (group.equals("うぅゔ") || group.equals("つっづ")) target = 2;
                else if ("ぁぃぇぉゃゅょゎ".indexOf(group.charAt(1)) >= 0) return;
                else target = 1;
            } else if (mark == '゜') {
                if ("はひふへほ".indexOf(group.charAt(0)) < 0) return;
                target = 2;
            }
            reading = reading.substring(0, last) + group.charAt(target);
            out.compose(reading);
            return;
        }
    }

    private void stepMark(int direction) {
        mark = (mark + direction + MARKS.length()) % MARKS.length();
        reading = String.valueOf(MARKS.charAt(mark));
        out.compose(reading);
    }

    private void cycle(int direction) {
        if (options == null) {
            options = dict.candidates(reading);
            choice = 0;
        } else {
            choice = (choice + direction + options.size()) % options.size();
        }
        out.compose(current());
    }

    boolean press(Key key) {
        switch (key) {
            case SWITCH:
                finish();
                out.picker();
                break;
            case MODE:
                finish();
                mode = Mode.values()[(mode.ordinal() + 1) % Mode.values().length];
                upper = false;
                break;
            case CHANGE:
                if (first >= 0 || converting()) return true;
                if (mode == Mode.LATIN) {
                    upper = !upper;
                    if (tap >= 0) {
                        reading = upper ? reading.toUpperCase(Locale.ROOT) : reading.toLowerCase(Locale.ROOT);
                        out.compose(reading);
                    }
                } else if (mode == Mode.KANA) {
                    if (!active() || choosingMark()) stepMark(1);
                    else modify('*');
                } else out.commit("*");
                break;
            case PREVIOUS:
            case NEXT:
            case SPACE:
                if (choosingMark()) {
                    stepMark(key == Key.PREVIOUS ? -1 : 1);
                } else if (key == Key.SPACE && (mode != Mode.KANA || !active())) {
                    finish();
                    out.commit(" ");
                } else if (first >= 0) {
                    return true;
                } else if (mode == Mode.KANA && active()) {
                    cycle(key == Key.PREVIOUS ? -1 : 1);
                } else return false;
                break;
            case LEFT:
            case CANCEL:
            case DELETE:
                if (first >= 0) first = -1;
                else if (converting()) {
                    options = null;
                    out.compose(reading);
                } else if (active()) {
                    reading = reading.substring(0, reading.length() - 1);
                    if (reading.isEmpty()) {
                        clear();
                        out.commit("");
                    } else out.compose(reading);
                } else if (key == Key.DELETE) out.deleteOne();
                else return false;
                break;
            case RIGHT:
            case ACCEPT:
                if (!active()) return false;
                if (first >= 0) first = -1;
                else finish();
                break;
            default: return false;
        }
        return true;
    }
}
