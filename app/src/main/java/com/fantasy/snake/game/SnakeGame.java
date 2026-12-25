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
public final class SnakeGame implements ItemField.Board {
    public enum State { READY, PLAYING, PAUSED, GAME_OVER }

    public static final int COLS = 18;
    public static final int ROWS = 30;
    public static final int START_LENGTH = 5;
    /** کوتاه‌تر از این شدن یعنی باخت. */
    public static final int MIN_LENGTH = 3;
    public static final float INTERVAL_STEP = 0.003f;
    public static final int BONUS_EVERY = 5;
    public static final float BONUS_SECONDS = 7f;
    public static final float COMBO_SECONDS = 6f;
    public static final int MAX_COMBO = 3;
    public static final int SHRINK_BY = 4;
    public static final int MAGNET_REACH = 2;
    /** جهش: چند خانه‌ی سریع. */
    public static final int DASH_CELLS = 3;
    public static final float BRAKE_SECONDS = 0.4f;
    private static final float DASH_FACTOR = 0.35f;
    private static final float DASH_REST = 0.6f;
    private static final float BRAKE_REST = 1.2f;
    private static final float FIRST_RIVAL_SECONDS = 18f;
    private static final int RIVAL_DISTANCE = 8;
    private static final float SLOW_FACTOR = 1.45f;
    private static final float TURBO_FACTOR = 0.72f;
    private static final float MAX_FRAME_SECONDS = 0.1f;
    private static final int MAX_QUEUED_TURNS = 2;
    private static final Cell START = new Cell(9, 15);
    private static final Cell FIRST_FOOD = new Cell(9, 9);
    private static final FoodType[] NORMAL_FOOD = {
            FoodType.APPLE, FoodType.CHERRY, FoodType.BANANA, FoodType.STRAWBERRY, FoodType.WATERMELON};
    private static final ItemType[] MYSTERY_OUTCOMES = {
            ItemType.GHOST, ItemType.SHIELD, ItemType.SLOW, ItemType.TURBO, ItemType.MAGNET, ItemType.SHRINK, ItemType.POISON};

    private final Random random;
    private final ArrayList<Cell> body = new ArrayList<>();
    private final ArrayDeque<Direction> turns = new ArrayDeque<>();
    private final List<GameEvent> events = new ArrayList<>();
    private final Effects effects = new Effects();
    private final ItemField field;
    private Difficulty difficulty = Difficulty.NORMAL;
    private Cell vacated;
    private Direction direction;
    private State state;
    private Food food;
    private Food bonus;
    private float bonusLeft;
    private float baseInterval;
    private float elapsed;
    private float comboLeft;
    private int combo;
    private int pendingGrowth;
    private boolean passing;
    private int dashCells;
    private float dashRest;
    private float brakeLeft;
    private float brakeRest;
    private Rival rival;
    private float rivalWait;
    private int score;
    private int eaten;
    private int steps;

    public SnakeGame(Random random) {
        this.random = random;
        this.field = new ItemField(random);
        reset();
    }

    public void reset() {
        body.clear();
        for (int i = 0; i < START_LENGTH; i++) body.add(new Cell(START.x, START.y + i));
        vacated = new Cell(START.x, START.y + START_LENGTH);
        direction = Direction.UP;
        turns.clear();
        events.clear();
        effects.reset();
        field.reset();
        state = State.READY;
        food = new Food(FIRST_FOOD, FoodType.APPLE);
        bonus = null;
        bonusLeft = 0f;
        baseInterval = difficulty.startInterval;
        elapsed = 0f;
        comboLeft = 0f;
        combo = 1;
        pendingGrowth = 0;
        passing = false;
        dashCells = 0;
        dashRest = 0f;
        brakeLeft = 0f;
        brakeRest = 0f;
        rival = null;
        rivalWait = FIRST_RIVAL_SECONDS;
        score = 0;
        eaten = 0;
        steps = 0;
    }

    /** سطح تازه یک دور تازه است. */
    public void setDifficulty(Difficulty value) {
        difficulty = value;
        reset();
    }

