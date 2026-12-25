package com.fantasy.snake.game;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * قواعد بازی، مستقل از اندروید. خانه‌های بدن «بازنشده» نگه داشته می‌شوند (سر پس از عبور از لبه
 * به عدد بعدی می‌رود) تا حرکت و دوربین پرش نداشته باشند؛ برخورد و غذا روی مختصات wrap شده است.
 */
public final class SnakeGame {
    public enum State { READY, PLAYING, PAUSED, GAME_OVER }

    public static final int COLS = 18;
    public static final int ROWS = 30;
    public static final int START_LENGTH = 5;
    public static final float START_INTERVAL = 0.20f;
    public static final float MIN_INTERVAL = 0.09f;
    public static final float INTERVAL_STEP = 0.003f;
    public static final int BONUS_EVERY = 5;
    public static final float BONUS_SECONDS = 7f;
    private static final float MAX_FRAME_SECONDS = 0.1f;
    private static final int MAX_QUEUED_TURNS = 2;
    private static final Cell START = new Cell(9, 15);
    private static final Cell FIRST_FOOD = new Cell(9, 9);
    private static final FoodType[] NORMAL_FOOD = {
            FoodType.APPLE, FoodType.CHERRY, FoodType.BANANA, FoodType.STRAWBERRY, FoodType.WATERMELON};

    private final Random random;
    private final ArrayList<Cell> body = new ArrayList<>();
    private final ArrayDeque<Direction> turns = new ArrayDeque<>();
    private final List<GameEvent> events = new ArrayList<>();
    private Cell vacated;
    private Direction direction;
    private State state;
    private Food food;
    private Food bonus;
    private float bonusLeft;
    private float interval;
    private float elapsed;
    private int score;
    private int eaten;
    private int steps;

    public SnakeGame(Random random) {
        this.random = random;
        reset();
    }

    public void reset() {
        body.clear();
        for (int i = 0; i < START_LENGTH; i++) body.add(new Cell(START.x, START.y + i));
        vacated = new Cell(START.x, START.y + START_LENGTH);
        direction = Direction.UP;
        turns.clear();
        events.clear();
        state = State.READY;
        food = new Food(FIRST_FOOD, FoodType.APPLE);
        bonus = null;
        bonusLeft = 0f;
        interval = START_INTERVAL;
        elapsed = 0f;
        score = 0;
        eaten = 0;
        steps = 0;
    }

    public void start() {
        if (state != State.READY) return;
        state = State.PLAYING;
        // اولین قدم در همان فریم بعد برداشته می‌شود تا سر مار به عقب نپرد
        elapsed = interval;
    }

    public void pause() {
        if (state == State.PLAYING) state = State.PAUSED;
    }

    public void resume() {
        if (state == State.PAUSED) state = State.PLAYING;
    }

    /** پیچیدن به جهت مطلق؛ برگشت به عقب و تکرار جهت فعلی پذیرفته نمی‌شود. */
    public boolean turn(Direction wanted) {
        Direction planned = plannedDirection();
        if (state != State.PLAYING || turns.size() >= MAX_QUEUED_TURNS) return false;
        if (wanted == planned || wanted == planned.opposite()) return false;
        turns.add(wanted);
        return true;
    }

    public boolean turnLeft() {
        return turn(plannedDirection().turnLeft());
    }

    public boolean turnRight() {
        return turn(plannedDirection().turnRight());
    }

    private Direction plannedDirection() {
        return turns.isEmpty() ? direction : turns.peekLast();
    }

    /** زمان را جلو می‌برد و رویدادهای همین فراخوانی را برمی‌گرداند. */
    public List<GameEvent> update(float seconds) {
        events.clear();
        if (state != State.PLAYING) return events;
        float dt = Math.min(seconds, MAX_FRAME_SECONDS);
        if (bonus != null) {
            bonusLeft -= dt;
            if (bonusLeft <= 0f) {
                events.add(new GameEvent(GameEvent.Type.BONUS_EXPIRED, bonus.type, body.get(0)));
                bonus = null;
            }
        }
        elapsed += dt;
        while (state == State.PLAYING && elapsed >= interval) {
            elapsed -= interval;
            step();
        }
        return events;
    }

