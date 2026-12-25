package com.fantasy.snake.game;

/** اندازه‌ی زمین یک مرحله. لبه‌ها به هم وصل‌اند و مختصات جهان سه‌بعدی نسبت به مرکز زمین است. */
public final class Arena {
    public static final Arena STAGE_ONE = new Arena(18, 30);

    public final int cols;
    public final int rows;

    public Arena(int cols, int rows) {
        this.cols = cols;
        this.rows = rows;
    }

    public Cell wrap(Cell cell) {
        return cell.wrapped(cols, rows);
    }

    public float worldX(float cellX) {
        return cellX + 0.5f - cols / 2f;
    }

    public float worldZ(float cellY) {
        return cellY + 0.5f - rows / 2f;
    }

    /** فاصله‌ی خانه‌ای دو خانه روی زمین دوره‌ای. */
    public int distance(Cell a, Cell b) {
        int dx = Math.abs(a.x - b.x), dy = Math.abs(a.y - b.y);
        return Math.min(dx, cols - dx) + Math.min(dy, rows - dy);
    }

    /** فاصله‌ی مربعی (برای «تا چند خانه دورتر»). */
    public int reach(Cell a, Cell b) {
        int dx = Math.abs(a.x - b.x), dy = Math.abs(a.y - b.y);
        return Math.max(Math.min(dx, cols - dx), Math.min(dy, rows - dy));
    }
}