    public void start() {
        if (state != State.READY) return;
        state = State.PLAYING;
        // اولین قدم در همان فریم بعد برداشته می‌شود تا سر مار به عقب نپرد
        elapsed = interval();
    }

    public void pause() {
        if (state == State.PLAYING) state = State.PAUSED;
    }

    public void resume() {
        if (state == State.PAUSED) state = State.PLAYING;
    }

    /** پیچیدن به جهت مطلق؛ برگشت به عقب و تکرار جهت فعلی پذیرفته نمی‌شود. */
    public boolean turn(Direction wanted) {
        // زهر کنترل‌ها را برعکس می‌کند
        Direction actual = effects.confused > 0f ? wanted.opposite() : wanted;
        Direction planned = plannedDirection();
        if (state != State.PLAYING || turns.size() >= MAX_QUEUED_TURNS) return false;
        if (actual == planned || actual == planned.opposite()) return false;
        turns.add(actual);
        return true;
    }

    public boolean turnLeft() {
        return turn(plannedDirection().turnLeft());
    }

    public boolean turnRight() {
        return turn(plannedDirection().turnRight());
    }

    /**
     * فرمان نمای بالا: همان جهتِ حرکت یعنی جهش، جهت عکس یعنی ترمز کوتاه، جهت‌های دیگر پیچ.
     * پیش از اولین قدم یا وقتی پیچی در صف است جهش و ترمز نداریم.
     */
    public boolean steer(Direction wanted) {
        if (state != State.PLAYING) return false;
        Direction actual = effects.confused > 0f ? wanted.opposite() : wanted;
        if (turns.isEmpty() && steps > 0) {
            if (actual == direction) return dash();
            if (actual == direction.opposite()) return brake();
        }
        return turn(wanted);
    }

    private boolean dash() {
        if (dashCells > 0 || dashRest > 0f) return false;
        float done = elapsed / interval();
        brakeLeft = 0f;
        dashCells = DASH_CELLS;
        // پیشرفت قدم حفظ می‌شود تا سر مار نپرد
        elapsed = done * interval();
        emit(GameEvent.Type.DASH, null, null, 0);
        return true;
    }

    private boolean brake() {
        if (brakeLeft > 0f || brakeRest > 0f) return false;
        float done = elapsed / interval();
        dashCells = 0;
        elapsed = done * interval();
        brakeLeft = BRAKE_SECONDS;
        brakeRest = BRAKE_SECONDS + BRAKE_REST;
        emit(GameEvent.Type.BRAKE, null, null, 0);
        return true;
    }

    private Direction plannedDirection() {
        return turns.isEmpty() ? direction : turns.peekLast();
    }

    /** زمان را جلو می‌برد و رویدادهای تازه (از جمله رویدادهای ورودی‌ها) را برمی‌گرداند. */
    public List<GameEvent> update(float seconds) {
        if (state == State.PLAYING) advance(Math.min(seconds, MAX_FRAME_SECONDS));
        if (events.isEmpty()) return Collections.emptyList();
        List<GameEvent> happened = new ArrayList<>(events);
        events.clear();
        return happened;
    }

    private void advance(float dt) {
        effects.tick(dt);
        dashRest = Math.max(0f, dashRest - dt);
        brakeRest = Math.max(0f, brakeRest - dt);
        if (comboLeft > 0f) {
            comboLeft -= dt;
            if (comboLeft <= 0f) combo = 1;
        }
        if (bonus != null) {
            bonusLeft -= dt;
            if (bonusLeft <= 0f) {
                emit(GameEvent.Type.BONUS_EXPIRED, bonus.type, null, 0);
                bonus = null;
            }
        }
        field.update(dt, this, difficulty);
        updateRival(dt);
        // آیتم متحرک ممکن است خودش به سر مار خورده باشد
        Item ran = field.at(head());
        if (ran != null) interact(ran);
        if (brakeLeft > 0f) {
            brakeLeft -= dt;
            return;
        }
        elapsed += dt;
        while (state == State.PLAYING && elapsed >= interval()) {
            elapsed -= interval();
            step();
        }
    }

