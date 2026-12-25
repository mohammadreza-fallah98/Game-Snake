package com.fantasy.snake.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.View;

/** دکمه‌ی گرد بازی با فلش یا آیکون دوربین. فلش‌ها روی لمس اول (بدون تأخیر) عمل می‌کنند. */
@SuppressLint("ViewConstructor")
public final class RoundButton extends View {
    public enum Icon { UP, RIGHT, DOWN, LEFT, CAMERA, SOUND, PAUSE, SETTINGS }

    private final Icon icon;
    private final boolean actOnDown;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint glyph = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private String label = "";
    private boolean toggled;

    public RoundButton(Context context, Icon icon, Runnable action) {
        super(context);
        this.icon = icon;
        this.actOnDown = icon.ordinal() <= Icon.LEFT.ordinal();
        ring.setStyle(Paint.Style.STROKE);
        ring.setColor(0xB36FE3FF);
        ring.setStrokeWidth(2f * getResources().getDisplayMetrics().density);
        glyph.setColor(0xFFFFFFFF);
        glyph.setTypeface(Typeface.DEFAULT_BOLD);
        glyph.setTextAlign(Paint.Align.CENTER);
        setClickable(true);
        setFocusable(true);
        setOnClickListener(view -> action.run());
    }

    /** متن زیر آیکون دوربین (نمایی که با زدن دکمه می‌رویم) و توضیح دسترس‌پذیری. */
    public void describe(String visibleLabel, String description) {
        label = visibleLabel;
        setContentDescription(description);
        invalidate();
    }

    /** حالت دکمه‌های دوحالته (صدا قطع است / بازی متوقف است) و توضیح دسترس‌پذیری آن‌ها. */
    public void showToggle(boolean on, String description) {
        toggled = on;
        setContentDescription(description);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float cx = getWidth() / 2f, cy = getHeight() / 2f;
        float radius = Math.min(cx, cy) - ring.getStrokeWidth();
        boolean active = isPressed() || isFocused();
        fill.setColor(active ? 0xCC6A3FC0 : 0x8C23114A);
        canvas.drawCircle(cx, cy, radius, fill);
        canvas.drawCircle(cx, cy, radius, ring);
        if (icon == Icon.CAMERA) drawCamera(canvas, cx, cy, radius);
        else if (icon == Icon.SOUND) drawSpeaker(canvas, cx, cy, radius);
        else if (icon == Icon.PAUSE) drawPause(canvas, cx, cy, radius);
        else if (icon == Icon.SETTINGS) drawGear(canvas, cx, cy, radius);
        else drawArrow(canvas, cx, cy, radius);
    }

    private void drawGear(Canvas canvas, float cx, float cy, float radius) {
        canvas.save();
        for (int tooth = 0; tooth < 8; tooth++) {
            canvas.drawRect(cx - radius * 0.09f, cy - radius * 0.56f, cx + radius * 0.09f, cy - radius * 0.30f, glyph);
            canvas.rotate(45f, cx, cy);
        }
        canvas.restore();
        canvas.drawCircle(cx, cy, radius * 0.38f, glyph);
        fill.setColor(0xFF23114A);
        canvas.drawCircle(cx, cy, radius * 0.16f, fill);
    }

    /** دو میله‌ی توقف؛ وقتی بازی متوقف است مثلث ادامه. */
    private void drawPause(Canvas canvas, float cx, float cy, float radius) {
        float r = radius;
        if (toggled) {
            path.reset();
            path.moveTo(cx - r * 0.24f, cy - r * 0.40f);
            path.lineTo(cx + r * 0.42f, cy);
            path.lineTo(cx - r * 0.24f, cy + r * 0.40f);
            path.close();
            canvas.drawPath(path, glyph);
        } else {
            canvas.drawRect(cx - r * 0.30f, cy - r * 0.38f, cx - r * 0.08f, cy + r * 0.38f, glyph);
            canvas.drawRect(cx + r * 0.08f, cy - r * 0.38f, cx + r * 0.30f, cy + r * 0.38f, glyph);
        }
    }

    private void drawSpeaker(Canvas canvas, float cx, float cy, float radius) {
        float r = radius;
        path.reset();
        path.moveTo(cx - r * 0.52f, cy - r * 0.18f);
        path.lineTo(cx - r * 0.30f, cy - r * 0.18f);
        path.lineTo(cx - r * 0.02f, cy - r * 0.44f);
        path.lineTo(cx - r * 0.02f, cy + r * 0.44f);
        path.lineTo(cx - r * 0.30f, cy + r * 0.18f);
        path.lineTo(cx - r * 0.52f, cy + r * 0.18f);
        path.close();
        canvas.drawPath(path, glyph);
        if (toggled) {
            canvas.drawLine(cx + r * 0.14f, cy - r * 0.2f, cx + r * 0.5f, cy + r * 0.2f, ring);
            canvas.drawLine(cx + r * 0.14f, cy + r * 0.2f, cx + r * 0.5f, cy - r * 0.2f, ring);
        } else {
            canvas.drawArc(cx - r * 0.26f, cy - r * 0.26f, cx + r * 0.26f, cy + r * 0.26f, -48f, 96f, false, ring);
            canvas.drawArc(cx - r * 0.50f, cy - r * 0.50f, cx + r * 0.50f, cy + r * 0.50f, -48f, 96f, false, ring);
        }
    }

    private void drawArrow(Canvas canvas, float cx, float cy, float radius) {
        float size = radius * 0.45f;
        path.reset();
        path.moveTo(cx, cy - size);
        path.lineTo(cx + size, cy + size * 0.65f);
        path.lineTo(cx - size, cy + size * 0.65f);
        path.close();
        canvas.save();
        canvas.rotate(icon.ordinal() * 90f, cx, cy);
        canvas.drawPath(path, glyph);
        canvas.restore();
    }

    private void drawCamera(Canvas canvas, float cx, float cy, float radius) {
        float w = radius * 0.62f, h = radius * 0.40f, top = cy - radius * 0.48f;
        canvas.drawRoundRect(cx - w / 2f - radius * 0.1f, top, cx + w / 2f - radius * 0.1f, top + h,
                radius * 0.08f, radius * 0.08f, glyph);
        path.reset();
        path.moveTo(cx + w / 2f - radius * 0.06f, top + h / 2f);
        path.lineTo(cx + w / 2f + radius * 0.22f, top + h * 0.05f);
        path.lineTo(cx + w / 2f + radius * 0.22f, top + h * 0.95f);
        path.close();
        canvas.drawPath(path, glyph);
        glyph.setTextSize(radius * 0.42f);
        canvas.drawText(label, cx, cy + radius * 0.52f, glyph);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!actOnDown) return super.onTouchEvent(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                setPressed(true);
                performClick();
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                setPressed(false);
                break;
            default:
                break;
        }
        return true;
    }

    @Override
    protected void drawableStateChanged() {
        super.drawableStateChanged();
        invalidate();
    }
}
