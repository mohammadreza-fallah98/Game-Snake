package com.fantasy.snake.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** ظاهر شدن، حرکت و ناپدید شدن آیتم‌ها. */
final class ItemField {
    /** چیزی که زمین باید از مار و غذا بداند. */
    interface Board {
        /** خانه‌ای که مار، غذا و هیچ آیتمی در آن نیست. */
        boolean isEmpty(Cell wrapped);

        Cell head();

        Direction direction();
    }

    static final int MAX_POTIONS = 2;
    /** خطر هیچ‌وقت نزدیک سر یا درست جلوی آن ظاهر نمی‌شود. */
    static final int SAFE_DISTANCE = 6;
    static final int CLEAR_AHEAD = 8;
    private static final ItemType[] POTIONS = {
            ItemType.GHOST, ItemType.GHOST, ItemType.SHIELD, ItemType.SHIELD, ItemType.SLOW, ItemType.TURBO,
            ItemType.TURBO, ItemType.MAGNET, ItemType.SHRINK, ItemType.MYSTERY};
    private static final ItemType[] HAZARDS = {
            ItemType.THORN, ItemType.THORN, ItemType.THORN, ItemType.BOMB, ItemType.POISON, ItemType.SPIKE_BALL};
    private static final ItemType[] PRIZES = {
            ItemType.MOUSE, ItemType.MOUSE, ItemType.BUTTERFLY, ItemType.BUTTERFLY, ItemType.STAR};

    private final Random random;
    private final List<Item> items = new ArrayList<>();
    private float potionClock;
    private float prizeClock;
    private float hazardClock;
    private boolean spawning = true;

    ItemField(Random random) {
        this.random = random;
        reset();
    }

    void reset() {
        items.clear();
        potionClock = 5f;
        prizeClock = 10f;
        hazardClock = 6f;
    }

    void setSpawning(boolean enabled) {
        spawning = enabled;
    }

    boolean isSpawning() {
        return spawning;
    }

    List<Item> items() {
        return Collections.unmodifiableList(items);
    }

    Item add(ItemType type, Cell cell) {
        Item item = new Item(type, cell, Direction.values()[random.nextInt(4)]);
        items.add(item);
        return item;
    }

    void remove(Item item) {
        items.remove(item);
    }

    Item at(Cell wrapped) {
        for (Item item : items) if (item.cell().equals(wrapped)) return item;
        return null;
    }

    void update(float seconds, Board board, Difficulty difficulty) {
        for (Iterator<Item> each = items.iterator(); each.hasNext(); ) {
            Item item = each.next();
            item.age(seconds);
            if (item.life() <= 0f) each.remove();
            else if (item.isDueToMove()) move(item, board);
        }
        if (!spawning) return;
        potionClock -= seconds;
        if (potionClock <= 0f) {
            potionClock = 7f + random.nextFloat() * 3f;
            if (count(ItemType.Kind.POTION) < MAX_POTIONS) spawn(POTIONS, board);
        }
        prizeClock -= seconds;
        if (prizeClock <= 0f) {
            prizeClock = 12f + random.nextFloat() * 5f;
            if (count(ItemType.Kind.PRIZE) == 0) spawn(PRIZES, board);
        }
        hazardClock -= seconds;
        if (hazardClock <= 0f) {
            hazardClock = 4f;
            if (count(ItemType.Kind.HAZARD) < difficulty.hazards) spawn(HAZARDS, board);
        }
    }

    int count(ItemType.Kind kind) {
        int count = 0;
        for (Item item : items) if (item.type.kind == kind) count++;
        return count;
    }

    private void spawn(ItemType[] choices, Board board) {
        ItemType type = choices[random.nextInt(choices.length)];
        List<Cell> free = new ArrayList<>();
        for (int y = 0; y < SnakeGame.ROWS; y++) {
            for (int x = 0; x < SnakeGame.COLS; x++) {
                Cell cell = new Cell(x, y);
                if (board.isEmpty(cell) && (type.kind != ItemType.Kind.HAZARD || isFair(cell, board))) free.add(cell);
            }
        }
        if (!free.isEmpty()) add(type, free.get(random.nextInt(free.size())));
    }

    static boolean isFair(Cell cell, Board board) {
        if (distance(cell, board.head()) < SAFE_DISTANCE) return false;
        Cell ahead = board.head();
        for (int i = 0; i < CLEAR_AHEAD; i++) {
            ahead = ahead.move(board.direction()).wrapped(SnakeGame.COLS, SnakeGame.ROWS);
            if (ahead.equals(cell)) return false;
        }
        return true;
    }

    private void move(Item item, Board board) {
        Direction best = null;
        float bestScore = -1f;
        for (Direction direction : Direction.values()) {
            Cell next = item.cell().move(direction).wrapped(SnakeGame.COLS, SnakeGame.ROWS);
            // رفتن روی سر مار مجاز است (برخورد)، روی بقیه‌ی چیزها نه
            if (!board.isEmpty(next) && !next.equals(board.head())) continue;
            float score = preference(item, direction, next, board);
            if (score > bestScore) {
                bestScore = score;
                best = direction;
            }
        }
        if (best == null) item.stay();
        else item.moveTo(item.cell().move(best).wrapped(SnakeGame.COLS, SnakeGame.ROWS), best);
    }

    /** موش از مار فرار می‌کند، پروانه پرسه می‌زند، ستاره و گوی تیغ‌دار تا بتوانند مستقیم می‌روند. */
    private float preference(Item item, Direction direction, Cell next, Board board) {
        boolean straight = direction == item.heading();
        switch (item.type) {
            case MOUSE:
                return distance(next, board.head()) + random.nextFloat() * 1.5f;
            case BUTTERFLY:
                return random.nextFloat() + (straight ? 0.6f : 0f);
            default:
                return straight ? 10f : random.nextFloat();
        }
    }

    /** فاصله‌ی خانه‌ای روی برد دوره‌ای. */
    static int distance(Cell a, Cell b) {
        int dx = Math.abs(a.x - b.x), dy = Math.abs(a.y - b.y);
        return Math.min(dx, SnakeGame.COLS - dx) + Math.min(dy, SnakeGame.ROWS - dy);
    }
}
