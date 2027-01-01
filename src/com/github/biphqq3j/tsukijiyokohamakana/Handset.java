package com.github.biphqq3j.tsukijiyokohamakana;

import android.content.Context;
import android.view.KeyEvent;
import android.view.Window;
import java.lang.reflect.Method;

/** KYF33-specific surface. No vendor library or resource is packaged. */
final class Handset {
    static final String PREFS = "display", BASIC = "basic";
    static final int HASH = KeyEvent.KEYCODE_POUND;
    private Object guide;
    private boolean failed;

    static int digit(int key) {
        if (KeyEvent.KEYCODE_0 <= key && key <= KeyEvent.KEYCODE_9) return key - KeyEvent.KEYCODE_0;
        if (KeyEvent.KEYCODE_NUMPAD_0 <= key && key <= KeyEvent.KEYCODE_NUMPAD_9)
            return key - KeyEvent.KEYCODE_NUMPAD_0;
        return -1;
    }

    static boolean corner(int code) {
        return code >= KeyEvent.KEYCODE_F1 && code <= KeyEvent.KEYCODE_F4
                || code == KeyEvent.KEYCODE_SOFT_LEFT || code == KeyEvent.KEYCODE_SOFT_RIGHT;
    }

    static Engine.Key action(int key, boolean active) {
        switch (key) {
            case KeyEvent.KEYCODE_F1:
            case KeyEvent.KEYCODE_SOFT_LEFT: return Engine.Key.MODE;
            case KeyEvent.KEYCODE_F2:
            case KeyEvent.KEYCODE_SOFT_RIGHT:
            case KeyEvent.KEYCODE_SPACE: return Engine.Key.SPACE;
            case KeyEvent.KEYCODE_F3: return Engine.Key.DELETE;
            case KeyEvent.KEYCODE_F4: return Engine.Key.SWITCH;
            case KeyEvent.KEYCODE_STAR: return Engine.Key.CHANGE;
            case KeyEvent.KEYCODE_DPAD_UP: return Engine.Key.PREVIOUS;
            case KeyEvent.KEYCODE_DPAD_DOWN: return Engine.Key.NEXT;
            case KeyEvent.KEYCODE_DPAD_LEFT: return Engine.Key.LEFT;
            case KeyEvent.KEYCODE_DPAD_RIGHT: return Engine.Key.RIGHT;
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER: return Engine.Key.ACCEPT;
            case KeyEvent.KEYCODE_CLEAR:
            case KeyEvent.KEYCODE_BACK:
            case KeyEvent.KEYCODE_DEL: return active ? Engine.Key.CANCEL : null;
            default: return null;
        }
    }

    static boolean plain(KeyEvent e) {
        return e.hasNoModifiers() && !e.isCanceled();
    }

    boolean show(Window window, String... labels) {
        if (failed || window == null) return false;
        if (window.getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(BASIC, false)) {
            hide();
            return false;
        }
        try {
            if (guide == null) {
                try {
                    guide = Window.class.getMethod("getSoftkeyGuide").invoke(window);
                } catch (NoSuchMethodException absent) {
                    Class<?> bridge = Class.forName("com.nextfp.android.util.NfpSoftkeyGuide");
                    guide = bridge.getMethod("getSoftkeyGuide", Window.class).invoke(null, window);
                }
            }
            if (guide == null) return false;
            Class<?> impl = guide.getClass();
            Method text = impl.getMethod("setText", int.class, CharSequence.class);
            Method enable = impl.getMethod("setEnabled", int.class, boolean.class);
            Method read = impl.getMethod("getText", int.class);
            Method enabled = impl.getMethod("getEnabled", int.class);
            for (int i = 0; i < labels.length; i++) {
                text.invoke(guide, i, labels[i]);
                enable.invoke(guide, i, !labels[i].isEmpty());
            }
            impl.getMethod("show").invoke(guide);
            impl.getMethod("invalidate").invoke(guide);
            for (int i = 0; i < labels.length; i++) {
                if (!labels[i].isEmpty() && (!labels[i].contentEquals((CharSequence) read.invoke(guide, i))
                        || !Boolean.TRUE.equals(enabled.invoke(guide, i)))) {
                    hide();
                    return false;
                }
            }
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            failed = true;
            hide();
            return false;
        }
    }

    void hide() {
        if (guide == null) return;
        try {
            guide.getClass().getMethod("hide").invoke(guide);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            failed = true;
        }
        guide = null;
    }
}
