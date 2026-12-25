package com.fantasy.snake.ui;

import android.annotation.SuppressLint;
import android.content.Context;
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
import com.fantasy.snake.game.SnakeGame;
import com.fantasy.snake.scene.HudState;

import java.text.NumberFormat;

/** امتیاز، رادار، پیام‌ها و حرکت‌های لمسی روی صحنه‌ی سه‌بعدی. */
@SuppressLint("ViewConstructor")
public final class HudView extends View {
    public interface Input {
        void onSwipe(Direction direction);

        void onTap(boolean leftHalf);
    }

    private static final long POP_MILLIS = 260L;

    private final Input input;
    private final float dp;
    private final float sp;
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shape = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path clip = new Path();
    private final NumberFormat numbers = NumberFormat.getIntegerInstance();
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
        drawScore(canvas, hud);
        if (hud.chaseView && hud.snake != null) drawRadar(canvas, hud);
        if (hud.bonusLeft > 0f && hud.state == SnakeGame.State.PLAYING) drawBonus(canvas, hud, width);
        if (hud.state == SnakeGame.State.READY) drawReady(canvas, hud, width, height);
        if (hud.state == SnakeGame.State.PAUSED) drawPaused(canvas, width, height);
        if (hud.showGameOver) drawGameOver(canvas, hud, width, height);
    }

    private void drawScore(Canvas canvas, HudState hud) {
        long now = SystemClock.uptimeMillis();
        if (hud.score != shownScore) {
            if (hud.score > shownScore) popStart = now;
            shownScore = hud.score;
        }
        float pop = Math.max(0f, 1f - (now - popStart) / (float) POP_MILLIS);
        label(canvas, getContext().getString(R.string.hud_score, numbers.format(hud.score)),
                16f * dp, 46f * dp, 28f * sp * (1f + 0.3f * pop), pop > 0f ? 0xFFFFE27A : 0xFFFFFFFF, Paint.Align.LEFT);
        label(canvas, getContext().getString(R.string.hud_best, numbers.format(hud.best)),
                16f * dp, 70f * dp, 15f * sp, 0xFFBFD6FF, Paint.Align.LEFT);
    }

    /** رادار رو به جلو: بالای دایره همیشه جلوی مار است. */
    private void drawRadar(Canvas canvas, HudState hud) {
        float radius = 56f * dp;
        float cx = 16f * dp + radius, cy = 88f * dp + radius;
        float cell = radius * 2f / (float) Math.hypot(SnakeGame.COLS, SnakeGame.ROWS);
        shape.setStyle(Paint.Style.FILL);
        shape.setColor(0x80160A32);
        canvas.drawCircle(cx, cy, radius, shape);

        canvas.save();
        clip.reset();
        clip.addCircle(cx, cy, radius, Path.Direction.CW);
        canvas.clipPath(clip);
        canvas.rotate(hud.yawDegrees, cx, cy);
        float left = cx - SnakeGame.COLS * cell / 2f, top = cy - SnakeGame.ROWS * cell / 2f;
        shape.setStyle(Paint.Style.STROKE);
        shape.setStrokeWidth(1.5f * dp);
        shape.setColor(0xCC6FE3FF);
        canvas.drawRect(left, top, left + SnakeGame.COLS * cell, top + SnakeGame.ROWS * cell, shape);
        shape.setStyle(Paint.Style.FILL);
        for (int i = hud.snake.length - 2; i >= 0; i -= 2) {
            shape.setColor(i == 0 ? 0xFFFFFFFF : 0xFF57E39A);
            canvas.drawCircle(left + hud.snake[i] * cell, top + hud.snake[i + 1] * cell, cell * (i == 0 ? 0.95f : 0.6f), shape);
        }
        dot(canvas, hud.food, left, top, cell, 0xFFFF5A5A);
        dot(canvas, hud.bonus, left, top, cell, 0xFFFFD23F);
        canvas.restore();

        shape.setStyle(Paint.Style.STROKE);
        shape.setStrokeWidth(2f * dp);
        shape.setColor(0x66FFFFFF);
        canvas.drawCircle(cx, cy, radius, shape);
        shape.setStyle(Paint.Style.FILL);
    }

    private void dot(Canvas canvas, float[] at, float left, float top, float cell, int color) {
        if (at == null) return;
        shape.setColor(color);
        canvas.drawCircle(left + at[0] * cell, top + at[1] * cell, cell * 1.2f, shape);
    }

    private void drawBonus(Canvas canvas, HudState hud, float width) {
        float half = 70f * dp, top = 100f * dp, right = width - 16f * dp;
        label(canvas, getContext().getString(R.string.hud_bonus), right, top, 13f * sp, 0xFFFFD23F, Paint.Align.RIGHT);
        shape.setColor(0x66000000);
        canvas.drawRoundRect(right - half * 2f, top + 8f * dp, right, top + 16f * dp, 4f * dp, 4f * dp, shape);
        shape.setColor(0xFFFFD23F);
        canvas.drawRoundRect(right - half * 2f * hud.bonusLeft, top + 8f * dp, right, top + 16f * dp, 4f * dp, 4f * dp, shape);
    }

    private void drawReady(Canvas canvas, HudState hud, float width, float height) {
        float pulse = 1f + 0.05f * (float) Math.sin(SystemClock.uptimeMillis() / 220.0);
        float y = height * 0.30f;
        label(canvas, getContext().getString(R.string.hud_ready_title), width / 2f, y, 32f * sp * pulse, 0xFFFFFFFF, Paint.Align.CENTER);
        String hint = getContext().getString(hud.chaseView ? R.string.hud_ready_hint_chase : R.string.hud_ready_hint_top);
        label(canvas, hint, width / 2f, y + 36f * dp, 15f * sp, 0xFFCFE6FF, Paint.Align.CENTER);
        postInvalidateOnAnimation();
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
        label(canvas, getContext().getString(R.string.hud_score, numbers.format(hud.score)),
                width / 2f, y + 52f * dp, 24f * sp, 0xFFFFFFFF, Paint.Align.CENTER);
        if (hud.newBest) {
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
                if (Math.abs(dx) > Math.abs(dy)) input.onSwipe(dx > 0 ? Direction.RIGHT : Direction.LEFT);
                else input.onSwipe(dy > 0 ? Direction.DOWN : Direction.UP);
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
