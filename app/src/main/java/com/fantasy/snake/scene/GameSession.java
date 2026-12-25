package com.fantasy.snake.scene;

import com.fantasy.snake.game.Cell;
import com.fantasy.snake.game.Difficulty;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.Effects;
import com.fantasy.snake.game.Food;
import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.GameEvent;
import com.fantasy.snake.game.Item;
import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.Rival;
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.game.Stage;

import java.util.List;
import java.util.Random;

/** بازی + دوربین + جلوه‌ها و معنای ورودی‌ها در هر نما. فقط از یک رشته صدا زده شود. */
public final class GameSession {
    public static final float GAME_OVER_DELAY = 0.9f;
    public static final float STAGE_CLEAR_DELAY = 1.2f;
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
    private HudState.Notice notice;
    private float noticeAge;
    private float hitAge = 10f;
    private float trailClock;
    private boolean bitten;
    private boolean mauled;
    private float clearSeconds;
    private int stageBonus;

    public GameSession(Random random, int best) {
        this(random, best, Difficulty.NORMAL);
    }

    public GameSession(Random random, int best, Difficulty difficulty) {
        this.game = new SnakeGame(random);
        game.setDifficulty(difficulty);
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
        if (game.state() == SnakeGame.State.STAGE_CLEAR) clearSeconds += dt;
        List<GameEvent> events = game.update(dt);
        path.update(game);
        for (GameEvent event : events) react(event);
        noticeAge += motion;
        hitAge += motion;
        trail(motion);
        particles.update(motion);
        camera.setArena(game.arena());
        camera.update(dt, path.headX(), path.headZ(), game.direction(), game.speedFactor(), aspect);
        composer.compose(game, path, camera, time, idlePhase);
        return events;
    }

    private void react(GameEvent event) {
        float x = game.arena().worldX(event.head.x), z = game.arena().worldZ(event.head.y);
        switch (event.type) {
            case ATE: {
                boolean golden = event.food == FoodType.GOLDEN_APPLE;
                SceneComposer.foodColor(event.food, color);
                particles.burst(x, 0.55f, z, color[0], color[1], color[2], golden ? 90 : 34, golden ? 4.2f : 3f);
                camera.shake(golden ? 0.8f : 0.25f);
                break;
            }
            case PICKUP:
                burst(x, z, event.item.color, 34, 3.4f);
                camera.shake(0.3f);
                announce(event.mystery ? HudState.Notice.Kind.MYSTERY : HudState.Notice.Kind.PICKUP, event.item, 0);
                break;
            case PRIZE:
                burst(x, z, event.item.color, 46, 4.2f);
                camera.shake(0.6f);
                announce(HudState.Notice.Kind.PRIZE, event.item, event.points);
                break;
            case HIT: {
                boolean blast = event.item == ItemType.BOMB;
                burst(x, z, event.item.color, blast ? 70 : 30, blast ? 6f : 3.5f);
                // خانه‌های کم‌شده هم از دم می‌ترکند
                Cell tail = game.vacated();
                particles.burst(game.arena().worldX(tail.x), 0.35f, game.arena().worldZ(tail.y), 1f, 0.45f, 0.35f, 30, 2.5f);
                camera.shake(blast ? 1.4f : 0.8f);
                hitAge = 0f;
                announce(HudState.Notice.Kind.HIT, event.item, 0);
                break;
            }
            case SHIELD_USED:
                burst(x, z, ItemType.SHIELD.color, 40, 4f);
                camera.shake(0.6f);
                announce(HudState.Notice.Kind.SHIELD_SAVED, event.item, 0);
                break;
            case GHOST_USED:
                burst(x, z, ItemType.GHOST.color, 34, 3f);
                announce(HudState.Notice.Kind.GHOST_PASS, null, 0);
                break;
            case DASH:
                particles.burst(path.headX(), 0.75f, path.headZ(), 0.6f, 0.95f, 1f, 22, 3f);
                camera.shake(0.2f);
                break;
            case BRAKE:
                particles.burst(path.headX(), 0.7f, path.headZ(), 0.75f, 0.68f, 0.9f, 18, 1.6f);
                camera.shake(0.35f);
                break;
            case RIVAL_APPEARED: {
                Rival rival = game.rival();
                if (rival != null) burst(game.arena().worldX(rival.head().x), game.arena().worldZ(rival.head().y), 0xFF2010, 40, 3f);
                camera.shake(0.3f);
                announce(HudState.Notice.Kind.RIVAL, null, 0);
                break;
            }
            case RIVAL_BIT:
                bitten = true;
                break;
            case BADGER_APPEARED:
                camera.shake(0.4f);
                announce(HudState.Notice.Kind.BADGER, null, 0);
                break;
            case BADGER_BIT: {
                Cell bite = game.biteAt();
                burst(game.arena().worldX(bite.x), game.arena().worldZ(bite.y), 0xFF9A20, 46, 4f);
                camera.shake(1f);
                hitAge = 0f;
                // اگر همین گاز باخت باشد، رویداد DIED بلافاصله بعدش می‌آید
                mauled = game.state() == SnakeGame.State.GAME_OVER;
                announce(HudState.Notice.Kind.BADGER_BITE, null, 0);
                break;
            }
            case BADGER_ATE_RIVAL: {
                Cell bite = game.biteAt();
                burst(game.arena().worldX(bite.x), game.arena().worldZ(bite.y), 0xFF2010, 60, 4f);
                camera.shake(0.5f);
                announce(HudState.Notice.Kind.BADGER_FEAST, null, 0);
                break;
            }
            case STAGE_CLEARED:
                clearSeconds = 0f;
                stageBonus = event.points;
                for (int i = 0; i < 5; i++) burst(x, z, i % 2 == 0 ? 0xFFD23F : 0x6FE3FF, 40, 5f);
                break;
            case DIED:
                deadSeconds = 0f;
                particles.burst(x, 0.5f, z, 1f, 0.2f, 0.25f, 55, 6f);
                particles.burst(x, 0.5f, z, 1f, 0.75f, 0.3f, 18, 4f);
                camera.shake(1.4f);
                break;
            default:
                break;
        }
        if (game.score() > best) {
            best = game.score();
            newBest = true;
        }
    }

