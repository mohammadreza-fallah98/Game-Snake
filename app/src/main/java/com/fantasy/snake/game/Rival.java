package com.fantasy.snake.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * مار سرخ و سیاهِ کوچک و کُندی که هر چند وقت یک بار می‌آید؛ برخورد مار بازیکن با آن باخت است.
 * مثل مار بازیکن، خانه‌هایش بازنشده نگه داشته می‌شوند.
 */
public final class Rival {
    public static final float STEP_SECONDS = 0.55f;
    public static final float LIFE_SECONDS = 16f;

    private final ArrayList<Cell> body = new ArrayList<>();
    private Cell vacated;
    private Direction direction;
    private float clock;
    private float life;
    private final Arena arena;
    private boolean moved;
    private int steps;

    Rival(Cell head, Direction direction, int length, float life, Arena arena) {
        this.direction = direction;
        this.life = life;
        this.arena = arena;
        for (int i = 0; i < length; i++) body.add(new Cell(head.x - direction.dx * i, head.y - direction.dy * i));
        vacated = new Cell(head.x - direction.dx * length, head.y - direction.dy * length);
    }

    /** از سر به دم، بدون wrap. */
    public List<Cell> body() {
        return Collections.unmodifiableList(body);
    }

    public Cell vacated() {
        return vacated;
    }

    /** پیشرفت قدم جاری بین ۰ و ۱؛ ۱ یعنی ایستاده روی خانه‌هایش. */
    public float progress() {
        return moved ? Math.min(1f, clock / STEP_SECONDS) : 1f;
    }

    public float travelled() {
        return steps == 0 ? 0f : steps - 1 + progress();
    }

    /** ثانیه تا رفتنش. */
    public float life() {
        return life;
    }

    Direction direction() {
        return direction;
    }

    /** خانه‌ی سر روی برد. */
    public Cell head() {
        return body.get(0).wrapped(arena.cols, arena.rows);
    }

    public boolean occupies(Cell wrapped) {
        for (Cell cell : body) {
            if (cell.wrapped(arena.cols, arena.rows).equals(wrapped)) return true;
        }
        return false;
    }

    /** true یعنی وقت قدم بعدی است. */
    boolean tick(float seconds) {
        life -= seconds;
        clock += seconds;
        return clock >= STEP_SECONDS;
    }

    void advance(Direction toward) {
        direction = toward;
        body.add(0, body.get(0).move(toward));
        vacated = body.remove(body.size() - 1);
        clock -= STEP_SECONDS;
        moved = true;
        steps++;
    }

    void stay() {
        clock = 0f;
        moved = false;
    }
}