    private void updateRival(float dt) {
        if (rival == null) {
            if (!field.isSpawning()) return;
            rivalWait -= dt;
            if (rivalWait > 0f) return;
            rival = findRivalSpot();
            if (rival == null) rivalWait = 3f;
            else emit(GameEvent.Type.RIVAL_APPEARED, null, null, 0);
            return;
        }
        boolean due = rival.tick(dt);
        if (rival.life() <= 0f) {
            emit(GameEvent.Type.RIVAL_LEFT, null, null, 0);
            rival = null;
            rivalWait = 20f + random.nextFloat() * 12f;
        } else if (due) {
            moveRival();
        }
    }

    /** بیشتر مستقیم می‌رود. خودش هیچ‌وقت به مار بازیکن نمی‌خورد و جلوی سر او هم نمی‌پرد. */
    private void moveRival() {
        Cell ahead = head().move(direction).wrapped(COLS, ROWS);
        List<Direction> open = new ArrayList<>();
        for (Direction way : Direction.values()) {
            if (way == rival.direction().opposite()) continue;
            Cell next = rival.head().move(way).wrapped(COLS, ROWS);
            if (isEmpty(next) && !next.equals(ahead)) open.add(way);
        }
        if (open.isEmpty()) rival.stay();
        else if (open.contains(rival.direction()) && random.nextFloat() < 0.7f) rival.advance(rival.direction());
        else rival.advance(open.get(random.nextInt(open.size())));
    }

    private Rival findRivalSpot() {
        for (int attempt = 0; attempt < 80; attempt++) {
            Rival candidate = new Rival(new Cell(random.nextInt(COLS), random.nextInt(ROWS)),
                    Direction.values()[random.nextInt(4)]);
            boolean fits = true;
            for (Cell cell : candidate.body()) {
                Cell at = cell.wrapped(COLS, ROWS);
                fits &= isEmpty(at) && ItemField.isFair(at, this) && ItemField.distance(at, head()) >= RIVAL_DISTANCE;
            }
            if (fits) return candidate;
        }
        return null;
    }

    private void step() {
        Direction next = turns.poll();
        if (next != null) direction = next;
        Cell head = body.get(0).move(direction);
        Cell at = head.wrapped(COLS, ROWS);
        if (!occupies(at)) {
            passing = false;
        } else if (!passing) {
            if (effects.ghost == 0) {
                die();
                return;
            }
            // یک بار مصرف تا وقتی سر از روی بدن بیرون برود
            effects.ghost--;
            passing = true;
            emit(GameEvent.Type.GHOST_USED, null, null, 0);
        }
        if (rival != null && rival.occupies(at)) {
            // سپر و روح جلوی این یکی را نمی‌گیرند
            emit(GameEvent.Type.RIVAL_BIT, null, null, 0);
            die();
            return;
        }
        body.add(0, head);
        steps++;
        if (dashCells > 0) {
            float done = elapsed / interval();
            dashCells--;
            if (dashCells == 0) {
                dashRest = DASH_REST;
                elapsed = done * interval();
            }
        }
        Food taken = reaches(at, food) ? food : reaches(at, bonus) ? bonus : null;
        if (taken != null) pendingGrowth++;
        if (pendingGrowth > 0) {
            pendingGrowth--;
            vacated = body.get(body.size() - 1);
        } else {
            vacated = body.remove(body.size() - 1);
        }
        if (taken != null) eat(taken);
        Item item = itemAt(at);
        if (state == State.PLAYING && item != null) interact(item);
    }

    private boolean reaches(Cell at, Food target) {
        return target != null && within(at, target.cell, effects.magnet > 0f ? MAGNET_REACH : 0);
    }