    private void step() {
        Direction next = turns.poll();
        if (next != null) direction = next;
        Cell head = body.get(0).move(direction);
        Cell at = head.wrapped(COLS, ROWS);
        if (occupies(at)) {
            die();
            return;
        }
        body.add(0, head);
        steps++;
        Food taken = food != null && food.cell.equals(at) ? food
                : bonus != null && bonus.cell.equals(at) ? bonus : null;
        if (taken == null) {
            vacated = body.remove(body.size() - 1);
            return;
        }
        vacated = body.get(body.size() - 1);
        eat(taken, head);
    }

    private void eat(Food taken, Cell head) {
        score += taken.type.points;
        interval = Math.max(MIN_INTERVAL, interval - INTERVAL_STEP);
        events.add(new GameEvent(GameEvent.Type.ATE, taken.type, head));
        if (taken == bonus) {
            bonus = null;
            return;
        }
        eaten++;
        food = null;
        food = spawn(NORMAL_FOOD[random.nextInt(NORMAL_FOOD.length)]);
        if (food == null) {
            die();
            return;
        }
        if (bonus == null && eaten % BONUS_EVERY == 0) {
            bonus = spawn(FoodType.GOLDEN_APPLE);
            if (bonus != null) {
                bonusLeft = BONUS_SECONDS;
                events.add(new GameEvent(GameEvent.Type.BONUS_APPEARED, bonus.type, head));
            }
        }
    }

    private void die() {
        state = State.GAME_OVER;
        turns.clear();
        events.add(new GameEvent(GameEvent.Type.DIED, null, body.get(0)));
    }

    private boolean occupies(Cell wrapped) {
        for (Cell cell : body) {
            if (cell.wrapped(COLS, ROWS).equals(wrapped)) return true;
        }
        return false;
    }

    private Food spawn(FoodType type) {
        boolean[] taken = new boolean[COLS * ROWS];
        for (Cell cell : body) {
            Cell at = cell.wrapped(COLS, ROWS);
            taken[at.y * COLS + at.x] = true;
        }
        if (food != null) taken[food.cell.y * COLS + food.cell.x] = true;
        if (bonus != null) taken[bonus.cell.y * COLS + bonus.cell.x] = true;
        int free = 0;
        for (boolean cell : taken) if (!cell) free++;
        if (free == 0) return null;
        int pick = random.nextInt(free);
        for (int i = 0; i < taken.length; i++) {
            if (!taken[i] && pick-- == 0) return new Food(new Cell(i % COLS, i / COLS), type);
        }
        return null;
    }

    public State state() {
        return state;
    }

    /** خانه‌های بدن از سر به دم، بدون wrap. */
    public List<Cell> body() {
        return Collections.unmodifiableList(body);
    }

    /** خانه‌ای که دم در آخرین قدم ترک کرده (برای میان‌یابی). */
    public Cell vacated() {
        return vacated;
    }

    public Direction direction() {
        return direction;
    }

    /** پیشرفت قدم جاری بین ۰ و ۱؛ پیش از شروع و پس از باخت، مار دقیقاً روی خانه‌هایش است. */
    public float progress() {
        return state == State.PLAYING || state == State.PAUSED ? Math.min(1f, elapsed / interval) : 1f;
    }

    /** مسافت طی‌شده‌ی سر بر حسب خانه؛ برای موج مارپیچ. */
    public float travelled() {
        return steps == 0 ? 0f : steps - 1 + progress();
    }

    /** از ۰ (سرعت شروع) تا ۱ (بیشترین سرعت). */
    public float speedFactor() {
        return (START_INTERVAL - interval) / (START_INTERVAL - MIN_INTERVAL);
    }

    public Food food() {
        return food;
    }

    public Food bonus() {
        return bonus;
    }

    public float bonusLeft() {
        return bonus == null ? 0f : bonusLeft;
    }

    public int score() {
        return score;
    }
}
