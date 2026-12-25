package com.fantasy.snake.game;

/** پنج سطح سختی: سرعت شروع، بیشترین سرعت (ثانیه برای هر خانه) و تعداد خطرهای همزمان. */
public enum Difficulty {
    VERY_EASY(0.270f, 0.150f, 2),
    EASY(0.235f, 0.120f, 3),
    NORMAL(0.200f, 0.090f, 5),
    HARD(0.170f, 0.078f, 7),
    EXPERT(0.140f, 0.064f, 9);

    public final float startInterval;
    public final float minInterval;
    public final int hazards;

    Difficulty(float startInterval, float minInterval, int hazards) {
        this.startInterval = startInterval;
        this.minInterval = minInterval;
        this.hazards = hazards;
    }

    /** ۱ تا ۵. */
    public int level() {
        return ordinal() + 1;
    }

    public static Difficulty ofLevel(int level) {
        return values()[Math.max(1, Math.min(values().length, level)) - 1];
    }
}
