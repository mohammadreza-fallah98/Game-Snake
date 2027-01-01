package com.fantasy.snake.web;

import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.game.Stage;
import com.fantasy.snake.scene.GameSession;
import com.fantasy.snake.scene.HudState;
import com.fantasy.snake.scene.SoundCues;

import org.teavm.jso.browser.Window;
import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLCanvasElement;
import org.teavm.jso.dom.html.HTMLDocument;
import org.teavm.jso.dom.html.HTMLImageElement;

import java.io.IOException;
import java.util.List;
import java.util.Random;

/** همتای MainActivity: حلقه‌ی بازی، ورودی‌ها و ذخیره‌ی رکورد در مرورگر. */
public final class WebMain {
    private static final String BEST_SCORE = "best_score_";
    private static final String DEFAULT_LANGUAGE = "fa";

    private final HTMLCanvasElement scene;
    private final HTMLCanvasElement overlay;
    private final WebRenderer renderer;
    private final WebHud hud;
    private final GameSession session;
    private int level;
    private int stage;
    private boolean muted;
    private String language;
    private boolean rightToLeft;
    private double lastFrame = -1;

    private WebMain() throws IOException {
        HTMLDocument document = HTMLDocument.current();
        scene = (HTMLCanvasElement) document.getElementById("scene");
        overlay = (HTMLCanvasElement) document.getElementById("hud");
        level = number("level", Difficulty.NORMAL.level());
        stage = number("stage", 1);
        muted = number("muted", 0) == 1;
        language = Page.read("language", DEFAULT_LANGUAGE);
        renderer = new WebRenderer(Page.gl());
        hud = new WebHud((CanvasRenderingContext2D) overlay.getContext("2d"),
                (HTMLImageElement) document.getElementById("logo"));
        session = new GameSession(new Random(), number(BEST_SCORE + level, 0), Difficulty.ofLevel(level));
        session.setStage(stage);
        if (Page.reducedMotion()) session.camera().disableShake();
    }

    public static void main(String[] args) throws IOException {
        WebMain game = new WebMain();
        game.rightToLeft = "fa".equals(Page.setLanguage(game.language));
        Page.setMuted(game.muted);
        Page.connect(game::act);
        Window.requestAnimationFrame(game::frame);
    }

    private static int number(String key, int fallback) {
        return Integer.parseInt(Page.read(key, Integer.toString(fallback)));
    }

    private void frame(double millis) {
        float seconds = lastFrame < 0 ? 0f : (float) ((millis - lastFrame) / 1000.0);
        lastFrame = millis;
        double width = Page.width(), height = Page.height(), scale = Page.scale();
        int pixelsWide = (int) Math.round(width * scale), pixelsHigh = (int) Math.round(height * scale);
        if (pixelsWide > 0 && pixelsHigh > 0) {
            if (scene.getWidth() != pixelsWide || scene.getHeight() != pixelsHigh) {
                scene.setWidth(pixelsWide);
                scene.setHeight(pixelsHigh);
                overlay.setWidth(pixelsWide);
                overlay.setHeight(pixelsHigh);
            }
            List<GameEvent> events = session.update(seconds, pixelsWide / (float) pixelsHigh);
            renderer.draw(session, pixelsWide, pixelsHigh);
            HudState state = session.hud();
            react(state, events);
            hud.draw(state, (float) width, (float) height, scale, rightToLeft);
        }
        Window.requestAnimationFrame(this::frame);
    }

    private void react(HudState state, List<GameEvent> events) {
        boolean playing = state.state == SnakeGame.State.PLAYING;
        boolean paused = state.state == SnakeGame.State.PAUSED;
        Page.controls(state.chaseView, playing, paused, playing || paused, muted);
        Page.music(SoundCues.musicPlays(state.state), SoundCues.musicRate(state.speed));
        for (GameEvent event : events) {
            SoundCues.Sound sound = SoundCues.of(event);
            if (sound != null) Page.play(sound.name().toLowerCase());
            vibrate(event.type);
            if (event.type == GameEvent.Type.STAGE_CLEARED) finishStage(state.stage.number);
        }
        if (!events.isEmpty() && state.tally.newBest) {
            Page.write(BEST_SCORE + state.level, Integer.toString(state.tally.best));
        }
    }

    /** بعد از پایان مرحله، مرحله‌ی بعد باز و به عنوان محل ادامه ذخیره می‌شود. */
    private void finishStage(int finished) {
        stage = finished == Stage.COUNT ? 1 : finished + 1;
        int unlocked = Math.max(number("unlocked_stage", 1), Math.min(Stage.COUNT, finished + 1));
        Page.write("stage", Integer.toString(stage));
        Page.write("unlocked_stage", Integer.toString(unlocked));
    }

    private void vibrate(GameEvent.Type type) {
        switch (type) {
            case DIED:
            case HIT:
            case SHIELD_USED:
            case STAGE_CLEARED:
                Page.vibrate(40);
                break;
            case ATE:
            case PICKUP:
            case PRIZE:
            case DASH:
            case BRAKE:
                Page.vibrate(10);
                break;
            default:
                break;
        }
    }

    /** همه‌ی ورودی‌های صفحه از shell.js به اینجا می‌رسند. */
    private void act(String name, int value, String text) {
        switch (name) {
            case "swipe":
                session.swipe(Direction.valueOf(text), value == 1);
                break;
            case "tap":
                session.tap(value == 1);
                break;
            case "press":
                session.press(Direction.valueOf(text));
                break;
            case "turnLeft":
                session.turnLeft();
                break;
            case "turnRight":
                session.turnRight();
                break;
            case "view":
                session.toggleView();
                break;
            case "togglePause":
                session.togglePause();
                break;
            case "pause":
                session.pause();
                break;
            case "sound":
                muted = !muted;
                Page.write("muted", muted ? "1" : "0");
                Page.setMuted(muted);
                break;
            case "settings":
                openSettings();
                break;
            case "level":
                chooseLevel(value);
                break;
            case "stage":
                chooseStage(value);
                break;
            case "language":
                language = text;
                Page.write("language", text);
                rightToLeft = "fa".equals(Page.setLanguage(text));
                break;
            default:
                break;
        }
    }

    private void openSettings() {
        session.pause();
        StringBuilder items = new StringBuilder();
        for (ItemType type : ItemType.values()) {
            items.append(type.name().toLowerCase()).append(':').append(type.color).append(';');
        }
        Page.openSettings(level, stage, number("unlocked_stage", 1), language, items.toString());
    }

    private void chooseLevel(int chosen) {
        if (chosen == level) return;
        level = chosen;
        Page.write("level", Integer.toString(chosen));
        session.setDifficulty(Difficulty.ofLevel(chosen), number(BEST_SCORE + chosen, 0));
    }

    private void chooseStage(int chosen) {
        if (chosen == stage) return;
        stage = chosen;
        Page.write("stage", Integer.toString(chosen));
        session.setStage(chosen);
    }
}