    private void burst(float x, float z, int rgb, int count, float power) {
        particles.burst(x, 0.5f, z, (rgb >> 16 & 0xFF) / 255f, (rgb >> 8 & 0xFF) / 255f, (rgb & 0xFF) / 255f, count, power);
    }

    private void announce(HudState.Notice.Kind kind, ItemType item, int points) {
        notice = new HudState.Notice(kind, item, points);
        noticeAge = 0f;
    }

    /** دنباله‌ی جرقه هنگام توربو و جهش. */
    private void trail(float seconds) {
        boolean dash = game.isDashing();
        if (game.state() != SnakeGame.State.PLAYING || (!dash && game.effects().turbo() <= 0f)) return;
        trailClock += seconds;
        if (trailClock < (dash ? 0.02f : 0.05f)) return;
        trailClock = 0f;
        // بالاتر از بدن، وگرنه در نمای بالا زیر مار پنهان می‌ماند
        if (dash) particles.burst(path.headX(), 0.75f, path.headZ(), 0.6f, 0.95f, 1f, 4, 1.6f);
        else particles.burst(path.headX(), 0.7f, path.headZ(), 1f, 0.8f, 0.15f, 3, 1.4f);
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

    /**
     * کشیدن انگشت: در نمای بالا جهت مطلق، در سوم‌شخص فقط چپ و راست نسبت به مار.
     * fresh یعنی اولین کشیدنِ این لمس؛ فقط آن می‌تواند جهش یا ترمز کند تا کشیدنِ پیوسته ناخواسته نکند.
     */
    public void swipe(Direction direction, boolean fresh) {
        if (consumedByState()) return;
        game.start();
        if (camera.mode() == CameraRig.Mode.TOP) {
            if (fresh) game.steer(direction);
            else game.turn(direction);
        }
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

    /** دکمه‌های جهت نمای بالا: همان جهت جهش، جهت عکس ترمز. */
    public void press(Direction direction) {
        if (consumedByState()) return;
        game.start();
        game.steer(direction);
    }

    /** در توقف، ورودی فقط ادامه می‌دهد و پس از باخت فقط (با کمی مکث) دوباره شروع می‌کند. */
    private boolean consumedByState() {
        if (game.state() == SnakeGame.State.PAUSED) {
            game.resume();
            return true;
        }
        if (game.state() == SnakeGame.State.STAGE_CLEAR) {
            if (clearSeconds >= STAGE_CLEAR_DELAY) {
                game.nextStage();
                startOver();
            }
            return true;
        }
        if (game.state() != SnakeGame.State.GAME_OVER) return false;
        if (deadSeconds >= GAME_OVER_DELAY) restart();
        return true;
    }

    private void restart() {
        game.reset();
        game.start();
        startOver();
    }

    /** رفتن به مرحله‌ای که بازیکن انتخاب کرده است. */
    public void setStage(int number) {
        game.setStage(number);
        startOver();
    }

    /** سطح تازه بازی تازه‌ای در حالت آماده می‌سازد؛ رکورد هر سطح جداست. */
    public void setDifficulty(Difficulty difficulty, int bestAtLevel) {
        game.setDifficulty(difficulty);
        best = bestAtLevel;
        startOver();
    }

    private void startOver() {
        particles.clear();
        newBest = false;
        deadSeconds = 0f;
        notice = null;
        bitten = false;
        mauled = false;
        hitAge = 10f;
        path.update(game);
        camera.setArena(game.arena());
        camera.snap(path.headX(), path.headZ(), game.direction());
    }

    public HudState hud() {
        Effects effects = game.effects();
        boolean chase = camera.mode() == CameraRig.Mode.CHASE;
        HudState.Tally tally = new HudState.Tally(game.score(), best, newBest, game.combo());
        HudState.Powers powers = new HudState.Powers(game.bonusLeft() / SnakeGame.BONUS_SECONDS,
                effects.slow() / Effects.SLOW_SECONDS, effects.turbo() / Effects.TURBO_SECONDS,
                effects.magnet() / Effects.MAGNET_SECONDS, effects.confused() / Effects.CONFUSE_SECONDS,
                effects.ghost(), effects.shield());
        return new HudState(game.state(), chase,
                game.state() == SnakeGame.State.GAME_OVER && deadSeconds >= GAME_OVER_DELAY, bitten, mauled,
                game.difficulty().level(), game.speedFactor(), tally, powers, notice, noticeAge, hitAge, level(),
                chase ? radar() : null);
    }

    private HudState.Level level() {
        Stage stage = game.stage();
        boolean clear = game.state() == SnakeGame.State.STAGE_CLEAR;
        return new HudState.Level(stage.number, game.timeLeft(), game.body().size(), stage.targetLength(), stage.isBoss(),
                stage.obstacleCount() > 0, game.stars(), stageBonus, clear && clearSeconds >= STAGE_CLEAR_DELAY);
    }

    private HudState.Radar radar() {
        List<Cell> body = game.body();
        float[] snake = new float[body.size() * 2];
        for (int i = 0; i < body.size(); i++) {
            Cell at = body.get(i).wrapped(game.arena().cols, game.arena().rows);
            snake[i * 2] = at.x + 0.5f;
            snake[i * 2 + 1] = at.y + 0.5f;
        }
        List<Item> items = game.items();
        float[] spots = new float[items.size() * 2];
        int[] colors = new int[items.size()];
        for (int i = 0; i < items.size(); i++) {
            Item item = items.get(i);
            spots[i * 2] = item.cell().x + 0.5f;
            spots[i * 2 + 1] = item.cell().y + 0.5f;
            colors[i] = 0xFF000000 | item.type.color;
        }
        Rival rival = game.rival();
        float[] enemy = new float[rival == null ? 0 : rival.body().size() * 2];
        for (int i = 0; i < enemy.length / 2; i++) {
            Cell at = rival.body().get(i).wrapped(game.arena().cols, game.arena().rows);
            enemy[i * 2] = at.x + 0.5f;
            enemy[i * 2 + 1] = at.y + 0.5f;
        }
        float[] walls = new float[game.obstacles().size() * 2];
        int at = 0;
        for (Cell cell : game.obstacles()) {
            walls[at++] = cell.x + 0.5f;
            walls[at++] = cell.y + 0.5f;
        }
        return new HudState.Radar(game.arena().cols, game.arena().rows, snake, point(game.food()), point(game.bonus()),
                spots, colors, enemy, walls, game.badger() == null ? null
                : new float[]{game.badger().cell().x + 0.5f, game.badger().cell().y + 0.5f});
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
