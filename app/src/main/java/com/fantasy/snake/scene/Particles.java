package com.fantasy.snake.scene;

import com.fantasy.snake.game.SnakeGame;

import java.util.Random;

/** جرقه‌های خوردن/مردن و کرم‌های شب‌تاب محیط. خروجی: x,y,z,r,g,b,a,size برای هر نقطه. */
public final class Particles {
    public static final int FLOATS = 8;
    private static final int CAPACITY = 320;
    private static final int FIREFLIES = 70;
    public static final int BUFFER_FLOATS = (CAPACITY + FIREFLIES) * FLOATS;

    private final Random random;
    private final float[][] state = new float[CAPACITY][12];
    private final float[][] fireflies = new float[FIREFLIES][4];
    private int next;

    public Particles(Random random) {
        this.random = random;
        for (float[] fly : fireflies) {
            fly[0] = (random.nextFloat() - 0.5f) * SnakeGame.COLS;
            fly[1] = 0.3f + random.nextFloat() * 2.2f;
            fly[2] = (random.nextFloat() - 0.5f) * SnakeGame.ROWS;
            fly[3] = random.nextFloat() * 6.28f;
        }
    }

    public void burst(float x, float y, float z, float red, float green, float blue, int count, float power) {
        for (int i = 0; i < count; i++) {
            float[] p = state[next];
            next = (next + 1) % CAPACITY;
            double angle = random.nextFloat() * Math.PI * 2.0;
            float speed = power * (0.35f + random.nextFloat() * 0.65f);
            p[0] = x;
            p[1] = y;
            p[2] = z;
            p[3] = (float) Math.cos(angle) * speed;
            p[4] = power * (0.5f + random.nextFloat());
            p[5] = (float) Math.sin(angle) * speed;
            p[6] = 0.6f + random.nextFloat() * 0.5f; // عمر باقی‌مانده
            p[7] = p[6];
            p[8] = red;
            p[9] = green;
            p[10] = blue;
            p[11] = 0.18f + random.nextFloat() * 0.22f;
        }
    }

    public void clear() {
        for (float[] p : state) p[6] = 0f;
    }

    public void update(float seconds) {
        for (float[] p : state) {
            if (p[6] <= 0f) continue;
            p[6] -= seconds;
            p[0] += p[3] * seconds;
            p[1] += p[4] * seconds;
            p[2] += p[5] * seconds;
            p[4] -= 9f * seconds;
            if (p[1] < 0.05f) {
                p[1] = 0.05f;
                p[4] *= -0.4f;
            }
        }
    }

    /** نقاط زنده را نزدیک دوربین در out می‌نویسد و تعدادشان را برمی‌گرداند. */
    public int write(float[] out, CameraRig camera, float time) {
        int count = 0;
        for (float[] p : state) {
            if (p[6] <= 0f) continue;
            float alpha = Math.min(1f, p[6] / p[7] * 1.5f);
            put(out, count++, camera.wrapX(p[0]), p[1], camera.wrapZ(p[2]), p[8], p[9], p[10], alpha, p[11]);
        }
        for (int i = 0; i < FIREFLIES; i++) {
            float[] f = fireflies[i];
            float x = camera.wrapX(f[0] + (float) Math.sin(time * 0.5f + f[3]) * 0.8f);
            float y = f[1] + (float) Math.sin(time * 1.3f + f[3] * 2f) * 0.25f;
            float z = camera.wrapZ(f[2] + (float) Math.cos(time * 0.4f + f[3]) * 0.8f);
            float glow = 0.35f + 0.35f * (float) Math.sin(time * 2.4f + f[3] * 3f);
            boolean warm = i % 3 == 0;
            put(out, count++, x, y, z, warm ? 1f : 0.5f, warm ? 0.85f : 0.9f, warm ? 0.4f : 1f, glow, 0.16f);
        }
        return count;
    }

    private static void put(float[] out, int index, float x, float y, float z, float r, float g, float b, float a, float size) {
        int at = index * FLOATS;
        out[at] = x;
        out[at + 1] = y;
        out[at + 2] = z;
        out[at + 3] = r;
        out[at + 4] = g;
        out[at + 5] = b;
        out[at + 6] = a;
        out[at + 7] = size;
    }
}
