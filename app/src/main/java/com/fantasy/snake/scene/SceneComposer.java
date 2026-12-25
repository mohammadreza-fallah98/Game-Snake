package com.fantasy.snake.scene;

import com.fantasy.snake.game.Food;
import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.SnakeGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** وضعیت بازی را به فهرست اشیای سه‌بعدی تبدیل می‌کند. */
public final class SceneComposer {
    private static final float HEAD_SCALE = 1.1f;
    private static final float TAIL_SCALE = 0.62f;

    private static final class Decoration {
        final MeshId mesh;
        final float x, z, yaw, scale, red, green, blue;

        Decoration(MeshId mesh, float x, float z, float yaw, float scale, float red, float green, float blue) {
            this.mesh = mesh;
            this.x = x;
            this.z = z;
            this.yaw = yaw;
            this.scale = scale;
            this.red = red;
            this.green = green;
            this.blue = blue;
        }
    }

    private final List<Decoration> decorations = new ArrayList<>();
    private final float[] sample = new float[4];
    private final float[] tint = new float[3];

    /** اشیای توپر و نوردیده. */
    public final DrawList solids = new DrawList();
    /** سایه‌ها؛ با شفافیت معمولی. */
    public final DrawList decals = new DrawList();
    /** حلقه و ستون نور؛ افزایشی. */
    public final DrawList glows = new DrawList();

    public SceneComposer() {
        Random random = new Random(42);
        float[][] flowerColors = {{1f, 0.55f, 0.8f}, {0.65f, 0.6f, 1f}, {1f, 0.8f, 0.35f}, {0.5f, 0.95f, 1f}};
        for (int i = 0; i < 80; i++) {
            MeshId mesh = i < 56 ? MeshId.GRASS : i < 75 ? MeshId.FLOWER : MeshId.MUSHROOM;
            float x = (random.nextFloat() - 0.5f) * (SnakeGame.COLS - 0.6f);
            float z = (random.nextFloat() - 0.5f) * (SnakeGame.ROWS - 0.6f);
            float[] color = mesh == MeshId.FLOWER ? flowerColors[random.nextInt(flowerColors.length)] : new float[]{1f, 1f, 1f};
            float scale = mesh == MeshId.MUSHROOM ? 0.65f : 0.8f + random.nextFloat() * 0.5f;
            decorations.add(new Decoration(mesh, x, z, random.nextFloat() * 6.28f, scale, color[0], color[1], color[2]));
        }
    }

    public void compose(SnakeGame game, BodyPath path, CameraRig camera, float time, float idlePhase) {
        solids.clear();
        decals.clear();
        glows.clear();
        scenery(camera);
        snake(game, path, camera, time, idlePhase);
        if (game.food() != null) food(game.food(), camera, time, true);
        if (game.bonus() != null) {
            boolean blinkOff = game.bonusLeft() < 2f && ((int) (time * 8f)) % 2 == 1;
            food(game.bonus(), camera, time, !blinkOff);
        }
    }

    private void snake(SnakeGame game, BodyPath path, CameraRig camera, float time, float idlePhase) {
        boolean dead = game.state() == SnakeGame.State.GAME_OVER;
        float flash = dead ? 0.5f + 0.5f * (float) Math.sin(time * 14f) : -1f;
        float length = path.length();
        // مار بلند با فاصله‌ی بیشتر رسم می‌شود تا تعداد draw زیاد نشود
        float spacing = length > 40f ? 0.22f : 0.15f;
        float hue = (time * 40f) % 360f;

        int index = 0;
        for (float s = 0.32f; s < length - 0.1f; s += spacing, index++) {
            path.sample(s, idlePhase, sample);
            float taper = Math.min(1f, TAIL_SCALE + (1f - TAIL_SCALE) * (length - s) / 2.2f);
            float x = camera.wrapX(sample[0]), z = camera.wrapZ(sample[1]);
            skin(hue + s * 16f, flash);
            MeshId mesh = index % 8 == 4 ? MeshId.SNAKE_BODY_SPOT : MeshId.SNAKE_BODY;
            solids.add(mesh, x, 0f, z, Mat4.yawOf(sample[2], sample[3]), taper).color(tint[0], tint[1], tint[2]);
            if (index % 4 == 0) shadow(x, z, 0.44f * taper);
        }

        path.sample(length, idlePhase, sample);
        skin(hue + length * 16f, flash);
        solids.add(MeshId.SNAKE_TAIL, camera.wrapX(sample[0]), 0f, camera.wrapZ(sample[1]),
                Mat4.yawOf(sample[2], sample[3]), TAIL_SCALE).color(tint[0], tint[1], tint[2]);

        // جهت سر از کمی عقب‌تر گرفته می‌شود تا در پیچ‌ها نرم بچرخد
        path.sample(0.25f, idlePhase, sample);
        float yaw = Mat4.yawOf(sample[2], sample[3]);
        path.sample(0f, idlePhase, sample);
        float x = camera.wrapX(sample[0]), z = camera.wrapZ(sample[1]);
        skin(hue, flash);
        solids.add(MeshId.SNAKE_HEAD, x, 0.02f, z, yaw, HEAD_SCALE).color(tint[0], tint[1], tint[2]);
        shadow(x, z, 0.55f);

        float cycle = time % 1.7f;
        if (!dead && cycle < 0.4f) {
            float out = (float) Math.sin(cycle / 0.4f * Math.PI);
            float reach = 0.54f * HEAD_SCALE;
            solids.add(MeshId.SNAKE_TONGUE, x - (float) Math.sin(yaw) * reach, 0.25f, z - (float) Math.cos(yaw) * reach,
                    yaw, HEAD_SCALE, HEAD_SCALE, 1.2f * out).amount(0.25f);
        }
    }

