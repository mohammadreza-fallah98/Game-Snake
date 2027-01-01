package com.fantasy.snake.web;

import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.game.Stage;
import com.fantasy.snake.scene.HudState;

import org.teavm.jso.canvas.CanvasRenderingContext2D;
import org.teavm.jso.dom.html.HTMLImageElement;

/** همتای HudView اندروید روی canvas دوبعدی؛ همه‌ی اندازه‌ها به dp است. */
final class WebHud {
    private static final long POP_MILLIS = 260L;
    private static final float NOTICE_SECONDS = 2.4f;
    private static final float HIT_SECONDS = 0.45f;
    private static final int CHIPS_TOP_DP = 150;
    private static final float dp = 1f;
    private static final float sp = 1f;

    private final CanvasRenderingContext2D ctx;
    private final HTMLImageElement logo;
    private int shownScore;
    private long popStart;

    WebHud(CanvasRenderingContext2D ctx, HTMLImageElement logo) {
        this.ctx = ctx;
        this.logo = logo;
    }

    /** scale: پیکسل واقعی هر dp. */
    void draw(HudState hud, float width, float height, double scale, boolean rightToLeft) {
        ctx.setTransform(scale, 0, 0, scale, 0, 0);
        ctx.clearRect(0, 0, width, height);
        Styles.text(ctx, rightToLeft, scale);
        drawTints(hud, width, height);
        drawScore(hud);
        if (hud.radar != null) drawRadar(hud.radar);
        if (hud.state == SnakeGame.State.PLAYING || hud.state == SnakeGame.State.PAUSED) drawChips(hud, width);
        if (hud.state == SnakeGame.State.PLAYING) drawNotice(hud, width, height);
        if (hud.state == SnakeGame.State.READY) drawReady(hud, width, height);
        if (hud.state == SnakeGame.State.PAUSED) drawPaused(width, height);
        if (hud.showGameOver) drawGameOver(hud, width, height);
        if (hud.state == SnakeGame.State.STAGE_CLEAR) drawStageClear(hud, width, height);
    }

    private String clock(float time) {
        int total = (int) Math.ceil(time);
        return Page.number(total / 60) + ":" + Page.twoDigits(total % 60);
    }

    private void drawStageClear(HudState hud, float width, float height) {
        cover(0x99081028, width, height);
        float y = height * 0.34f;
        boolean last = hud.stage.number == Stage.COUNT;
        label(Text.of(last ? "hud_won" : "hud_stage_clear"), width / 2f, y, 34f * sp, 0xFF7CFFB2, "center");
        StringBuilder stars = new StringBuilder();
        for (int i = 0; i < 3; i++) stars.append(i < hud.stage.stars ? '★' : '☆');
        label(stars.toString(), width / 2f, y + 64f * dp, 48f * sp, 0xFFFFD23F, "center");
        label(Text.of("hud_stage_bonus", Page.number(hud.stage.bonus)), width / 2f, y + 104f * dp, 18f * sp, 0xFFFFFFFF, "center");
        label(Text.of("hud_score", Page.number(hud.tally.score)), width / 2f, y + 134f * dp, 18f * sp, 0xFFBFD6FF, "center");
        if (hud.stage.showClear) {
            label(Text.of(last ? "hud_play_from_start" : "hud_next_stage"), width / 2f, y + 178f * dp, 18f * sp, 0xFFCFE6FF, "center");
        }
    }

    /** برق قرمز هنگام ضربه و هاله‌ی سبز وقتی کنترل‌ها برعکس‌اند. */
    private void drawTints(HudState hud, float width, float height) {
        if (hud.hitAge < HIT_SECONDS) {
            int alpha = Math.round(110f * (1f - hud.hitAge / HIT_SECONDS));
            cover(alpha << 24 | 0xFF2A20, width, height);
        }
        if (hud.powers.confusedLeft > 0f) {
                        ctx.setLineWidth(18f * dp);
            paint(0x668CFF2B);
            ctx.strokeRect(0f, 0f, width, height);
                    }
    }

