package com.fantasy.snake.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.RectF;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import com.fantasy.snake.R;
import com.fantasy.snake.game.Direction;
import com.fantasy.snake.game.ItemType;
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.game.Stage;
import com.fantasy.snake.scene.HudState;

import java.text.NumberFormat;

/** امتیاز، رادار، پیام‌ها و حرکت‌های لمسی روی صحنه‌ی سه‌بعدی. */
@SuppressLint("ViewConstructor")
public final class HudView extends View {
    public interface Input {
        /** fresh: اولین کشیدنِ این لمس (برداشتن انگشت آن را تازه می‌کند). */
        void onSwipe(Direction direction, boolean fresh);

        void onTap(boolean leftHalf);
    }

    private static final long POP_MILLIS = 260L;
    private static final float NOTICE_SECONDS = 2.4f;
    private static final float HIT_SECONDS = 0.45f;
    private static final int CHIPS_TOP_DP = 150;

    private final Input input;
    private final float dp;
    private final float sp;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final Bitmap logo;
    private final RectF logoBounds = new RectF();
    private final NumberFormat numbers = NumberFormat.getIntegerInstance();
    private final NumberFormat seconds = NumberFormat.getIntegerInstance();
    private volatile HudState state;
    private int shownScore;
    private long popStart;
    private float startX;
    private float startY;
    private boolean swiped;

