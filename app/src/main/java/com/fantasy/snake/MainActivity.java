package com.fantasy.snake;

import android.animation.ValueAnimator;
import android.app.Activity;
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

import com.fantasy.snake.audio.GameAudio;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.render.GameRenderer;
import com.fantasy.snake.scene.GameSession;
import com.fantasy.snake.scene.HudState;
import com.fantasy.snake.scene.SoundCues;
import com.fantasy.snake.ui.HudView;
import com.fantasy.snake.ui.MultisampleConfigChooser;
import com.fantasy.snake.ui.RoundButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class MainActivity extends Activity implements GameRenderer.Listener, HudView.Input {
    private static final String PREFERENCES = "snake";
    private static final String BEST_SCORE = "best_score";
    private static final String MUTED = "muted";

    private final List<RoundButton> turnButtons = new ArrayList<>();
    private final List<RoundButton> padButtons = new ArrayList<>();
    private GLSurfaceView surface;
    private HudView hud;
    private RoundButton viewButton;
    private RoundButton soundButton;
    private RoundButton pauseButton;
    private GameAudio audio;
    private GameSession session;
    private SharedPreferences preferences;
    /** نمایی که دکمه‌ها الان برایش چیده شده‌اند؛ از رشته‌ی GL هم خوانده می‌شود. */
    private volatile Boolean shownChaseView;
    /** فقط روی رشته‌ی GL: آخرین حالتی که به صدا خبر داده شده. */
    private SnakeGame.State heardState;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE);
        session = new GameSession(new Random(), preferences.getInt(BEST_SCORE, 0));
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
        setContentView(root);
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
        audio.music(SoundCues.musicPlays(state.state), SoundCues.musicRate(state.speed));
        for (GameEvent event : events) {
            SoundCues.Sound sound = SoundCues.of(event);
            if (sound != null) audio.play(sound);
            if (event.type == GameEvent.Type.DIED) {
                hud.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            } else if (event.type == GameEvent.Type.ATE) {
                hud.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                // همان لحظه ذخیره می‌شود تا بستن برنامه وسط بازی رکورد را از بین نبرد
                if (state.newBest) preferences.edit().putInt(BEST_SCORE, state.best).apply();
            }
        }
    }

    @Override
    public void onSwipe(Direction direction) {
        surface.queueEvent(() -> session.swipe(direction));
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
        audio.release();
        super.onDestroy();
    }
}