    private void drawScore(HudState hud) {
        long now = System.currentTimeMillis();
        int score = hud.tally.score;
        if (score != shownScore) {
            if (score > shownScore) popStart = now;
            shownScore = score;
        }
        float pop = Math.max(0f, 1f - (now - popStart) / (float) POP_MILLIS);
        label(Text.of("hud_score", Page.number(score)),
                16f * dp, 46f * dp, 28f * sp * (1f + 0.3f * pop), pop > 0f ? 0xFFFFE27A : 0xFFFFFFFF, "left");
        label(Text.of("hud_best", Page.number(hud.tally.best)),
                16f * dp, 70f * dp, 15f * sp, 0xFFBFD6FF, "left");
        HudState.Level stage = hud.stage;
        String line = Text.of("hud_stage_line", Page.number(stage.number), clock(stage.timeLeft),
                Page.number(stage.length), Page.number(stage.target));
        boolean hurry = stage.timeLeft <= SnakeGame.WARNING_SECONDS;
        label(line, 16f * dp, 92f * dp, 14f * sp, hurry ? 0xFFFF6A5E : 0xFFFFE9A8, "left");
    }

    /** ستون نشان‌های فعال در سمت راست. */
    private void drawChips(HudState hud, float width) {
        HudState.Powers powers = hud.powers;
        float top = CHIPS_TOP_DP * dp;
        float right = width - 12f * dp;
        if (hud.tally.combo > 1) {
            top = chip(right, top, Text.of("chip_combo", Page.number(hud.tally.combo)), 0xFFFF9F1C, 0f);
        }
        if (powers.bonusLeft > 0f) {
            top = chip(right, top, Text.of("hud_bonus"), 0xFFFFD23F, powers.bonusLeft);
        }
        if (powers.ghostCharges > 0) top = chip(right, top, charges(ItemType.GHOST, powers.ghostCharges), color(ItemType.GHOST), 0f);
        if (powers.shieldCharges > 0) top = chip(right, top, charges(ItemType.SHIELD, powers.shieldCharges), color(ItemType.SHIELD), 0f);
        top = timed(right, top, ItemType.SLOW, powers.slowLeft);
        top = timed(right, top, ItemType.TURBO, powers.turboLeft);
        top = timed(right, top, ItemType.MAGNET, powers.magnetLeft);
        timed(right, top, ItemType.POISON, powers.confusedLeft);
    }

    private String charges(ItemType type, int count) {
        return Text.of("chip_charges", Text.of("item_" + key(type)), Page.number(count));
    }

    private float timed(float right, float top, ItemType type, float left) {
        return left > 0f ? chip(right, top, Text.of("item_" + key(type)), color(type), left) : top;
    }

    private static int color(ItemType type) {
        return 0xFF000000 | type.color;
    }

    private float chip(float right, float top, String value, int color, float bar) {
        float chipWidth = 160f * dp, chipHeight = 30f * dp;
        paint(0xA8160A32);
        ctx.fillRect(right - chipWidth, top, chipWidth, chipHeight);
        paint(color);
        circle(right - 14f * dp, top + chipHeight / 2f, 6f * dp);
        label(value, right - 27f * dp, top + 20f * dp, 13f * sp, 0xFFFFFFFF, "right");
        if (bar > 0f) {
            paint(color);
            float length = (chipWidth - 16f * dp) * Math.min(1f, bar);
            ctx.fillRect(right - 8f * dp - length, top + chipHeight - 4f * dp, length, 2f * dp);
        }
        return top + chipHeight + 6f * dp;
    }

