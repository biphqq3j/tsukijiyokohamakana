package com.github.biphqq3j.tsukijiyokohamakana;

import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethod;
import java.util.Locale;

final class Targets {
    static final int AUTO = 0, EXTRACT = 1, INLINE = 2;
    private Targets() {}

    /** Ignore an immediate request to reopen the same editor as it regains focus. */
    static final class ReturnGuard {
        private String owner;
        private int field;
        private long until;

        void close(String pkg, int id, long now) {
            owner = pkg;
            field = id;
            until = now + 1200;
        }

        void start(String pkg, int id, long now) {
            if (!hold(now) || !owner.equals(pkg) || field != id) resume();
        }

        boolean hold(long now) { return returned() && now < until; }
        boolean returned() { return owner != null; }
        void resume() { owner = null; }
    }

    /** Only for eligible editors. Configuration is independent of app identity. */
    static boolean useExtract(int type, int options, int setting, int showFlags) {
        if (!text(type) || setting == INLINE ||
                (options & (EditorInfo.IME_FLAG_NO_FULLSCREEN | EditorInfo.IME_FLAG_NO_EXTRACT_UI)) != 0)
            return false;
        if (setting == EXTRACT) return true;
        boolean document = (type & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0;
        boolean forced = (showFlags & InputMethod.SHOW_FORCED) != 0;
        boolean done = (options & EditorInfo.IME_MASK_ACTION) == EditorInfo.IME_ACTION_DONE;
        return document && (forced || done);
    }

    private static boolean text(int type) {
        if ((type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false;
        int v = type & InputType.TYPE_MASK_VARIATION;
        return v != InputType.TYPE_TEXT_VARIATION_PASSWORD &&
                v != InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD &&
                v != InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
    }

    static boolean allowed(String pkg, int type) {
        if (pkg == null || pkg.isEmpty() || !text(type)) return false;
        for (String part : pkg.toLowerCase(Locale.ROOT).split("\\.")) {
            if (part.contains("dialer") || part.contains("incall") || part.contains("emergency")
                    || part.equals("phone") || part.equals("telecom") || part.equals("telephony")
                    || part.equals("contacts") || part.startsWith("launcher") || part.equals("home")
                    || part.equals("systemui") || part.equals("keyguard")) return false;
        }
        return true;
    }

    static Engine.Mode initial(int type) {
        int v = type & InputType.TYPE_MASK_VARIATION;
        return v == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
                || v == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                || v == InputType.TYPE_TEXT_VARIATION_URI
                ? Engine.Mode.LATIN : Engine.Mode.KANA;
    }
}
