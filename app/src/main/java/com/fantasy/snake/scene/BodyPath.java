package com.fantasy.snake.scene;

import com.fantasy.snake.game.Arena;
import com.fantasy.snake.game.Cell;
import com.fantasy.snake.game.SnakeGame;

import java.util.List;

/**
 * مسیر پیوسته‌ی بدن مار در جهان سه‌بعدی: میان‌یابی بین دو قدم، گرد کردن پیچ‌ها و موج مارپیچ.
 * s فاصله از سر بر حسب خانه است.
 */
public final class BodyPath {
    static final float WAVE_AMPLITUDE = 0.17f;
    static final float WAVE_LENGTH = 2.6f;
    private static final float CORNER_WINDOW = 0.45f;
    private static final float TANGENT_STEP = 0.3f;

    private float[] px = new float[64];
    private float[] pz = new float[64];
    private float[] distance = new float[64];
    private int count;
    private float travelled;
    private final float[] ahead = new float[2];
    private final float[] behind = new float[2];
    private final float[] before = new float[2];
    private final float[] after = new float[2];

    private Arena arena = Arena.STAGE_ONE;

    /** اندازه‌ی زمینی که مختصات خانه‌ها نسبت به مرکز آن است. */
    void setArena(Arena value) {
        arena = value;
    }

    public void update(SnakeGame game) {
        arena = game.arena();
        update(game.body(), game.vacated(), game.progress(), game.travelled());
    }

    void update(List<Cell> body, Cell vacated, float progress, float travelledCells) {
        int size = body.size();
        ensure(size + 1);
        travelled = travelledCells;
        Cell head = body.get(0);
        Cell neck = body.get(1);
        px[0] = arena.worldX(neck.x + (head.x - neck.x) * progress);
        pz[0] = arena.worldZ(neck.y + (head.y - neck.y) * progress);
        for (int i = 1; i < size; i++) {
            px[i] = arena.worldX(body.get(i).x);
            pz[i] = arena.worldZ(body.get(i).y);
        }
        Cell tail = body.get(size - 1);
        px[size] = arena.worldX(vacated.x + (tail.x - vacated.x) * progress);
        pz[size] = arena.worldZ(vacated.y + (tail.y - vacated.y) * progress);
        count = size + 1;
        distance[0] = 0f;
        for (int i = 1; i < count; i++) {
            float dx = px[i] - px[i - 1], dz = pz[i] - pz[i - 1];
            distance[i] = distance[i - 1] + (float) Math.sqrt(dx * dx + dz * dz);
        }
    }

    public float length() {
        return distance[count - 1];
    }

    /** موقعیت سر بدون گرد کردن و موج؛ دوربین همین را دنبال می‌کند. */
    public float headX() {
        return px[0];
    }

    public float headZ() {
        return pz[0];
    }

    /** نقطه‌ی مسیر در فاصله‌ی s با پیچ‌های گرد شده. */
    public void point(float s, float[] out) {
        float window = Math.max(0f, Math.min(CORNER_WINDOW, Math.min(s, length() - s)));
        float x = 0f, z = 0f;
        for (int tap = -2; tap <= 2; tap++) {
            float at = Math.max(0f, Math.min(length(), s + tap * window / 2f));
            int i = 1;
            while (i < count - 1 && distance[i] < at) i++;
            float segment = distance[i] - distance[i - 1];
            float t = segment > 0f ? (at - distance[i - 1]) / segment : 0f;
            x += px[i - 1] + (px[i] - px[i - 1]) * t;
            z += pz[i - 1] + (pz[i] - pz[i - 1]) * t;
        }
        out[0] = x / 5f;
        out[1] = z / 5f;
    }

    /**
     * نمونه‌ی موج‌دار: out = {x, z, dirX, dirZ} که جهت رو به سر است. موج به زمین (نه به بدن)
     * چسبیده تا هر بند از همان مسیر مارپیچ سر عبور کند. idlePhase وقتی مار ایستاده موج می‌دهد.
     */
    public void sample(float s, float idlePhase, float[] out) {
        waved(Math.max(0f, s - TANGENT_STEP / 2f), idlePhase, ahead);
        waved(Math.min(length(), s + TANGENT_STEP / 2f), idlePhase, behind);
        float dx = ahead[0] - behind[0], dz = ahead[1] - behind[1];
        float size = (float) Math.sqrt(dx * dx + dz * dz);
        waved(s, idlePhase, ahead);
        out[0] = ahead[0];
        out[1] = ahead[1];
        out[2] = size > 1e-5f ? dx / size : 0f;
        out[3] = size > 1e-5f ? dz / size : -1f;
    }

    private void waved(float s, float idlePhase, float[] out) {
        point(Math.max(0f, s - TANGENT_STEP / 2f), before);
        point(Math.min(length(), s + TANGENT_STEP / 2f), after);
        float tx = before[0] - after[0], tz = before[1] - after[1];
        float size = (float) Math.sqrt(tx * tx + tz * tz);
        point(s, out);
        if (size < 1e-5f) return;
        float offset = waveOffset(s, idlePhase);
        out[0] += -tz / size * offset;
        out[1] += tx / size * offset;
    }

    float waveOffset(float s, float idlePhase) {
        float grow = Math.min(1f, s / 1.6f);
        float envelope = 0.25f + 0.75f * grow * grow * (3f - 2f * grow);
        double phase = 2.0 * Math.PI * (travelled - s) / WAVE_LENGTH + idlePhase;
        return WAVE_AMPLITUDE * envelope * (float) Math.sin(phase);
    }

    private void ensure(int needed) {
        if (px.length >= needed) return;
        int size = Math.max(needed, px.length * 2);
        px = new float[size];
        pz = new float[size];
        distance = new float[size];
    }
}
