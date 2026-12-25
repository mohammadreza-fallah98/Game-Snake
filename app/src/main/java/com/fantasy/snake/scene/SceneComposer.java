package com.fantasy.snake.scene;

import com.fantasy.snake.game.Food;
import com.fantasy.snake.game.Effects;
import com.fantasy.snake.game.FoodType;
import com.fantasy.snake.game.Item;
import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.Rival;
import com.fantasy.snake.game.SnakeGame;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** وضعیت بازی را به فهرست اشیای سه‌بعدی تبدیل می‌کند. */
public final class SceneComposer {
    private static final float HEAD_SCALE = 1.1f;
    private static final float TAIL_SCALE = 0.62f;
    private static final float RIVAL_SCALE = 0.66f;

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
    private final BodyPath rivalPath = new BodyPath();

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
        for (Item item : game.items()) item(item, camera, time);
        if (game.rival() != null) rival(game.rival(), camera, time);
    }

    /** مار کوچک با حلقه‌های سرخ و سیاه و حلقه‌ی هشدار دور سرش. */
    private void rival(Rival rival, CameraRig camera, float time) {
        rivalPath.update(rival.body(), rival.vacated(), rival.progress(), rival.travelled());
        // پیش از رفتن چشمک می‌زند
        if (rival.life() < 2.5f && ((int) (time * 8f)) % 2 == 1) return;
        float length = rivalPath.length();
        float bigger = 0.18f * (1f - camera.chaseBlend());
        int index = 0;
        for (float s = 0.2f; s < length - 0.05f; s += 0.13f, index++) {
            rivalPath.sample(s, 0f, sample);
            float taper = Math.min(1f, 0.6f + 0.4f * (length - s) / 1.6f);
            float x = camera.wrapX(sample[0]), z = camera.wrapZ(sample[1]);
            boolean red = ((int) (s / 0.45f)) % 2 == 1;
            solids.add(MeshId.SNAKE_BODY, x, 0f, z, Mat4.yawOf(sample[2], sample[3]), (RIVAL_SCALE + bigger) * taper)
                    .color(red ? 1f : 0.08f, red ? 0.07f : 0.05f, red ? 0.05f : 0.08f).amount(red ? 0.22f : 0f);
            if (index % 5 == 0) shadow(x, z, 0.3f * taper);
        }
        rivalPath.sample(length, 0f, sample);
        solids.add(MeshId.SNAKE_TAIL, camera.wrapX(sample[0]), 0f, camera.wrapZ(sample[1]),
                Mat4.yawOf(sample[2], sample[3]), 0.42f + bigger).color(0.95f, 0.07f, 0.05f);

        rivalPath.sample(0.25f, 0f, sample);
        float yaw = Mat4.yawOf(sample[2], sample[3]);
        rivalPath.sample(0f, 0f, sample);
        float x = camera.wrapX(sample[0]), z = camera.wrapZ(sample[1]);
        solids.add(MeshId.RIVAL_HEAD, x, 0.02f, z, yaw, 0.78f + bigger).amount(0.12f);
        shadow(x, z, 0.4f);
        float pulse = 0.66f + 0.16f * (float) Math.sin(time * 9f);
        glows.add(MeshId.RING, x, 0.04f, z, 0f, pulse).color(1f, 0.05f, 0.05f).amount(0.85f);
    }

    private void item(Item item, CameraRig camera, float time) {
        ItemType type = item.type;
        // بین خانه‌ی قبلی و فعلی
        float behind = 1f - item.moveProgress();
        float x = camera.wrapX(BodyPath.worldX(item.cell().x - item.heading().dx * behind));
        float z = camera.wrapZ(BodyPath.worldZ(item.cell().y - item.heading().dy * behind));
        set(tint, (type.color >> 16 & 0xFF) / 255f, (type.color >> 8 & 0xFF) / 255f, (type.color & 0xFF) / 255f);
        boolean blinkOff = item.life() < 2f && ((int) (time * 8f)) % 2 == 1;
        float bigger = 0.3f * (1f - camera.chaseBlend());
        float wave = (float) Math.sin(time * 3f + item.cell().x);
        if (!blinkOff) {
            MeshId mesh = MeshId.of(type);
            float facing = Mat4.yawOf(item.heading().dx, item.heading().dy);
            switch (type) {
                case MOUSE:
                    solids.add(mesh, x, 0.04f * Math.abs((float) Math.sin(time * 14f)), z, facing, 1.25f + bigger).amount(0.2f);
                    break;
                case BUTTERFLY: {
                    float flap = 0.3f + 0.7f * Math.abs((float) Math.sin(time * 13f));
                    float size = 1.3f + bigger;
                    solids.add(mesh, x, 0.55f + 0.2f * wave, z, facing, size * flap, size, size).amount(0.45f);
                    break;
                }
                case STAR:
                    solids.add(mesh, x, 0.2f + 0.12f * wave, z, time * 4f, 1.1f + bigger).amount(0.5f);
                    break;
                case SPIKE_BALL:
                    solids.add(mesh, x, 0f, z, time * 6f, 1.05f + bigger).amount(0.12f);
                    break;
                case THORN:
                    solids.add(mesh, x, 0f, z, item.cell().y, 1.1f + bigger).amount(0.12f);
                    break;
                case BOMB:
                    solids.add(mesh, x, 0f, z, time * 0.8f, 1.05f + bigger + 0.1f * Math.abs((float) Math.sin(time * 6f)))
                            .amount(0.08f);
                    break;
                default:
                    solids.add(mesh, x, 0.08f + 0.08f * wave, z, time * 1.3f, 0.95f + bigger).amount(0.3f);
                    break;
            }
        }
        shadow(x, z, 0.4f);
        boolean danger = type.kind == ItemType.Kind.HAZARD;
        float pulse = 0.62f + (danger ? 0.2f : 0.1f) * (float) Math.sin(time * (danger ? 8f : 4f));
        glows.add(MeshId.RING, x, 0.035f, z, 0f, pulse).color(tint[0], tint[1], tint[2]).amount(0.8f);
        if (!danger) {
            float strength = 0.24f * (0.35f + 0.65f * camera.chaseBlend());
            glows.add(MeshId.BEAM, x, 1.6f, z, 0f, 0.1f, type == ItemType.STAR ? 6f : 2.6f, 0.1f)
                    .color(tint[0], tint[1], tint[2]).amount(strength);
        }
    }

    /** جلوه‌ی قدرت‌های فعال دور سر مار. */
    private void powers(SnakeGame game, float x, float z, float time) {
        Effects effects = game.effects();
        if (effects.shield() > 0) {
            float size = 0.82f + 0.03f * (float) Math.sin(time * 5f);
            glows.add(MeshId.BUBBLE, x, 0.36f, z, time, size).color(0.25f, 0.65f, 1f).amount(0.2f + 0.05f * effects.shield());
        }
        if (effects.magnet() > 0f) {
            for (int i = 0; i < 2; i++) {
                float t = (time * 0.9f + i * 0.5f) % 1f;
                // حلقه‌ها به سمت سر جمع می‌شوند
                glows.add(MeshId.RING, x, 0.1f, z, 0f, 2.6f - 1.9f * t).color(1f, 0.3f, 0.3f).amount(0.6f * t);
            }
        }
        if (effects.ghost() > 0 || game.isPassing()) halo(x, z, 0.95f, 0.7f, 0.45f, 1f, time);
        if (effects.turbo() > 0f) halo(x, z, 0.8f, 1f, 0.8f, 0.1f, time * 2f);
        if (effects.slow() > 0f) halo(x, z, 0.8f, 0.3f, 1f, 0.55f, time * 0.4f);
        if (effects.confused() > 0f) {
            for (int i = 0; i < 3; i++) {
                float a = time * 5f + i * 2.094f;
                glows.add(MeshId.BUBBLE, x + (float) Math.cos(a) * 0.45f, 0.95f, z + (float) Math.sin(a) * 0.45f, 0f, 0.09f)
                        .color(0.6f, 1f, 0.2f).amount(0.8f);
            }
        }
    }

    private void halo(float x, float z, float size, float r, float g, float b, float time) {
        float pulse = size + 0.08f * (float) Math.sin(time * 6f);
        glows.add(MeshId.RING, x, 0.05f, z, 0f, pulse).color(r, g, b).amount(0.75f);
    }

    private void snake(SnakeGame game, BodyPath path, CameraRig camera, float time, float idlePhase) {
        boolean dead = game.state() == SnakeGame.State.GAME_OVER;
        float flash = dead ? 0.5f + 0.5f * (float) Math.sin(time * 14f) : -1f;
        float length = path.length();
        // مار بلند با فاصله‌ی بیشتر رسم می‌شود تا تعداد draw زیاد نشود
        float spacing = length > 40f ? 0.22f : 0.15f;
        float hue = (time * 40f) % 360f;
        // مار در حال رد شدن از خودش (یا آماده‌ی آن) می‌درخشد
        float aura = game.isPassing() ? 0.75f + 0.25f * (float) Math.sin(time * 18f)
                : game.effects().ghost() > 0 ? 0.18f + 0.12f * (float) Math.sin(time * 4f) : 0f;

        int index = 0;
        for (float s = 0.32f; s < length - 0.1f; s += spacing, index++) {
            path.sample(s, idlePhase, sample);
            float taper = Math.min(1f, TAIL_SCALE + (1f - TAIL_SCALE) * (length - s) / 2.2f);
            float x = camera.wrapX(sample[0]), z = camera.wrapZ(sample[1]);
            skin(hue + s * 16f, flash);
            MeshId mesh = index % 8 == 4 ? MeshId.SNAKE_BODY_SPOT : MeshId.SNAKE_BODY;
            solids.add(mesh, x, 0f, z, Mat4.yawOf(sample[2], sample[3]), taper).color(tint[0], tint[1], tint[2]).amount(aura);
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
        boolean leap = game.isDashing();
        solids.add(MeshId.SNAKE_HEAD, x, leap ? 0.18f : 0.02f, z, yaw, leap ? HEAD_SCALE * 1.18f : HEAD_SCALE)
                .color(tint[0], tint[1], tint[2]).amount(leap ? 0.45f : aura * 0.6f);
        shadow(x, z, 0.55f);
        if (!dead) powers(game, x, z, time);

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
