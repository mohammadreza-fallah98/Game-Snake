package com.fantasy.snake;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioManager;
import android.opengl.GLSurfaceView;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;

import com.fantasy.snake.audio.GameAudio;
import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.game.Stage;
import com.fantasy.snake.render.GameRenderer;
import com.fantasy.snake.scene.GameSession;
import com.fantasy.snake.scene.HudState;
import com.fantasy.snake.scene.SoundCues;
import com.fantasy.snake.ui.AppLanguage;
import com.fantasy.snake.ui.HudView;
import com.fantasy.snake.ui.MultisampleConfigChooser;
import com.fantasy.snake.ui.RoundButton;
import com.fantasy.snake.ui.SettingsDialog;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity implements GameRenderer.Listener, HudView.Input {
    private static final String PREFERENCES = "snake";
    /** رکورد هر سطح جداست: best_score_1 تا best_score_5. */
    private static final String BEST_SCORE = "best_score";
    private static final String LEVEL = "level";
    private static final String STAGE = "stage";
    private static final String LANGUAGE = "language";
    private static final String DEFAULT_LANGUAGE = "fa";
    private static final long SPLASH_MILLIS = 1500L;
    private static final long SPLASH_FADE_MILLIS = 250L;
    private static final String UNLOCKED = "unlocked_stage";
    private static final String MUTED = "muted";

    private final List<RoundButton> turnButtons = new ArrayList<>();
    private final List<RoundButton> padButtons = new ArrayList<>();
    private GLSurfaceView surface;
    private HudView hud;
    private RoundButton viewButton;
    private RoundButton soundButton;
    private RoundButton pauseButton;
    private RoundButton settingsButton;
    private Dialog settings;
    private int level;
    private int stage;
    private GameAudio audio;
    private GameSession session;
    private SharedPreferences preferences;
    /** نمایی که دکمه‌ها الان برایش چیده شده‌اند؛ از رشته‌ی GL هم خوانده می‌شود. */
    private volatile Boolean shownChaseView;
    /** فقط روی رشته‌ی GL: آخرین حالتی که به صدا خبر داده شده. */
    private SnakeGame.State heardState;

    @Override
    protected void attachBaseContext(Context base) {
        String language = base.getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString(LANGUAGE, DEFAULT_LANGUAGE);
        super.attachBaseContext(AppLanguage.apply(base, language));
    }

    /** بازی در جریان هنگام عوض شدن زبان (بازسازی صفحه) از بین نمی‌رود. */
    @Override
    public Object onRetainNonConfigurationInstance() {
        return session;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        level = preferences.getInt(LEVEL, Difficulty.NORMAL.level());
        stage = preferences.getInt(STAGE, 1);
        session = (GameSession) getLastNonConfigurationInstance();
        if (session == null) {
            session = new GameSession(new Random(), best(level), Difficulty.ofLevel(level));
            session.setStage(stage);
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) {
            session.camera().disableShake();
        }

        // دکمه‌های صدای گوشی، صدای بازی را تنظیم کنند
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
        audio = new GameAudio(this, preferences.getBoolean(MUTED, false));

        surface = new GLSurfaceView(this);
        surface.setEGLContextClientVersion(2);
        surface.setEGLConfigChooser(new MultisampleConfigChooser());
        surface.setPreserveEGLContextOnPause(true);
        surface.setRenderer(new GameRenderer(getAssets(), session, this));

        hud = new HudView(this, this);
        FrameLayout root = new FrameLayout(this);
        // دکمه‌های چپ و راست فیزیکی‌اند و در زبان راست‌چین هم نباید جابه‌جا شوند
        root.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        root.addView(surface);
        root.addView(hud);
        addControls(root);
        // فقط هنگام باز شدن برنامه، نه بعد از عوض کردن زبان
        if (savedInstanceState == null && getLastNonConfigurationInstance() == null) showSplash(root);
        setContentView(root);
    }

    /** لوگو تمام صفحه را می‌پوشاند و بعد از ۱.۵ ثانیه محو می‌شود. */
    private void showSplash(FrameLayout root) {
        FrameLayout splash = new FrameLayout(this);
        // لمس‌ها به بازی زیر آن نمی‌رسند
        splash.setClickable(true);
        ImageView back = new ImageView(this);
        back.setImageResource(R.drawable.splash_back);
        back.setScaleType(ImageView.ScaleType.CENTER_CROP);
        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.splash_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        logo.setContentDescription(getString(R.string.app_name));
        splash.addView(back);
        splash.addView(logo);
        root.addView(splash);
        // شمارش از وقتی که صفحه واقعاً روی نمایشگر آمده است
        splash.post(() -> splash.postDelayed(() -> splash.animate().alpha(0f).setDuration(SPLASH_FADE_MILLIS)
                .withEndAction(() -> root.removeView(splash)), SPLASH_MILLIS));
    }

    private void addControls(FrameLayout root) {
        viewButton = new RoundButton(this, RoundButton.Icon.CAMERA, () -> surface.queueEvent(session::toggleView));
        place(root, viewButton, 64, Gravity.TOP | Gravity.END, 0, 20, 16, 0);
        soundButton = new RoundButton(this, RoundButton.Icon.SOUND, this::toggleSound);
        place(root, soundButton, 48, Gravity.TOP | Gravity.END, 0, 28, 90, 0);
        showSound();
        pauseButton = new RoundButton(this, RoundButton.Icon.PAUSE, () -> surface.queueEvent(session::togglePause));
        place(root, pauseButton, 48, Gravity.TOP | Gravity.END, 0, 28, 146, 0);
        showPause(SnakeGame.State.READY);
        settingsButton = new RoundButton(this, RoundButton.Icon.SETTINGS, this::openSettings);
        settingsButton.setContentDescription(getString(R.string.settings_title));
        place(root, settingsButton, 48, Gravity.TOP | Gravity.END, 0, 94, 24, 0);

        turnButtons.add(arrow(root, RoundButton.Icon.LEFT, R.string.turn_left, session::turnLeft,
                80, Gravity.BOTTOM | Gravity.START, 20, 0, 0, 28));
        turnButtons.add(arrow(root, RoundButton.Icon.RIGHT, R.string.turn_right, session::turnRight,
                80, Gravity.BOTTOM | Gravity.END, 0, 0, 20, 28));

        int middle = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        padButtons.add(arrow(root, RoundButton.Icon.UP, R.string.move_up, () -> session.press(Direction.UP),
                54, middle, 0, 0, 0, 66));
        padButtons.add(arrow(root, RoundButton.Icon.LEFT, R.string.move_left, () -> session.press(Direction.LEFT),
                54, middle, 0, 0, 62, 8));
        padButtons.add(arrow(root, RoundButton.Icon.DOWN, R.string.move_down, () -> session.press(Direction.DOWN),
                54, middle, 0, 0, 0, 8));
        padButtons.add(arrow(root, RoundButton.Icon.RIGHT, R.string.move_right, () -> session.press(Direction.RIGHT),
                54, middle, 62, 0, 0, 8));
        showControls(true);
    }

    private RoundButton arrow(FrameLayout root, RoundButton.Icon icon, int description, Runnable onGameThread,
                              int size, int gravity, int left, int top, int right, int bottom) {
        RoundButton button = new RoundButton(this, icon, () -> surface.queueEvent(onGameThread));
        button.setContentDescription(getString(description));
        place(root, button, size, gravity, left, top, right, bottom);
        return button;
    }

    private void place(FrameLayout root, View view, int size, int gravity, int left, int top, int right, int bottom) {
        float dp = getResources().getDisplayMetrics().density;
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(Math.round(size * dp), Math.round(size * dp), gravity);
        params.setMargins(Math.round(left * dp), Math.round(top * dp), Math.round(right * dp), Math.round(bottom * dp));
        root.addView(view, params);
    }

    private void showControls(boolean chaseView) {
        shownChaseView = chaseView;
        for (RoundButton button : turnButtons) button.setVisibility(chaseView ? View.VISIBLE : View.GONE);
        for (RoundButton button : padButtons) button.setVisibility(chaseView ? View.GONE : View.VISIBLE);
        viewButton.describe(getString(chaseView ? R.string.view_label_top : R.string.view_label_chase),
                getString(chaseView ? R.string.view_to_top : R.string.view_to_chase));
    }

    private void toggleSound() {
        audio.setMuted(!audio.isMuted());
        preferences.edit().putBoolean(MUTED, audio.isMuted()).apply();
        showSound();
    }

    private void showSound() {
        soundButton.showToggle(audio.isMuted(), getString(audio.isMuted() ? R.string.sound_on : R.string.sound_off));
    }

    private int best(int atLevel) {
        // رکورد نسخه‌ی قبلی (بدون سطح) متعلق به سطح معمولی است
        int fallback = atLevel == Difficulty.NORMAL.level() ? preferences.getInt(BEST_SCORE, 0) : 0;
        return preferences.getInt(BEST_SCORE + "_" + atLevel, fallback);
    }

    private void openSettings() {
        if (settings != null && settings.isShowing()) return;
        surface.queueEvent(session::pause);
        settings = SettingsDialog.show(this, level, stage, preferences.getInt(UNLOCKED, 1),
                preferences.getString(LANGUAGE, DEFAULT_LANGUAGE), this::applySettings);
    }

    private void applySettings(int chosenLevel, int chosenStage, String chosenLanguage) {
        if (chosenLevel != level) {
            level = chosenLevel;
            preferences.edit().putInt(LEVEL, chosenLevel).apply();
            Difficulty difficulty = Difficulty.ofLevel(chosenLevel);
            int record = best(chosenLevel);
            surface.queueEvent(() -> session.setDifficulty(difficulty, record));
        }
        if (chosenStage != stage) {
            stage = chosenStage;
            preferences.edit().putInt(STAGE, chosenStage).apply();
            surface.queueEvent(() -> session.setStage(chosenStage));
        }
        if (!chosenLanguage.equals(preferences.getString(LANGUAGE, DEFAULT_LANGUAGE))) {
            preferences.edit().putString(LANGUAGE, chosenLanguage).apply();
            // پس از تغییرهای بالا روی همان رشته، تا پیش از بازسازی صفحه اعمال شده باشند
            surface.queueEvent(() -> runOnUiThread(this::recreate));
        }
    }

    /** بعد از پایان مرحله، مرحله‌ی بعد باز و به عنوان محل ادامه ذخیره می‌شود. */
    private void finishStage(int finished) {
        stage = finished == Stage.COUNT ? 1 : finished + 1;
        int unlocked = Math.max(preferences.getInt(UNLOCKED, 1), Math.min(Stage.COUNT, finished + 1));
        preferences.edit().putInt(STAGE, stage).putInt(UNLOCKED, unlocked).apply();
    }

    /** دکمه‌ی توقف فقط وسط بازی دیده می‌شود. */
    private void showPause(SnakeGame.State state) {
        boolean paused = state == SnakeGame.State.PAUSED;
        pauseButton.setVisibility(paused || state == SnakeGame.State.PLAYING ? View.VISIBLE : View.GONE);
        pauseButton.showToggle(paused, getString(paused ? R.string.resume_game : R.string.pause_game));
    }

    @Override
    public void onFrame(HudState state, List<GameEvent> events) {
        hud.show(state);
        boolean stateChanged = heardState != state.state;
        heardState = state.state;
        if (events.isEmpty() && !stateChanged && shownChaseView != null && shownChaseView == state.chaseView) return;
        runOnUiThread(() -> react(state, events));
    }

    private void react(HudState state, List<GameEvent> events) {
        if (shownChaseView == null || shownChaseView != state.chaseView) showControls(state.chaseView);
        showPause(state.state);
        // وسط بازی پنهان است تا ناخواسته زده نشود
        settingsButton.setVisibility(state.state == SnakeGame.State.PLAYING ? View.GONE : View.VISIBLE);
        audio.music(SoundCues.musicPlays(state.state), SoundCues.musicRate(state.speed));
        for (GameEvent event : events) {
            SoundCues.Sound sound = SoundCues.of(event);
            if (sound != null) audio.play(sound);
            vibrate(event.type);
            if (event.type == GameEvent.Type.STAGE_CLEARED) finishStage(state.stage.number);
        }
        // همان لحظه ذخیره می‌شود تا بستن برنامه وسط بازی رکورد را از بین نبرد
        if (!events.isEmpty() && state.tally.newBest) {
            preferences.edit().putInt(BEST_SCORE + "_" + state.level, state.tally.best).apply();
        }
    }

    private void vibrate(GameEvent.Type type) {
        switch (type) {
            case DIED:
            case HIT:
            case SHIELD_USED:
            case STAGE_CLEARED:
                hud.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                break;
            case ATE:
            case PICKUP:
            case PRIZE:
            case DASH:
            case BRAKE:
                hud.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                break;
            default:
                break;
        }
    }

    @Override
    public void onSwipe(Direction direction, boolean fresh) {
        surface.queueEvent(() -> session.swipe(direction, fresh));
    }

    @Override
    public void onTap(boolean leftHalf) {
        surface.queueEvent(() -> session.tap(leftHalf));
    }

    @Override
    protected void onResume() {
        super.onResume();
        surface.onResume();
        audio.resume();
    }

    @Override
    protected void onPause() {
        // بعد از برگشت به برنامه، مار بی‌خبر راه نمی‌افتد
        surface.queueEvent(session::pause);
        surface.onPause();
        audio.pause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (settings != null) settings.dismiss();
        audio.release();
        super.onDestroy();
    }
}