    public HudView(Context context, Input input) {
        super(context);
        this.input = input;
        dp = getResources().getDisplayMetrics().density;
        sp = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 1f, getResources().getDisplayMetrics());
        text.setTypeface(Typeface.DEFAULT_BOLD);
        logo = BitmapFactory.decodeResource(getResources(), R.drawable.logo);
        seconds.setMinimumIntegerDigits(2);
    }

    /** از رشته‌ی GL هم قابل صدا زدن است. */
    public void show(HudState next) {
        state = next;
        postInvalidateOnAnimation();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        HudState hud = state;
        if (hud == null) return;
        float width = getWidth(), height = getHeight();
        drawTints(canvas, hud, width, height);
        drawScore(canvas, hud);
        if (hud.radar != null) drawRadar(canvas, hud.radar);
        if (hud.state == SnakeGame.State.PLAYING || hud.state == SnakeGame.State.PAUSED) drawChips(canvas, hud, width);
        if (hud.state == SnakeGame.State.PLAYING) drawNotice(canvas, hud, width, height);
        if (hud.state == SnakeGame.State.READY) drawReady(canvas, hud, width, height);
        if (hud.state == SnakeGame.State.PAUSED) drawPaused(canvas, width, height);
        if (hud.showGameOver) drawGameOver(canvas, hud, width, height);
        if (hud.state == SnakeGame.State.STAGE_CLEAR) drawStageClear(canvas, hud, width, height);
    }

    private String clock(float time) {
        int total = (int) Math.ceil(time);
        return numbers.format(total / 60) + ":" + seconds.format(total % 60);
    }

    private void drawStageClear(Canvas canvas, HudState hud, float width, float height) {
        canvas.drawColor(0x99081028);
        float y = height * 0.34f;
        boolean last = hud.stage.number == Stage.COUNT;
        label(canvas, getContext().getString(last ? R.string.hud_won : R.string.hud_stage_clear), width / 2f, y, 34f * sp, 0xFF7CFFB2, Paint.Align.CENTER);
        StringBuilder stars = new StringBuilder();
        for (int i = 0; i < 3; i++) stars.append(i < hud.stage.stars ? '★' : '☆');
        label(canvas, stars.toString(), width / 2f, y + 64f * dp, 48f * sp, 0xFFFFD23F, Paint.Align.CENTER);
        label(canvas, getContext().getString(R.string.hud_stage_bonus, numbers.format(hud.stage.bonus)), width / 2f, y + 104f * dp, 18f * sp, 0xFFFFFFFF, Paint.Align.CENTER);
        label(canvas, getContext().getString(R.string.hud_score, numbers.format(hud.tally.score)), width / 2f, y + 134f * dp, 18f * sp, 0xFFBFD6FF, Paint.Align.CENTER);
        if (hud.stage.showClear) {
            label(canvas, getContext().getString(last ? R.string.hud_play_from_start : R.string.hud_next_stage), width / 2f, y + 178f * dp, 18f * sp, 0xFFCFE6FF, Paint.Align.CENTER);
        }
    }

    /** برق قرمز هنگام ضربه و هاله‌ی سبز وقتی کنترل‌ها برعکس‌اند. */
    private void drawTints(Canvas canvas, HudState hud, float width, float height) {
        if (hud.hitAge < HIT_SECONDS) {
            int alpha = Math.round(110f * (1f - hud.hitAge / HIT_SECONDS));
            canvas.drawColor(alpha << 24 | 0xFF2A20);
        }
        if (hud.powers.confusedLeft > 0f) {
            shape.setStyle(Paint.Style.STROKE);
            shape.setStrokeWidth(18f * dp);
            shape.setColor(0x668CFF2B);
            canvas.drawRect(0f, 0f, width, height, shape);
            shape.setStyle(Paint.Style.FILL);
        }
    }

    private void drawScore(Canvas canvas, HudState hud) {
        long now = SystemClock.uptimeMillis();
        int score = hud.tally.score;
        if (score != shownScore) {
            if (score > shownScore) popStart = now;
            shownScore = score;
        }
        float pop = Math.max(0f, 1f - (now - popStart) / (float) POP_MILLIS);
        label(canvas, getContext().getString(R.string.hud_score, numbers.format(score)),
                16f * dp, 46f * dp, 28f * sp * (1f + 0.3f * pop), pop > 0f ? 0xFFFFE27A : 0xFFFFFFFF, Paint.Align.LEFT);
        label(canvas, getContext().getString(R.string.hud_best, numbers.format(hud.tally.best)),
                16f * dp, 70f * dp, 15f * sp, 0xFFBFD6FF, Paint.Align.LEFT);
        HudState.Level stage = hud.stage;
        String line = getContext().getString(R.string.hud_stage_line, numbers.format(stage.number), clock(stage.timeLeft),
                numbers.format(stage.length), numbers.format(stage.target));
        boolean hurry = stage.timeLeft <= SnakeGame.WARNING_SECONDS;
        label(canvas, line, 16f * dp, 92f * dp, 14f * sp, hurry ? 0xFFFF6A5E : 0xFFFFE9A8, Paint.Align.LEFT);
    }

    /** ستون نشان‌های فعال در سمت راست. */
    private void drawChips(Canvas canvas, HudState hud, float width) {
        HudState.Powers powers = hud.powers;
        float top = CHIPS_TOP_DP * dp;
        float right = width - 12f * dp;
        if (hud.tally.combo > 1) {
            top = chip(canvas, right, top, getContext().getString(R.string.chip_combo, numbers.format(hud.tally.combo)), 0xFFFF9F1C, 0f);
        }
        if (powers.bonusLeft > 0f) {
            top = chip(canvas, right, top, getContext().getString(R.string.hud_bonus), 0xFFFFD23F, powers.bonusLeft);
        }
        if (powers.ghostCharges > 0) top = chip(canvas, right, top, charges(ItemType.GHOST, powers.ghostCharges), color(ItemType.GHOST), 0f);
        if (powers.shieldCharges > 0) top = chip(canvas, right, top, charges(ItemType.SHIELD, powers.shieldCharges), color(ItemType.SHIELD), 0f);
        top = timed(canvas, right, top, ItemType.SLOW, powers.slowLeft);
        top = timed(canvas, right, top, ItemType.TURBO, powers.turboLeft);
        top = timed(canvas, right, top, ItemType.MAGNET, powers.magnetLeft);
        timed(canvas, right, top, ItemType.POISON, powers.confusedLeft);
    }

    private String charges(ItemType type, int count) {
        return getContext().getString(R.string.chip_charges, getContext().getString(ItemText.name(type)), numbers.format(count));
    }

    private float timed(Canvas canvas, float right, float top, ItemType type, float left) {
        return left > 0f ? chip(canvas, right, top, getContext().getString(ItemText.name(type)), color(type), left) : top;
    }

    private static int color(ItemType type) {
        return 0xFF000000 | type.color;
    }

    private float chip(Canvas canvas, float right, float top, String value, int color, float bar) {
        float chipWidth = 160f * dp, chipHeight = 30f * dp;
        shape.setColor(0xA8160A32);
        canvas.drawRoundRect(right - chipWidth, top, right, top + chipHeight, 10f * dp, 10f * dp, shape);
        shape.setColor(color);
        canvas.drawCircle(right - 14f * dp, top + chipHeight / 2f, 6f * dp, shape);
        label(canvas, value, right - 27f * dp, top + 20f * dp, 13f * sp, 0xFFFFFFFF, Paint.Align.RIGHT);
        if (bar > 0f) {
            shape.setColor(color);
            float length = (chipWidth - 16f * dp) * Math.min(1f, bar);
            canvas.drawRect(right - 8f * dp - length, top + chipHeight - 4f * dp, right - 8f * dp, top + chipHeight - 2f * dp, shape);
        }
        return top + chipHeight + 6f * dp;
    }

    private void drawNotice(Canvas canvas, HudState hud, float width, float height) {
        HudState.Notice notice = hud.notice;
        if (notice == null || hud.noticeAge >= NOTICE_SECONDS) return;
        String title;
        String detail;
        int color = notice.item == null ? color(ItemType.GHOST) : color(notice.item);
        String name = notice.item == null ? "" : getContext().getString(ItemText.name(notice.item));
        String about = notice.item == null ? "" : getContext().getString(ItemText.description(notice.item));
        switch (notice.kind) {
            case MYSTERY:
                title = getContext().getString(R.string.notice_mystery, name);
                detail = about;
                break;
            case PRIZE:
                title = name;
                detail = getContext().getString(R.string.notice_points, numbers.format(notice.points));
                break;
            case SHIELD_SAVED:
                title = getContext().getString(R.string.notice_shield);
                detail = name;
                color = color(ItemType.SHIELD);
                break;
            case GHOST_PASS:
                title = getContext().getString(R.string.notice_ghost);
                detail = "";
                break;
            case BADGER:
                title = getContext().getString(R.string.notice_badger);
                detail = getContext().getString(R.string.notice_badger_about);
                color = 0xFFFF9E1A;
                break;
            case BADGER_BITE:
                title = getContext().getString(R.string.notice_badger_bite);
                detail = "";
                color = 0xFFFF6A5E;
                break;
            case BADGER_FEAST:
                title = getContext().getString(R.string.notice_badger_feast);
                detail = "";
                color = 0xFF7CFFB2;
                break;
            case RIVAL:
                title = getContext().getString(R.string.notice_rival);
                detail = getContext().getString(R.string.notice_rival_about);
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
        label(canvas, title, width / 2f, y, 24f * sp, alpha | color & 0xFFFFFF, Paint.Align.CENTER);
        if (!detail.isEmpty()) label(canvas, detail, width / 2f, y + 26f * dp, 14f * sp, alpha | 0xFFFFFF, Paint.Align.CENTER);
    }

    /** نقشه‌ی کل زمین؛ هیچ‌وقت نمی‌چرخد (بالا همیشه شمال است). */
    private void drawRadar(Canvas canvas, HudState.Radar radar) {
        float height = 118f * dp;
        float cell = height / radar.rows;
        float left = 16f * dp, top = 104f * dp;
        float right = left + radar.cols * cell, bottom = top + height;
        shape.setStyle(Paint.Style.FILL);
        shape.setColor(0x99160A32);
        canvas.drawRect(left, top, right, bottom, shape);

        shape.setColor(0xFFA8A8B8);
        for (int i = 0; i < radar.obstacles.length; i += 2) {
            float x = left + radar.obstacles[i] * cell, y = top + radar.obstacles[i + 1] * cell;
            canvas.drawRect(x - cell * 0.5f, y - cell * 0.5f, x + cell * 0.5f, y + cell * 0.5f, shape);
        }
        float unit = Math.max(cell, 2.4f * dp);
        for (int i = radar.snake.length - 2; i >= 0; i -= 2) {
            shape.setColor(i == 0 ? 0xFFFFFFFF : 0xFF57E39A);
            canvas.drawCircle(left + radar.snake[i] * cell, top + radar.snake[i + 1] * cell, unit * (i == 0 ? 0.95f : 0.6f), shape);
        }
        for (int i = 0; i < radar.itemColors.length; i++) {
            shape.setColor(radar.itemColors[i]);
            canvas.drawCircle(left + radar.items[i * 2] * cell, top + radar.items[i * 2 + 1] * cell, unit * 0.8f, shape);
        }
        // مار سرخ: نقطه‌ی قرمز با دور سیاه
        for (int i = 0; i < radar.rival.length; i += 2) {
            float x = left + radar.rival[i] * cell, y = top + radar.rival[i + 1] * cell;
            shape.setColor(0xFF000000);
            canvas.drawCircle(x, y, unit * 0.9f, shape);
            shape.setColor(0xFFFF2A20);
            canvas.drawCircle(x, y, unit * (i == 0 ? 0.75f : 0.5f), shape);
        }
        dot(canvas, radar.badger, left, top, cell, unit * 1.1f, 0xFFFFFFFF);
        dot(canvas, radar.badger, left, top, cell, unit * 0.6f, 0xFF15101A);
        dot(canvas, radar.food, left, top, cell, unit, 0xFFFF5A5A);
        dot(canvas, radar.bonus, left, top, cell, unit, 0xFFFFD23F);

        shape.setStyle(Paint.Style.STROKE);
        shape.setStrokeWidth(1.5f * dp);
        shape.setColor(0xCC6FE3FF);
        canvas.drawRect(left, top, right, bottom, shape);
        shape.setStyle(Paint.Style.FILL);
    }

    private void dot(Canvas canvas, float[] at, float left, float top, float cell, float unit, int color) {
        if (at == null) return;
        shape.setColor(color);
        canvas.drawCircle(left + at[0] * cell, top + at[1] * cell, unit * 1.1f, shape);
    }

    private void drawReady(Canvas canvas, HudState hud, float width, float height) {
        float pulse = 1f + 0.05f * (float) Math.sin(SystemClock.uptimeMillis() / 220.0);
        float y = height * 0.30f;
        HudState.Level stage = hud.stage;
        drawLogo(canvas, width / 2f, y - 74f * dp);
        label(canvas, getContext().getString(R.string.stage_title, numbers.format(stage.number), getContext().getString(StageText.name(stage.number))),
                width / 2f, y - 44f * dp, 22f * sp, 0xFF7CFFB2, Paint.Align.CENTER);
        label(canvas, getContext().getString(R.string.hud_ready_title), width / 2f, y, 32f * sp * pulse, 0xFFFFFFFF, Paint.Align.CENTER);
        String hint = getContext().getString(hud.chaseView ? R.string.hud_ready_hint_chase : R.string.hud_ready_hint_top);
        label(canvas, hint, width / 2f, y + 32f * dp, 14f * sp, 0xFFCFE6FF, Paint.Align.CENTER);
        label(canvas, getContext().getString(R.string.stage_goal, numbers.format(stage.target), clock(Stage.SECONDS)),
                width / 2f, y + 60f * dp, 14f * sp, 0xFFFFFFFF, Paint.Align.CENTER);
        float next = y + 86f * dp;
        if (stage.boss) {
            label(canvas, getContext().getString(R.string.stage_boss), width / 2f, next, 15f * sp, 0xFFFF6A5E, Paint.Align.CENTER);
            next += 24f * dp;
        } else if (stage.obstacles) {
            label(canvas, getContext().getString(R.string.stage_obstacles), width / 2f, next, 14f * sp, 0xFFFFB86B, Paint.Align.CENTER);
            next += 24f * dp;
        }
        String level = getContext().getString(R.string.hud_level, getContext().getString(SettingsDialog.levelName(hud.level)));
        label(canvas, level, width / 2f, next, 15f * sp, 0xFFFFD23F, Paint.Align.CENTER);
        postInvalidateOnAnimation();
    }

    /** لوگو بالای عنوان مرحله؛ در صفحه‌های کوتاه کوچک‌تر یا حذف می‌شود تا روی امتیاز نیفتد. */
    private void drawLogo(Canvas canvas, float centerX, float bottom) {
        float size = Math.min(112f * dp, bottom - 100f * dp);
        if (size < 56f * dp) return;
        logoBounds.set(centerX - size / 2f, bottom - size, centerX + size / 2f, bottom);
        shape.setFilterBitmap(true);
        shape.setColor(0xFFFFFFFF);
        canvas.drawBitmap(logo, null, logoBounds, shape);
    }

    private void drawPaused(Canvas canvas, float width, float height) {
        canvas.drawColor(0x730A0418);
        float y = height * 0.40f;
        label(canvas, getContext().getString(R.string.hud_paused), width / 2f, y, 40f * sp, 0xFFFFFFFF, Paint.Align.CENTER);
        label(canvas, getContext().getString(R.string.hud_resume_hint), width / 2f, y + 44f * dp, 18f * sp, 0xFFCFE6FF, Paint.Align.CENTER);
    }

    private void drawGameOver(Canvas canvas, HudState hud, float width, float height) {
        canvas.drawColor(0x8C0A0418);
        float y = height * 0.40f;
        label(canvas, getContext().getString(R.string.hud_game_over), width / 2f, y, 44f * sp, 0xFFFF7BD5, Paint.Align.CENTER);
        if (hud.mauled) {
            label(canvas, getContext().getString(R.string.hud_mauled), width / 2f, y - 56f * dp, 18f * sp, 0xFFFFB04A, Paint.Align.CENTER);
        }
        if (hud.bitten) {
            label(canvas, getContext().getString(R.string.hud_bitten), width / 2f, y - 56f * dp, 18f * sp, 0xFFFF6A5E, Paint.Align.CENTER);
        }
        label(canvas, getContext().getString(R.string.hud_score, numbers.format(hud.tally.score)),
                width / 2f, y + 52f * dp, 24f * sp, 0xFFFFFFFF, Paint.Align.CENTER);
        if (hud.tally.newBest) {
            label(canvas, getContext().getString(R.string.hud_new_best), width / 2f, y + 90f * dp, 20f * sp, 0xFFFFD23F, Paint.Align.CENTER);
        }
        label(canvas, getContext().getString(R.string.hud_restart), width / 2f, y + 136f * dp, 18f * sp, 0xFFCFE6FF, Paint.Align.CENTER);
    }

    private void label(Canvas canvas, String value, float x, float y, float size, int color, Paint.Align align) {
        text.setTextSize(size);
        text.setColor(color);
        text.setTextAlign(align);
        text.setShadowLayer(6f * dp, 0f, 2f * dp, 0xE6000000);
        canvas.drawText(value, x, y, text);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        float threshold = 24f * dp;
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                startX = event.getX();
                startY = event.getY();
                swiped = false;
                return true;
            case MotionEvent.ACTION_MOVE: {
                float dx = event.getX() - startX, dy = event.getY() - startY;
                if (Math.abs(dx) < threshold && Math.abs(dy) < threshold) return true;
                if (Math.abs(dx) > Math.abs(dy)) input.onSwipe(dx > 0 ? Direction.RIGHT : Direction.LEFT, !swiped);
                else input.onSwipe(dy > 0 ? Direction.DOWN : Direction.UP, !swiped);
                // مبدأ جابه‌جا می‌شود تا بدون برداشتن انگشت بتوان پشت سر هم پیچید
                startX = event.getX();
                startY = event.getY();
                swiped = true;
                return true;
            }
            case MotionEvent.ACTION_UP:
                if (!swiped) input.onTap(event.getX() < getWidth() / 2f);
                return true;
            default:
                return true;
        }
    }
}
