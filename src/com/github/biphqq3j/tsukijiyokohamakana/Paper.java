package com.github.biphqq3j.tsukijiyokohamakana;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** One vertical focus order. All guidance is available without touch. */
abstract class Paper extends Activity {
    static final int INK = 0xff161616, MUTED = 0xff595959, WHITE = 0xffffffff, LINE = 0xffd9d9d9;
    LinearLayout content;
    final Handset guide = new Handset();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setFocusable(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(content);
        setContentView(scroll);
    }

    int dp(int value) { return Math.round(getResources().getDisplayMetrics().density * value); }

    TextView label(String text, int size, int ink, int vPad) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(ink);
        view.setTextSize(size);
        view.setPadding(dp(12), dp(vPad), dp(12), dp(vPad));
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    void title(String heading) {
        TextView name = label(heading, 18, INK, 9);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        content.addView(name);
        divider();
    }

    void divider() {
        View line = new View(this);
        line.setBackgroundColor(LINE);
        content.addView(line, -1, 1);
    }

    TextView row(String text, View.OnClickListener listener) {
        TextView item = label(text, 16, INK, 8);
        item.setMinHeight(dp(42));
        item.setFocusable(true);
        item.setOnClickListener(listener);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_pressed}, new ColorDrawable(0xffafc8e5));
        bg.addState(new int[]{android.R.attr.state_focused}, new ColorDrawable(0xffd4e6fc));
        bg.addState(new int[]{}, new ColorDrawable(WHITE));
        item.setBackground(bg);
        content.addView(item);
        divider();
        return item;
    }

    @Override protected void onPause() {
        guide.hide();
        super.onPause();
    }
}
