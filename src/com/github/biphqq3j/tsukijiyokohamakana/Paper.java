package com.github.biphqq3j.tsukijiyokohamakana;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Compact, single-column focus order at 320 dp. */
abstract class Paper extends Activity {
    static final int INK = 0xff163e40, RED = 0xffaa4026, CREAM = 0xfffaf5e8, MUTED = 0xff456565;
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

    TextView label(String text, int size, int ink, int bg, int vPad) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(ink);
        view.setBackgroundColor(bg);
        view.setTextSize(size);
        view.setPadding(dp(14), dp(vPad), dp(14), dp(vPad));
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    void title(String heading, String sub) {
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(14), dp(12), dp(8), dp(12));
        head.setBackgroundColor(INK);
        ImageView icon = new ImageView(this);
        icon.setImageResource(R.drawable.line);
        head.addView(icon, dp(48), dp(48));
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        TextView name = label(heading, 21, CREAM, INK, 0);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        column.addView(name);
        column.addView(label(sub, 12, 0xffdfd8be, INK, 0));
        head.addView(column);
        content.addView(head);
    }

    TextView row(String text, View.OnClickListener listener) {
        TextView item = label(text, 16, INK, CREAM, 9);
        item.setMinHeight(dp(44));
        item.setFocusable(true);
        item.setOnClickListener(listener);
        int[][] states = {{android.R.attr.state_pressed}, {android.R.attr.state_focused}, {}};
        StateListDrawable bg = new StateListDrawable();
        bg.addState(states[0], new ColorDrawable(INK));
        bg.addState(states[1], new ColorDrawable(RED));
        bg.addState(states[2], new ColorDrawable(CREAM));
        item.setBackground(bg);
        item.setTextColor(new ColorStateList(states, new int[]{CREAM, CREAM, INK}));
        content.addView(item);
        content.addView(new View(this), -1, dp(1));
        View divider = content.getChildAt(content.getChildCount() - 1);
        divider.setBackgroundColor(0xffded7c5);
        return item;
    }

    @Override protected void onPause() {
        guide.hide();
        super.onPause();
    }
}