    private void drawNotice(HudState hud, float width, float height) {
        HudState.Notice notice = hud.notice;
        if (notice == null || hud.noticeAge >= NOTICE_SECONDS) return;
        String title;
        String detail;
        int color = notice.item == null ? color(ItemType.GHOST) : color(notice.item);
        String name = notice.item == null ? "" : Text.of("item_" + key(notice.item));
        String about = notice.item == null ? "" : Text.of("item_" + key(notice.item) + "_about");
        switch (notice.kind) {
            case MYSTERY:
                title = Text.of("notice_mystery", name);
                detail = about;
                break;
            case PRIZE:
                title = name;
                detail = Text.of("notice_points", Page.number(notice.points));
                break;
            case SHIELD_SAVED:
                title = Text.of("notice_shield");
                detail = name;
                color = color(ItemType.SHIELD);
                break;
            case GHOST_PASS:
                title = Text.of("notice_ghost");
                detail = "";
                break;
            case BADGER:
                title = Text.of("notice_badger");
                detail = Text.of("notice_badger_about");
                color = 0xFFFF9E1A;
                break;
            case BADGER_BITE:
                title = Text.of("notice_badger_bite");
                detail = "";
                color = 0xFFFF6A5E;
                break;
            case BADGER_FEAST:
                title = Text.of("notice_badger_feast");
                detail = "";
                color = 0xFF7CFFB2;
                break;
            case RIVAL:
                title = Text.of("notice_rival");
                detail = Text.of("notice_rival_about");
                color = 0xFFFF4238;
                break;
            default:
                title = name;
                detail = about;
                break;
        }
        // پایین صفحه و بالای دکمه‌ها، تا روی چیزهای پیش رو و نشان‌ها نیفتد
        float y = height - 172f * dp;
        float fade = Math.min(1f, (NOTICE_SECONDS - hud.noticeAge) / 0.4f);
        int alpha = Math.round(255f * fade) << 24;
        label(title, width / 2f, y, 24f * sp, alpha | color & 0xFFFFFF, "center");
        if (!detail.isEmpty()) label(detail, width / 2f, y + 26f * dp, 14f * sp, alpha | 0xFFFFFF, "center");
    }

    /** نقشه‌ی کل زمین؛ هیچ‌وقت نمی‌چرخد (بالا همیشه شمال است). */
    private void drawRadar(HudState.Radar radar) {
        float height = 118f * dp;
        float cell = height / radar.rows;
        float left = 16f * dp, top = 104f * dp;
        float right = left + radar.cols * cell, bottom = top + height;
                paint(0x99160A32);
        ctx.fillRect(left, top, right - left, bottom - top);

        paint(0xFFA8A8B8);
        for (int i = 0; i < radar.obstacles.length; i += 2) {
            float x = left + radar.obstacles[i] * cell, y = top + radar.obstacles[i + 1] * cell;
            ctx.fillRect(x - cell * 0.5f, y - cell * 0.5f, cell, cell);
        }
        float unit = Math.max(cell, 2.4f * dp);
        for (int i = radar.snake.length - 2; i >= 0; i -= 2) {
            paint(i == 0 ? 0xFFFFFFFF : 0xFF57E39A);
            circle(left + radar.snake[i] * cell, top + radar.snake[i + 1] * cell, unit * (i == 0 ? 0.95f : 0.6f));
        }
        for (int i = 0; i < radar.itemColors.length; i++) {
            paint(radar.itemColors[i]);
            circle(left + radar.items[i * 2] * cell, top + radar.items[i * 2 + 1] * cell, unit * 0.8f);
        }
        // مار سرخ: نقطه‌ی قرمز با دور سیاه
        for (int i = 0; i < radar.rival.length; i += 2) {
            float x = left + radar.rival[i] * cell, y = top + radar.rival[i + 1] * cell;
            paint(0xFF000000);
            circle(x, y, unit * 0.9f);
            paint(0xFFFF2A20);
            circle(x, y, unit * (i == 0 ? 0.75f : 0.5f));
        }
        dot(radar.badger, left, top, cell, unit * 1.1f, 0xFFFFFFFF);
        dot(radar.badger, left, top, cell, unit * 0.6f, 0xFF15101A);
        dot(radar.food, left, top, cell, unit, 0xFFFF5A5A);
        dot(radar.bonus, left, top, cell, unit, 0xFFFFD23F);

                ctx.setLineWidth(1.5f * dp);
        paint(0xCC6FE3FF);
        ctx.strokeRect(left, top, right - left, bottom - top);
            }

    private void dot(float[] at, float left, float top, float cell, float unit, int color) {
        if (at == null) return;
        paint(color);
        circle(left + at[0] * cell, top + at[1] * cell, unit * 1.1f);
    }

