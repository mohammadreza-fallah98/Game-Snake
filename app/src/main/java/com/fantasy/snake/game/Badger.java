package com.fantasy.snake.game;

/**
 * گورکن عسل‌خوار: سراغ مارها می‌آید. به هر جای بدن مار بازیکن برسد از همان‌جا قطعش می‌کند
 * و مار سرخ و سیاه را کامل می‌خورد. خانه‌اش همیشه داخل زمین (wrap شده) است.
 */
public final class Badger {
    public static final float STEP_SECONDS = 0.45f;
    public static final float LIFE_SECONDS = 15f;

    private Cell cell;
    private Direction heading = Direction.DOWN;
    private float life = LIFE_SECONDS;
    private float clock;
    private float eating;
    private boolean moved;

    Badger(Cell cell) {
        this.cell = cell;
    }

    public Cell cell() {
        return cell;
    }

    public Direction heading() {
        return heading;
    }

    /** ثانیه تا رفتنش. */
    public float life() {
        return life;
    }

    public boolean isEating() {
        return eating > 0f;
    }

    /** پیشرفت حرکت از خانه‌ی قبلی به فعلی؛ ۱ یعنی رسیده. */
    public float moveProgress() {
        return moved ? Math.min(1f, clock / STEP_SECONDS) : 1f;
    }

    /** true یعنی وقت قدم بعدی است. */
    boolean tick(float seconds) {
        life -= seconds;
        if (eating > 0f) {
            eating -= seconds;
            clock = 0f;
            moved = false;
            return false;
        }
        clock += seconds;
        return clock >= STEP_SECONDS;
    }

    void moveTo(Cell to, Direction toward) {
        cell = to;
        heading = toward;
        clock -= STEP_SECONDS;
        moved = true;
    }

    void eat(float seconds) {
        eating = seconds;
    }

    void stay() {
        clock = 0f;
        moved = false;
    }
}