    private Item itemAt(Cell at) {
        Item direct = field.at(at);
        if (direct != null || effects.magnet <= 0f) return direct;
        // آهنربا فقط جایزه‌ها را می‌کشد، نه خطر و شیشه
        for (Item item : field.items()) {
            if (item.type.kind == ItemType.Kind.PRIZE && within(at, item.cell(), MAGNET_REACH)) return item;
        }
        return null;
    }

    private static boolean within(Cell a, Cell b, int reach) {
        int dx = Math.abs(a.x - b.x), dy = Math.abs(a.y - b.y);
        return Math.min(dx, COLS - dx) <= reach && Math.min(dy, ROWS - dy) <= reach;
    }

    /** امتیاز با ضریب زنجیره (خوردن پشت سر هم) و توربو. */
    private int reward(int points) {
        combo = comboLeft > 0f ? Math.min(MAX_COMBO, combo + 1) : 1;
        comboLeft = COMBO_SECONDS;
        int gained = points * combo * (effects.turbo > 0f ? 2 : 1);
        score += gained;
        return gained;
    }

    private void eat(Food taken) {
        int gained = reward(taken.type.points);
        baseInterval = Math.max(difficulty.minInterval, baseInterval - INTERVAL_STEP);
        emit(GameEvent.Type.ATE, taken.type, null, gained);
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
                emit(GameEvent.Type.BONUS_APPEARED, bonus.type, null, 0);
            }
        }
    }

    private void interact(Item item) {
        field.remove(item);
        ItemType type = item.type;
        switch (type.kind) {
            case POTION: {
                boolean mystery = type == ItemType.MYSTERY;
                ItemType result = mystery ? MYSTERY_OUTCOMES[random.nextInt(MYSTERY_OUTCOMES.length)] : type;
                apply(result);
                events.add(new GameEvent(GameEvent.Type.PICKUP, null, result, mystery, 0, body.get(0)));
                break;
            }
            case PRIZE:
                pendingGrowth++;
                emit(GameEvent.Type.PRIZE, null, type, reward(type.value));
                break;
            default:
                hit(type);
                break;
        }
    }

    private void hit(ItemType hazard) {
        if (effects.shield > 0) {
            effects.shield--;
            emit(GameEvent.Type.SHIELD_USED, null, hazard, 0);
            return;
        }
        combo = 1;
        comboLeft = 0f;
        emit(GameEvent.Type.HIT, null, hazard, 0);
        if (hazard == ItemType.POISON) apply(ItemType.POISON);
        else if (body.size() - hazard.value < MIN_LENGTH) die();
        else shrink(hazard.value);
    }

    private void apply(ItemType power) {
        switch (power) {
            case GHOST:
                effects.ghost = Math.min(Effects.MAX_CHARGES, effects.ghost + 1);
                break;
            case SHIELD:
                effects.shield = Math.min(Effects.MAX_CHARGES, effects.shield + 1);
                break;
            case SLOW:
                effects.slow = Effects.SLOW_SECONDS;
                effects.turbo = 0f;
                break;
            case TURBO:
                effects.turbo = Effects.TURBO_SECONDS;
                effects.slow = 0f;
                break;
            case MAGNET:
                effects.magnet = Effects.MAGNET_SECONDS;
                break;
            case SHRINK:
                shrink(SHRINK_BY);
                break;
            case POISON:
                effects.confused = Effects.CONFUSE_SECONDS;
                turns.clear();
                break;
            default:
                throw new IllegalArgumentException("Not a power: " + power);
        }
    }

    /** از دم کم می‌کند ولی هیچ‌وقت کوتاه‌تر از حداقل نمی‌شود. */
    private void shrink(int segments) {
        pendingGrowth = 0;
        for (int i = 0; i < segments && body.size() > MIN_LENGTH; i++) vacated = body.remove(body.size() - 1);
    }

    private void die() {
        state = State.GAME_OVER;
        turns.clear();
        dashCells = 0;
        brakeLeft = 0f;
        emit(GameEvent.Type.DIED, null, null, 0);
    }

    private void emit(GameEvent.Type type, FoodType foodType, ItemType item, int points) {
        events.add(new GameEvent(type, foodType, item, false, points, body.get(0)));
    }

    private boolean occupies(Cell wrapped) {
        for (Cell cell : body) {
            if (cell.wrapped(COLS, ROWS).equals(wrapped)) return true;
        }
        return false;
    }

    private Food spawn(FoodType type) {
        List<Cell> free = new ArrayList<>();
        for (int y = 0; y < ROWS; y++) {
            for (int x = 0; x < COLS; x++) {
                Cell cell = new Cell(x, y);
                if (isEmpty(cell)) free.add(cell);
            }
        }
        return free.isEmpty() ? null : new Food(free.get(random.nextInt(free.size())), type);
    }

    @Override
    public boolean isEmpty(Cell wrapped) {
        return !occupies(wrapped) && field.at(wrapped) == null && (rival == null || !rival.occupies(wrapped))
                && (food == null || !food.cell.equals(wrapped)) && (bonus == null || !bonus.cell.equals(wrapped));
    }

    /** خانه‌ی سر روی برد. */
    @Override
    public Cell head() {
        return body.get(0).wrapped(COLS, ROWS);
    }

    @Override
    public Direction direction() {
        return direction;
    }

    public State state() {
        return state;
    }

    public Difficulty difficulty() {
        return difficulty;
    }

    /** خانه‌های بدن از سر به دم، بدون wrap. */
    public List<Cell> body() {
        return Collections.unmodifiableList(body);
    }

    /** خانه‌ای که دم در آخرین قدم ترک کرده (برای میان‌یابی). */
    public Cell vacated() {
        return vacated;
    }

    /** ثانیه برای هر خانه، با اثر شیشه‌ها و جهش. */
    public float interval() {
        return dashCells > 0 ? cruiseInterval() * DASH_FACTOR : cruiseInterval();
    }

    private float cruiseInterval() {
        float value = baseInterval;
        if (effects.slow > 0f) value *= SLOW_FACTOR;
        if (effects.turbo > 0f) value *= TURBO_FACTOR;
        return value;
    }

    /** پیشرفت قدم جاری بین ۰ و ۱؛ پیش از شروع و پس از باخت، مار دقیقاً روی خانه‌هایش است. */
    public float progress() {
        return state == State.PLAYING || state == State.PAUSED ? Math.min(1f, elapsed / interval()) : 1f;
    }

    /** مسافت طی‌شده‌ی سر بر حسب خانه؛ برای موج مارپیچ. */
    public float travelled() {
        return steps == 0 ? 0f : steps - 1 + progress();
    }

    /** از ۰ (سرعت شروع این سطح) تا ۱ (بیشترین سرعت آن). */
    public float speedFactor() {
        float factor = (difficulty.startInterval - cruiseInterval()) / (difficulty.startInterval - difficulty.minInterval);
        return Math.max(0f, Math.min(1f, factor));
    }

    /** سر مار الان دارد از روی بدن خودش رد می‌شود. */
    public boolean isPassing() {
        return passing;
    }

    public boolean isDashing() {
        return dashCells > 0;
    }

    public boolean isBraking() {
        return brakeLeft > 0f;
    }

    /** مار سرخ و سیاه، یا null وقتی در صحنه نیست. */
    public Rival rival() {
        return rival;
    }

    public Effects effects() {
        return effects;
    }

    public List<Item> items() {
        return field.items();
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

    /** ضریب زنجیره‌ی فعلی (۱ یعنی زنجیره‌ای نیست). */
    public int combo() {
        return combo;
    }

    /** تعداد خوراکی‌های معمولی خورده‌شده. */
    public int eaten() {
        return eaten;
    }

    public int score() {
        return score;
    }

    // ------ فقط برای تست‌ها

    void setSpawning(boolean enabled) {
        field.setSpawning(enabled);
    }

    Item place(ItemType type, Cell cell) {
        return field.add(type, cell);
    }

    Rival placeRival(Cell head, Direction direction) {
        rival = new Rival(head, direction);
        return rival;
    }
}
