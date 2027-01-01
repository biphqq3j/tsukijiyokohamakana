package com.github.biphqq3j.tsukijiyokohamakana;

import android.text.InputType;
import java.util.Locale;

final class Targets {
    private Targets() {}

    static boolean allowed(String pkg, int type) {
        if (pkg == null || pkg.isEmpty() || (type & InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT)
            return false;
        int v = type & InputType.TYPE_MASK_VARIATION;
        if (v == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            v == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD) return false;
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
