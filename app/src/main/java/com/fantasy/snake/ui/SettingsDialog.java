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
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import com.fantasy.snake.R;
import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.ItemType;

import java.text.NumberFormat;

/** تنظیمات: انتخاب سطح سختی و راهنمای آیتم‌ها. */
public final class SettingsDialog {
    private static final int[] LEVEL_NAMES = {
            R.string.level_1, R.string.level_2, R.string.level_3, R.string.level_4, R.string.level_5};

    /** انتخاب‌های بازیکن هنگام بستن (چه عوض شده باشند چه نه). */
    public interface Choice {
        void accept(int level, int stage, String language);
    }

    private SettingsDialog() {
    }

    public static int levelName(int level) {
        return LEVEL_NAMES[Math.max(1, Math.min(LEVEL_NAMES.length, level)) - 1];
    }

    /** مرحله‌ها تا unlocked باز است. */
    public static Dialog show(Context context, int currentLevel, int currentStage, int unlocked, String language, Choice onClosed) {
        // context همان Activity با زبان انتخابی است
        Context themed = new android.view.ContextThemeWrapper(context, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        float dp = themed.getResources().getDisplayMetrics().density;
        LinearLayout list = new LinearLayout(themed);
        list.setOrientation(LinearLayout.VERTICAL);
        int side = Math.round(22f * dp);
        list.setPadding(side, Math.round(8f * dp), side, Math.round(8f * dp));

        heading(list, R.string.settings_language);
        Spinner languages = new Spinner(themed);
        // نام هر زبان به همان زبان نوشته می‌شود تا همیشه قابل پیدا کردن باشد
        languages.setAdapter(new ArrayAdapter<>(themed, android.R.layout.simple_spinner_dropdown_item,
                new String[]{context.getString(R.string.language_auto), context.getString(R.string.language_fa),
                        context.getString(R.string.language_en)}));
        languages.setSelection(AppLanguage.indexOf(language));
        languages.setMinimumHeight(Math.round(48f * dp));
        languages.setContentDescription(context.getString(R.string.settings_language));
        list.addView(languages);

        heading(list, R.string.settings_stage);
        String[] names = new String[Math.max(unlocked, currentStage)];
        for (int i = 0; i < names.length; i++) {
            names[i] = context.getString(R.string.stage_title, NumberFormat.getIntegerInstance().format(i + 1),
                    context.getString(StageText.name(i + 1)));
        }
        Spinner stages = new Spinner(themed);
        stages.setAdapter(new ArrayAdapter<>(themed, android.R.layout.simple_spinner_dropdown_item, names));
        stages.setSelection(currentStage - 1);
        stages.setMinimumHeight(Math.round(48f * dp));
        stages.setContentDescription(context.getString(R.string.settings_stage));
        list.addView(stages);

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
        note(list, creature(context, 0xFFFF2A20, R.string.rival_name, R.string.rival_about));
        note(list, creature(context, 0xFFFF9E1A, R.string.badger_name, R.string.badger_about));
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
                .setIcon(R.mipmap.ic_launcher)
                .setTitle(R.string.settings_title)
                .setView(scroll)
                .setPositiveButton(R.string.settings_close, null)
                .setOnDismissListener(dialog -> {
                    int chosen = currentLevel;
                    for (int i = 0; i < ids.length; i++) if (levels.getCheckedRadioButtonId() == ids[i]) chosen = i + 1;
                    onClosed.accept(chosen, stages.getSelectedItemPosition() + 1,
                            AppLanguage.CODES[languages.getSelectedItemPosition()]);
                })
                .show();
    }

    private static CharSequence creature(Context context, int color, int name, int about) {
        SpannableStringBuilder line = new SpannableStringBuilder("● ");
        line.setSpan(new ForegroundColorSpan(color), 0, 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int start = line.length();
        line.append(context.getString(name));
        line.setSpan(new StyleSpan(Typeface.BOLD), start, line.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return line.append("\n").append(context.getString(about));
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
