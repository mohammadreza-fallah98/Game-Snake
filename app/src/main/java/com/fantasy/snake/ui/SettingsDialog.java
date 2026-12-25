package com.fantasy.snake.ui;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Typeface;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;

import com.fantasy.snake.R;
import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.ItemType;

import java.util.function.IntConsumer;

/** تنظیمات: انتخاب سطح سختی و راهنمای آیتم‌ها. */
public final class SettingsDialog {
    private static final int[] LEVEL_NAMES = {
            R.string.level_1, R.string.level_2, R.string.level_3, R.string.level_4, R.string.level_5};

    private SettingsDialog() {
    }

    public static int levelName(int level) {
        return LEVEL_NAMES[Math.max(1, Math.min(LEVEL_NAMES.length, level)) - 1];
    }

    /** onClosed سطح انتخاب‌شده را می‌گیرد (چه عوض شده باشد چه نه). */
    public static Dialog show(Context context, int currentLevel, IntConsumer onClosed) {
        Context themed = new android.view.ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        float dp = themed.getResources().getDisplayMetrics().density;
        LinearLayout list = new LinearLayout(themed);
        list.setOrientation(LinearLayout.VERTICAL);
        int side = Math.round(22f * dp);
        list.setPadding(side, Math.round(8f * dp), side, Math.round(8f * dp));

        heading(list, R.string.settings_level);
        RadioGroup levels = new RadioGroup(themed);
        int[] ids = new int[Difficulty.values().length];
        for (int i = 0; i < ids.length; i++) {
            RadioButton choice = new RadioButton(themed);
            ids[i] = View.generateViewId();
            choice.setId(ids[i]);
            choice.setText(LEVEL_NAMES[i]);
            choice.setMinHeight(Math.round(48f * dp));
            levels.addView(choice);
        }
        levels.check(ids[currentLevel - 1]);
        list.addView(levels);
        note(list, context.getString(R.string.settings_level_about));

        heading(list, R.string.settings_moves);
        note(list, context.getString(R.string.settings_moves_about));

        heading(list, R.string.settings_guide);
        note(list, rivalLine(context));
        for (ItemType type : ItemType.values()) {
            SpannableStringBuilder line = new SpannableStringBuilder("● ");
            line.setSpan(new ForegroundColorSpan(0xFF000000 | type.color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            int start = line.length();
            line.append(context.getString(ItemText.name(type)));
            line.setSpan(new StyleSpan(Typeface.BOLD), start, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.append("\n").append(context.getString(ItemText.description(type)));
            note(list, line);
        }

        ScrollView scroll = new ScrollView(themed);
        scroll.addView(list);
        return new AlertDialog.Builder(themed)
                .setTitle(R.string.settings_title)
                .setView(scroll)
                .setPositiveButton(R.string.settings_close, null)
                .setOnDismissListener(dialog -> {
                    int chosen = currentLevel;
                    for (int i = 0; i < ids.length; i++) if (levels.getCheckedRadioButtonId() == ids[i]) chosen = i + 1;
                    onClosed.accept(chosen);
                })
                .show();
    }

    private static CharSequence rivalLine(Context context) {
        SpannableStringBuilder line = new SpannableStringBuilder("● ");
        line.setSpan(new ForegroundColorSpan(0xFFFF2A20), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int start = line.length();
        line.append(context.getString(R.string.rival_name));
        line.setSpan(new StyleSpan(Typeface.BOLD), start, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return line.append("\n").append(context.getString(R.string.rival_about));
    }

    private static void heading(LinearLayout list, int text) {
        TextView view = new TextView(list.getContext());
        view.setText(text);
        view.setTextSize(18f);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(0, Math.round(12f * list.getResources().getDisplayMetrics().density), 0, 0);
        list.addView(view);
    }

    private static void note(LinearLayout list, CharSequence text) {
        TextView view = new TextView(list.getContext());
        view.setText(text);
        view.setTextSize(14f);
        view.setPadding(0, Math.round(8f * list.getResources().getDisplayMetrics().density), 0, 0);
        list.addView(view);
    }
}
