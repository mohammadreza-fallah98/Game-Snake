package com.fantasy.snake.game;

/** هر چیزی که جز خوراکی روی برد ظاهر می‌شود: شیشه‌ی جادویی، خطر و جایزه‌ی متحرک. */
public enum ItemType {
    GHOST(Kind.POTION, 0, 12f, 0f, 0xB070FF),
    SHIELD(Kind.POTION, 0, 12f, 0f, 0x3FA9FF),
    SLOW(Kind.POTION, 0, 12f, 0f, 0x4BE08A),
    TURBO(Kind.POTION, 0, 12f, 0f, 0xFFD21F),
    MAGNET(Kind.POTION, 0, 12f, 0f, 0xFF5A5A),
    SHRINK(Kind.POTION, 0, 12f, 0f, 0xFF7AC8),
    MYSTERY(Kind.POTION, 0, 12f, 0f, 0xF2F2FF),
    THORN(Kind.HAZARD, 1, 25f, 0f, 0xFF3B30),
    BOMB(Kind.HAZARD, 3, 15f, 0f, 0xFF6A00),
    POISON(Kind.HAZARD, 0, 14f, 0f, 0x8CFF2B),
    SPIKE_BALL(Kind.HAZARD, 2, 20f, 0.55f, 0xFF3B6B),
    MOUSE(Kind.PRIZE, 3, 16f, 0.6f, 0xFFC98A),
    BUTTERFLY(Kind.PRIZE, 2, 14f, 0.4f, 0x66E6FF),
    STAR(Kind.PRIZE, 8, 7f, 0.25f, 0xFFF06A);

    public enum Kind { POTION, HAZARD, PRIZE }

    public final Kind kind;
    /** خطر: تعداد خانه‌ای که کم می‌شود؛ جایزه: امتیاز. */
    public final int value;
    /** ثانیه تا ناپدید شدن. */
    public final float lifetime;
    /** ثانیه برای هر خانه حرکت؛ صفر یعنی ثابت. */
    public final float movePeriod;
    /** رنگ شاخص (RGB) برای حلقه، رادار و راهنما. */
    public final int color;

    ItemType(Kind kind, int value, float lifetime, float movePeriod, int color) {
        this.kind = kind;
        this.value = value;
        this.lifetime = lifetime;
        this.movePeriod = movePeriod;
        this.color = color;
    }
}
