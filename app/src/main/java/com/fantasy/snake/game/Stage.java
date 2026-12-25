package com.fantasy.snake.game;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/** بیست مرحله: هر مرحله زمین بزرگ‌تر، مار سرخ بلندتر و از مرحله‌ی ۴ مانع ثابت. */
public final class Stage {
    public static final int COUNT = 20;
    public static final float SECONDS = 300f;
    public static final int FIRST_OBSTACLE_STAGE = 4;
    /** دور خانه‌ی شروع و مسیر پیش رو خالی می‌ماند. */
    private static final int CLEAR_AROUND = 4;
    private static final int CLEAR_AHEAD = 12;
    private static final int LONGEST_WALL = 3;

    public final int number;
    public final Arena arena;

    private Stage(int number) {
        this.number = number;
        this.arena = new Arena(18 + 2 * (number / 2), 30 + 2 * ((number - 1) / 2));
    }

    public static Stage of(int number) {
        return new Stage(Math.max(1, Math.min(COUNT, number)));
    }

    /** طولی که با رسیدن به آن مرحله تمام می‌شود. */
    public int targetLength() {
        return 14 + number;
    }

    public int rivalLength() {
        return 3 + number;
    }

    public int obstacleCount() {
        return number < FIRST_OBSTACLE_STAGE ? 0 : (number - FIRST_OBSTACLE_STAGE + 1) * 3;
    }

    /** هر مرحله‌ی پنجم: مار سرخ زودتر می‌آید و بیشتر می‌ماند. */
    public boolean isBoss() {
        return number % 5 == 0;
    }

    public Cell start() {
        return new Cell(arena.cols / 2, arena.rows / 2);
    }

    /**
     * دیوارهای کوتاه با حداقل دو خانه فاصله از هم، تا هیچ بخشی از زمین بسته نشود.
     * چیدمان هر مرحله همیشه یکسان است تا بازیکن یاد بگیرد.
     */
    public Set<Cell> obstacles() {
        Random random = new Random(number * 7919L);
        Set<Cell> placed = new HashSet<>();
        int wanted = obstacleCount();
        for (int attempt = 0; attempt < 4000 && placed.size() < wanted; attempt++) {
            Cell anchor = new Cell(random.nextInt(arena.cols), random.nextInt(arena.rows));
            Direction way = random.nextBoolean() ? Direction.RIGHT : Direction.DOWN;
            int length = Math.min(wanted - placed.size(), 1 + random.nextInt(LONGEST_WALL));
            Set<Cell> wall = new HashSet<>();
            boolean fits = true;
            Cell cell = anchor;
            for (int i = 0; i < length; i++) {
                fits &= isFree(cell, placed);
                wall.add(cell);
                cell = arena.wrap(cell.move(way));
            }
            if (fits) placed.addAll(wall);
        }
        return placed;
    }

    private boolean isFree(Cell cell, Set<Cell> placed) {
        Cell start = start();
        if (arena.reach(cell, start) <= CLEAR_AROUND) return false;
        if (cell.x == start.x && start.y - cell.y >= 0 && start.y - cell.y <= CLEAR_AHEAD) return false;
        for (Cell other : placed) {
            if (arena.reach(cell, other) <= 2) return false;
        }
        return true;
    }
}
