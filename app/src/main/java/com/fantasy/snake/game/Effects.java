package com.fantasy.snake.game;

/** قدرت‌های فعال مار: ذخیره‌ای (روح، سپر) و زمان‌دار. */
public final class Effects {
    public static final int MAX_CHARGES = 3;
    public static final float SLOW_SECONDS = 8f;
    public static final float TURBO_SECONDS = 6f;
    public static final float MAGNET_SECONDS = 9f;
    public static final float CONFUSE_SECONDS = 5f;

    int ghost;
    int shield;
    float slow;
    float turbo;
    float magnet;
    float confused;

    void reset() {
        ghost = 0;
        shield = 0;
        slow = 0f;
        turbo = 0f;
        magnet = 0f;
        confused = 0f;
    }

    void tick(float seconds) {
        slow = Math.max(0f, slow - seconds);
        turbo = Math.max(0f, turbo - seconds);
        magnet = Math.max(0f, magnet - seconds);
        confused = Math.max(0f, confused - seconds);
    }

    /** دفعاتی که می‌توان از بدن خود رد شد. */
    public int ghost() {
        return ghost;
    }

    /** برخوردهایی با خطر که خنثی می‌شوند. */
    public int shield() {
        return shield;
    }

    /** ثانیه‌های باقی‌مانده. */
    public float slow() {
        return slow;
    }

    public float turbo() {
        return turbo;
    }

    public float magnet() {
        return magnet;
    }

    public float confused() {
        return confused;
    }
}
