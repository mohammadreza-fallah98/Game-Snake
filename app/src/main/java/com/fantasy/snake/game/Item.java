package com.fantasy.snake.game;

/** یک آیتم روی برد. خانه همیشه داخل برد (wrap شده) است. */
public final class Item {
    public final ItemType type;
    private Cell cell;
    private Direction heading;
    private float life;
    private float moveClock;
    private boolean moved;

    Item(ItemType type, Cell cell, Direction heading) {
        this.type = type;
        this.cell = cell;
        this.heading = heading;
        this.life = type.lifetime;
    }

    public Cell cell() {
        return cell;
    }

    public Direction heading() {
        return heading;
    }

    public float life() {
        return life;
    }

    /** پیشرفت حرکت از خانه‌ی قبلی به فعلی؛ ۱ یعنی رسیده (یا اصلاً حرکت نکرده). */
    public float moveProgress() {
        return moved ? Math.min(1f, moveClock / type.movePeriod) : 1f;
    }

    void age(float seconds) {
        life -= seconds;
        moveClock += seconds;
    }

    boolean isDueToMove() {
        return type.movePeriod > 0f && moveClock >= type.movePeriod;
    }

    void moveTo(Cell to, Direction toward) {
        cell = to;
        heading = toward;
        moveClock -= type.movePeriod;
        moved = true;
    }

    void stay() {
        moveClock = 0f;
        moved = false;
    }
}