    private void skin(float hue, float flash) {
        if (flash < 0f) {
            hsv(hue, 0.72f, 0.95f, tint);
        } else {
            set(tint, 1f, 0.08f + 0.3f * flash, 0.1f + 0.15f * flash);
        }
    }

    private void food(Food food, CameraRig camera, float time, boolean visible) {
        boolean golden = food.type == FoodType.GOLDEN_APPLE;
        float x = camera.wrapX(BodyPath.worldX(food.cell.x));
        float z = camera.wrapZ(BodyPath.worldZ(food.cell.y));
        foodColor(food.type, tint);
        if (visible) {
            float lift = 0.1f + 0.08f * (float) Math.sin(time * 3f);
            float scale = (golden ? 1.25f : 1.12f) + 0.4f * (1f - camera.chaseBlend()) + 0.06f * (float) Math.sin(time * 5f);
            solids.add(MeshId.of(food.type), x, lift, z, time * 1.6f, scale).amount(golden ? 0.35f : 0.16f);
        }
        shadow(x, z, 0.42f);
        float pulse = 0.72f + 0.14f * (float) Math.sin(time * 4f);
        glows.add(MeshId.RING, x, 0.03f, z, 0f, pulse).color(tint[0], tint[1], tint[2]).amount(0.85f);
        float height = golden ? 8f : 4.5f;
        float strength = (golden ? 0.5f : 0.3f) * (0.35f + 0.65f * camera.chaseBlend());
        // ستون نور از بالای خود غذا شروع می‌شود تا روی مدل نیفتد
        glows.add(MeshId.BEAM, x, 0.95f, z, 0f, 0.16f, height, 0.16f).color(tint[0], tint[1], tint[2]).amount(strength);
    }

    private void scenery(CameraRig camera) {
        boolean boardOnly = camera.chaseBlend() < 0.5f;
        for (Decoration d : decorations) {
            images(camera, boardOnly, 22f, d.mesh, d.x, d.z, d.yaw, d.scale, d.red, d.green, d.blue, 0f);
        }
        // ستون‌های کریستال گوشه‌ها و وسط لبه‌ها: مرز برد (دروازه به طرف مقابل)
        float left = -SnakeGame.COLS / 2f, top = -SnakeGame.ROWS / 2f;
        images(camera, boardOnly, 32f, MeshId.CRYSTAL, left, top, 0.4f, 1.1f, 1f, 1f, 1f, 0.25f);
        images(camera, boardOnly, 32f, MeshId.CRYSTAL, left, 0f, 2.1f, 0.6f, 1f, 1f, 1f, 0.25f);
        images(camera, boardOnly, 32f, MeshId.CRYSTAL, 0f, top, 4.0f, 0.6f, 1f, 1f, 1f, 0.25f);
    }

    private void images(CameraRig camera, boolean boardOnly, float radius, MeshId mesh, float x, float z, float yaw,
                        float scale, float red, float green, float blue, float glow) {
        float baseX = camera.wrapX(x), baseZ = camera.wrapZ(z);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                float px = baseX + i * SnakeGame.COLS, pz = baseZ + j * SnakeGame.ROWS;
                float dx = px - camera.centerX(), dz = pz - camera.centerZ();
                boolean shown = boardOnly
                        ? Math.abs(dx) <= SnakeGame.COLS / 2f + 0.01f && Math.abs(dz) <= SnakeGame.ROWS / 2f + 0.01f
                        : dx * dx + dz * dz <= radius * radius;
                if (shown) solids.add(mesh, px, 0f, pz, yaw, scale).color(red, green, blue).amount(glow);
            }
        }
    }

    private void shadow(float x, float z, float radius) {
        decals.add(MeshId.DISC, x, 0.015f, z, 0f, radius).color(0.02f, 0f, 0.06f).amount(0.34f);
    }

    public static void foodColor(FoodType type, float[] out) {
        switch (type) {
            case APPLE:
                set(out, 1f, 0.25f, 0.2f);
                break;
            case CHERRY:
                set(out, 1f, 0.15f, 0.45f);
                break;
            case BANANA:
                set(out, 1f, 0.85f, 0.2f);
                break;
            case STRAWBERRY:
                set(out, 1f, 0.3f, 0.35f);
                break;
            case WATERMELON:
                set(out, 0.35f, 1f, 0.45f);
                break;
            default:
                set(out, 1f, 0.75f, 0.1f);
                break;
        }
    }

    private static void set(float[] out, float r, float g, float b) {
        out[0] = r;
        out[1] = g;
        out[2] = b;
    }

    static void hsv(float hue, float saturation, float value, float[] out) {
        float h = ((hue % 360f) + 360f) % 360f / 60f;
        float chroma = value * saturation;
        float x = chroma * (1f - Math.abs(h % 2f - 1f));
        float m = value - chroma;
        switch ((int) h) {
            case 0:
                set(out, chroma + m, x + m, m);
                break;
            case 1:
                set(out, x + m, chroma + m, m);
                break;
            case 2:
                set(out, m, chroma + m, x + m);
                break;
            case 3:
                set(out, m, x + m, chroma + m);
                break;
            case 4:
                set(out, x + m, m, chroma + m);
                break;
            default:
                set(out, chroma + m, m, x + m);
                break;
        }
    }
}