    private void drawReady(HudState hud, float width, float height) {
        float pulse = 1f + 0.05f * (float) Math.sin(System.currentTimeMillis() / 220.0);
        float y = height * 0.30f;
        HudState.Level stage = hud.stage;
        drawLogo(width / 2f, y - 74f * dp);
        label(Text.of("stage_title", Page.number(stage.number), Text.of("stage_" + stage.number)),
                width / 2f, y - 44f * dp, 22f * sp, 0xFF7CFFB2, "center");
        label(Text.of("hud_ready_title"), width / 2f, y, 32f * sp * pulse, 0xFFFFFFFF, "center");
        String hint = Text.of(hud.chaseView ? "hud_ready_hint_chase" : "hud_ready_hint_top");
        label(hint, width / 2f, y + 32f * dp, 14f * sp, 0xFFCFE6FF, "center");
        label(Text.of("stage_goal", Page.number(stage.target), clock(Stage.SECONDS)),
                width / 2f, y + 60f * dp, 14f * sp, 0xFFFFFFFF, "center");
        float next = y + 86f * dp;
        if (stage.boss) {
            label(Text.of("stage_boss"), width / 2f, next, 15f * sp, 0xFFFF6A5E, "center");
            next += 24f * dp;
        } else if (stage.obstacles) {
            label(Text.of("stage_obstacles"), width / 2f, next, 14f * sp, 0xFFFFB86B, "center");
            next += 24f * dp;
        }
        String level = Text.of("hud_level", Text.of("level_" + hud.level));
        label(level, width / 2f, next, 15f * sp, 0xFFFFD23F, "center");
            }

    private void drawPaused(float width, float height) {
        cover(0x730A0418, width, height);
        float y = height * 0.40f;
        label(Text.of("hud_paused"), width / 2f, y, 40f * sp, 0xFFFFFFFF, "center");
        label(Text.of("hud_resume_hint"), width / 2f, y + 44f * dp, 18f * sp, 0xFFCFE6FF, "center");
    }

    private void drawGameOver(HudState hud, float width, float height) {
        cover(0x8C0A0418, width, height);
        float y = height * 0.40f;
        label(Text.of("hud_game_over"), width / 2f, y, 44f * sp, 0xFFFF7BD5, "center");
        if (hud.mauled) {
            label(Text.of("hud_mauled"), width / 2f, y - 56f * dp, 18f * sp, 0xFFFFB04A, "center");
        }
        if (hud.bitten) {
            label(Text.of("hud_bitten"), width / 2f, y - 56f * dp, 18f * sp, 0xFFFF6A5E, "center");
        }
        label(Text.of("hud_score", Page.number(hud.tally.score)),
                width / 2f, y + 52f * dp, 24f * sp, 0xFFFFFFFF, "center");
        if (hud.tally.newBest) {
            label(Text.of("hud_new_best"), width / 2f, y + 90f * dp, 20f * sp, 0xFFFFD23F, "center");
        }
        label(Text.of("hud_restart"), width / 2f, y + 136f * dp, 18f * sp, 0xFFCFE6FF, "center");
    }

    /** لوگو بالای عنوان مرحله؛ در صفحه‌های کوتاه کوچک‌تر یا حذف می‌شود تا روی امتیاز نیفتد. */
    private void drawLogo(float centerX, float bottom) {
        float size = Math.min(112f * dp, bottom - 100f * dp);
        if (size < 56f * dp) return;
        ctx.drawImage(logo, centerX - size / 2f, bottom - size, size, size);
    }

    private static String key(ItemType type) {
        return type.name().toLowerCase();
    }

    private void paint(int argb) {
        Styles.color(ctx, css(argb));
    }

    private void cover(int argb, float width, float height) {
        paint(argb);
        ctx.fillRect(0, 0, width, height);
    }

    private void circle(float x, float y, float radius) {
        ctx.beginPath();
        ctx.arc(x, y, radius, 0, Math.PI * 2);
        ctx.fill();
    }

    private void label(String value, float x, float y, float size, int color, String align) {
        Styles.label(ctx, value, x, y, size, css(color), align);
    }

    private static String css(int argb) {
        return "rgba(" + (argb >> 16 & 0xFF) + "," + (argb >> 8 & 0xFF) + "," + (argb & 0xFF) + ","
                + (argb >>> 24) / 255f + ")";
    }
}
