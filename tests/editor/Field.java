package local.offline.editor;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputConnectionWrapper;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Standalone, offline editor. No submit button, storage, log, or injected input. */
public final class Field extends Activity {
    private EditText reopen;

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused && reopen != null) {
            InputMethodManager ime = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            ime.restartInput(reopen);
            ime.showSoftInput(reopen, InputMethodManager.SHOW_FORCED);
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        String kind = getIntent().getStringExtra("kind");
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        TextView label = new TextView(this);
        label.setText("Editor / " + kind);
        root.addView(label);
        EditText field = new EditText(this) {
            @Override public InputConnection onCreateInputConnection(EditorInfo info) {
                InputConnection ic = super.onCreateInputConnection(info);
                if (ic == null || !"commitOnly".equals(kind)) return ic;
                return new InputConnectionWrapper(ic, false) {
                    @Override public boolean setComposingText(CharSequence value, int cursor) {
                        return false;
                    }
                };
            }
        };
        int type = InputType.TYPE_CLASS_TEXT;
        int options = EditorInfo.IME_ACTION_UNSPECIFIED;
        switch (kind == null ? "" : kind) {
            case "reopen":
            case "document":
            case "inline":
                type |= InputType.TYPE_TEXT_FLAG_AUTO_CORRECT | InputType.TYPE_TEXT_FLAG_MULTI_LINE;
                options = EditorInfo.IME_FLAG_NO_ENTER_ACTION | EditorInfo.IME_ACTION_DONE;
                if ("inline".equals(kind)) options |= EditorInfo.IME_FLAG_NO_EXTRACT_UI;
                break;
            case "multi": type |= InputType.TYPE_TEXT_FLAG_MULTI_LINE; break;
            case "search": options = EditorInfo.IME_ACTION_SEARCH; break;
            case "email": type |= InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS; break;
            case "url": type |= InputType.TYPE_TEXT_VARIATION_URI; break;
            case "web": type |= InputType.TYPE_TEXT_VARIATION_WEB_EDIT_TEXT; break;
        }
        field.setInputType(type);
        field.setImeOptions(options);
        field.setSaveEnabled(false);
        field.setHint("Input");
        root.addView(field);
        if ("transfer".equals(kind)) {
            EditText second = new EditText(this);
            second.setHint("Second");
            second.setSaveEnabled(false);
            root.addView(second);
        }
        setContentView(root);
        if ("reopen".equals(kind)) reopen = field;
        field.requestFocus();
    }
}
