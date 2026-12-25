package com.fantasy.snake.scene;

import com.fantasy.snake.game.Cell;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.Food;
import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.SnakeGame;

import java.util.List;
import java.util.Random;

/** بازی + دوربین + جلوه‌ها و معنای ورودی‌ها در هر نما. فقط از یک رشته صدا زده شود. */
public final class GameSession {
    public static final float GAME_OVER_DELAY = 0.9f;
    private static final float MAX_FRAME_SECONDS = 0.1f;

    private final SnakeGame game;
    private final BodyPath path = new BodyPath();
    private final CameraRig camera = new CameraRig();
    private final Particles particles;
    private final SceneComposer composer = new SceneComposer();
    private final float[] color = new float[3];
    private float time;
    private float idlePhase;
    private float deadSeconds;
    private int best;
    private boolean newBest;

    public GameSession(Random random, int best) {
        this.game = new SnakeGame(random);
        this.particles = new Particles(random);
        this.best = best;
        path.update(game);
        camera.snap(path.headX(), path.headZ(), game.direction());
    }

    public List<GameEvent> update(float seconds, float aspect) {
        float dt = Math.max(0f, Math.min(seconds, MAX_FRAME_SECONDS));
        // هنگام توقف، مار و جلوه‌ها می‌ایستند ولی دوربین (تغییر نما) کار می‌کند
        float motion = game.state() == SnakeGame.State.PAUSED ? 0f : dt;
        time += motion;
        if (game.state() == SnakeGame.State.READY) idlePhase += dt * 3f;
        if (game.state() == SnakeGame.State.GAME_OVER) deadSeconds += dt;
        List<GameEvent> events = game.update(dt);
        path.update(game);
        for (GameEvent event : events) react(event);
        particles.update(motion);
        camera.update(dt, path.headX(), path.headZ(), game.direction(), game.speedFactor(), aspect);
        composer.compose(game, path, camera, time, idlePhase);
        return events;
    }

    private void react(GameEvent event) {
        float x = BodyPath.worldX(event.head.x), z = BodyPath.worldZ(event.head.y);
        if (event.type == GameEvent.Type.ATE) {
            boolean golden = event.food == FoodType.GOLDEN_APPLE;
            SceneComposer.foodColor(event.food, color);
            particles.burst(x, 0.55f, z, color[0], color[1], color[2], golden ? 90 : 34, golden ? 4.2f : 3f);
            camera.shake(golden ? 0.8f : 0.25f);
            if (game.score() > best) {
                best = game.score();
                newBest = true;
            }
        } else if (event.type == GameEvent.Type.DIED) {
            deadSeconds = 0f;
            particles.burst(x, 0.5f, z, 1f, 0.2f, 0.25f, 55, 6f);
            particles.burst(x, 0.5f, z, 1f, 0.75f, 0.3f, 18, 4f);
            camera.shake(1.4f);
        }
    }

    public void toggleView() {
        camera.toggle();
    }

    public void pause() {
        game.pause();
    }

    public void togglePause() {
        if (game.state() == SnakeGame.State.PAUSED) game.resume();
        else game.pause();
    }

    /** کشیدن انگشت: در نمای بالا جهت مطلق، در سوم‌شخص فقط چپ و راست نسبت به مار. */
    public void swipe(Direction direction) {
        if (consumedByState()) return;
        game.start();
        if (camera.mode() == CameraRig.Mode.TOP) game.turn(direction);
        else if (direction == Direction.LEFT) game.turnLeft();
        else if (direction == Direction.RIGHT) game.turnRight();
    }

    /** ضربه روی صفحه: شروع؛ در سوم‌شخص نیمه‌ی چپ/راست می‌پیچد. */
    public void tap(boolean leftHalf) {
        if (consumedByState()) return;
        if (game.state() == SnakeGame.State.READY) {
            game.start();
        } else if (camera.mode() == CameraRig.Mode.CHASE) {
            if (leftHalf) game.turnLeft();
            else game.turnRight();
        }
    }

    public void turnLeft() {
        if (consumedByState()) return;
        game.start();
        game.turnLeft();
    }

    public void turnRight() {
        if (consumedByState()) return;
        game.start();
        game.turnRight();
    }

    /** دکمه‌های جهت نمای بالا. */
    public void press(Direction direction) {
        if (consumedByState()) return;
        game.start();
        game.turn(direction);
    }

    /** در توقف، ورودی فقط ادامه می‌دهد و پس از باخت فقط (با کمی مکث) دوباره شروع می‌کند. */
    private boolean consumedByState() {
        if (game.state() == SnakeGame.State.PAUSED) {
            game.resume();
            return true;
        }
        if (game.state() != SnakeGame.State.GAME_OVER) return false;
        if (deadSeconds >= GAME_OVER_DELAY) restart();
        return true;
    }

    private void restart() {
        game.reset();
        game.start();
        particles.clear();
        newBest = false;
        deadSeconds = 0f;
        path.update(game);
        camera.snap(path.headX(), path.headZ(), game.direction());
    }

    public HudState hud() {
        boolean chase = camera.mode() == CameraRig.Mode.CHASE;
        float[] snake = null;
        if (chase) {
            List<Cell> body = game.body();
            snake = new float[body.size() * 2];
            for (int i = 0; i < body.size(); i++) {
                Cell at = body.get(i).wrapped(SnakeGame.COLS, SnakeGame.ROWS);
                snake[i * 2] = at.x + 0.5f;
                snake[i * 2 + 1] = at.y + 0.5f;
            }
        }
        return new HudState(game.state(), game.score(), best, newBest, chase,
                game.state() == SnakeGame.State.GAME_OVER && deadSeconds >= GAME_OVER_DELAY,
                game.bonusLeft() / SnakeGame.BONUS_SECONDS, (float) Math.toDegrees(camera.yaw()),
                game.speedFactor(), snake, point(game.food()), point(game.bonus()));
    }

    private static float[] point(Food food) {
        return food == null ? null : new float[]{food.cell.x + 0.5f, food.cell.y + 0.5f};
    }

    public SnakeGame game() {
        return game;
    }

    public CameraRig camera() {
        return camera;
    }

    public SceneComposer scene() {
        return composer;
    }

    public Particles particles() {
        return particles;
    }

    public float time() {
        return time;
    }
}
